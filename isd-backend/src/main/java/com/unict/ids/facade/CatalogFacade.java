package com.unict.ids.facade;

import com.unict.ids.auth.Authenticator;
import com.unict.ids.dto.AuthDTO;
import com.unict.ids.dto.BatchRequest;
import com.unict.ids.dto.BatchRequestItem;
import com.unict.ids.dto.ReviewDTO;
import com.unict.ids.dto.ProductDTO;
import com.unict.ids.service.ProductService;
import com.unict.ids.service.ReviewService;
import com.unict.ids.ai.AiSearchService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CatalogFacade {

    private final Authenticator authenticator;
    private final ProductService productService;
    private final ReviewService reviewService;
    private final AiSearchService aiSearchService;

    public CatalogFacade(Authenticator authenticator, ProductService productService, ReviewService reviewService, AiSearchService aiSearchService) {
        this.authenticator = authenticator;
        this.productService = productService;
        this.reviewService = reviewService;
        this.aiSearchService = aiSearchService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody AuthDTO dto) {
        boolean ok = authenticator.register(dto.username(), dto.password(), dto.role());
        if (!ok) return ResponseEntity.status(409).body(Map.of("error", "Username già esistente"));
        return ResponseEntity.ok(Map.of("message", "Registrazione completata"));
    }

    @PostMapping("/login")
    // la responseEntity è usata per poter restituire un messaggio di errore in caso di credenziali errate, altrimenti restituisce solo il token
    public ResponseEntity<?> login(@RequestBody AuthDTO dto) {
        String token = authenticator.login(dto.username(), dto.password());
        if (token == null) return ResponseEntity.status(401).body(Map.of("error", "Credenziali errate"));
        return ResponseEntity.ok(Map.of("token", token));
    }

    @GetMapping("/categorie")
    public List<String> getCategories() {
        return productService.getCategories();
    }

    @GetMapping("/products")
    public List<ProductDTO> getProducts(@RequestParam(required = false) String category, @RequestParam(defaultValue = "0") int page) {
        return productService.getProducts(category, page);
    }

    @GetMapping("/products/top-rating")
    public List<ProductDTO> getTopRating(@RequestParam String category, @RequestParam(defaultValue = "0") int page) {
        return productService.getTopRating(category, page);
    }

    @GetMapping("/products/best-price")
    public List<ProductDTO> getBestPrice(@RequestParam String category, @RequestParam(defaultValue = "0") int page) {
        return productService.getBestPrice(category, page);
    }

    @GetMapping("/products/search")
    public List<ProductDTO> search(@RequestParam String q) {
        return productService.search(q);
    }

    @GetMapping("/products/{id}/reviews")
    public List<ReviewDTO> getReviews(@PathVariable Long id) {
        return reviewService.getReviews(id);
    }

    @PostMapping("/products/{id}/reviews")
    public ResponseEntity<?> addReview(@PathVariable Long id, @RequestBody ReviewDTO dto, HttpServletRequest request) {
        String username = (String) request.getAttribute("authenticated_username");
        if (reviewService.alreadyReviewed(username, id))
            return ResponseEntity.status(409).body(Map.of("error", "Hai già recensito questo prodotto"));
        ReviewDTO saved = reviewService.addReview(id, username, dto.body(), dto.rating());
        if (saved == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(saved);
    }

    @PatchMapping("/products/{productId}/reviews/{reviewId}")
    public ResponseEntity<?> editReview(@PathVariable Long productId, @PathVariable Long reviewId, @RequestBody ReviewDTO dto) {
        ReviewDTO saved = reviewService.editReview(productId, reviewId, dto.body(), dto.rating());
        if (saved == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/products/{productId}/reviews/{reviewId}")
    public ResponseEntity<?> deleteReview(@PathVariable Long productId, @PathVariable Long reviewId) {
        if (!reviewService.deleteReview(productId, reviewId)) return ResponseEntity.notFound().build();
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/products/{id}")
    public ResponseEntity<?> editProduct(@PathVariable Long id, @RequestBody ProductDTO dto) {
        ProductDTO saved = productService.editProduct(id, dto.price(), dto.description());
        if (saved == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/batch")
    public Map<String, Object> batch(@RequestBody BatchRequest batchRequest) {
        Map<String, Object> results = new LinkedHashMap<>();
        for (BatchRequestItem item : batchRequest.requests()) {
            switch (item.type()) {
                case "REVIEWS"  -> results.put("REVIEWS",  reviewService.getReviews(item.productId()));
                case "SIMILAR"  -> results.put("SIMILAR",  productService.getSimilar(item.productId()));
                default         -> results.put(item.type(), "Tipo non supportato");
            }
        }
        return results;
    }

    @PostMapping("/products/ai-search")
    public ResponseEntity<?> aiSearch(@RequestBody Map<String, String> body) {
        String query = body.get("query");
        if (query == null || query.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Query mancante"));
        try {
            return ResponseEntity.ok(aiSearchService.findBestMatch(query));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "Errore AI: " + e.getMessage()));
        }
    }

    @GetMapping("/products/by-price-range")
    public Map<String, List<ProductDTO>> getByPriceRange(
            @RequestParam(required = false) String category) {
        return productService.getGroupedByPrice(category);
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        return productService.getStats();
    }
}
