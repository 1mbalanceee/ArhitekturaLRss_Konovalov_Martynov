package ru.ssau.jewelry;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.listener.DefaultMessageListenerContainer;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import ru.ssau.jewelry.config.JmsConfig;
import ru.ssau.jewelry.dto.ProductForm;
import ru.ssau.jewelry.messaging.EntityChange;
import ru.ssau.jewelry.service.ProductService;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static ru.ssau.jewelry.TestData.category;

@Testcontainers
@DirtiesContext
@SpringBootTest(properties = "notifications.threshold=3")
class MessagingIT {
    private static final String PASSWORD = UUID.randomUUID().toString();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.6")
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("sql").toAbsolutePath()),
                    "/docker-entrypoint-initdb.d");

    @Container
    static final GenericContainer<?> BROKER = new GenericContainer<>("apache/activemq-artemis:2.40.0-alpine")
            .withEnv("ARTEMIS_USER", "jewelry")
            .withEnv("ARTEMIS_PASSWORD", PASSWORD)
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("broker/broker.xml").toAbsolutePath()),
                    "/var/lib/artemis-instance/etc-override/broker.xml")
            .withExposedPorts(61616);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.artemis.broker-url", () -> "tcp://" + BROKER.getHost() + ":" + BROKER.getMappedPort(61616));
        registry.add("spring.artemis.user", () -> "jewelry");
        registry.add("spring.artemis.password", () -> PASSWORD);
    }

    @Autowired ProductService products;
    @Autowired TransactionTemplate transactions;
    @Autowired JmsTemplate jms;
    @Autowired JmsListenerEndpointRegistry listeners;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean JavaMailSender mail;

    @Test
    void onlyCommittedChangeReachesBothSubscriptionsEvenWhenMailIsOffline() {
        ProductForm form = products.findForm(1L);
        form.setPrice(new BigDecimal("25990"));
        form.setWeightGrams(new BigDecimal("3.2"));
        form.setSku(" ring-001 ");
        products.save(form);

        form.setStock(1);
        transactions.executeWithoutResult(status -> {
            products.save(form);
            status.setRollbackOnly();
        });
        assertEquals(5, products.findForm(1L).getStock());

        var notifications = (DefaultMessageListenerContainer) listeners.getListenerContainer("notifications");
        notifications.shutdown();
        try {
            form.setStock(2);
            products.save(form);
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
                var history = jdbc.queryForList("""
                        select old_values->>'stock' as before, new_values->>'stock' as after
                        from audit_log where entity_type = 'PRODUCT' and entity_id = 1
                        """);
                assertEquals(1, history.size());
                assertEquals("5", history.getFirst().get("before"));
                assertEquals("2", history.getFirst().get("after"));
            });
            verifyNoInteractions(mail);
        } finally {
            notifications.initialize();
            notifications.start();
        }
        verify(mail, timeout(10000)).send(argThat((SimpleMailMessage letter) ->
                letter.getSubject().contains("RING-001") && letter.getText().contains("Текущий остаток: 2 шт.")));
    }

    @Test
    void temporaryMailFailureRetriesOnlyTheNotification() {
        doThrow(new MailSendException("SMTP временно недоступен")).doNothing()
                .when(mail).send(any(SimpleMailMessage.class));
        ProductForm form = products.findForm(2L);
        form.setStock(0);
        var audit = (DefaultMessageListenerContainer) listeners.getListenerContainer("audit");
        audit.shutdown();
        try {
            products.save(form);
            verify(mail, timeout(12000).times(2)).send(any(SimpleMailMessage.class));
            assertEquals(0, productAuditCount(2L));
        } finally {
            audit.initialize();
            audit.start();
        }
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertEquals(1, productAuditCount(2L)));
    }

    private int productAuditCount(long id) {
        return jdbc.queryForObject("select count(*) from audit_log where entity_type = 'PRODUCT' and entity_id = ?",
                Integer.class, id);
    }

    @Test
    void rejectsMalformedMessagesAndStoresRepeatedEventOnce() throws Exception {
        var values = EntityChange.snapshot(category(42L, 0));
        var create = EntityChange.of(EntityChange.EntityType.CATEGORY, 42L, null, values);
        String json = mapper.writeValueAsString(create);
        jms.send(JmsConfig.TOPIC, session -> session.createBytesMessage());
        jms.convertAndSend(JmsConfig.TOPIC, "{");
        jms.convertAndSend(JmsConfig.TOPIC, json.replace("CREATE", "UPDATE")
                .replace(create.eventId().toString(), UUID.randomUUID().toString()));
        jms.convertAndSend(JmsConfig.TOPIC, json);
        jms.convertAndSend(JmsConfig.TOPIC, json);
        var delete = EntityChange.of(EntityChange.EntityType.CATEGORY, 42L, values, null);
        jms.convertAndSend(JmsConfig.TOPIC, mapper.writeValueAsString(delete));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertEquals(
                List.of(create.eventId(), delete.eventId()),
                jdbc.queryForList("select event_id from audit_log where entity_type = 'CATEGORY' order by id", UUID.class)));
        verifyNoInteractions(mail);
    }
}
