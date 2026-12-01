package com.university.restaurant.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * [M3] US-ADMIN-03 - KPI cards + chart payload of {@code GET /api/v1/admin/reports}.
 * <p>Revenue and paid orders are selected by {@code paidAt}; reservation counters by
 * {@code createdAt}. An empty range returns zeros and an empty {@code topDishes} list, never null.</p>
 */
public record RevenueSummaryDto(
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalRevenue,
        long paidOrderCount,
        long completedReservationCount,
        long cancelledBookingCount,
        List<TopDishDto> topDishes) {
}
