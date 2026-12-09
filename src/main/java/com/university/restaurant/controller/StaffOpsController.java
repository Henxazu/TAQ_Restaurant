package com.university.restaurant.controller;

import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.common.response.ApiResponse;
import com.university.restaurant.dto.request.AddOrderItemsRequest;
import com.university.restaurant.dto.request.AssignTableRequest;
import com.university.restaurant.dto.request.CheckoutRequest;
import com.university.restaurant.dto.request.RejectReservationRequest;
import com.university.restaurant.dto.request.UpdateItemStatusRequest;
import com.university.restaurant.dto.response.ActiveOrderDto;
import com.university.restaurant.dto.response.DiningTableDto;
import com.university.restaurant.dto.response.InvoiceDto;
import com.university.restaurant.dto.response.PendingReservationDto;
import com.university.restaurant.dto.response.StaffDashboardDto;
import com.university.restaurant.dto.response.StaffOrderItemDto;
import com.university.restaurant.service.StaffOpsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * [M3] The staff door: /api/v1/staff/**
 *
 * A controller only does three things:
 * 1. read the URL and the JSON body
 * 2. call the service
 * 3. wrap the answer in ApiResponse
 *
 * Security: SecurityConfig already limits this path to ROLE_STAFF and ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/staff")
public class StaffOpsController {

    private final StaffOpsService staffOpsService;

    public StaffOpsController(StaffOpsService staffOpsService) {
        this.staffOpsService = staffOpsService;
    }

    // The whole screen, asked again every 10 seconds.
    @GetMapping("/dashboard")
    public ApiResponse<StaffDashboardDto> getDashboard(
            @RequestParam(value = "zone", required = false) String zone) {
        StaffDashboardDto dashboard = staffOpsService.getDashboard(zone);
        return ApiResponse.ok("Dashboard loaded", dashboard);
    }

    // The free tables that are big enough for this group.
    @GetMapping("/tables/assignable")
    public ApiResponse<List<DiningTableDto>> getAssignableTables(
            @RequestParam(value = "guestCount", defaultValue = "1") int guestCount) {
        List<DiningTableDto> tables = staffOpsService.getAssignableTables(guestCount);
        return ApiResponse.ok("Assignable tables loaded", tables);
    }

    // The booking list (pending + confirmed by default).
    @GetMapping("/reservations")
    public ApiResponse<List<PendingReservationDto>> getReservations(
            @RequestParam(value = "status", required = false) String status) {
        List<PendingReservationDto> reservations = staffOpsService.listReservations(status);
        return ApiResponse.ok("Reservations loaded", reservations);
    }

    // US-STAFF-01: give this booking a table.
    @PostMapping("/reservations/{id}/assign")
    public ApiResponse<PendingReservationDto> assignTable(@PathVariable("id") Long reservationId,
                                                          @RequestBody(required = false) AssignTableRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with tableId.");
        }
        PendingReservationDto result = staffOpsService.assignTable(reservationId, request.getTableId());
        return ApiResponse.ok("Reservation confirmed", result);
    }

    // US-STAFF-01: refuse the booking.
    @PostMapping("/reservations/{id}/reject")
    public ApiResponse<PendingReservationDto> rejectReservation(@PathVariable("id") Long reservationId,
                                                                @RequestBody(required = false) RejectReservationRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with a reason.");
        }
        PendingReservationDto result = staffOpsService.rejectReservation(reservationId, request.getReason());
        return ApiResponse.ok("Reservation rejected", result);
    }

    // US-STAFF-01: the guest arrived.
    @PostMapping("/reservations/{id}/check-in")
    public ApiResponse<ActiveOrderDto> checkIn(@PathVariable("id") Long reservationId) {
        ActiveOrderDto order = staffOpsService.checkIn(reservationId);
        return ApiResponse.ok("Guest checked in", order);
    }

    // US-STAFF-01: the guest never came.
    @PostMapping("/reservations/{id}/no-show")
    public ApiResponse<PendingReservationDto> markNoShow(@PathVariable("id") Long reservationId) {
        PendingReservationDto result = staffOpsService.markNoShow(reservationId);
        return ApiResponse.ok("Reservation marked as no-show", result);
    }

    // Staff adds extra dishes to an active table order.
    @PostMapping("/orders/{id}/items")
    public ApiResponse<ActiveOrderDto> addOrderItems(@PathVariable("id") Long orderId,
                                                     @Valid @RequestBody AddOrderItemsRequest request) {
        ActiveOrderDto order = staffOpsService.addItemsToOrder(orderId, request.getItems());
        return ApiResponse.ok("Dishes added", order);
    }

    // US-STAFF-02: move a dish forward.
    @PatchMapping("/order-items/{id}/status")
    public ApiResponse<StaffOrderItemDto> updateItemStatus(@PathVariable("id") Long orderItemId,
                                                           @RequestBody(required = false) UpdateItemStatusRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with a status.");
        }
        StaffOrderItemDto item = staffOpsService.updateItemStatus(orderItemId, request.getStatus());
        return ApiResponse.ok("Dish status updated", item);
    }

    // US-STAFF-03: take the money.
    @PostMapping("/orders/{id}/checkout")
    public ApiResponse<InvoiceDto> checkout(@PathVariable("id") Long orderId,
                                            @RequestBody(required = false) CheckoutRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with paymentMethod.");
        }
        InvoiceDto invoice = staffOpsService.checkout(orderId, request.getPaymentMethod());
        return ApiResponse.ok("Payment confirmed", invoice);
    }

    // The receipt.
    @GetMapping("/orders/{id}/invoice")
    public ApiResponse<InvoiceDto> getInvoice(@PathVariable("id") Long orderId) {
        InvoiceDto invoice = staffOpsService.getInvoice(orderId);
        return ApiResponse.ok("Invoice loaded", invoice);
    }
}
