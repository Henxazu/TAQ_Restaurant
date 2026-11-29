package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderItemStatus;

import java.math.BigDecimal;

/**
 * [M3] Order_Item_Row, Staff_View: one dish of the processing tray.
 */
public record StaffOrderItemDto(
        Long id,
        Long menuItemId,
        String name,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        OrderItemStatus status) {
}
