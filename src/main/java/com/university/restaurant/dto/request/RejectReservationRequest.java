package com.university.restaurant.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * [M3] US-STAFF-01 - Reason shown to the customer when a booking cannot be honoured.
 */
public record RejectReservationRequest(
        @NotBlank(message = "A rejection reason is required")
        @Size(max = 255, message = "Rejection reason must be at most 255 characters")
        String reason) {
}
