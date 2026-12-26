package com.groupbuy.quotation;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {

    Optional<Quotation> findByGroupIdAndDealerId(Long groupId, Long dealerId);

    List<Quotation> findByGroupId(Long groupId);

    List<Quotation> findByDealerIdOrderByUpdatedAtDesc(Long dealerId);

    long countByGroupIdAndStatusInAndValidUntilAfter(Long groupId, Collection<QuotationStatus> statuses, Instant now);
}
