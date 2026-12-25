package com.groupbuy.group;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseGroupRepository
        extends JpaRepository<PurchaseGroup, Long>, JpaSpecificationExecutor<PurchaseGroup> {

    /** Row lock: serialises concurrent joins/leaves so the member count cannot race past the threshold. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from PurchaseGroup g where g.id = :id")
    Optional<PurchaseGroup> findByIdForUpdate(@Param("id") Long id);

    Optional<PurchaseGroup> findFirstByVariantIdAndPurchaseTimelineAndStatusAndCityIgnoreCaseOrderByCreatedAtAsc(
            Long variantId, PurchaseTimeline timeline, GroupStatus status, String city);

    List<PurchaseGroup> findByStatusAndQuoteDeadlineBefore(GroupStatus status, Instant cutoff);

    List<PurchaseGroup> findByStatusAndCreatedAtBefore(GroupStatus status, Instant cutoff);
}
