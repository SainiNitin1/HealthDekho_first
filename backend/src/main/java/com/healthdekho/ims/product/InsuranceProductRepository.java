package com.healthdekho.ims.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InsuranceProductRepository extends JpaRepository<InsuranceProduct, Long> {

    Optional<InsuranceProduct> findByProductCode(String productCode);

    List<InsuranceProduct> findByActiveTrue();
}
