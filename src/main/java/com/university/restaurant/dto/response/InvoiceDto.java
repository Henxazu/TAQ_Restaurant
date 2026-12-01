package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * [M3] Printable receipt data of {@code GET /api/v1/staff/orders/{id}/invoice}.
 * {@code grandTotal} equals {@code subtotal}: no tax/service charge is modelled in the PRD.
 */
public record InvoiceDto(
        Long orderId,
        String invoiceNumber,
        String tableCode,
        String customerName,
        OrderStatus status,
        String paymentMethod,
        LocalDateTime issuedAt,
        LocalDateTime paidAt,
        List<StaffOrderItemDto> items,
        int itemCount,
        BigDecimal subtotal,
        BigDecimal grandTotal) {
}
