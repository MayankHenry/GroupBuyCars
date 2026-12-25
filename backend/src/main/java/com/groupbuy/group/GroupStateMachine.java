package com.groupbuy.group;

import com.groupbuy.audit.AuditService;
import com.groupbuy.common.ApiException;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The only place a group's status may change. Every transition is validated and audited.
 *
 * COLLECTING -> OPEN_FOR_QUOTES -> CLOSED -> SELECTION
 * Any non-terminal state can also end in EXPIRED or CANCELLED where allowed below.
 */
@Component
public class GroupStateMachine {

    private static final Map<GroupStatus, Set<GroupStatus>> ALLOWED = Map.of(
            GroupStatus.COLLECTING, EnumSet.of(GroupStatus.OPEN_FOR_QUOTES, GroupStatus.EXPIRED, GroupStatus.CANCELLED),
            GroupStatus.OPEN_FOR_QUOTES, EnumSet.of(GroupStatus.CLOSED, GroupStatus.CANCELLED),
            GroupStatus.CLOSED, EnumSet.of(GroupStatus.SELECTION, GroupStatus.EXPIRED, GroupStatus.CANCELLED),
            GroupStatus.SELECTION, EnumSet.of(GroupStatus.CANCELLED),
            GroupStatus.EXPIRED, EnumSet.noneOf(GroupStatus.class),
            GroupStatus.CANCELLED, EnumSet.noneOf(GroupStatus.class));

    private final AuditService audit;

    public GroupStateMachine(AuditService audit) {
        this.audit = audit;
    }

    public boolean canTransition(GroupStatus from, GroupStatus to) {
        return ALLOWED.get(from).contains(to);
    }

    /** actorId is null for automatic (system) transitions. */
    public void transition(PurchaseGroup group, GroupStatus to, Long actorId, String reason) {
        GroupStatus from = group.getStatus();
        if (!canTransition(from, to)) {
            throw new ApiException(HttpStatus.CONFLICT, "Illegal group transition " + from + " -> " + to);
        }
        group.setStatus(to);
        group.setUpdatedAt(Instant.now());
        audit.log(actorId, "GROUP_" + to.name(), "PURCHASE_GROUP", group.getId(),
                Map.of("from", from.name(), "to", to.name(), "reason", reason == null ? "" : reason));
    }
}
