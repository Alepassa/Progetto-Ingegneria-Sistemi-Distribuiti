package com.unict.ids.idempotent;

import com.unict.ids.domain.ReviewRepository;
import org.springframework.stereotype.Component;

@Component
public class IdempotentReceiver {

    private final ReviewRepository reviewRepository;

    public IdempotentReceiver(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    /**
     * Verifica se l'utente ha già recensito il prodotto.
     * La chiave di idempotenza è la coppia (username, productId).
     */
    public boolean alreadyProcessed(String username, Long productId) {
        return reviewRepository.existsByUsernameAndProductId(username, productId);
    }
}