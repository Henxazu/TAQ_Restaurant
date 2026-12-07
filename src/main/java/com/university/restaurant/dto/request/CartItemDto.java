package com.university.restaurant.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** [M2] One dish line in a pre-order cart or add-on order. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CartItemDto {

    @NotNull(message = "Dish is required")
    private Long menuItemId;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 20, message = "Quantity must not exceed 20")
    private Integer quantity;
}
