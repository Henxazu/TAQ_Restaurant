package com.university.restaurant.dto.response;

import java.math.BigDecimal;

/**
 * One row of the "Top 5 dishes" table on the admin report page.
 */
public class TopDishDto {

    private Long menuItemId;
    private String name;
    private String imageUrl;
    private Long quantitySold;
    private BigDecimal revenue;

    public TopDishDto(Long menuItemId, String name, Long quantitySold, BigDecimal revenue) {
        this(menuItemId, name, null, quantitySold, revenue);
    }

    public TopDishDto(Long menuItemId, String name, String imageUrl, Long quantitySold, BigDecimal revenue) {
        this.menuItemId = menuItemId;
        this.name = name;
        this.imageUrl = imageUrl;
        this.quantitySold = quantitySold;
        this.revenue = revenue;
    }

    public Long getMenuItemId() {
        return menuItemId;
    }

    public String getName() {
        return name;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public Long getQuantitySold() {
        return quantitySold;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }
}
