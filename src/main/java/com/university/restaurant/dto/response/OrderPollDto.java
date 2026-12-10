package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * [M2] The customer's open order, polled every 10 seconds.
 * Field names match ActiveOrderDto, which the staff dashboard uses.
 */
@Getter
@AllArgsConstructor
public class OrderPollDto {

    private Long orderId;
    private String tableCode;
    private Long reservationId;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private List<StaffOrderItemDto> items;

    /** Call inside a transaction: items and dishes are loaded lazily. */
    public static OrderPollDto fromEntity(Order order) {
        return new OrderPollDto(
                order.getId(),
                order.getDiningTable() == null ? null : order.getDiningTable().getTableCode(),
                order.getReservation() == null ? null : order.getReservation().getId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getItems().stream().map(OrderPollDto::toItem).toList());
    }

    public static StaffOrderItemDto toItem(OrderItem item) {
        return new StaffOrderItemDto(item.getId(), item.getMenuItem().getId(), item.getMenuItem().getName(),
                item.getQuantity(), item.getUnitPrice(),
                item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())), item.getStatus());
    }
}
