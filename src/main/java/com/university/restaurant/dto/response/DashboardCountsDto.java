package com.university.restaurant.dto.response;

/**
 * [M3] Quick counters of the staff topbar chips.
 */
public record DashboardCountsDto(
        long available,
        long reserved,
        long occupied,
        long paymentRequested,
        long maintenance,
        long pendingReservations,
        long activeOrders) {
}
