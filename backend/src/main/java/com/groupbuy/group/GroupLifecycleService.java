package com.groupbuy.group;

import com.groupbuy.quotation.QuotationRepository;
import com.groupbuy.quotation.QuotationStatus;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Moves CLOSED groups on: to SELECTION if at least one valid offer exists, otherwise to EXPIRED. */
@Service
public class GroupLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(GroupLifecycleService.class);

    private final PurchaseGroupRepository groups;
    private final QuotationRepository quotations;
    private final GroupStateMachine stateMachine;

    public GroupLifecycleService(PurchaseGroupRepository groups, QuotationRepository quotations,
                                 GroupStateMachine stateMachine) {
        this.groups = groups;
        this.quotations = quotations;
        this.stateMachine = stateMachine;
    }

    @Transactional
    public int advanceClosedGroups() {
        List<PurchaseGroup> closed = groups.findAll((r, q, cb) -> cb.equal(r.get("status"), GroupStatus.CLOSED));
        Instant now = Instant.now();
        for (PurchaseGroup g : closed) {
            long valid = quotations.countByGroupIdAndStatusInAndValidUntilAfter(
                    g.getId(), List.of(QuotationStatus.SUBMITTED, QuotationStatus.REVISED), now);
            if (valid > 0) {
                stateMachine.transition(g, GroupStatus.SELECTION, null, valid + " valid offer(s)");
            } else {
                stateMachine.transition(g, GroupStatus.EXPIRED, null, "No valid offers received");
            }
        }
        if (!closed.isEmpty()) {
            log.info("Advanced {} closed group(s)", closed.size());
        }
        return closed.size();
    }
}
