package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.TableStatus;

/**
 * [M3] Admin table list row ({@code GET /api/v1/admin/tables}).
 */
public record DiningTableDto(
        Long id,
        String tableCode,
        Integer capacity,
        String zone,
        TableStatus status) {
}
