package com.groupbuy.catalog;

import com.groupbuy.catalog.CatalogDtos.*;
import com.groupbuy.common.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final BrandRepository brands;
    private final CarModelRepository models;
    private final VariantRepository variants;

    public CatalogService(BrandRepository brands, CarModelRepository models, VariantRepository variants) {
        this.brands = brands;
        this.models = models;
        this.variants = variants;
    }

    public List<BrandDto> listBrands() {
        return brands.findAll().stream().map(BrandDto::from).toList();
    }

    public List<ModelDto> listModels(Long brandId) {
        List<CarModel> result = brandId == null
                ? models.findAllByOrderByNameAsc()
                : models.findByBrandIdOrderByNameAsc(brandId);
        return result.stream().map(ModelDto::from).toList();
    }

    public ModelDetailDto getModel(Long id) {
        CarModel model = models.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Car model not found"));
        List<VariantDto> vs = variants.findByModelIdOrderByExShowroomPriceAsc(id)
                .stream().map(VariantDto::from).toList();
        return new ModelDetailDto(ModelDto.from(model), vs);
    }
}
