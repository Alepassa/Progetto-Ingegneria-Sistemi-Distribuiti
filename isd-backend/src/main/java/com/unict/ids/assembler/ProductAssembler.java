package com.unict.ids.assembler;

import com.unict.ids.domain.Product;
import com.unict.ids.dto.ProductDTO;
import org.springframework.stereotype.Component;

@Component
public class ProductAssembler {

    public ProductDTO toDTO(Product p) {
        return new ProductDTO(
            p.getId(),
            p.getName(),
            p.getBrand(),
            p.getCategory(),
            p.getPrice(),
            p.getRating(),
            p.getReviewCount(),
            p.getDescription()
        );
    }
}