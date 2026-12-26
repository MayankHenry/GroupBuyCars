package com.groupbuy.quotation;

import com.groupbuy.catalog.FuelType;
import com.groupbuy.catalog.Transmission;
import com.groupbuy.group.GroupStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class QuotationDtos {

    private QuotationDtos() {
    }

    public record QuoteItemRequest(
            @NotNull ItemType itemType,
            @NotBlank @Size(max = 120) String label,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal amount) {
    }

    public record QuotationRequest(
            @NotEmpty @Size(max = 30) List<@Valid QuoteItemRequest> items,
            @NotNull Instant validUntil) {
    }

    public record QuoteItemDto(ItemType itemType, String label, BigDecimal amount) {
    }

    public record QuotationDto(
            Long id, Long groupId, Long dealerId, String dealerName, QuotationStatus status,
            int revisionCount, Instant validUntil, BigDecimal totalOnRoad,
            Instant createdAt, Instant updatedAt, List<QuoteItemDto> items) {
    }

    /** A group a dealer may quote on, with the dealer's own quote if one exists. */
    public record OpportunityDto(
            Long groupId, String brandName, String modelName, String variantName,
            FuelType fuelType, Transmission transmission, BigDecimal exShowroomPrice,
            String city, long activeMembers, Instant quoteDeadline,
            Long myQuotationId, BigDecimal myTotalOnRoad) {
    }

    public record OfferDto(
            int rank, Long quotationId, Long dealerId, String dealerName, String dealerCity,
            QuotationStatus status, int revisionCount, Instant validUntil,
            BigDecimal exShowroom, BigDecimal totalDiscounts, BigDecimal totalOnRoad,
            BigDecimal savingsVsHighest, boolean best, Instant updatedAt, List<QuoteItemDto> items) {
    }

    public record ComparisonDto(
            Long groupId, GroupStatus groupStatus, Instant quoteDeadline,
            int offerCount, BigDecimal bestTotal, List<OfferDto> offers) {
    }
}
