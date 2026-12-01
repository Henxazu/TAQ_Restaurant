package com.university.restaurant.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The whole staff dashboard in one object, so the browser needs only one request
 * every 10 seconds.
 */
public class StaffDashboardDto {

    private List<TableNodeDto> tableGrid;
    private List<PendingReservationDto> pendingReservations;
    private List<ActiveOrderDto> activeOrders;
    private DashboardCountsDto counts;
    private LocalDateTime serverTime;
    private int refreshSeconds;

    public StaffDashboardDto(List<TableNodeDto> tableGrid,
                             List<PendingReservationDto> pendingReservations,
                             List<ActiveOrderDto> activeOrders,
                             DashboardCountsDto counts,
                             LocalDateTime serverTime,
                             int refreshSeconds) {
        this.tableGrid = tableGrid;
        this.pendingReservations = pendingReservations;
        this.activeOrders = activeOrders;
        this.counts = counts;
        this.serverTime = serverTime;
        this.refreshSeconds = refreshSeconds;
    }

    public List<TableNodeDto> getTableGrid() {
        return tableGrid;
    }

    public List<PendingReservationDto> getPendingReservations() {
        return pendingReservations;
    }

    public List<ActiveOrderDto> getActiveOrders() {
        return activeOrders;
    }

    public DashboardCountsDto getCounts() {
        return counts;
    }

    public LocalDateTime getServerTime() {
        return serverTime;
    }

    public int getRefreshSeconds() {
        return refreshSeconds;
    }
}
