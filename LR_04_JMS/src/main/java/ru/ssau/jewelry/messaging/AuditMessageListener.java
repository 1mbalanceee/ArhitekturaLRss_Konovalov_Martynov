package ru.ssau.jewelry.messaging;

import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.ssau.jewelry.config.JmsConfig;
import ru.ssau.jewelry.model.AuditLog;
import ru.ssau.jewelry.repository.AuditLogRepository;

@Component
public class AuditMessageListener {
    private final ChangeReader reader;
    private final AuditLogRepository audit;

    public AuditMessageListener(ChangeReader reader, AuditLogRepository audit) {
        this.reader = reader;
        this.audit = audit;
    }

    @Transactional
    @JmsListener(id = "audit", destination = JmsConfig.TOPIC, subscription = "audit-subscription")
    public void receive(Message message) throws JMSException {
        reader.read(message)
                .filter(change -> !audit.existsByEventId(change.eventId()))
                .ifPresent(change -> audit.save(new AuditLog(change)));
    }
}
