package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderItemStatus;

import java.math.BigDecimal;

/**
 * One dish line of a bill.
 * lineTotal is simply unitPrice * quantity, calculated here so the browser does not have to.
 */
public class StaffOrderItemDto {

    private Long id;
    private Long menuItemId;
    private String name;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;
    private OrderItemStatus status;

    public StaffOrderItemDto(Long id, Long menuItemId, String name, Integer quantity,
                             BigDecimal unitPrice, BigDecimal lineTotal, OrderItemStatus status) {
        this.id = id;
        this.menuItemId = menuItemId;
        this.name = name;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public Long getMenuItemId() {
        return menuItemId;
    }

    public String getName() {
        return name;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public OrderItemStatus getStatus() {
        return status;
    }
}
