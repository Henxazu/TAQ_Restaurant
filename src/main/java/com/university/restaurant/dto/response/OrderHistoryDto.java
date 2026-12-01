package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.PaymentMethod;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * [M1] Outbound JSON payload for a customer's dining order history (EPIC-01).
 * PAID orders expose the stored final total; unpaid orders expose a running
 * total of non-cancelled items.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderHistoryDto {

    private Long orderId;
    private OrderStatus status;
    private String tableCode;
    private PaymentMethod paymentMethod;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
    private List<Item> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Item {
        private Long orderItemId;
        private Long menuItemId;
        private String name;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal lineTotal;
        private OrderItemStatus status;
    }

    public static OrderHistoryDto fromEntity(Order order) {
        List<Item> itemDtos = order.getItems().stream()
                .map(OrderHistoryDto::toItem)
                .toList();

        BigDecimal total = order.getStatus() == OrderStatus.PAID
                ? order.getTotalAmount()
                : itemDtos.stream()
                        .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                        .map(Item::getLineTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        return OrderHistoryDto.builder()
                .orderId(order.getId())
                .status(order.getStatus())
                .tableCode(order.getDiningTable() != null ? order.getDiningTable().getTableCode() : null)
                .paymentMethod(order.getPaymentMethod())
                .totalAmount(total)
                .createdAt(order.getCreatedAt())
                .paidAt(order.getPaidAt())
                .items(itemDtos)
                .build();
    }

    private static Item toItem(OrderItem oi) {
        return Item.builder()
                .orderItemId(oi.getId())
                .menuItemId(oi.getMenuItem().getId())
                .name(oi.getMenuItem().getName())
                .quantity(oi.getQuantity())
                .unitPrice(oi.getUnitPrice())
                .lineTotal(oi.getUnitPrice().multiply(BigDecimal.valueOf(oi.getQuantity())))
                .status(oi.getStatus())
                .build();
    }
}
