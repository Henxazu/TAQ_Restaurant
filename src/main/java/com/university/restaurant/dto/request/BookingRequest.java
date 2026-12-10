package com.university.restaurant.dto.request;

import jakarta.validation.Valid;
import java.util.List;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * [M2] Inbound JSON payload for a new table booking (US-CUST-02).
 * Time rules (1 hour ahead, opening hours) are checked in ReservationService.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingRequest {

    /** Restaurant local time, e.g. "2026-12-10T18:30:00". */
    @NotNull(message = "Reservation date and time is required")
    private LocalDateTime reservationDateTime;

    @NotNull(message = "Guest count is required")
    @Min(value = 1, message = "Guest count must be at least 1")
    @Max(value = 12, message = "Guest count must not exceed 12")
    private Integer guestCount;

    @Size(max = 500, message = "Special notes must not exceed 500 characters")
    private String specialNotes;

    /** Optional pre-order cart; null or empty means a table-only booking. */
    private List<@NotNull @Valid CartItemDto> items;
}
