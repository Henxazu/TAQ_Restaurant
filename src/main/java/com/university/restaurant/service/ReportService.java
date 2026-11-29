package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.response.RevenueSummaryDto;
import com.university.restaurant.dto.response.TopDishDto;
import com.university.restaurant.repository.OrderItemRepository;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * [M3] US-ADMIN-03 revenue analytics: PAID revenue, completed vs cancelled bookings and the Top 5
 * best-selling dishes for a date range.
 *
 * <p>Revenue and paid-order counts are selected by {@code paidAt}; booking counters by
 * {@code createdAt}. A range with no data returns zeros and an empty dish list (never a 500).</p>
 */
@Service
public class ReportService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DEFAULT_RANGE_DAYS = 30;
    private static final int TOP_DISH_LIMIT = 5;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ReservationRepository reservationRepository;

    public ReportService(OrderRepository orderRepository,
                         OrderItemRepository orderItemRepository,
                         ReservationRepository reservationRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional(readOnly = true)
    public RevenueSummaryDto getSummary(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now(ZONE);
        LocalDate start = startDate != null ? startDate : end.minusDays(DEFAULT_RANGE_DAYS - 1L);
        if (start.isAfter(end)) {
            throw BusinessException.badRequest("Start date must be on or before the end date.");
        }

        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.plusDays(1).atStartOfDay().minusNanos(1);

        BigDecimal revenue = orderRepository.sumRevenueBetween(OrderStatus.PAID, from, to);
        long paidOrders = orderRepository.countByStatusAndPaidAtBetween(OrderStatus.PAID, from, to);
        long completedBookings = reservationRepository
                .countByStatusAndCreatedAtBetween(ReservationStatus.COMPLETED, from, to);
        long cancelledBookings = reservationRepository.countByStatusInAndCreatedAtBetween(
                List.of(ReservationStatus.RES_REJECTED, ReservationStatus.RES_CANCELLED, ReservationStatus.RES_NO_SHOW),
                from, to);

        List<TopDishDto> topDishes = orderItemRepository.findTopSellingDishes(
                OrderStatus.PAID, OrderItemStatus.CANCELLED, from, to, PageRequest.of(0, TOP_DISH_LIMIT));

        return new RevenueSummaryDto(
                start,
                end,
                revenue == null ? BigDecimal.ZERO : revenue,
                paidOrders,
                completedBookings,
                cancelledBookings,
                topDishes);
    }
}
