package ru.ssau.jewelry.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.ssau.jewelry.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    boolean existsByEventId(UUID eventId);
    List<AuditLog> findAllByOrderByOccurredAtDescIdDesc();
}
