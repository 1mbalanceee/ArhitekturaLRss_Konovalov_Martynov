package ru.ssau.jewelry.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ru.ssau.jewelry.messaging.EntityChange;
import ru.ssau.jewelry.messaging.EntityChange.EntityType;
import ru.ssau.jewelry.messaging.EntityChange.EventType;

@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EntityType entityType;

    @Column(nullable = false)
    private Long entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    private ObjectNode oldValues;

    @JdbcTypeCode(SqlTypes.JSON)
    private ObjectNode newValues;

    @Column(nullable = false)
    private Instant occurredAt;

    protected AuditLog() {}

    public AuditLog(EntityChange change) {
        eventId = change.eventId();
        eventType = change.eventType();
        entityType = change.entityType();
        entityId = change.entityId();
        oldValues = change.oldValues();
        newValues = change.newValues();
        occurredAt = change.occurredAt();
    }

    public UUID getEventId() { return eventId; }
    public EventType getEventType() { return eventType; }
    public EntityType getEntityType() { return entityType; }
    public Long getEntityId() { return entityId; }
    public ObjectNode getOldValues() { return oldValues; }
    public ObjectNode getNewValues() { return newValues; }
    public Instant getOccurredAt() { return occurredAt; }
}
