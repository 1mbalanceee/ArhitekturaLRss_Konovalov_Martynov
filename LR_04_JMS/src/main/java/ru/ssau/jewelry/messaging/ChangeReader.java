package ru.ssau.jewelry.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;

import static com.fasterxml.jackson.databind.DeserializationFeature.*;

@Component
public class ChangeReader {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeReader.class);
    private final ObjectReader reader;

    public ChangeReader(ObjectMapper mapper) {
        reader = mapper.readerFor(EntityChange.class)
                .with(FAIL_ON_UNKNOWN_PROPERTIES, FAIL_ON_MISSING_CREATOR_PROPERTIES, FAIL_ON_TRAILING_TOKENS,
                        FAIL_ON_READING_DUP_TREE_KEY, FAIL_ON_NUMBERS_FOR_ENUMS, USE_BIG_DECIMAL_FOR_FLOATS)
                .without(ACCEPT_FLOAT_AS_INT);
    }

    public Optional<EntityChange> read(Message message) throws JMSException {
        String body = message instanceof TextMessage text ? text.getText() : null;
        if (body == null) {
            return skip(message, "ожидается TextMessage с текстом");
        }
        try {
            EntityChange change = reader.readValue(body);
            return validEvent(change) ? Optional.of(change) : skip(message, "неверная структура события");
        } catch (JsonProcessingException ex) {
            return skip(message, "некорректный JSON");
        }
    }

    private static Optional<EntityChange> skip(Message message, String reason) throws JMSException {
        LOG.warn("Пропущено сообщение {}: {}", message.getJMSMessageID(), reason);
        return Optional.empty();
    }

    private static boolean validEvent(EntityChange change) {
        if (change == null || change.eventId() == null || change.occurredAt() == null
                || change.entityId() == null || change.entityId() <= 0
                || change.eventType() == null || change.entityType() == null) {
            return false;
        }
        ObjectNode before = change.oldValues();
        ObjectNode after = change.newValues();
        EntityType type = change.entityType();
        return switch (change.eventType()) {
            case CREATE -> before == null && validSnapshot(type, after);
            case UPDATE -> validSnapshot(type, before) && validSnapshot(type, after) && !before.equals(after);
            case DELETE -> validSnapshot(type, before) && after == null;
        };
    }

    private static boolean validSnapshot(EntityType type, ObjectNode values) {
        return values != null && hasText(values.path("name")) && switch (type) {
            case CATEGORY -> validCategory(values);
            case PRODUCT -> validProduct(values);
        };
    }

    private static boolean validCategory(ObjectNode values) {
        JsonNode description = values.path("description");
        return values.size() == 2 && (description.isNull() || description.isTextual());
    }

    private static boolean validProduct(ObjectNode values) {
        String sku = values.path("sku").textValue();
        JsonNode categoryName = values.get("categoryName");
        boolean validFields = categoryName == null ? values.size() == 8 : values.size() == 9 && hasText(categoryName);
        return validFields
                && sku != null && sku.matches("[A-Z0-9-]{1,40}")
                && hasText(values.path("metal"))
                && integer(values.path("fineness"), 1, 999)
                && integer(values.path("stock"), 0, Integer.MAX_VALUE)
                && integer(values.path("categoryId"), 1, Long.MAX_VALUE)
                && decimal(values.path("weightGrams"), 7, 3)
                && decimal(values.path("price"), 10, 2);
    }

    private static boolean hasText(JsonNode value) {
        return value.isTextual() && !value.textValue().isBlank();
    }

    private static boolean integer(JsonNode value, long min, long max) {
        return value.isIntegralNumber() && value.canConvertToLong()
                && value.longValue() >= min && value.longValue() <= max;
    }

    private static boolean decimal(JsonNode value, int digits, int scale) {
        if (!value.isNumber()) {
            return false;
        }
        var number = value.decimalValue().stripTrailingZeros();
        return number.signum() > 0 && number.scale() <= scale && number.precision() - number.scale() <= digits;
    }
}
