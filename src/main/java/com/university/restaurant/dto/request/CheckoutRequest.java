package com.university.restaurant.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * [M3] US-STAFF-03 - Counter payment confirmation. No online gateway is in scope, so the cashier
 * records how the guest paid.
 */
public record CheckoutRequest(
        @NotBlank(message = "paymentMethod is required")
        @Pattern(regexp = "CASH|BANK_TRANSFER", message = "paymentMethod must be CASH or BANK_TRANSFER")
        String paymentMethod) {
}
