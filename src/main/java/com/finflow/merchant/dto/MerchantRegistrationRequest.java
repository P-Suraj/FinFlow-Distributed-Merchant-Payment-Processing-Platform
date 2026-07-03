package com.finflow.merchant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record MerchantRegistrationRequest(
    @NotBlank(message = "name is required")
    String name,

    @NotBlank(message = "email is required")
    @Email(message = "valid email is required")
    String email
) {}
