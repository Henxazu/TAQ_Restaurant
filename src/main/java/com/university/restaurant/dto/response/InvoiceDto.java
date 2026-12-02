package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * The receipt the cashier prints.
 * The PRD has no tax, so subtotal and grandTotal are the same number.
 */
public class InvoiceDto {

    private Long orderId;
    private String invoiceNumber;
    private String tableCode;
    private String customerName;
    private OrderStatus status;
    private String paymentMethod;
    private LocalDateTime issuedAt;
    private LocalDateTime paidAt;
    private List<StaffOrderItemDto> items;

    /** Lines that are actually charged. A cancelled dish is printed but not counted. */
    private int itemCount;
    private BigDecimal subtotal;
    private BigDecimal grandTotal;

    public InvoiceDto(Long orderId, String invoiceNumber, String tableCode, String customerName,
                      OrderStatus status, String paymentMethod, LocalDateTime issuedAt, LocalDateTime paidAt,
                      List<StaffOrderItemDto> items, int itemCount, BigDecimal subtotal, BigDecimal grandTotal) {
        this.orderId = orderId;
        this.invoiceNumber = invoiceNumber;
        this.tableCode = tableCode;
        this.customerName = customerName;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.issuedAt = issuedAt;
        this.paidAt = paidAt;
        this.items = items;
        this.itemCount = itemCount;
        this.subtotal = subtotal;
        this.grandTotal = grandTotal;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getTableCode() {
        return tableCode;
    }

    public String getCustomerName() {
        return customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public List<StaffOrderItemDto> getItems() {
        return items;
    }

    public int getItemCount() {
        return itemCount;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }
}
