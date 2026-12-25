package com.groupbuy.dealer;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DealerRepository extends JpaRepository<Dealer, Long> {

    Optional<Dealer> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    boolean existsByGstNumber(String gstNumber);

    List<Dealer> findByStatusOrderByCreatedAtAsc(DealerStatus status);
}
