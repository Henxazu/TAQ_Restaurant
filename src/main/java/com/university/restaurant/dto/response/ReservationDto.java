package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.entity.Reservation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * [M2] One booking as its owner sees it.
 */
@Getter
@Builder
@AllArgsConstructor
public class ReservationDto {

    private Long id;
    private LocalDateTime reservationDateTime;
    private Integer guestCount;
    private String specialNotes;
    private ReservationStatus status;
    private String tableCode;
    private String rejectReason;
    private LocalDateTime createdAt;

    /** Call inside a transaction: diningTable is loaded lazily. */
    public static ReservationDto fromEntity(Reservation reservation) {
        return ReservationDto.builder()
                .id(reservation.getId())
                .reservationDateTime(reservation.getReservationDateTime())
                .guestCount(reservation.getGuestCount())
                .specialNotes(reservation.getSpecialNotes())
                .status(reservation.getStatus())
                .tableCode(reservation.getDiningTable() == null
                        ? null
                        : reservation.getDiningTable().getTableCode())
                .rejectReason(reservation.getRejectReason())
                .createdAt(reservation.getCreatedAt())
                .build();
    }
}
