package com.groupbuy.appointment;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByQuotationIdAndUserIdAndStatusIn(Long quotationId, Long userId,
                                                    Collection<AppointmentStatus> statuses);

    List<Appointment> findByUserIdOrderByScheduledAtAsc(Long userId);

    List<Appointment> findByDealerIdOrderByScheduledAtAsc(Long dealerId);
}
