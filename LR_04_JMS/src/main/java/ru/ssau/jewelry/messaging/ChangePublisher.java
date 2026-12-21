package ru.ssau.jewelry.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.ssau.jewelry.config.JmsConfig;

@Component
public class ChangePublisher {
    private static final Logger LOG = LoggerFactory.getLogger(ChangePublisher.class);
    private final JmsTemplate jms;
    private final ObjectMapper mapper;

    public ChangePublisher(JmsTemplate jms, ObjectMapper mapper) {
        this.jms = jms;
        this.mapper = mapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(EntityChange change) {
        try {
            String json = mapper.writeValueAsString(change);
            jms.send(JmsConfig.TOPIC, session -> session.createTextMessage(json));
        } catch (JsonProcessingException | RuntimeException ex) {
            LOG.error("Изменения сохранены в БД, но не удалось отправить событие {} в JMS", change.eventId(), ex);
        }
    }
}
