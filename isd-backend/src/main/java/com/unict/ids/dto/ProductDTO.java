package com.unict.ids.dto;

public record ProductDTO(
        Long id,
        String name,
        String brand,
        String category,
        Double price,
        Double rating,
        Integer reviewCount,
        String description
) {}