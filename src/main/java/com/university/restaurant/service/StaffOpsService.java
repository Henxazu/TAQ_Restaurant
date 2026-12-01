package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.PaymentMethod;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.exception.BusinessException;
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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * [M3] All-in-One Staff Operations: dashboard, reservation triage, guest check-in, kitchen item
 * progression, counter checkout and invoice data.
 *
 * <p>Every state change mirrors the PRD state machine:
 * {@code RES_PENDING -> RES_CONFIRMED -> RES_CHECKED_IN -> COMPLETED} and
 * {@code AVAILABLE -> RESERVED -> OCCUPIED -> AVAILABLE}, with
 * {@code PENDING -> COOKING -> SERVED} (or {@code PENDING -> CANCELLED}) for dish lines.</p>
 */
@Service
public class StaffOpsService {

    /** Restaurant business timezone (same as spring.jackson.time-zone). */
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int POLL_SECONDS = 10;
    private static final DateTimeFormatter INVOICE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static final List<ReservationStatus> ACTIVE_BOOKING_STATUSES =
            List.of(ReservationStatus.RES_CONFIRMED, ReservationStatus.RES_CHECKED_IN);
    private static final List<OrderStatus> OPEN_ORDER_STATUSES =
            List.of(OrderStatus.ACTIVE, OrderStatus.PAYMENT_REQUESTED);
    private static final List<OrderItemStatus> UNSERVED_ITEM_STATUSES =
            List.of(OrderItemStatus.PENDING, OrderItemStatus.COOKING);

    private final DiningTableRepository diningTableRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public StaffOpsService(DiningTableRepository diningTableRepository,
                           ReservationRepository reservationRepository,
                           OrderRepository orderRepository,
                           OrderItemRepository orderItemRepository) {
        this.diningTableRepository = diningTableRepository;
        this.reservationRepository = reservationRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    // ------------------------------------------------------------------ dashboard

    /** Single payload for the 10-second polling loop of the staff POS. */
    @Transactional(readOnly = true)
    public StaffDashboardDto getDashboard(String zone) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay().minusNanos(1);

        List<DiningTable> tables = (zone == null || zone.isBlank())
                ? diningTableRepository.findAllByOrderByTableCodeAsc()
                : diningTableRepository.findByZoneOrderByTableCodeAsc(zone.trim());

        List<Reservation> bookingsToday = reservationRepository
                .findByStatusInAndReservationDateTimeBetweenOrderByReservationDateTimeAsc(
                        ACTIVE_BOOKING_STATUSES, dayStart, dayEnd);
        List<Order> openOrders = orderRepository.findByStatusInOrderByCreatedAtAsc(OPEN_ORDER_STATUSES);

        Map<Long, Reservation> bookingByTable = new HashMap<>();
        for (Reservation booking : bookingsToday) {
            if (booking.getDiningTable() == null) {
                continue;
            }
            Long tableId = booking.getDiningTable().getId();
            Reservation known = bookingByTable.get(tableId);
            // A guest who is already seated wins over a later booking of the same table.
            if (known == null || booking.getStatus() == ReservationStatus.RES_CHECKED_IN) {
                bookingByTable.put(tableId, booking);
            }
        }

        Map<Long, Order> orderByTable = new HashMap<>();
        Map<Long, Order> orderByReservation = new HashMap<>();
        for (Order order : openOrders) {
            if (order.getDiningTable() != null) {
                orderByTable.put(order.getDiningTable().getId(), order);
            }
            if (order.getReservation() != null) {
                orderByReservation.put(order.getReservation().getId(), order);
            }
        }

        List<TableNodeDto> grid = new ArrayList<>();
        for (DiningTable table : tables) {
            grid.add(toTableNode(table, bookingByTable.get(table.getId()), orderByTable.get(table.getId())));
        }

        List<PendingReservationDto> pending = new ArrayList<>();
        for (Reservation reservation : reservationRepository
                .findByStatusOrderByReservationDateTimeAsc(ReservationStatus.RES_PENDING)) {
            pending.add(toPendingReservation(reservation, orderByReservation.get(reservation.getId())));
        }

        List<ActiveOrderDto> queue = new ArrayList<>();
        for (Order order : openOrders) {
            queue.add(toActiveOrder(order));
        }

        long available = 0;
        long reserved = 0;
        long occupied = 0;
        long paymentRequested = 0;
        long maintenance = 0;
        for (TableNodeDto node : grid) {
            switch (node.status()) {
                case AVAILABLE -> available++;
                case RESERVED -> reserved++;
                case OCCUPIED -> occupied++;
                case PAYMENT_REQUESTED -> paymentRequested++;
                case MAINTENANCE -> maintenance++;
            }
        }
        DashboardCountsDto counts = new DashboardCountsDto(
                available, reserved, occupied, paymentRequested, maintenance, pending.size(), queue.size());

        return new StaffDashboardDto(grid, pending, queue, counts, LocalDateTime.now(ZONE), POLL_SECONDS);
    }

    /** Tables the assign-table modal may offer: AVAILABLE and big enough for the party. */
    @Transactional(readOnly = true)
    public List<DiningTableDto> getAssignableTables(int guestCount) {
        return diningTableRepository.findByStatusOrderByCapacityAsc(TableStatus.AVAILABLE).stream()
                .filter(table -> table.getCapacity() != null && table.getCapacity() >= guestCount)
                .map(table -> new DiningTableDto(table.getId(), table.getTableCode(), table.getCapacity(),
                        table.getZone(), table.getStatus()))
                .toList();
    }

    /** Booking list; defaults to the triage view (RES_PENDING). */
    @Transactional(readOnly = true)
    public List<PendingReservationDto> listReservations(String status) {
        List<Reservation> found;
        if (status == null || status.isBlank()) {
            found = reservationRepository.findByStatusInOrderByReservationDateTimeAsc(
                    List.of(ReservationStatus.RES_PENDING, ReservationStatus.RES_CONFIRMED));
        } else {
            found = reservationRepository.findByStatusOrderByReservationDateTimeAsc(parseReservationStatus(status));
        }
        List<PendingReservationDto> result = new ArrayList<>();
        for (Reservation reservation : found) {
            Order preOrder = orderRepository.findFirstByReservationIdOrderByIdDesc(reservation.getId()).orElse(null);
            result.add(toPendingReservation(reservation, preOrder));
        }
        return result;
    }

    // ------------------------------------------------------------- reservation triage

    /** US-STAFF-01 scenario 1: approve a booking and link it to a physical table. */
    @Transactional
    public PendingReservationDto assignTable(Long reservationId, Long tableId) {
        Reservation reservation = findReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.RES_PENDING) {
            throw BusinessException.conflict(
                    "Only a RES_PENDING booking can be confirmed (current status: " + reservation.getStatus() + ").");
        }

        DiningTable table = lockTable(tableId);
        if (table.getStatus() != TableStatus.AVAILABLE) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is not available (current status: " + table.getStatus() + ").");
        }
        int capacity = table.getCapacity() == null ? 0 : table.getCapacity();
        if (capacity < reservation.getGuestCount()) {
            throw BusinessException.badRequest("Table " + table.getTableCode() + " seats " + capacity
                    + " guests but the booking is for " + reservation.getGuestCount() + ".");
        }

        LocalDateTime slot = reservation.getReservationDateTime();
        boolean overlapping = reservationRepository.existsOverlappingBooking(
                tableId, reservationId, ACTIVE_BOOKING_STATUSES, slot.minusHours(2), slot.plusHours(2));
        if (overlapping) {
            throw BusinessException.conflict("Table was just assigned to another booking.");
        }

        table.setStatus(TableStatus.RESERVED);
        reservation.setDiningTable(table);
        reservation.setStatus(ReservationStatus.RES_CONFIRMED);
        reservation.setRejectReason(null);

        diningTableRepository.save(table);
        reservationRepository.save(reservation);

        return toPendingReservation(reservation, orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).orElse(null));
    }

    /** US-STAFF-01: no free table / policy decision - release the booking and cancel its pre-order. */
    @Transactional
    public PendingReservationDto rejectReservation(Long reservationId, String reason) {
        Reservation reservation = findReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.RES_PENDING) {
            throw BusinessException.conflict(
                    "Only a RES_PENDING booking can be rejected (current status: " + reservation.getStatus() + ").");
        }
        reservation.setStatus(ReservationStatus.RES_REJECTED);
        reservation.setRejectReason(reason == null ? null : reason.trim());
        cancelLinkedOrder(reservationId);
        reservationRepository.save(reservation);
        return toPendingReservation(reservation, orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).orElse(null));
    }

    /** US-STAFF-01 scenario 2: seat the guest, occupy the table and activate the dine-in bill. */
    @Transactional
    public ActiveOrderDto checkIn(Long reservationId) {
        Reservation reservation = findReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.RES_CONFIRMED) {
            throw BusinessException.conflict(
                    "Only a RES_CONFIRMED booking can check in (current status: " + reservation.getStatus() + ").");
        }
        if (reservation.getDiningTable() == null) {
            throw BusinessException.badRequest("Reservation #" + reservationId
                    + " has no assigned table yet. Assign one before checking the guest in.");
        }

        DiningTable table = lockTable(reservation.getDiningTable().getId());
        if (table.getStatus() == TableStatus.OCCUPIED || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is still occupied by an unpaid order. Settle it before seating the next guest.");
        }
        if (table.getStatus() == TableStatus.MAINTENANCE) {
            throw BusinessException.conflict("Table " + table.getTableCode() + " is under maintenance.");
        }

        Order order = orderRepository
                .findFirstByReservationIdAndStatusInOrderByIdDesc(reservationId, OPEN_ORDER_STATUSES)
                .orElse(null);
        if (order == null) {
            order = new Order();
            order.setReservation(reservation);
            order.setCustomer(reservation.getCustomer());
            order.setStatus(OrderStatus.ACTIVE);
            order.setTotalAmount(BigDecimal.ZERO);
            order.setDiningTable(table);
            order = orderRepository.save(order);
        } else {
            order.setDiningTable(table);
            recalculateTotal(order);
            order = orderRepository.save(order);
        }

        table.setStatus(TableStatus.OCCUPIED);
        reservation.setStatus(ReservationStatus.RES_CHECKED_IN);

        diningTableRepository.save(table);
        reservationRepository.save(reservation);
        return toActiveOrder(order);
    }

    /** US-STAFF-01 edge case: guest never showed up, free the held table. */
    @Transactional
    public PendingReservationDto markNoShow(Long reservationId) {
        Reservation reservation = findReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.RES_CONFIRMED) {
            throw BusinessException.conflict(
                    "Only a RES_CONFIRMED booking can be marked as no-show (current status: " + reservation.getStatus() + ").");
        }
        DiningTable table = reservation.getDiningTable();
        if (table != null && table.getStatus() == TableStatus.RESERVED) {
            table.setStatus(TableStatus.AVAILABLE);
            diningTableRepository.save(table);
        }
        reservation.setStatus(ReservationStatus.RES_NO_SHOW);
        cancelLinkedOrder(reservationId);
        reservationRepository.save(reservation);
        return toPendingReservation(reservation, orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).orElse(null));
    }

    // --------------------------------------------------------------- kitchen workflow

    /** US-STAFF-02: PENDING -> COOKING -> SERVED, or PENDING -> CANCELLED when the dish runs out. */
    @Transactional
    public StaffOrderItemDto updateItemStatus(Long orderItemId, String targetStatus) {
        OrderItemStatus target = parseItemStatus(targetStatus);
        OrderItem item = orderItemRepository.findById(orderItemId)
                .orElseThrow(() -> BusinessException.notFound("Order item " + orderItemId + " was not found."));
        Order order = item.getOrder();

        if (order.getStatus() == OrderStatus.PAID) {
            throw BusinessException.conflict("Order #" + order.getId() + " is already paid and can no longer change.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw BusinessException.conflict("Order #" + order.getId() + " was cancelled.");
        }

        OrderItemStatus current = item.getStatus();
        boolean allowed = (current == OrderItemStatus.PENDING
                    && (target == OrderItemStatus.COOKING || target == OrderItemStatus.CANCELLED))
                || (current == OrderItemStatus.COOKING && target == OrderItemStatus.SERVED);
        if (!allowed) {
            throw BusinessException.conflict(
                    "Cannot move a " + current + " dish to " + target + " (expected PENDING -> COOKING -> SERVED).");
        }

        item.setStatus(target);
        orderItemRepository.save(item);
        recalculateTotal(order);
        orderRepository.save(order);
        return toStaffOrderItem(item);
    }

    // ---------------------------------------------------------------------- billing

    /**
     * US-STAFF-03: confirm counter payment atomically - order PAID, reservation COMPLETED, table
     * released. Calling it again for an already paid order returns the same invoice without adding
     * revenue twice (idempotent).
     */
    @Transactional
    public InvoiceDto checkout(Long orderId, String paymentMethod) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Order #" + orderId + " was not found."));

        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);

        if (order.getStatus() == OrderStatus.PAID) {
            return buildInvoice(order, items);
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw BusinessException.conflict("Order #" + orderId + " was cancelled and cannot be paid.");
        }

        String method = paymentMethod == null ? "" : paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!"CASH".equals(method) && !"BANK_TRANSFER".equals(method)) {
            throw BusinessException.badRequest("paymentMethod must be CASH or BANK_TRANSFER.");
        }
        if (items.isEmpty()) {
            throw BusinessException.badRequest("Order #" + orderId + " has no dishes to bill.");
        }
        for (OrderItem item : items) {
            if (UNSERVED_ITEM_STATUSES.contains(item.getStatus())) {
                throw BusinessException.conflict("Order #" + orderId + " still has dishes in PENDING or COOKING."
                        + " Serve or cancel them before taking payment.");
            }
        }

        order.setTotalAmount(billableTotal(items));
        order.setPaymentMethod(PaymentMethod.valueOf(method));
        order.setPaidAt(LocalDateTime.now(ZONE));
        order.setStatus(OrderStatus.PAID);
        Order paid = orderRepository.save(order);

        Reservation reservation = paid.getReservation();
        if (reservation != null) {
            reservation.setStatus(ReservationStatus.COMPLETED);
            reservationRepository.save(reservation);
        }

        DiningTable table = paid.getDiningTable();
        if (table == null && reservation != null) {
            table = reservation.getDiningTable();
        }
        if (table != null) {
            table.setStatus(TableStatus.AVAILABLE);
            diningTableRepository.save(table);
        }

        return buildInvoice(paid, items);
    }

    /** Printable receipt data; safe to call before payment to preview the bill. */
    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Order #" + orderId + " was not found."));
        return buildInvoice(order, orderItemRepository.findByOrderIdOrderByIdAsc(orderId));
    }

    // ---------------------------------------------------------------------- helpers

    private Reservation findReservation(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> BusinessException.notFound("Reservation #" + reservationId + " was not found."));
    }

    private DiningTable lockTable(Long tableId) {
        return diningTableRepository.findWithLockById(tableId)
                .orElseThrow(() -> BusinessException.notFound("Table #" + tableId + " was not found."));
    }

    /** GEMINI domain rule: a rejected / cancelled / no-show booking cancels its linked order. */
    private void cancelLinkedOrder(Long reservationId) {
        orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId).ifPresent(order -> {
            if (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.CANCELLED) {
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
            }
        });
    }

    private void recalculateTotal(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        order.setTotalAmount(billableTotal(items));
    }

    private BigDecimal billableTotal(List<OrderItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItem item : items) {
            if (item.getStatus() != OrderItemStatus.CANCELLED) {
                total = total.add(lineTotal(item));
            }
        }
        return total;
    }

    /** unitPrice x quantity, null-safe. Lives here so the shared OrderItem entity stays untouched. */
    private BigDecimal lineTotal(OrderItem item) {
        if (item.getUnitPrice() == null || item.getQuantity() == null) {
            return BigDecimal.ZERO;
        }
        return item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    private TableNodeDto toTableNode(DiningTable table, Reservation booking, Order order) {
        Long occupiedMinutes = null;
        BigDecimal currentTotal = null;
        long pendingItems = 0;
        if (order != null) {
            occupiedMinutes = order.getCreatedAt() == null ? null : minutesSince(order.getCreatedAt());
            currentTotal = money(order.getTotalAmount());
            for (OrderItem item : order.getItems()) {
                if (UNSERVED_ITEM_STATUSES.contains(item.getStatus())) {
                    pendingItems++;
                }
            }
        }
        return new TableNodeDto(
                table.getId(),
                table.getTableCode(),
                table.getCapacity(),
                table.getZone(),
                table.getStatus(),
                booking == null ? null : booking.getId(),
                booking == null ? null : booking.getCustomer().getFullName(),
                booking == null ? null : booking.getReservationDateTime(),
                order == null ? null : order.getId(),
                occupiedMinutes,
                currentTotal,
                pendingItems);
    }

    private PendingReservationDto toPendingReservation(Reservation reservation, Order preOrder) {
        int preOrderItems = 0;
        BigDecimal preOrderTotal = BigDecimal.ZERO;
        // A rejected / cancelled booking keeps its order only for audit; nothing is billable any more.
        if (preOrder != null && preOrder.getStatus() != OrderStatus.CANCELLED) {
            for (OrderItem item : preOrder.getItems()) {
                if (item.getStatus() != OrderItemStatus.CANCELLED) {
                    preOrderItems++;
                    preOrderTotal = preOrderTotal.add(lineTotal(item));
                }
            }
        }
        DiningTable table = reservation.getDiningTable();
        return new PendingReservationDto(
                reservation.getId(),
                reservation.getCustomer().getFullName(),
                reservation.getCustomer().getPhone(),
                reservation.getGuestCount(),
                reservation.getReservationDateTime(),
                reservation.getSpecialNotes(),
                reservation.getStatus(),
                table == null ? null : table.getId(),
                table == null ? null : table.getTableCode(),
                reservation.getCreatedAt(),
                preOrderItems,
                preOrderTotal);
    }

    private ActiveOrderDto toActiveOrder(Order order) {
        List<StaffOrderItemDto> items = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            items.add(toStaffOrderItem(item));
        }
        return new ActiveOrderDto(
                order.getId(),
                order.getDiningTable() == null ? null : order.getDiningTable().getTableCode(),
                order.getReservation() == null ? null : order.getReservation().getId(),
                customerNameOf(order),
                order.getStatus(),
                money(order.getTotalAmount()),
                order.getCreatedAt(),
                order.getCreatedAt() == null ? 0 : minutesSince(order.getCreatedAt()),
                items);
    }

    private StaffOrderItemDto toStaffOrderItem(OrderItem item) {
        return new StaffOrderItemDto(
                item.getId(),
                item.getMenuItem() == null ? null : item.getMenuItem().getId(),
                item.getMenuItem() == null ? null : item.getMenuItem().getName(),
                item.getQuantity(),
                item.getUnitPrice(),
                lineTotal(item),
                item.getStatus());
    }

    private InvoiceDto buildInvoice(Order order, List<OrderItem> items) {
        List<StaffOrderItemDto> lines = new ArrayList<>();
        for (OrderItem item : items) {
            lines.add(toStaffOrderItem(item));
        }
        BigDecimal total = billableTotal(items);
        Reservation reservation = order.getReservation();
        DiningTable table = order.getDiningTable() != null
                ? order.getDiningTable()
                : (reservation == null ? null : reservation.getDiningTable());
        String invoiceNumber = order.getPaidAt() == null
                ? "INV-DRAFT-" + order.getId()
                : "INV-" + order.getPaidAt().format(INVOICE_DATE) + "-" + String.format("%05d", order.getId());

        return new InvoiceDto(
                order.getId(),
                invoiceNumber,
                table == null ? null : table.getTableCode(),
                customerNameOf(order),
                order.getStatus(),
                order.getPaymentMethod() == null ? null : order.getPaymentMethod().name(),
                order.getPaidAt() != null ? order.getPaidAt() : order.getCreatedAt(),
                order.getPaidAt(),
                lines,
                lines.size(),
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

    private BigDecimal money(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private long minutesSince(LocalDateTime moment) {
        return Math.max(0, Duration.between(moment, LocalDateTime.now(ZONE)).toMinutes());
    }

    private OrderItemStatus parseItemStatus(String raw) {
        try {
            return OrderItemStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ex) {
            throw BusinessException.badRequest("status must be one of COOKING, SERVED, CANCELLED.");
        }
    }

    private ReservationStatus parseReservationStatus(String raw) {
        try {
            return ReservationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ex) {
            throw BusinessException.badRequest("status must be one of RES_PENDING, RES_CONFIRMED, RES_REJECTED,"
                    + " RES_CANCELLED, RES_CHECKED_IN, RES_NO_SHOW, COMPLETED.");
        }
    }
}
