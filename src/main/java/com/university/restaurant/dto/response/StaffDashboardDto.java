package com.university.restaurant.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * [M3] Payload of {@code GET /api/v1/staff/dashboard} - the single object the All-in-One Staff POS
 * polls every 10 seconds (shared polling contract with M2's customer view).
 *
 * @param tableGrid          every table node of the floor plan (optionally filtered by zone)
 * @param pendingReservations RES_PENDING bookings waiting for triage
 * @param activeOrders       bills in ACTIVE / PAYMENT_REQUESTED state
 * @param counts             chip counters
 * @param serverTime         server clock, so the "Refresh: 08s" widget can stay in sync
 * @param refreshSeconds     polling interval the frontend should use (10)
 */
public record StaffDashboardDto(
        List<TableNodeDto> tableGrid,
        List<PendingReservationDto> pendingReservations,
        List<ActiveOrderDto> activeOrders,
        DashboardCountsDto counts,
        LocalDateTime serverTime,
        int refreshSeconds) {
}
