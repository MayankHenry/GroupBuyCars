package com.groupbuy.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarModelRepository extends JpaRepository<CarModel, Long> {
    List<CarModel> findByBrandIdOrderByNameAsc(Long brandId);

    List<CarModel> findAllByOrderByNameAsc();
}
