package com.university.restaurant.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One calendar day's paid revenue and paid order count for Admin Reports Chart.js series.
 */
public class DailyRevenueDto {

    private LocalDate date;
    private BigDecimal revenue;
    private long orderCount;

    public DailyRevenueDto(LocalDate date, BigDecimal revenue, long orderCount) {
        this.date = date;
        this.revenue = revenue;
        this.orderCount = orderCount;
    }

    public LocalDate getDate() {
        return date;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public long getOrderCount() {
        return orderCount;
    }
}
