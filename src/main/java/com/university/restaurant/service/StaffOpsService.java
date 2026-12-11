package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.PaymentMethod;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.request.CartItemDto;
import com.university.restaurant.dto.response.ActiveOrderDto;
import com.university.restaurant.dto.response.DashboardCountsDto;
import com.university.restaurant.dto.response.DiningTableDto;
import com.university.restaurant.dto.response.InvoiceDto;
import com.university.restaurant.dto.response.PendingReservationDto;
import com.university.restaurant.dto.response.StaffDashboardDto;
import com.university.restaurant.dto.response.StaffOrderItemDto;
import com.university.restaurant.dto.response.TableNodeDto;
import com.university.restaurant.entity.DiningTable;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import com.university.restaurant.entity.Reservation;
import com.university.restaurant.repository.DiningTableRepository;
import com.university.restaurant.repository.OrderItemRepository;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * [M3] Everything the staff does on the dashboard.
 *
 * The rules are written as plain if-statements so they are easy to follow:
 * - a booking goes RES_PENDING -> RES_CONFIRMED -> RES_CHECKED_IN -> COMPLETED
 * - a table goes AVAILABLE -> RESERVED -> OCCUPIED -> AVAILABLE
 * - a dish goes PENDING -> COOKING -> SERVED (or PENDING -> CANCELLED)
 *
 * When a rule is broken we throw BusinessException, which
 * GlobalExceptionHandler turns into a JSON error with code 400, 404 or 409.
 */
@Service
public class StaffOpsService {

    // The restaurant works in Vietnam time.
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // The dashboard asks the server again every 10 seconds.
    private static final int REFRESH_SECONDS = 10;

    // Two bookings of the same table must be at least 2 hours apart.
    private static final long MINUTES_BETWEEN_BOOKINGS = 120;

    private final DiningTableRepository diningTableRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerOrderService customerOrderService;

    public StaffOpsService(DiningTableRepository diningTableRepository,
                           ReservationRepository reservationRepository,
                           OrderRepository orderRepository,
                           OrderItemRepository orderItemRepository,
                           CustomerOrderService customerOrderService) {
        this.diningTableRepository = diningTableRepository;
        this.reservationRepository = reservationRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.customerOrderService = customerOrderService;
    }

    // =====================================================================
    // 1. DASHBOARD
    // =====================================================================

    /**
     * Builds the whole staff screen in one object.
     * If a zone is given, only the tables of that zone are returned.
     */
    @Transactional(readOnly = true)
    public StaffDashboardDto getDashboard(String zone) {

        // --- the tables we want to show ---
        List<DiningTable> tables;
        if (zone == null || zone.trim().isEmpty()) {
            tables = diningTableRepository.findAllByOrderByTableCodeAsc();
        } else {
            tables = diningTableRepository.findByZoneOrderByTableCodeAsc(zone.trim());
        }

        // --- today's bookings, from 00:00 to 23:59:59 ---
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay().minusSeconds(1);

        List<ReservationStatus> bookedStatuses =
                Arrays.asList(ReservationStatus.RES_CONFIRMED, ReservationStatus.RES_CHECKED_IN);

        List<Reservation> todaysBookings = reservationRepository
                .findByStatusInAndReservationDateTimeBetweenOrderByReservationDateTimeAsc(
                        bookedStatuses, dayStart, dayEnd);

        // --- bills that are still open (not paid yet) ---
        List<OrderStatus> openStatuses =
                Arrays.asList(OrderStatus.ACTIVE, OrderStatus.PAYMENT_REQUESTED);

        List<Order> openOrders = orderRepository.findByStatusInOrderByCreatedAtAsc(openStatuses);

        // --- bookings waiting for a decision ---
        List<PendingReservationDto> pendingReservations = new ArrayList<>();
        for (Reservation reservation : reservationRepository
                .findByStatusOrderByReservationDateTimeAsc(ReservationStatus.RES_PENDING)) {
            pendingReservations.add(toPendingReservation(reservation));
        }

        // --- the queue of open bills on the right of the screen ---
        List<ActiveOrderDto> activeOrders = new ArrayList<>();
        for (Order order : openOrders) {
            activeOrders.add(toActiveOrder(order));
        }

        // --- one tile per table, plus the counters in the top bar ---
        List<TableNodeDto> tableGrid = new ArrayList<>();
        long available = 0;
        long reserved = 0;
        long occupied = 0;
        long paymentRequested = 0;
        long maintenance = 0;

        for (DiningTable table : tables) {
            Reservation booking = findBookingOfTable(todaysBookings, table.getId());
            Order order = findOrderOfTable(openOrders, table.getId());

            tableGrid.add(toTableNode(table, booking, order));

            if (table.getStatus() == TableStatus.AVAILABLE) {
                available++;
            } else if (table.getStatus() == TableStatus.RESERVED) {
                reserved++;
            } else if (table.getStatus() == TableStatus.OCCUPIED) {
                occupied++;
            } else if (table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
                paymentRequested++;
            } else if (table.getStatus() == TableStatus.MAINTENANCE) {
                maintenance++;
            }
        }

        DashboardCountsDto counts = new DashboardCountsDto(
                available, reserved, occupied, paymentRequested, maintenance,
                pendingReservations.size(), activeOrders.size());

        return new StaffDashboardDto(tableGrid, pendingReservations, activeOrders,
                counts, LocalDateTime.now(ZONE), REFRESH_SECONDS);
    }

    // The booking of this table today, if there is one.
    private Reservation findBookingOfTable(List<Reservation> bookings, Long tableId) {
        for (Reservation booking : bookings) {
            if (booking.getDiningTable() != null
                    && booking.getDiningTable().getId().equals(tableId)) {
                return booking;
            }
        }
        return null;
    }

    // The open bill of this table, if there is one.
    private Order findOrderOfTable(List<Order> orders, Long tableId) {
        for (Order order : orders) {
            if (order.getDiningTable() != null
                    && order.getDiningTable().getId().equals(tableId)) {
                return order;
            }
        }
        return null;
    }

    /**
     * Tables the staff may give to a guest: free tables with enough chairs.
     */
    @Transactional(readOnly = true)
    public List<DiningTableDto> getAssignableTables(int guestCount) {
        List<DiningTableDto> result = new ArrayList<>();

        for (DiningTable table : diningTableRepository
                .findByStatusOrderByCapacityAsc(TableStatus.AVAILABLE)) {
            if (table.getCapacity() != null && table.getCapacity() >= guestCount) {
                result.add(toDiningTable(table));
            }
        }
        return result;
    }

    /**
     * The booking list. Without a status we show the ones staff must handle:
     * pending and confirmed.
     */
    @Transactional(readOnly = true)
    public List<PendingReservationDto> listReservations(String status) {
        List<Reservation> bookings;

        if (status == null || status.trim().isEmpty()) {
            List<ReservationStatus> statuses =
                    Arrays.asList(ReservationStatus.RES_PENDING, ReservationStatus.RES_CONFIRMED);
            bookings = reservationRepository.findByStatusInOrderByReservationDateTimeAsc(statuses);
        } else {
            bookings = reservationRepository
                    .findByStatusOrderByReservationDateTimeAsc(readReservationStatus(status));
        }

        List<PendingReservationDto> result = new ArrayList<>();
        for (Reservation booking : bookings) {
            result.add(toPendingReservation(booking));
        }
        return result;
    }

    // =====================================================================
    // 2. BOOKING TRIAGE (US-STAFF-01)
    // =====================================================================

    /**
     * Confirm a booking and give it a table.
     */
    @Transactional
    public PendingReservationDto assignTable(Long reservationId, Long tableId) {
        Reservation reservation = findReservation(reservationId);

        if (reservation.getStatus() != ReservationStatus.RES_PENDING) {
            throw BusinessException.conflict("This booking is not pending any more. Current status: "
                    + reservation.getStatus());
        }
        if (tableId == null) {
            throw BusinessException.badRequest("Please choose a table.");
        }

        DiningTable table = diningTableRepository.findById(tableId)
                .orElseThrow(() -> BusinessException.notFound("Table " + tableId + " was not found."));

        // No other booking of this table may be close in time.
        // This runs before the availability check, because a confirmed booking
        // already puts the table in RESERVED, and then "is not free" would hide
        // the real problem: the two bookings are too close together.
        for (Reservation other : reservationRepository.findByDiningTableId(tableId)) {
            if (other.getId().equals(reservationId)) {
                continue;
            }
            boolean active = other.getStatus() == ReservationStatus.RES_CONFIRMED
                    || other.getStatus() == ReservationStatus.RES_CHECKED_IN;
            if (!active) {
                continue;
            }
            long minutesApart = Math.abs(Duration.between(
                    other.getReservationDateTime(), reservation.getReservationDateTime()).toMinutes());
            if (minutesApart < MINUTES_BETWEEN_BOOKINGS) {
                throw BusinessException.conflict("Table " + table.getTableCode()
                        + " already has a booking at " + other.getReservationDateTime() + ".");
            }
        }

        if (table.getStatus() != TableStatus.AVAILABLE) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is not free. Current status: " + table.getStatus());
        }

        int capacity = table.getCapacity() == null ? 0 : table.getCapacity();
        if (capacity < reservation.getGuestCount()) {
            throw BusinessException.badRequest("Table " + table.getTableCode() + " has " + capacity
                    + " seats but the booking is for " + reservation.getGuestCount() + " guests.");
        }

        table.setStatus(TableStatus.RESERVED);
        reservation.setDiningTable(table);
        reservation.setStatus(ReservationStatus.RES_CONFIRMED);
        reservation.setRejectReason(null);

        diningTableRepository.save(table);
        reservationRepository.save(reservation);

        return toPendingReservation(reservation);
    }

    /**
     * Refuse a booking. The food they pre-ordered is cancelled too.
     */
    @Transactional
    public PendingReservationDto rejectReservation(Long reservationId, String reason) {
        Reservation reservation = findReservation(reservationId);

        if (reservation.getStatus() != ReservationStatus.RES_PENDING) {
            throw BusinessException.conflict("Only a pending booking can be rejected. Current status: "
                    + reservation.getStatus());
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw BusinessException.badRequest("Please write why the booking is rejected.");
        }

        reservation.setStatus(ReservationStatus.RES_REJECTED);
        reservation.setRejectReason(reason.trim());
        cancelOrderOfReservation(reservationId);
        reservationRepository.save(reservation);

        return toPendingReservation(reservation);
    }

    /**
     * The guest arrived: occupy the table and open the bill.
     */
    @Transactional
    public ActiveOrderDto checkIn(Long reservationId) {
        Reservation reservation = findReservation(reservationId);

        if (reservation.getStatus() != ReservationStatus.RES_CONFIRMED) {
            throw BusinessException.conflict("Only a confirmed booking can check in. Current status: "
                    + reservation.getStatus());
        }
        if (reservation.getDiningTable() == null) {
            throw BusinessException.badRequest("This booking has no table yet. Assign a table first.");
        }

        DiningTable table = reservation.getDiningTable();

        if (table.getStatus() == TableStatus.OCCUPIED || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is still occupied. The previous bill must be paid first.");
        }
        if (table.getStatus() == TableStatus.MAINTENANCE) {
            throw BusinessException.conflict("Table " + table.getTableCode() + " is under maintenance.");
        }

        // One booking has at most one bill.
        Order order;
        Order existing = orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).orElse(null);

        if (existing == null) {
            order = new Order();
            order.setReservation(reservation);
            order.setCustomer(reservation.getCustomer());
            order.setDiningTable(table);
            order.setStatus(OrderStatus.ACTIVE);
            order.setTotalAmount(BigDecimal.ZERO);
        } else {
            if (existing.getStatus() == OrderStatus.PAID) {
                throw BusinessException.conflict("The bill of this booking is already paid.");
            }
            if (existing.getStatus() == OrderStatus.CANCELLED) {
                throw BusinessException.conflict("The bill of this booking was cancelled.");
            }
            order = existing;
            order.setDiningTable(table);
            order.setTotalAmount(calculateTotal(order.getItems()));
        }

        order = orderRepository.save(order);

        table.setStatus(TableStatus.OCCUPIED);
        reservation.setStatus(ReservationStatus.RES_CHECKED_IN);

        diningTableRepository.save(table);
        reservationRepository.save(reservation);

        return toActiveOrder(order);
    }

    /**
     * The guest never came. The table becomes free again.
     */
    @Transactional
    public PendingReservationDto markNoShow(Long reservationId) {
        Reservation reservation = findReservation(reservationId);

        if (reservation.getStatus() != ReservationStatus.RES_CONFIRMED) {
            throw BusinessException.conflict("Only a confirmed booking can be a no-show. Current status: "
                    + reservation.getStatus());
        }

        DiningTable table = reservation.getDiningTable();
        if (table != null && table.getStatus() == TableStatus.RESERVED) {
            table.setStatus(TableStatus.AVAILABLE);
            diningTableRepository.save(table);
        }

        reservation.setStatus(ReservationStatus.RES_NO_SHOW);
        cancelOrderOfReservation(reservationId);
        reservationRepository.save(reservation);

        return toPendingReservation(reservation);
    }

    // =====================================================================
    // 3. KITCHEN (US-STAFF-02) & STAFF ADD-ON ORDERING
    // =====================================================================

    /**
     * Append extra dishes to an active dine-in order on behalf of seated guests.
     */
    @Transactional
    public ActiveOrderDto addItemsToOrder(Long orderId, List<CartItemDto> cart) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Bill " + orderId + " was not found."));

        if (order.getStatus() != OrderStatus.ACTIVE) {
            throw BusinessException.conflict("Ordering is closed for this bill (" + order.getStatus() + ").");
        }
        if (cart == null || cart.isEmpty()) {
            throw BusinessException.badRequest("Choose at least one dish.");
        }

        // Validate every dish before saving any of them.
        List<OrderItem> lines = new ArrayList<>();
        for (CartItemDto line : cart) {
            lines.add(customerOrderService.newLine(order, line));
        }
        for (OrderItem line : lines) {
            order.getItems().add(orderItemRepository.save(line));
        }

        order.setTotalAmount(calculateTotal(order.getItems()));
        orderRepository.save(order);
        return toActiveOrder(order);
    }

    /**
     * Move one dish forward: PENDING -> COOKING -> SERVED, or PENDING -> CANCELLED.
     */
    @Transactional
    public StaffOrderItemDto updateItemStatus(Long orderItemId, String statusText) {
        OrderItem item = orderItemRepository.findById(orderItemId)
                .orElseThrow(() -> BusinessException.notFound("Dish line " + orderItemId + " was not found."));

        Order order = item.getOrder();

        if (order.getStatus() == OrderStatus.PAID) {
            throw BusinessException.conflict("This bill is already paid and cannot change.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw BusinessException.conflict("This bill was cancelled.");
        }

        OrderItemStatus target = readItemStatus(statusText);
        OrderItemStatus current = item.getStatus();

        boolean allowed =
                (current == OrderItemStatus.PENDING && target == OrderItemStatus.COOKING)
                        || (current == OrderItemStatus.PENDING && target == OrderItemStatus.CANCELLED)
                        || (current == OrderItemStatus.COOKING && target == OrderItemStatus.SERVED);

        if (!allowed) {
            throw BusinessException.conflict("Cannot change a " + current + " dish to " + target + ".");
        }

        item.setStatus(target);
        orderItemRepository.save(item);

        // The bill total must follow the dishes.
        order.setTotalAmount(calculateTotal(order.getItems()));
        orderRepository.save(order);

        return toStaffOrderItem(item);
    }

    // =====================================================================
    // 4. CASHIER (US-STAFF-03)
    // =====================================================================

    /**
     * Take the money. Everything happens together: bill paid, booking completed,
     * table free.
     *
     * If the bill is already paid we simply return the same invoice, so pressing
     * the button twice cannot charge twice.
     */
    @Transactional
    public InvoiceDto checkout(Long orderId, String paymentMethodText) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Bill " + orderId + " was not found."));

        if (order.getStatus() == OrderStatus.PAID) {
            return buildInvoice(order);
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw BusinessException.conflict("This bill was cancelled and cannot be paid.");
        }

        // Only cash or bank transfer.
        if (paymentMethodText == null || paymentMethodText.trim().isEmpty()) {
            throw BusinessException.badRequest("Please choose a payment method: CASH or BANK_TRANSFER.");
        }
        String methodText = paymentMethodText.trim().toUpperCase(Locale.ROOT);
        if (!methodText.equals("CASH") && !methodText.equals("BANK_TRANSFER")) {
            throw BusinessException.badRequest("Payment method must be CASH or BANK_TRANSFER.");
        }

        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);

        if (items.isEmpty()) {
            throw BusinessException.badRequest("This bill has no dishes.");
        }
        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.PENDING || item.getStatus() == OrderItemStatus.COOKING) {
                throw BusinessException.conflict("Some dishes are still being prepared. Serve or cancel them first.");
            }
        }

        order.setTotalAmount(calculateTotal(items));
        order.setPaymentMethod(PaymentMethod.valueOf(methodText));
        order.setPaidAt(LocalDateTime.now(ZONE));
        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);

        // The booking is finished.
        Reservation reservation = order.getReservation();
        if (reservation != null) {
            reservation.setStatus(ReservationStatus.COMPLETED);
            reservationRepository.save(reservation);
        }

        // The table is free again.
        DiningTable table = order.getDiningTable();
        if (table == null && reservation != null) {
            table = reservation.getDiningTable();
        }
        if (table != null) {
            table.setStatus(TableStatus.AVAILABLE);
            diningTableRepository.save(table);
        }

        return buildInvoice(order);
    }

    /**
     * The receipt. It can be shown before payment too (it is then a draft).
     */
    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Bill " + orderId + " was not found."));
        return buildInvoice(order);
    }

    // =====================================================================
    // 5. SMALL HELPERS (turn database objects into screen objects)
    // =====================================================================

    private Reservation findReservation(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> BusinessException.notFound(
                        "Booking " + reservationId + " was not found."));
    }

    // A rejected or no-show booking also cancels the food it pre-ordered.
    private void cancelOrderOfReservation(Long reservationId) {
        Order order = orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).orElse(null);
        if (order == null) {
            return;
        }
        if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.CANCELLED) {
            return;
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }

    // Sum of unitPrice * quantity, skipping cancelled dishes.
    private BigDecimal calculateTotal(List<OrderItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItem item : items) {
            if (item.getStatus() != OrderItemStatus.CANCELLED) {
                total = total.add(lineTotal(item));
            }
        }
        return total;
    }

    // unitPrice * quantity
    private BigDecimal lineTotal(OrderItem item) {
        if (item.getUnitPrice() == null || item.getQuantity() == null) {
            return BigDecimal.ZERO;
        }
        return item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    // How many minutes ago was this moment?
    private long minutesSince(LocalDateTime moment) {
        if (moment == null) {
            return 0;
        }
        long minutes = Duration.between(moment, LocalDateTime.now(ZONE)).toMinutes();
        return minutes < 0 ? 0 : minutes;
    }

    private DiningTableDto toDiningTable(DiningTable table) {
        return new DiningTableDto(table.getId(), table.getTableCode(), table.getCapacity(),
                table.getZone(), table.getStatus());
    }

    private StaffOrderItemDto toStaffOrderItem(OrderItem item) {
        Long menuItemId = item.getMenuItem() == null ? null : item.getMenuItem().getId();
        String menuItemName = item.getMenuItem() == null ? null : item.getMenuItem().getName();

        return new StaffOrderItemDto(item.getId(), menuItemId, menuItemName, item.getQuantity(),
                item.getUnitPrice(), lineTotal(item), item.getStatus());
    }

    private TableNodeDto toTableNode(DiningTable table, Reservation booking, Order order) {
        Long reservationId = null;
        String guestName = null;
        LocalDateTime reservationTime = null;
        if (booking != null) {
            reservationId = booking.getId();
            guestName = booking.getCustomer().getFullName();
            reservationTime = booking.getReservationDateTime();
        }

        Long activeOrderId = null;
        Long occupiedMinutes = null;
        BigDecimal currentTotal = null;
        long pendingItems = 0;

        if (order != null) {
            activeOrderId = order.getId();
            occupiedMinutes = minutesSince(order.getCreatedAt());
            currentTotal = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();

            for (OrderItem item : order.getItems()) {
                if (item.getStatus() == OrderItemStatus.PENDING
                        || item.getStatus() == OrderItemStatus.COOKING) {
                    pendingItems++;
                }
            }
        }

        return new TableNodeDto(table.getId(), table.getTableCode(), table.getCapacity(),
                table.getZone(), table.getStatus(), reservationId, guestName, reservationTime,
                activeOrderId, occupiedMinutes, currentTotal, pendingItems);
    }

    private PendingReservationDto toPendingReservation(Reservation reservation) {
        int preOrderItemCount = 0;
        BigDecimal preOrderTotal = BigDecimal.ZERO;
        List<StaffOrderItemDto> preOrderItems = new ArrayList<>();

        Order preOrder = orderRepository.findFirstByReservationIdOrderByIdDesc(reservation.getId())
                .orElse(null);

        if (preOrder != null && preOrder.getStatus() != OrderStatus.CANCELLED) {
            for (OrderItem item : preOrder.getItems()) {
                if (item.getStatus() != OrderItemStatus.CANCELLED) {
                    preOrderItemCount++;
                    preOrderTotal = preOrderTotal.add(lineTotal(item));
                    preOrderItems.add(toStaffOrderItem(item));
                }
            }
        }

        Long tableId = null;
        String tableCode = null;
        if (reservation.getDiningTable() != null) {
            tableId = reservation.getDiningTable().getId();
            tableCode = reservation.getDiningTable().getTableCode();
        }

        return new PendingReservationDto(
                reservation.getId(),
                reservation.getCustomer().getFullName(),
                reservation.getCustomer().getPhone(),
                reservation.getGuestCount(),
                reservation.getReservationDateTime(),
                reservation.getSpecialNotes(),
                reservation.getStatus(),
                tableId,
                tableCode,
                reservation.getCreatedAt(),
                preOrderItemCount,
                preOrderTotal,
                preOrderItems);
    }

    private ActiveOrderDto toActiveOrder(Order order) {
        String tableCode = order.getDiningTable() == null ? null : order.getDiningTable().getTableCode();
        Long reservationId = order.getReservation() == null ? null : order.getReservation().getId();

        List<StaffOrderItemDto> items = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            items.add(toStaffOrderItem(item));
        }

        return new ActiveOrderDto(
                order.getId(),
                tableCode,
                reservationId,
                customerNameOf(order),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                minutesSince(order.getCreatedAt()),
                items);
    }

    private InvoiceDto buildInvoice(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());

        List<StaffOrderItemDto> lines = new ArrayList<>();
        int chargedLines = 0;
        for (OrderItem item : items) {
            lines.add(toStaffOrderItem(item));
            // A cancelled dish stays printed on the receipt, but it is not charged.
            if (item.getStatus() != OrderItemStatus.CANCELLED) {
                chargedLines++;
            }
        }

        BigDecimal total = calculateTotal(items);

        String tableCode = null;
        if (order.getDiningTable() != null) {
            tableCode = order.getDiningTable().getTableCode();
        } else if (order.getReservation() != null && order.getReservation().getDiningTable() != null) {
            tableCode = order.getReservation().getDiningTable().getTableCode();
        }

        // INV-20261202-00042 after payment, INV-DRAFT-42 before payment.
        String invoiceNumber;
        if (order.getPaidAt() == null) {
            invoiceNumber = "INV-DRAFT-" + order.getId();
        } else {
            String date = order.getPaidAt().toLocalDate().toString().replace("-", "");
            invoiceNumber = "INV-" + date + "-" + String.format("%05d", order.getId());
        }

        String paymentMethod = order.getPaymentMethod() == null
                ? null
                : order.getPaymentMethod().name();

        LocalDateTime issuedAt = order.getPaidAt() == null ? order.getCreatedAt() : order.getPaidAt();

        return new InvoiceDto(
                order.getId(),
                invoiceNumber,
                tableCode,
                customerNameOf(order),
                order.getStatus(),
                paymentMethod,
                issuedAt,
                order.getPaidAt(),
                lines,
                chargedLines,
                total,
                total);
    }

    private String customerNameOf(Order order) {
        if (order.getCustomer() != null) {
            return order.getCustomer().getFullName();
        }
        if (order.getReservation() != null && order.getReservation().getCustomer() != null) {
            return order.getReservation().getCustomer().getFullName();
        }
        return null;
    }

    // Turn "cooking" into COOKING, and give a friendly error for anything else.
    private OrderItemStatus readItemStatus(String text) {
        if (text == null) {
            throw BusinessException.badRequest("Status is required: COOKING, SERVED or CANCELLED.");
        }
        String value = text.trim().toUpperCase(Locale.ROOT);

        if (value.equals("COOKING")) {
            return OrderItemStatus.COOKING;
        }
        if (value.equals("SERVED")) {
            return OrderItemStatus.SERVED;
        }
        if (value.equals("CANCELLED")) {
            return OrderItemStatus.CANCELLED;
        }
        throw BusinessException.badRequest("Status must be COOKING, SERVED or CANCELLED.");
    }

    private ReservationStatus readReservationStatus(String text) {
        String value = text.trim().toUpperCase(Locale.ROOT);

        if (value.equals("RES_PENDING")) {
            return ReservationStatus.RES_PENDING;
        }
        if (value.equals("RES_CONFIRMED")) {
            return ReservationStatus.RES_CONFIRMED;
        }
        if (value.equals("RES_REJECTED")) {
            return ReservationStatus.RES_REJECTED;
        }
        if (value.equals("RES_CANCELLED")) {
            return ReservationStatus.RES_CANCELLED;
        }
        if (value.equals("RES_CHECKED_IN")) {
            return ReservationStatus.RES_CHECKED_IN;
        }
        if (value.equals("RES_NO_SHOW")) {
            return ReservationStatus.RES_NO_SHOW;
        }
        if (value.equals("COMPLETED")) {
            return ReservationStatus.COMPLETED;
        }
        throw BusinessException.badRequest("Unknown booking status: " + text);
    }
}
