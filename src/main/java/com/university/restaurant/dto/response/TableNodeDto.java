package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.TableStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * [M3] One node of the Staff POS table grid (component Table_Map_Node).
 *
 * @param id              table id
 * @param tableCode       e.g. "T-01"
 * @param capacity        seats
 * @param zone            room area, nullable
 * @param status          AVAILABLE | RESERVED | OCCUPIED | PAYMENT_REQUESTED | MAINTENANCE
 * @param reservationId   booking currently held by this table, nullable
 * @param guestName       customer name of that booking, nullable
 * @param reservationTime booking time, nullable
 * @param activeOrderId   open bill on this table, nullable
 * @param occupiedMinutes minutes since the open bill started, nullable
 * @param currentTotal    running total of the open bill, nullable
 * @param pendingItemCount dishes not yet SERVED/CANCELLED ("2 món chờ nấu")
 */
public record TableNodeDto(
        Long id,
        String tableCode,
        Integer capacity,
        String zone,
        TableStatus status,
        Long reservationId,
        String guestName,
        LocalDateTime reservationTime,
        Long activeOrderId,
        Long occupiedMinutes,
        BigDecimal currentTotal,
        long pendingItemCount) {
}
