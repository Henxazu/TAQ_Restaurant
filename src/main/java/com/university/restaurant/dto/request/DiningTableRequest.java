package com.university.restaurant.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * [M3] US-ADMIN-02 - Admin creates or edits a physical dining table.
 * <p>{@code status} is optional and limited to AVAILABLE / MAINTENANCE: RESERVED, OCCUPIED and
 * PAYMENT_REQUESTED are runtime states produced by the service flow, never set by hand.</p>
 */
public record DiningTableRequest(
        @NotBlank(message = "tableCode is required")
        @Size(max = 20, message = "tableCode must be at most 20 characters")
        String tableCode,

        @NotNull(message = "capacity is required")
        @Min(value = 1, message = "capacity must be at least 1")
        @Max(value = 50, message = "capacity must be at most 50")
        Integer capacity,

        @Size(max = 30, message = "zone must be at most 30 characters")
        String zone,

        @Pattern(regexp = "AVAILABLE|MAINTENANCE", message = "status must be AVAILABLE or MAINTENANCE")
        String status) {
}
