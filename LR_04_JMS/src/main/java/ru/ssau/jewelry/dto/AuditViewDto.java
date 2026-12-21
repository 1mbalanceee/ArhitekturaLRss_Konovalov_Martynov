package ru.ssau.jewelry.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
import ru.ssau.jewelry.messaging.EntityChange.EventType;
import ru.ssau.jewelry.model.AuditLog;

public record AuditViewDto(String time, String operation, String entity, Long id, List<String> details) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
            .withZone(ZoneId.of("Europe/Samara"));

    public static AuditViewDto from(AuditLog log) {
        String operation = switch (log.getEventType()) {
            case CREATE -> "Создание";
            case UPDATE -> "Изменение";
            case DELETE -> "Удаление";
        };
        boolean product = log.getEntityType() == EntityType.PRODUCT;
        List<String> details = new ArrayList<>();
        add(details, log, "name", "Название");
        if (product) {
            add(details, log, "sku", "Артикул");
            add(details, log, "metal", "Металл");
            add(details, log, "fineness", "Проба");
            add(details, log, "weightGrams", "Вес, г");
            add(details, log, "price", "Цена");
            add(details, log, "stock", "Остаток");
            add(details, log, "categoryId", "Категория");
        } else {
            add(details, log, "description", "Описание");
        }
        return new AuditViewDto(TIME.format(log.getOccurredAt()), operation,
                product ? "Изделие" : "Категория", log.getEntityId(), details);
    }

    private static void add(List<String> details, AuditLog log, String key, String label) {
        String before = value(log.getOldValues(), key);
        String after = value(log.getNewValues(), key);
        if (!Objects.equals(before, after)) {
            String text = log.getEventType() == EventType.UPDATE
                    ? Objects.toString(before, "-") + " → " + Objects.toString(after, "-")
                    : before == null ? after : before;
            details.add(label + ": " + text);
        }
    }

    private static String value(JsonNode snapshot, String key) {
        if (snapshot == null || !snapshot.hasNonNull(key)) {
            return null;
        }
        JsonNode field = snapshot.get(key);
        return switch (key) {
            case "categoryId" -> snapshot.path("categoryName").asText("№" + field.asText());
            case "price", "weightGrams" -> field.decimalValue().setScale(key.equals("price") ? 2 : 3)
                    .toPlainString().replace('.', ',');
            default -> field.asText();
        };
    }
}
