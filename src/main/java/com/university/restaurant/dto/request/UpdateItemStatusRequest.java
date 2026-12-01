package com.university.restaurant.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * [M3] US-STAFF-02 / edge case - Staff moves a dish line forward or cancels it.
 * <p>Allowed targets: {@code COOKING} (from PENDING), {@code SERVED} (from COOKING),
 * {@code CANCELLED} (only from PENDING).</p>
 */
public record UpdateItemStatusRequest(
        @NotBlank(message = "status is required")
        @Pattern(regexp = "COOKING|SERVED|CANCELLED",
                message = "status must be one of COOKING, SERVED, CANCELLED")
        String status) {
}
