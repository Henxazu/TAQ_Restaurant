package com.university.restaurant.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/**
 * Everything the admin report page needs for one date range.
 */
public class RevenueSummaryDto {

    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal totalRevenue;
    private BigDecimal averageOrderValue;
    private long paidOrderCount;
    private long completedReservationCount;
    private long cancelledBookingCount;
    private List<DailyRevenueDto> dailyRevenue;
    private List<TopDishDto> topDishes;

    public RevenueSummaryDto(LocalDate startDate, LocalDate endDate, BigDecimal totalRevenue,
                             long paidOrderCount, long completedReservationCount, long cancelledBookingCount,
                             List<TopDishDto> topDishes) {
        this(startDate, endDate, totalRevenue, BigDecimal.ZERO, paidOrderCount,
                completedReservationCount, cancelledBookingCount, Collections.emptyList(), topDishes);
    }

    public RevenueSummaryDto(LocalDate startDate, LocalDate endDate, BigDecimal totalRevenue,
                             BigDecimal averageOrderValue, long paidOrderCount,
                             long completedReservationCount, long cancelledBookingCount,
                             List<DailyRevenueDto> dailyRevenue, List<TopDishDto> topDishes) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.totalRevenue = totalRevenue;
        this.averageOrderValue = averageOrderValue;
        this.paidOrderCount = paidOrderCount;
        this.completedReservationCount = completedReservationCount;
        this.cancelledBookingCount = cancelledBookingCount;
        this.dailyRevenue = dailyRevenue;
        this.topDishes = topDishes;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public BigDecimal getAverageOrderValue() {
        return averageOrderValue;
    }

    public long getPaidOrderCount() {
        return paidOrderCount;
    }

    public long getCompletedReservationCount() {
        return completedReservationCount;
    }

    public long getCancelledBookingCount() {
        return cancelledBookingCount;
    }

    public List<DailyRevenueDto> getDailyRevenue() {
        return dailyRevenue;
    }

    public List<TopDishDto> getTopDishes() {
        return topDishes;
    }
}
