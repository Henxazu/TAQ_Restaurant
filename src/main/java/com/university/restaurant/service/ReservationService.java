package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.dto.request.CartItemDto;
import com.university.restaurant.entity.Order;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.request.BookingRequest;
import com.university.restaurant.dto.response.ReservationDto;
import com.university.restaurant.entity.Reservation;
import com.university.restaurant.entity.User;
import com.university.restaurant.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * [M2] Create a booking, list own bookings, cancel while RES_PENDING (US-CUST-02).
 * A booking may include a pre-order cart.
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalTime OPENING_TIME = LocalTime.of(10, 0);
    private static final LocalTime LAST_BOOKING_TIME = LocalTime.of(21, 30);
    private static final long MINUTES_BETWEEN_BOOKINGS = 120;

    private final ReservationRepository reservationRepository;
    private final AuthService authService;
    private final OrderRepository orderRepository;
    private final CustomerOrderService customerOrderService;

    @Transactional
    public ReservationDto create(BookingRequest request) {
        User customer = authService.getAuthenticatedUserEntity();
        LocalDateTime time = request.getReservationDateTime();

        checkTime(time);
        checkNoOverlap(customer.getId(), time);
        // Validate every pre-order dish before saving the reservation (fail fast).
        if (request.getItems() != null) {
            for (CartItemDto line : request.getItems()) {
                customerOrderService.requireOrderableDish(line.getMenuItemId());
            }
        }

        String notes = request.getSpecialNotes() == null ? null : request.getSpecialNotes().trim();

        Reservation reservation = Reservation.builder()
                .customer(customer)
                .reservationDateTime(time)
                .guestCount(request.getGuestCount())
                .specialNotes(notes == null || notes.isEmpty() ? null : notes)
                .status(ReservationStatus.RES_PENDING)
                .build();

        reservation = reservationRepository.save(reservation);
        savePreOrder(reservation, request.getItems());

        return ReservationDto.fromEntity(reservation);
    }

    /** The pre-order waits without a table until staff check the guest in. */
    private void savePreOrder(Reservation reservation, List<CartItemDto> cart) {
        if (cart == null || cart.isEmpty()) {
            return;
        }
        Order order = Order.builder()
                .reservation(reservation)
                .customer(reservation.getCustomer())
                .status(OrderStatus.ACTIVE)
                .build();
        for (CartItemDto line : cart) {
            order.getItems().add(customerOrderService.newLine(order, line));
        }
        order.setTotalAmount(customerOrderService.total(order));
        orderRepository.save(order);
    }

    /** Own bookings, latest reservation time first. */
    @Transactional(readOnly = true)
    public List<ReservationDto> listMine() {
        User customer = authService.getAuthenticatedUserEntity();
        return reservationRepository.findByCustomerIdOrderByReservationDateTimeDesc(customer.getId())
                .stream()
                .map(ReservationDto::fromEntity)
                .toList();
    }

    @Transactional
    public ReservationDto cancel(Long reservationId) {
        User customer = authService.getAuthenticatedUserEntity();

        // Someone else's booking looks the same as a missing one.
        Reservation reservation = reservationRepository
                .findByIdAndCustomerId(reservationId, customer.getId())
                .orElseThrow(() -> BusinessException.notFound("Booking " + reservationId + " was not found."));

        if (reservation.getStatus() != ReservationStatus.RES_PENDING) {
            throw BusinessException.conflict("Only a pending booking can be cancelled. Current status: "
                    + reservation.getStatus());
        }

        reservation.setStatus(ReservationStatus.RES_CANCELLED);
        orderRepository.findFirstByReservationIdOrderByIdDesc(reservationId)
                .ifPresent(order -> order.setStatus(OrderStatus.CANCELLED));
        return ReservationDto.fromEntity(reservationRepository.save(reservation));
    }

    private void checkTime(LocalDateTime time) {
        if (time.isBefore(LocalDateTime.now(ZONE).plusHours(1))) {
            throw BusinessException.badRequest("Please book at least 1 hour in advance.");
        }
        LocalTime clock = time.toLocalTime();
        if (clock.isBefore(OPENING_TIME) || clock.isAfter(LAST_BOOKING_TIME)) {
            throw BusinessException.badRequest("Bookings are accepted from 10:00 to 21:30.");
        }
    }

    private void checkNoOverlap(Long customerId, LocalDateTime time) {
        List<Reservation> activeBookings = reservationRepository.findByCustomerIdAndStatusIn(
                customerId, List.of(ReservationStatus.RES_PENDING, ReservationStatus.RES_CONFIRMED));

        for (Reservation other : activeBookings) {
            long minutesApart = Math.abs(Duration.between(other.getReservationDateTime(), time).toMinutes());
            if (minutesApart < MINUTES_BETWEEN_BOOKINGS) {
                throw BusinessException.conflict("You already have a booking at "
                        + other.getReservationDateTime() + ".");
            }
        }
    }
}
