package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * [M3] Active order ticket of the staff order queue.
 */
public record ActiveOrderDto(
        Long orderId,
        String tableCode,
        Long reservationId,
        String customerName,
        OrderStatus status,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        long elapsedMinutes,
        List<StaffOrderItemDto> items) {
}
