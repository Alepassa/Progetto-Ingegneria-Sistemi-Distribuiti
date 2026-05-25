package com.unict.ids.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

// stiamo creando una tabella di prodotti 
@Entity
@Table(name = "products")
public class Product {

    // ogni prodotto ha un chiave primaria che è un id generato automaticamente
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // JPA ha un limite massimo di 255, quindi lo estendiamo  a 2000 per le descrizioni 
    @Column(length = 2000)
    private String description;

    private String name;
    private String category;
    private Double price;
    private Double rating;
    private Integer reviewCount;
    private String brand;
    
    // ogni prodotto ha una lista di recensioni, che è una relazione uno a molti con la tabella delle recensioni
    // se cancello o modifico un prodotto, voglio che tutte le recensioni associate vengano cancellate o modificate di conseguenza 
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Review> reviews = new ArrayList<>();

    public Product() {}
    
    public Product(String name, String category, Double price, Double rating, Integer reviewCount, String description, String brand) {
        this.name = name;
        this.category = category;
        this.price = price;
        this.rating = rating;
        this.reviewCount = reviewCount;
        this.description = description;
        this.brand = brand;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<Review> getReviews() { return reviews; }

}