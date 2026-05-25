package com.unict.ids.dto;

import java.time.LocalDateTime;

public record ReviewDTO(
        Long id,
        String username,
        String body,
        Double rating,
        LocalDateTime createdAt
) {}