package com.university.restaurant.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * [M3] US-ADMIN-02 - Lock / unlock a staff account.
 */
public record StaffLockRequest(
        @NotNull(message = "locked is required")
        Boolean locked) {
}
