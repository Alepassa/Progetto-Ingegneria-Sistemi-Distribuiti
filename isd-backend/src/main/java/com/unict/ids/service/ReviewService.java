package com.unict.ids.service;

import com.unict.ids.assembler.ReviewAssembler;
import com.unict.ids.domain.Product;
import com.unict.ids.domain.ProductRepository;
import com.unict.ids.domain.Review;
import com.unict.ids.domain.ReviewRepository;
import com.unict.ids.dto.ReviewDTO;
import com.unict.ids.idempotent.IdempotentReceiver;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepo;
    private final ProductRepository productRepo;
    private final ReviewAssembler reviewAssembler;
    private final IdempotentReceiver idempotentReceiver;
    private final ProductService productService;

    public ReviewService(ReviewRepository reviewRepo, ProductRepository productRepo, ReviewAssembler reviewAssembler, IdempotentReceiver idempotentReceiver, ProductService productService) {
        this.reviewRepo = reviewRepo;
        this.productRepo = productRepo;
        this.reviewAssembler = reviewAssembler;
        this.idempotentReceiver = idempotentReceiver;
        this.productService = productService;
    }

    public List<ReviewDTO> getReviews(Long productId) {
        return reviewRepo.findByProductId(productId).stream().map(reviewAssembler::toDTO).toList();
    }

    public boolean alreadyReviewed(String username, Long productId) {
        return idempotentReceiver.alreadyProcessed(username, productId);
    }

    public ReviewDTO addReview(Long productId, String username, String body, Double rating) {
        Product p = productRepo.findById(productId).orElse(null);
        if (p == null) return null;
        Review r = new Review();
        r.setProduct(p);
        r.setUsername(username);
        r.setBody(body);
        r.setRating(rating);
        r.setCreatedAt(LocalDateTime.now());
        ReviewDTO saved = reviewAssembler.toDTO(reviewRepo.save(r));
        productService.recalcProductRating(p);
        return saved;
    }

    public ReviewDTO editReview(Long productId, Long reviewId, String body, Double rating) {
        Review r = reviewRepo.findById(reviewId).orElse(null);
        if (r == null || !r.getProduct().getId().equals(productId)) return null;
        if (body != null)   r.setBody(body);
        if (rating != null) r.setRating(rating);
        ReviewDTO saved = reviewAssembler.toDTO(reviewRepo.save(r));
        productService.recalcProductRating(r.getProduct());
        return saved;
    }

    public boolean deleteReview(Long productId, Long reviewId) {
        Review r = reviewRepo.findById(reviewId).orElse(null);
        if (r == null || !r.getProduct().getId().equals(productId)) return false;
        Product p = r.getProduct();
        reviewRepo.delete(r);
        productService.recalcProductRating(p);
        return true;
    }
}
