package com.unict.ids.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    // torna tutte le recensioni associate ad un prodotto ID
    List<Review> findByProductId(Long productId);

    // torna tutte le recensioni associate ad un prodotto ID e ad un username
    boolean existsByUsernameAndProductId(String username, Long productId);
}