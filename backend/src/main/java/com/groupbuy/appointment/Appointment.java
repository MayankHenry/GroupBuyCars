package com.groupbuy.appointment;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "appointments")
@Getter
@Setter
@NoArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long quotationId;

    private Long userId;

    private Long dealerId;

    private Instant scheduledAt;

    private boolean testDrive;

    /** True only if the customer explicitly agreed to share contact details with the dealer. */
    private boolean shareContact;

    @Enumerated(EnumType.STRING)
    private AppointmentStatus status = AppointmentStatus.REQUESTED;

    private Instant createdAt = Instant.now();
}
