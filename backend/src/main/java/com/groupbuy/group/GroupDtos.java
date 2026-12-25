package com.groupbuy.group;

import com.groupbuy.catalog.FuelType;
import com.groupbuy.catalog.Transmission;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateGroupRequest(
            @NotNull Long variantId,
            @NotBlank @Size(max = 80) String city,
            @NotNull PurchaseTimeline purchaseTimeline,
            @Min(2) @Max(500) Integer minSize) {
    }

    public record GroupDto(
            Long id, Long variantId, String brandName, String modelName, String variantName,
            FuelType fuelType, Transmission transmission, BigDecimal exShowroomPrice,
            String city, PurchaseTimeline purchaseTimeline, int minSize, long activeMembers,
            GroupStatus status, Instant quoteDeadline, Instant createdAt, boolean joined) {
    }

    public record CreateResult(GroupDto group, boolean created) {
    }
}
