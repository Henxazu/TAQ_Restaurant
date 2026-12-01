package com.university.restaurant.dto.response;

import java.math.BigDecimal;

/**
 * [M3] US-ADMIN-03 - one bar of the Top 5 best-selling dishes chart.
 * Constructed directly by the JPQL constructor expression in {@code OrderItemRepository}.
 */
public record TopDishDto(
        Long menuItemId,
        String name,
        Long quantitySold,
        BigDecimal revenue) {
}
