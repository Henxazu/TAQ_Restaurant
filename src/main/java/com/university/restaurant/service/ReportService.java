package com.university.restaurant.service;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.response.DailyRevenueDto;
import com.university.restaurant.dto.response.RevenueSummaryDto;
import com.university.restaurant.dto.response.TopDishDto;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * [M3] The admin report: money earned, AOV, daily revenue series, bookings made, and the 5 best dishes.
 */
@Service
public class ReportService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DEFAULT_DAYS = 30;
    private static final int TOP_DISH_LIMIT = 5;

    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;

    public ReportService(OrderRepository orderRepository,
                         ReservationRepository reservationRepository) {
        this.orderRepository = orderRepository;
        this.reservationRepository = reservationRepository;
    }

    /**
     * Report for one date range.
     * Without dates we use the last 30 days.
     */
    @Transactional(readOnly = true)
    public RevenueSummaryDto getSummary(LocalDate startDate, LocalDate endDate) {
        LocalDate end = (endDate == null) ? LocalDate.now(ZONE) : endDate;
        LocalDate start = (startDate == null) ? end.minusDays(DEFAULT_DAYS - 1) : startDate;

        if (start.isAfter(end)) {
            throw BusinessException.badRequest("The start date must be before the end date.");
        }

        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.plusDays(1).atStartOfDay().minusSeconds(1);

        // ---- money & per-day aggregation: only PAID bills, counted by paidAt ----
        List<Order> paidOrders = orderRepository.findByStatusAndPaidAtBetween(OrderStatus.PAID, from, to);

        BigDecimal totalRevenue = BigDecimal.ZERO;
        Map<LocalDate, BigDecimal> revenueByDay = new HashMap<>();
        Map<LocalDate, Long> ordersByDay = new HashMap<>();

        for (Order order : paidOrders) {
            BigDecimal amount = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
            totalRevenue = totalRevenue.add(amount);
            if (order.getPaidAt() != null) {
                LocalDate day = order.getPaidAt().toLocalDate();
                revenueByDay.put(day, revenueByDay.getOrDefault(day, BigDecimal.ZERO).add(amount));
                ordersByDay.put(day, ordersByDay.getOrDefault(day, 0L) + 1L);
            }
        }

        BigDecimal averageOrderValue = paidOrders.isEmpty()
                ? BigDecimal.ZERO
                : totalRevenue.divide(BigDecimal.valueOf(paidOrders.size()), 2, RoundingMode.HALF_UP);

        List<DailyRevenueDto> dailyRevenue = new ArrayList<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            dailyRevenue.add(new DailyRevenueDto(
                    day,
                    revenueByDay.getOrDefault(day, BigDecimal.ZERO),
                    ordersByDay.getOrDefault(day, 0L)));
        }

        // ---- bookings: completed and cancelled, counted by createdAt ----
        long completedBookings = reservationRepository.countByStatusAndCreatedAtBetween(
                ReservationStatus.COMPLETED, from, to);

        long cancelledBookings = reservationRepository.countByStatusInAndCreatedAtBetween(
                Arrays.asList(ReservationStatus.RES_REJECTED,
                        ReservationStatus.RES_CANCELLED,
                        ReservationStatus.RES_NO_SHOW),
                from, to);

        // ---- top dishes: count every non-cancelled dish line ----
        Map<Long, String> dishNames = new HashMap<>();
        Map<Long, String> dishImages = new HashMap<>();
        Map<Long, Long> dishQuantities = new HashMap<>();
        Map<Long, BigDecimal> dishRevenues = new HashMap<>();

        for (Order order : paidOrders) {
            for (OrderItem item : order.getItems()) {
                if (item.getStatus() == OrderItemStatus.CANCELLED) {
                    continue;
                }
                if (item.getMenuItem() == null) {
                    continue;
                }

                Long dishId = item.getMenuItem().getId();
                dishNames.put(dishId, item.getMenuItem().getName());
                dishImages.put(dishId, item.getMenuItem().getImageUrl());

                long oldQuantity = dishQuantities.getOrDefault(dishId, 0L);
                int quantity = item.getQuantity() == null ? 0 : item.getQuantity();
                dishQuantities.put(dishId, oldQuantity + quantity);

                BigDecimal oldRevenue = dishRevenues.getOrDefault(dishId, BigDecimal.ZERO);
                BigDecimal lineRevenue = item.getUnitPrice() == null
                        ? BigDecimal.ZERO
                        : item.getUnitPrice().multiply(BigDecimal.valueOf(quantity));
                dishRevenues.put(dishId, oldRevenue.add(lineRevenue));
            }
        }

        List<TopDishDto> topDishes = new ArrayList<>();
        for (Long dishId : dishNames.keySet()) {
            topDishes.add(new TopDishDto(dishId, dishNames.get(dishId), dishImages.get(dishId),
                    dishQuantities.get(dishId), dishRevenues.get(dishId)));
        }

        Collections.sort(topDishes, new Comparator<TopDishDto>() {
            @Override
            public int compare(TopDishDto first, TopDishDto second) {
                return second.getQuantitySold().compareTo(first.getQuantitySold());
            }
        });

        if (topDishes.size() > TOP_DISH_LIMIT) {
            topDishes = new ArrayList<>(topDishes.subList(0, TOP_DISH_LIMIT));
        }

        return new RevenueSummaryDto(start, end, totalRevenue, averageOrderValue, paidOrders.size(),
                completedBookings, cancelledBookings, dailyRevenue, topDishes);
    }
}
