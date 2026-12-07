package com.university.restaurant.repository;

import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * [M2 / M3] Database access for bookings.
 * M3 only reads bookings and changes their status; it never creates one.
 */
@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    // All bookings with one status, earliest booking first.
    List<Reservation> findByStatusOrderByReservationDateTimeAsc(ReservationStatus status);

    // All bookings with one of several statuses, earliest booking first.
    List<Reservation> findByStatusInOrderByReservationDateTimeAsc(Collection<ReservationStatus> statuses);

    // Today's bookings (any of these statuses) between two moments.
    List<Reservation> findByStatusInAndReservationDateTimeBetweenOrderByReservationDateTimeAsc(
            Collection<ReservationStatus> statuses, LocalDateTime from, LocalDateTime to);

    // All bookings of one table (used to check for overlapping bookings).
    List<Reservation> findByDiningTableId(Long tableId);

    // Has this table ever been booked? (protects the table from being deleted)
    boolean existsByDiningTableId(Long tableId);

    // Does this table have a booking with one of these statuses?
    boolean existsByDiningTableIdAndStatusIn(Long tableId, Collection<ReservationStatus> statuses);

    // How many bookings have this status and were created in this period? (report)
    long countByStatusAndCreatedAtBetween(ReservationStatus status, LocalDateTime from, LocalDateTime to);

    // How many bookings have one of these statuses and were created in this period? (report)
    long countByStatusInAndCreatedAtBetween(Collection<ReservationStatus> statuses,
                                           LocalDateTime from, LocalDateTime to);

    // M2: a customer's own bookings, latest first.
    List<Reservation> findByCustomerIdOrderByReservationDateTimeDesc(Long customerId);

    // M2: one booking, only if it belongs to this customer.
    Optional<Reservation> findByIdAndCustomerId(Long id, Long customerId);

    // M2: used to block overlapping bookings by the same customer.
    List<Reservation> findByCustomerIdAndStatusIn(Long customerId, Collection<ReservationStatus> statuses);
}
