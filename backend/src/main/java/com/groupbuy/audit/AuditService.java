package com.groupbuy.audit;

import java.util.Map;
import org.springframework.stereotype.Service;

/** Writes audit rows inside the caller's transaction, so an action and its audit entry commit together. */
@Service
public class AuditService {

    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) {
        this.repo = repo;
    }

    /** actorUserId is null for system actions (scheduler, automatic transitions). */
    public void log(Long actorUserId, String action, String entityType, Long entityId, Map<String, Object> details) {
        AuditLog row = new AuditLog();
        row.setActorUserId(actorUserId);
        row.setAction(action);
        row.setEntityType(entityType);
        row.setEntityId(entityId);
        row.setDetails(details);
        repo.save(row);
    }
}
