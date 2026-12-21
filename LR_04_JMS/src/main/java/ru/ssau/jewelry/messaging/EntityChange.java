package ru.ssau.jewelry.messaging;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.UUID;
import ru.ssau.jewelry.model.Category;
import ru.ssau.jewelry.model.Product;

public record EntityChange(UUID eventId, EventType eventType, EntityType entityType, Long entityId,
                           Instant occurredAt, ObjectNode oldValues, ObjectNode newValues) {
    public enum EventType { CREATE, UPDATE, DELETE }
    public enum EntityType { CATEGORY, PRODUCT }

    public static EntityChange of(EntityType type, Long id, ObjectNode before, ObjectNode after) {
        EventType operation = before == null ? EventType.CREATE
                : after == null ? EventType.DELETE : EventType.UPDATE;
        return new EntityChange(UUID.randomUUID(), operation, type, id, Instant.now(), before, after);
    }

    public static ObjectNode snapshot(Category category) {
        return JsonNodeFactory.instance.objectNode()
                .put("name", category.getName())
                .put("description", category.getDescription());
    }

    public static ObjectNode snapshot(Product product) {
        return JsonNodeFactory.instance.objectNode()
                .put("sku", product.getSku())
                .put("name", product.getName())
                .put("metal", product.getMetal())
                .put("fineness", product.getFineness())
                .put("weightGrams", product.getWeightGrams())
                .put("price", product.getPrice())
                .put("stock", product.getStock())
                .put("categoryId", product.getCategory().getId())
                .put("categoryName", product.getCategory().getName());
    }
}
