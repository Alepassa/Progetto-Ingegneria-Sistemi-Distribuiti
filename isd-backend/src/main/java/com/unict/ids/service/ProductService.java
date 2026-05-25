package com.unict.ids.service;

import com.unict.ids.assembler.ProductAssembler;
import com.unict.ids.domain.Product;
import com.unict.ids.domain.ProductRepository;
import com.unict.ids.domain.Review;
import com.unict.ids.domain.ReviewRepository;
import com.unict.ids.dto.ProductDTO;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProductService {

    private final ProductRepository productRepo;
    private final ReviewRepository reviewRepo;
    private final ProductAssembler productAssembler;

    public ProductService(ProductRepository productRepo, ReviewRepository reviewRepo, ProductAssembler productAssembler) {
        this.productRepo = productRepo;
        this.reviewRepo = reviewRepo;
        this.productAssembler = productAssembler;
    }

    public List<String> getCategories() {
        return productRepo.findDistinctCategories();
    }

    public List<ProductDTO> getProducts(String category, int page) {
        var pageable = PageRequest.of(page, 100);
        if (category == null || category.isBlank())
            return productRepo.findAllByOrderByRatingDescIdAsc(pageable).stream().map(productAssembler::toDTO).toList();
        return productRepo.findByCategoryOrderByRatingDescIdAsc(category, pageable).stream().map(productAssembler::toDTO).toList();
    }

    public List<ProductDTO> getTopRating(String category, int page) {
        return productRepo.findByCategoryOrderByRatingDescReviewCountDescIdAsc(category, PageRequest.of(page, 10))
                .stream().map(productAssembler::toDTO).toList();
    }

    public List<ProductDTO> getBestPrice(String category, int page) {
        return productRepo.findByCategoryOrderByPriceAscIdAsc(category, PageRequest.of(page, 10))
                .stream().map(productAssembler::toDTO).toList();
    }

    public List<ProductDTO> search(String q) {
        return productRepo.findByNameContainingIgnoreCase(q, PageRequest.of(0, 100))
                .stream().map(productAssembler::toDTO).toList();
    }

    public List<ProductDTO> getSimilar(Long productId) {
        Product p = productRepo.findById(productId).orElse(null);
        if (p == null) return List.of();
        return productRepo.findTop10ByCategoryOrderByRatingDesc(p.getCategory()).stream()
                .filter(other -> !other.getId().equals(productId))
                .map(productAssembler::toDTO).toList();
    }

    public ProductDTO editProduct(Long id, Double price, String description) {
        Product p = productRepo.findById(id).orElse(null);
        if (p == null) return null;
        if (price != null)       p.setPrice(price);
        if (description != null) p.setDescription(description);
        return productAssembler.toDTO(productRepo.save(p));
    }

    public void recalcProductRating(Product p) {
        Long productId = p.getId();
        Product fresh = productRepo.findById(productId).orElse(null);
        if (fresh == null) return;
        List<Review> all = reviewRepo.findByProductId(productId);
        double avg = all.stream().mapToDouble(Review::getRating).average().orElse(0.0);
        fresh.setRating(Math.round(avg * 10.0) / 10.0);
        fresh.setReviewCount(all.size());
        productRepo.save(fresh);

    }
    
    public Map<String, List<ProductDTO>> getGroupedByPrice(String category) {
        Map<String, List<ProductDTO>> groups = new LinkedHashMap<>();
        groups.put("Budget (£0–25)",      queryRange(category, 0.0,  25.0,  false));
        groups.put("Mid-range (£25–100)", queryRange(category, 25.0, 100.0, false));
        groups.put("Premium (£100–300)",  queryRange(category, 100.0, 300.0, false));
        groups.put("Luxury (£300+)",      queryRange(category, 300.0, null,  true));
        return groups;
    }

    // cerca i prodotti in una fascia di prezzo, eventualmente filtrando per categoria
    private List<ProductDTO> queryRange(String category, Double min, Double max, boolean open) {
        List<Product> raw;
        if (open) {
            raw = productRepo.findByPriceGreaterThanEqualOrderByPriceAsc(min);
        } else {
            raw = productRepo.findByPriceBetweenOrderByPriceAsc(min, max);
        }
        if (category != null && !category.isBlank())
            raw = raw.stream().filter(p -> p.getCategory().equalsIgnoreCase(category)).toList();
        return raw.stream().map(productAssembler::toDTO).toList();
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        // Top 10 categorie
        List<Map<String, Object>> catList = new ArrayList<>();
            for (Object[] row : productRepo.countByCategory()) {
                catList.add(Map.of("label", row[0], "count", row[1]));
            }
            stats.put("productsByCategory", catList.stream().limit(10).toList());

            // Distribuzione rating (stelle 1-5)
            List<Map<String, Object>> ratingList = new ArrayList<>();
            for (Object[] row : productRepo.countByRating()) {
                ratingList.add(Map.of("label", row[0] + " stelle", "count", row[1]));
            }
            stats.put("ratingDistribution", ratingList);

            // Distribuzione fasce prezzo
            stats.put("priceDistribution", List.of(
                Map.of("label", "Budget (£0–25)",      "count", productRepo.findByPriceBetweenOrderByPriceAsc(0.0, 25.0).size()),
                Map.of("label", "Mid-range (£25–100)", "count", productRepo.findByPriceBetweenOrderByPriceAsc(25.0, 100.0).size()),
                Map.of("label", "Premium (£100–300)",  "count", productRepo.findByPriceBetweenOrderByPriceAsc(100.0, 300.0).size()),
                Map.of("label", "Luxury (£300+)",      "count", productRepo.findByPriceGreaterThanEqualOrderByPriceAsc(300.0).size())
            ));

            return stats;
        }
    
}
