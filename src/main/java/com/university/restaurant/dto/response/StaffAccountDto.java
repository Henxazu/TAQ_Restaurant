package com.university.restaurant.dto.response;

import java.time.LocalDateTime;

/**
 * [M3] Admin staff list row. The password hash is never exposed.
 */
public record StaffAccountDto(
        Long id,
        String fullName,
        String email,
        String phone,
        boolean locked,
        LocalDateTime createdAt) {
}
