package com.university.restaurant.dto.response;

/**
 * The small number chips at the top of the staff dashboard.
 */
public class DashboardCountsDto {

    private long available;
    private long reserved;
    private long occupied;
    private long paymentRequested;
    private long maintenance;
    private long pendingReservations;
    private long activeOrders;

    public DashboardCountsDto(long available, long reserved, long occupied, long paymentRequested,
                              long maintenance, long pendingReservations, long activeOrders) {
        this.available = available;
        this.reserved = reserved;
        this.occupied = occupied;
        this.paymentRequested = paymentRequested;
        this.maintenance = maintenance;
        this.pendingReservations = pendingReservations;
        this.activeOrders = activeOrders;
    }

    public long getAvailable() {
        return available;
    }

    public long getReserved() {
        return reserved;
    }

    public long getOccupied() {
        return occupied;
    }

    public long getPaymentRequested() {
        return paymentRequested;
    }

    public long getMaintenance() {
        return maintenance;
    }

    public long getPendingReservations() {
        return pendingReservations;
    }

    public long getActiveOrders() {
        return activeOrders;
    }
}
