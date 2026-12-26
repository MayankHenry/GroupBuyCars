package com.groupbuy.appointment;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public final class AppointmentDtos {

    private AppointmentDtos() {
    }

    public record CreateAppointmentRequest(
            @NotNull Long quotationId,
            @NotNull Instant scheduledAt,
            boolean testDrive,
            @NotNull Boolean shareContact) {
    }

    public record AppointmentDto(
            Long id, Long quotationId, Long groupId, Long dealerId, String dealerName,
            String customerName, String customerPhone, Instant scheduledAt, boolean testDrive,
            boolean shareContact, AppointmentStatus status, Instant createdAt) {
    }
}
