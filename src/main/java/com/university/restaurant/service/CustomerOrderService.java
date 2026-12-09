package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.request.CartItemDto;
import com.university.restaurant.dto.response.InvoiceDto;
import com.university.restaurant.dto.response.OrderPollDto;
import com.university.restaurant.dto.response.StaffOrderItemDto;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import com.university.restaurant.repository.MenuItemRepository;
import com.university.restaurant.repository.OrderItemRepository;
import com.university.restaurant.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * [M2] Active order polling, add-on items, cancel PENDING item, request bill.
 */
@Service
@RequiredArgsConstructor
public class CustomerOrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final MenuItemRepository menuItemRepository;
    private final AuthService authService;

    /** Returns the customer's own invoice (same contract as /api/v1/staff/orders/{id}/invoice). */
    @Transactional(readOnly = true)
    public InvoiceDto getOwnInvoice(Long orderId) {
        Long customerId = authService.getAuthenticatedUserEntity().getId();
        Order order = orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> BusinessException.notFound("Bill " + orderId + " was not found."));

        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        List<StaffOrderItemDto> lines = items.stream().map(OrderPollDto::toItem).toList();
        int chargedLines = (int) items.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .count();
        BigDecimal subtotal = items.stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String tableCode = null;
        if (order.getDiningTable() != null) {
            tableCode = order.getDiningTable().getTableCode();
        } else if (order.getReservation() != null && order.getReservation().getDiningTable() != null) {
            tableCode = order.getReservation().getDiningTable().getTableCode();
        }

        String invoiceNumber;
        if (order.getPaidAt() == null) {
            invoiceNumber = "INV-DRAFT-" + order.getId();
        } else {
            String date = order.getPaidAt().toLocalDate().toString().replace("-", "");
            invoiceNumber = "INV-" + date + "-" + String.format("%05d", order.getId());
        }

        String paymentMethod = order.getPaymentMethod() == null ? null : order.getPaymentMethod().name();
        LocalDateTime issuedAt = order.getPaidAt() == null ? order.getCreatedAt() : order.getPaidAt();

        return new InvoiceDto(
                order.getId(),
                invoiceNumber,
                tableCode,
                order.getCustomer().getFullName(),
                order.getStatus(),
                paymentMethod,
                issuedAt,
                order.getPaidAt(),
                lines,
                chargedLines,
                subtotal,
                subtotal);
    }

    /** Returns null when the customer is not dining right now. */
    @Transactional(readOnly = true)
    public OrderPollDto getActive() {
        Order order = findOpenOrder();
        return order == null ? null : OrderPollDto.fromEntity(order);
    }

    @Transactional
    public OrderPollDto addItems(List<CartItemDto> cart) {
        return append(requireOpenOrder(), cart);
    }

    @Transactional
    public OrderPollDto cancelItem(Long itemId) {
        Order order = requireOpenOrder();
        if (order.getStatus() != OrderStatus.ACTIVE) {
            throw BusinessException.conflict("Cannot cancel dishes once the bill has been requested.");
        }
        OrderItem item = order.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> BusinessException.notFound("Dish line " + itemId + " was not found."));

        if (item.getStatus() != OrderItemStatus.PENDING) {
            throw BusinessException.conflict("Only a pending dish can be cancelled.");
        }
        item.setStatus(OrderItemStatus.CANCELLED);
        order.setTotalAmount(total(order));
        return OrderPollDto.fromEntity(orderRepository.save(order));
    }

    @Transactional
    public OrderPollDto requestBill() {
        Order order = requireOpenOrder();
        if (order.getStatus() != OrderStatus.ACTIVE) {
            throw BusinessException.conflict("The bill has already been requested.");
        }
        boolean cooking = order.getItems().stream().anyMatch(i ->
                i.getStatus() == OrderItemStatus.PENDING || i.getStatus() == OrderItemStatus.COOKING);
        if (cooking) {
            throw BusinessException.conflict("You still have dishes being prepared. "
                    + "Please ask Staff to cancel pending items or wait until all dishes are served.");
        }
        if (order.getItems().stream().noneMatch(i -> i.getStatus() == OrderItemStatus.SERVED)) {
            throw BusinessException.conflict("No dish has been served yet.");
        }
        order.setStatus(OrderStatus.PAYMENT_REQUESTED);
        if (order.getDiningTable() != null) {
            order.getDiningTable().setStatus(TableStatus.PAYMENT_REQUESTED);
        }
        return OrderPollDto.fromEntity(orderRepository.save(order));
    }

    /** Validates that a dish exists, is not soft-deleted, is available, and belongs to an active category. */
    public MenuItem requireOrderableDish(Long menuItemId) {
        MenuItem dish = menuItemRepository.findActiveById(menuItemId)
                .orElseThrow(() -> BusinessException.notFound("Dish " + menuItemId + " was not found."));
        if (!Boolean.TRUE.equals(dish.getIsAvailable()) || !Boolean.TRUE.equals(dish.getCategory().getIsActive())) {
            throw BusinessException.conflict("'" + dish.getName() + "' is out of stock. Please remove it.");
        }
        return dish;
    }

    /** Builds a PENDING line with today's price; rejects dishes that cannot be ordered. */
    public OrderItem newLine(Order order, CartItemDto line) {
        MenuItem dish = requireOrderableDish(line.getMenuItemId());
        return OrderItem.builder()
                .order(order)
                .menuItem(dish)
                .quantity(line.getQuantity())
                .unitPrice(dish.getPrice())
                .status(OrderItemStatus.PENDING)
                .build();
    }

    public BigDecimal total(Order order) {
        return order.getItems().stream()
                .filter(i -> i.getStatus() != OrderItemStatus.CANCELLED)
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderPollDto append(Order order, List<CartItemDto> cart) {
        if (order.getStatus() != OrderStatus.ACTIVE) {
            throw BusinessException.conflict("Ordering is closed for this bill (" + order.getStatus() + ").");
        }
        // Check every dish before saving any of them.
        List<OrderItem> lines = cart.stream().map(line -> newLine(order, line)).toList();
        for (OrderItem line : lines) {
            order.getItems().add(orderItemRepository.save(line));
        }
        order.setTotalAmount(total(order));
        return OrderPollDto.fromEntity(orderRepository.save(order));
    }

    private boolean isDining(Order order) {
        return order.getReservation() == null
                || order.getReservation().getStatus() == ReservationStatus.RES_CHECKED_IN;
    }

    private Order findOpenOrder() {
        Long customerId = authService.getAuthenticatedUserEntity().getId();
        return orderRepository
                .findByCustomerIdAndStatusInOrderByIdDesc(
                        customerId, List.of(OrderStatus.ACTIVE, OrderStatus.PAYMENT_REQUESTED))
                .stream()
                .filter(this::isDining)
                .findFirst()
                .orElse(null);
    }

    private Order requireOpenOrder() {
        Order order = findOpenOrder();
        if (order == null) {
            throw BusinessException.notFound("You have no active table order.");
        }
        return order;
    }
}
