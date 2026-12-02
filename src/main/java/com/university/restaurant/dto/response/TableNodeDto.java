package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.TableStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One tile on the table map of the staff dashboard.
 * It mixes three things: the table itself, the booking attached to it (if any)
 * and the open bill at that table (if any).
 */
public class TableNodeDto {

    private Long id;
    private String tableCode;
    private Integer capacity;
    private String zone;
    private TableStatus status;

    private Long reservationId;
    private String guestName;
    private LocalDateTime reservationTime;

    private Long activeOrderId;
    private Long occupiedMinutes;
    private BigDecimal currentTotal;
    private long pendingItemCount;

    public TableNodeDto(Long id, String tableCode, Integer capacity, String zone, TableStatus status,
                        Long reservationId, String guestName, LocalDateTime reservationTime,
                        Long activeOrderId, Long occupiedMinutes, BigDecimal currentTotal,
                        long pendingItemCount) {
        this.id = id;
        this.tableCode = tableCode;
        this.capacity = capacity;
        this.zone = zone;
        this.status = status;
        this.reservationId = reservationId;
        this.guestName = guestName;
        this.reservationTime = reservationTime;
        this.activeOrderId = activeOrderId;
        this.occupiedMinutes = occupiedMinutes;
        this.currentTotal = currentTotal;
        this.pendingItemCount = pendingItemCount;
    }

    public Long getId() {
        return id;
    }

    public String getTableCode() {
        return tableCode;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public String getZone() {
        return zone;
    }

    public TableStatus getStatus() {
        return status;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public String getGuestName() {
        return guestName;
    }

    public LocalDateTime getReservationTime() {
        return reservationTime;
    }

    public Long getActiveOrderId() {
        return activeOrderId;
    }

    public Long getOccupiedMinutes() {
        return occupiedMinutes;
    }

    public BigDecimal getCurrentTotal() {
        return currentTotal;
    }

    public long getPendingItemCount() {
        return pendingItemCount;
    }
}
