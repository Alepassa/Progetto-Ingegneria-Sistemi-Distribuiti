package com.unict.ids.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reviews", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"username", "product_id"})
})
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;
    private Double rating;
    private LocalDateTime createdAt;

    @Column(length = 2000)
    private String body;

    // ogni recensione è associata a un prodotto, che è una relazione molti a uno con la tabella dei prodotti
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    public Review() {}

    public Review(String username, Double rating, String body, Product product) {
        this.username = username;
        this.rating = rating;
        this.body = body;
        this.product = product;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
}