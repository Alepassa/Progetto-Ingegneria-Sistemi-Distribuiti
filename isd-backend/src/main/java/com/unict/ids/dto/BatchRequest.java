package com.unict.ids.dto;

import java.util.List;

// DTO per rappresentare una batch request, che contiene una lista di richieste individuali
public record BatchRequest(List<BatchRequestItem> requests) {}