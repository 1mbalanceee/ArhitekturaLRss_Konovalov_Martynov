package ru.ssau.jewelry.messaging;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import ru.ssau.jewelry.config.JmsConfig;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
import ru.ssau.jewelry.messaging.EntityChange.EventType;

@Component
public class NotificationMessageListener {
    private final ChangeReader reader;
    private final JavaMailSender mail;
    private final String from;
    private final String[] to;
    private final int threshold;

    public NotificationMessageListener(ChangeReader reader, JavaMailSender mail,
                                       @Value("${notifications.from}") String from,
                                       @Value("${notifications.to}") String[] to,
                                       @Value("${notifications.threshold}") int threshold) {
        this.reader = reader;
        this.mail = mail;
        this.from = from;
        this.to = to;
        this.threshold = threshold;
    }

    @JmsListener(id = "notifications", destination = JmsConfig.TOPIC, subscription = "notification-subscription")
    public void receive(Message message) throws JMSException {
        reader.read(message).filter(this::crossedThreshold).ifPresent(this::notifyManager);
    }

    private boolean crossedThreshold(EntityChange change) {
        return change.entityType() == EntityType.PRODUCT && change.eventType() == EventType.UPDATE
                && change.oldValues().get("stock").intValue() >= threshold
                && change.newValues().get("stock").intValue() < threshold;
    }

    private void notifyManager(EntityChange change) {
        ObjectNode product = change.newValues();
        String sku = product.get("sku").asText();
        String category = product.path("categoryName").asText("№" + product.get("categoryId").asText());
        SimpleMailMessage letter = new SimpleMailMessage();
        letter.setFrom(from);
        letter.setTo(to);
        letter.setSubject("Низкий остаток изделия " + sku);
        letter.setText("""
                Изделие: %s
                Артикул: %s
                Категория: %s
                Предыдущий остаток: %d шт.
                Текущий остаток: %d шт.
                Минимальный остаток: %d шт.

                Рекомендуется пополнить товарный запас.
                """.formatted(product.get("name").asText(), sku, category,
                change.oldValues().get("stock").intValue(), product.get("stock").intValue(), threshold));
        mail.send(letter);
    }
}
