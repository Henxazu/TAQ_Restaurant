package com.university.restaurant.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** [M2] Dishes to append to an open dine-in order. */
@Getter
@Setter
public class AddOrderItemsRequest {

    @NotEmpty(message = "Choose at least one dish")
    private List<@NotNull @Valid CartItemDto> items;
}
