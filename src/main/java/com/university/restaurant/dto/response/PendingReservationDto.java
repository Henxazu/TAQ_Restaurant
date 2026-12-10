package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * One booking in the staff booking list.
 * preOrderItemCount / preOrderTotal / preOrderItems show food the guest ordered before arriving.
 */
public class PendingReservationDto {

    private Long id;
    private String customerName;
    private String customerPhone;
    private Integer guestCount;
    private LocalDateTime reservationDateTime;
    private String specialNotes;
    private ReservationStatus status;

    private Long assignedTableId;
    private String assignedTableCode;

    private LocalDateTime createdAt;
    private int preOrderItemCount;
    private BigDecimal preOrderTotal;
    private List<StaffOrderItemDto> preOrderItems;

    public PendingReservationDto(Long id, String customerName, String customerPhone, Integer guestCount,
                                 LocalDateTime reservationDateTime, String specialNotes,
                                 ReservationStatus status, Long assignedTableId, String assignedTableCode,
                                 LocalDateTime createdAt, int preOrderItemCount, BigDecimal preOrderTotal) {
        this(id, customerName, customerPhone, guestCount, reservationDateTime, specialNotes,
                status, assignedTableId, assignedTableCode, createdAt,
                preOrderItemCount, preOrderTotal, Collections.emptyList());
    }

    public PendingReservationDto(Long id, String customerName, String customerPhone, Integer guestCount,
                                 LocalDateTime reservationDateTime, String specialNotes,
                                 ReservationStatus status, Long assignedTableId, String assignedTableCode,
                                 LocalDateTime createdAt, int preOrderItemCount, BigDecimal preOrderTotal,
                                 List<StaffOrderItemDto> preOrderItems) {
        this.id = id;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.guestCount = guestCount;
        this.reservationDateTime = reservationDateTime;
        this.specialNotes = specialNotes;
        this.status = status;
        this.assignedTableId = assignedTableId;
        this.assignedTableCode = assignedTableCode;
        this.createdAt = createdAt;
        this.preOrderItemCount = preOrderItemCount;
        this.preOrderTotal = preOrderTotal;
        this.preOrderItems = preOrderItems == null ? Collections.emptyList() : preOrderItems;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public Integer getGuestCount() {
        return guestCount;
    }

    public LocalDateTime getReservationDateTime() {
        return reservationDateTime;
    }

    public String getSpecialNotes() {
        return specialNotes;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Long getAssignedTableId() {
        return assignedTableId;
    }

    public String getAssignedTableCode() {
        return assignedTableCode;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public int getPreOrderItemCount() {
        return preOrderItemCount;
    }

    public BigDecimal getPreOrderTotal() {
        return preOrderTotal;
    }

    public List<StaffOrderItemDto> getPreOrderItems() {
        return preOrderItems;
    }
}
