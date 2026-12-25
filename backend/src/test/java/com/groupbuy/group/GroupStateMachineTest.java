package com.groupbuy.group;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.groupbuy.audit.AuditService;
import com.groupbuy.common.ApiException;
import org.junit.jupiter.api.Test;

class GroupStateMachineTest {

    private final AuditService audit = mock(AuditService.class);
    private final GroupStateMachine machine = new GroupStateMachine(audit);

    private PurchaseGroup group(GroupStatus status) {
        PurchaseGroup g = new PurchaseGroup();
        g.setId(1L);
        g.setStatus(status);
        return g;
    }

    @Test
    void collectingCanOpenForQuotesAndIsAudited() {
        PurchaseGroup g = group(GroupStatus.COLLECTING);
        machine.transition(g, GroupStatus.OPEN_FOR_QUOTES, null, "threshold reached");
        assertEquals(GroupStatus.OPEN_FOR_QUOTES, g.getStatus());
        verify(audit).log(isNull(), eq("GROUP_OPEN_FOR_QUOTES"), eq("PURCHASE_GROUP"), eq(1L), anyMap());
    }

    @Test
    void cannotSkipStates() {
        PurchaseGroup g = group(GroupStatus.COLLECTING);
        assertThrows(ApiException.class, () -> machine.transition(g, GroupStatus.CLOSED, null, "x"));
        assertEquals(GroupStatus.COLLECTING, g.getStatus());
        verifyNoInteractions(audit);
    }

    @Test
    void happyPathReachesSelection() {
        PurchaseGroup g = group(GroupStatus.COLLECTING);
        machine.transition(g, GroupStatus.OPEN_FOR_QUOTES, null, "");
        machine.transition(g, GroupStatus.CLOSED, null, "");
        machine.transition(g, GroupStatus.SELECTION, null, "");
        assertEquals(GroupStatus.SELECTION, g.getStatus());
    }

    @Test
    void terminalStatesAreFinal() {
        for (GroupStatus terminal : new GroupStatus[]{GroupStatus.EXPIRED, GroupStatus.CANCELLED}) {
            for (GroupStatus target : GroupStatus.values()) {
                PurchaseGroup g = group(terminal);
                assertThrows(ApiException.class, () -> machine.transition(g, target, null, ""));
            }
        }
    }
}
