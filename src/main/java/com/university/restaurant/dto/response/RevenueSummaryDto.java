package com.university.restaurant.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the admin report page needs for one date range.
 */
public class RevenueSummaryDto {

    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal totalRevenue;
    private long paidOrderCount;
    private long completedReservationCount;
    private long cancelledBookingCount;
    private List<TopDishDto> topDishes;

    public RevenueSummaryDto(LocalDate startDate, LocalDate endDate, BigDecimal totalRevenue,
                             long paidOrderCount, long completedReservationCount, long cancelledBookingCount,
                             List<TopDishDto> topDishes) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.totalRevenue = totalRevenue;
        this.paidOrderCount = paidOrderCount;
        this.completedReservationCount = completedReservationCount;
        this.cancelledBookingCount = cancelledBookingCount;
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

    public long getPaidOrderCount() {
        return paidOrderCount;
    }

    public long getCompletedReservationCount() {
        return completedReservationCount;
    }

    public long getCancelledBookingCount() {
        return cancelledBookingCount;
    }

    public List<TopDishDto> getTopDishes() {
        return topDishes;
    }
}
