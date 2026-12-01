package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * [M3] Row of the Booking Triage list on the staff dashboard.
 *
 * @param preOrderItemCount dishes already in the optional pre-order cart
 * @param preOrderTotal     value of those dishes
 */
public record PendingReservationDto(
        Long id,
        String customerName,
        String customerPhone,
        Integer guestCount,
        LocalDateTime reservationDateTime,
        String specialNotes,
        ReservationStatus status,
        Long assignedTableId,
        String assignedTableCode,
        LocalDateTime createdAt,
        int preOrderItemCount,
        BigDecimal preOrderTotal) {
}
