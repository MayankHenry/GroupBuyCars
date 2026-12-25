package com.groupbuy.dealer;

import com.groupbuy.catalog.Brand;
import com.groupbuy.catalog.CatalogDtos.BrandDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public final class DealerDtos {

    private DealerDtos() {
    }

    public record DealerRegisterRequest(
            @NotBlank @Size(max = 160) String dealershipName,
            @NotBlank @Size(max = 120) String contactPerson,
            @NotBlank @Pattern(regexp = "^[0-9+\\- ]{10,15}$", message = "Invalid phone number") String phone,
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$",
                    flags = Pattern.Flag.CASE_INSENSITIVE, message = "Invalid GST number") String gstNumber,
            @Size(max = 50) String businessRegNo,
            @NotBlank @Size(max = 400) String address,
            @NotBlank @Size(max = 80) String city,
            Double latitude,
            Double longitude,
            @NotEmpty Set<Long> brandIds) {
    }

    public record DecisionRequest(@Size(max = 300) String reason) {
    }

    public record DealerDto(
            Long id, Long userId, String dealershipName, String contactPerson, String phone, String email,
            String gstNumber, String businessRegNo, String address, String city, Double latitude,
            Double longitude, DealerStatus status, Instant verifiedAt, Instant createdAt,
            List<BrandDto> brands) {

        static DealerDto from(Dealer d) {
            List<BrandDto> brands = d.getBrands().stream()
                    .sorted(Comparator.comparing(Brand::getName))
                    .map(b -> new BrandDto(b.getId(), b.getName()))
                    .toList();
            return new DealerDto(d.getId(), d.getUserId(), d.getDealershipName(), d.getContactPerson(),
                    d.getPhone(), d.getEmail(), d.getGstNumber(), d.getBusinessRegNo(), d.getAddress(),
                    d.getCity(), d.getLatitude(), d.getLongitude(), d.getStatus(), d.getVerifiedAt(),
                    d.getCreatedAt(), brands);
        }
    }
}
