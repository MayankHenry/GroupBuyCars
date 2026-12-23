package com.groupbuy.catalog;

import com.groupbuy.catalog.CatalogDtos.*;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/brands")
    public List<BrandDto> brands() {
        return catalog.listBrands();
    }

    @GetMapping("/models")
    public List<ModelDto> models(@RequestParam(required = false) Long brandId) {
        return catalog.listModels(brandId);
    }

    @GetMapping("/models/{id}")
    public ModelDetailDto model(@PathVariable Long id) {
        return catalog.getModel(id);
    }
}
