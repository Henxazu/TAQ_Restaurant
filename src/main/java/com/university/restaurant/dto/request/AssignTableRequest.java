package com.university.restaurant.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * [M3] US-STAFF-01 - Staff picks the physical table to hold for a pending reservation.
 */
public record AssignTableRequest(
        @NotNull(message = "tableId is required")
        Long tableId) {
}
