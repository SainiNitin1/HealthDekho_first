package com.healthdekho.ims.product;

import com.healthdekho.ims.security.CurrentCustomer;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/available")
    public List<ProductResponse> available(@AuthenticationPrincipal Jwt jwt) {
        return productService.availableFor(CurrentCustomer.id(jwt));
    }
}
