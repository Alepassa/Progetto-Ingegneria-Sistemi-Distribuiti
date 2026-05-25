package com.unict.ids.dto;

// DTO per rappresentare una singola richiesta all'interno di una batch request
public record BatchRequestItem(String type, Long productId) {}