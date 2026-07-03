package com.finflow.merchant.dto;

import jakarta.validation.constraints.NotBlank;

public record ApiKeyCreateRequest(
    @NotBlank(message = "name is required")
    String name
) {}
