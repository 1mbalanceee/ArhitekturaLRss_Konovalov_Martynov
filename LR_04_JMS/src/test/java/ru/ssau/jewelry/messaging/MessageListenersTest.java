package ru.ssau.jewelry.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.jms.BytesMessage;
import jakarta.jms.TextMessage;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
import ru.ssau.jewelry.model.Product;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static ru.ssau.jewelry.TestData.*;

class MessageListenersTest {
    private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();
    private final ChangeReader reader = new ChangeReader(mapper);
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final NotificationMessageListener listener = new NotificationMessageListener(reader, mail,
            "notifications@jewelry.example", new String[]{"manager@jewelry.example", "shop@jewelry.example"}, 3);

    @ParameterizedTest
    @CsvSource({"5,2,true", "3,2,true", "3,0,true", "5,3,false", "2,1,false", "2,10,false", "5,5,false"})
    void sendsOnlyOnDownwardCrossing(int before, int after, boolean expected) throws Exception {
        ObjectNode oldValues = snapshot(before);
        ObjectNode newValues = snapshot(after).put("price", 1500);
        listener.receive(message(EntityChange.of(EntityType.PRODUCT, 1L, oldValues, newValues)));
        if (!expected) {
            verifyNoInteractions(mail);
            return;
        }
        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        SimpleMailMessage letter = sent.getValue();
        assertEquals("notifications@jewelry.example", letter.getFrom());
        assertArrayEquals(new String[]{"manager@jewelry.example", "shop@jewelry.example"}, letter.getTo());
        assertEquals("Низкий остаток изделия RING-001", letter.getSubject());
        assertTrue(letter.getText().contains("Изделие: Кольцо"));
        assertTrue(letter.getText().contains("Категория: Кольца"));
        assertTrue(letter.getText().contains("Предыдущий остаток: " + before + " шт."));
        assertTrue(letter.getText().contains("Текущий остаток: " + after + " шт."));
        assertTrue(letter.getText().contains("Минимальный остаток: 3 шт."));
    }

    @Test
    void ignoresCreationDeletionAndCategoryChanges() throws Exception {
        listener.receive(message(EntityChange.of(EntityType.PRODUCT, 1L, null, snapshot(0))));
        listener.receive(message(EntityChange.of(EntityType.PRODUCT, 1L, snapshot(5), null)));
        var category = EntityChange.snapshot(category(1L, 0));
        listener.receive(message(EntityChange.of(EntityType.CATEGORY, 1L, category, category.deepCopy().put("name", "Цепи"))));
        verifyNoInteractions(mail);
    }

    @Test
    void validatesEnvelopeAndSnapshots() throws Exception {
        var change = EntityChange.of(EntityType.PRODUCT, 1L, snapshot(5), snapshot(2));
        String json = mapper.writeValueAsString(change);
        assertEquals(change.eventId(), reader.read(text(json)).orElseThrow().eventId());
        assertTrue(reader.read(mock(BytesMessage.class)).isEmpty());
        assertTrue(reader.read(text(null)).isEmpty());
        assertTrue(reader.read(text("null")).isEmpty());
        assertTrue(reader.read(text("broken")).isEmpty());
        assertTrue(reader.read(text(json.replace("UPDATE", "CREATE"))).isEmpty());
        assertTrue(reader.read(text(json.replace("UPDATE", "UPSERT"))).isEmpty());
        assertTrue(reader.read(text(json.replace("PRODUCT", "UNKNOWN"))).isEmpty());
        assertTrue(reader.read(text(json.replace("eventId", "missing"))).isEmpty());
        assertTrue(reader.read(text(json.replace("stock", "missing"))).isEmpty());
        assertTrue(reader.read(text(json.replace("\"stock\":2", "\"stock\":-1"))).isEmpty());
        assertTrue(reader.read(text(json.replace("\"stock\":2", "\"stock\":\"2\""))).isEmpty());
        assertTrue(reader.read(message(EntityChange.of(EntityType.PRODUCT, 0L, null, snapshot(1)))).isEmpty());
    }

    @Test
    void distinguishesMissingFieldsFromNulls() throws Exception {
        ObjectNode category = EntityChange.snapshot(category(1L, 0));
        var create = EntityChange.of(EntityType.CATEGORY, 1L, null, category);
        assertTrue(reader.read(message(create)).isPresent());
        category.remove("description");
        assertTrue(reader.read(message(create)).isEmpty());
        category.put("description", 42);
        assertTrue(reader.read(message(create)).isEmpty());

        ObjectNode product = snapshot(1);
        product.remove("categoryName");
        var delete = EntityChange.of(EntityType.PRODUCT, 1L, product, null);
        assertTrue(reader.read(message(delete)).isPresent());
        product.putNull("categoryName");
        assertTrue(reader.read(message(delete)).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sku", "name", "metal", "fineness", "weightGrams", "price", "stock", "categoryId"})
    void rejectsMissingProductFieldsEvenWhenReplacedByAnotherField(String field) throws Exception {
        ObjectNode product = snapshot(2);
        product.set("unknown", product.remove(field));
        assertTrue(reader.read(message(EntityChange.of(EntityType.PRODUCT, 1L, snapshot(5), product))).isEmpty());
    }

    @Test
    void checksProductLimitsAndRejectsUnchangedUpdates() throws Exception {
        ObjectNode values = snapshot(Integer.MAX_VALUE).put("fineness", 999).put("categoryId", Long.MAX_VALUE)
                .put("weightGrams", new BigDecimal("9999999.999")).put("price", new BigDecimal("9999999999.990"));
        assertTrue(reader.read(message(EntityChange.of(EntityType.PRODUCT, 1L, null, values))).isPresent());
        for (ObjectNode invalid : List.of(
                values.deepCopy(), values.deepCopy().put("extra", 1), values.deepCopy().put("sku", 123),
                values.deepCopy().put("sku", "ring"), values.deepCopy().put("metal", " "),
                values.deepCopy().put("fineness", 1000), values.deepCopy().put("categoryId", 0),
                values.deepCopy().put("stock", 2147483648L), values.deepCopy().put("stock", 2.5),
                values.deepCopy().put("price", new BigDecimal("0.001")), values.deepCopy().put("price", 0),
                values.deepCopy().put("weightGrams", 10000000))) {
            assertTrue(reader.read(message(EntityChange.of(EntityType.PRODUCT, 1L, values, invalid))).isEmpty(),
                    invalid::toString);
        }
    }

    private ObjectNode snapshot(int stock) {
        Product item = product(1L, 0);
        item.setStock(stock);
        item.setSku("RING-001");
        item.setName("Кольцо");
        item.setMetal("Золото");
        item.setFineness(585);
        item.setPrice(new BigDecimal("1990.00"));
        item.setWeightGrams(new BigDecimal("2.500"));
        return EntityChange.snapshot(item);
    }

    private TextMessage message(EntityChange event) throws Exception {
        return text(mapper.writeValueAsString(event));
    }

    private TextMessage text(String body) throws Exception {
        TextMessage message = mock(TextMessage.class);
        when(message.getText()).thenReturn(body);
        return message;
    }
}
