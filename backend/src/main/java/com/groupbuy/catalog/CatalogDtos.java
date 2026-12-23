package com.groupbuy.catalog;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record BrandDto(Long id, String name) {
        static BrandDto from(Brand b) {
            return new BrandDto(b.getId(), b.getName());
        }
    }

    public record ModelDto(Long id, Long brandId, String brandName, String name,
                           String bodyType, Integer seating, String imageUrl) {
        static ModelDto from(CarModel m) {
            return new ModelDto(m.getId(), m.getBrand().getId(), m.getBrand().getName(), m.getName(),
                    m.getBodyType(), m.getSeating(), m.getImageUrl());
        }
    }

    public record VariantDto(Long id, String name, FuelType fuelType,
                             Transmission transmission, BigDecimal exShowroomPrice) {
        static VariantDto from(Variant v) {
            return new VariantDto(v.getId(), v.getName(), v.getFuelType(),
                    v.getTransmission(), v.getExShowroomPrice());
        }
    }

    public record ModelDetailDto(ModelDto model, List<VariantDto> variants) {
    }
}
