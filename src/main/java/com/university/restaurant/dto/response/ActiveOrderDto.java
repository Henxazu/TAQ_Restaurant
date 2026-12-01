package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One open bill shown in the "active orders" queue on the staff dashboard.
 */
public class ActiveOrderDto {

    private Long orderId;
    private String tableCode;
    private Long reservationId;
    private String customerName;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private long elapsedMinutes;
    private List<StaffOrderItemDto> items;

    public ActiveOrderDto(Long orderId, String tableCode, Long reservationId, String customerName,
                          OrderStatus status, BigDecimal totalAmount, LocalDateTime createdAt,
                          long elapsedMinutes, List<StaffOrderItemDto> items) {
        this.orderId = orderId;
        this.tableCode = tableCode;
        this.reservationId = reservationId;
        this.customerName = customerName;
        this.status = status;
        this.totalAmount = totalAmount;
        this.createdAt = createdAt;
        this.elapsedMinutes = elapsedMinutes;
        this.items = items;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getTableCode() {
        return tableCode;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public long getElapsedMinutes() {
        return elapsedMinutes;
    }

    public List<StaffOrderItemDto> getItems() {
        return items;
    }
}
