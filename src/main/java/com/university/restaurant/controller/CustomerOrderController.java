package com.university.restaurant.controller;

import com.university.restaurant.common.response.ApiResponse;
import com.university.restaurant.dto.request.AddOrderItemsRequest;
import com.university.restaurant.dto.response.InvoiceDto;
import com.university.restaurant.dto.response.OrderPollDto;
import com.university.restaurant.service.CustomerOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * [M2] /api/v1/customer/orders/** (active order, add-on items, cancel item, request bill)
 */
@RestController
@RequestMapping("/api/v1/customer/orders")
@RequiredArgsConstructor
public class CustomerOrderController {

    private final CustomerOrderService customerOrderService;

    @GetMapping("/active")
    public ApiResponse<OrderPollDto> active() {
        return ApiResponse.ok("Active order loaded", customerOrderService.getActive());
    }

    @PostMapping("/active/items")
    public ApiResponse<OrderPollDto> addItems(@Valid @RequestBody AddOrderItemsRequest request) {
        return ApiResponse.ok("Dishes added", customerOrderService.addItems(request.getItems()));
    }

    @PatchMapping("/active/items/{itemId}/cancel")
    public ApiResponse<OrderPollDto> cancelItem(@PathVariable Long itemId) {
        return ApiResponse.ok("Dish cancelled", customerOrderService.cancelItem(itemId));
    }

    @PostMapping("/active/request-bill")
    public ApiResponse<OrderPollDto> requestBill() {
        return ApiResponse.ok("Bill requested", customerOrderService.requestBill());
    }

    @GetMapping("/{id}/invoice")
    public ApiResponse<InvoiceDto> getOwnInvoice(@PathVariable Long id) {
        return ApiResponse.ok("Invoice loaded", customerOrderService.getOwnInvoice(id));
    }
}
