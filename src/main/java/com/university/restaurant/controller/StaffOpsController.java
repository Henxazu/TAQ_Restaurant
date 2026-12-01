package com.university.restaurant.controller;

import com.university.restaurant.common.response.ApiResponse;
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
 * [M3] /api/v1/staff/** - All-in-One Staff POS. Access is restricted to ROLE_STAFF / ROLE_ADMIN by
 * SecurityConfig; unauthenticated calls get 401, customers get 403.
 */
@RestController
@RequestMapping("/api/v1/staff")
public class StaffOpsController {

    private final StaffOpsService staffOpsService;

    public StaffOpsController(StaffOpsService staffOpsService) {
        this.staffOpsService = staffOpsService;
    }

    /** 10-second polling payload: table grid + booking triage + open bills. */
    @GetMapping("/dashboard")
    public ApiResponse<StaffDashboardDto> getDashboard(@RequestParam(required = false) String zone) {
        return ApiResponse.ok("Dashboard loaded", staffOpsService.getDashboard(zone));
    }

    /** Tables offered in the assign-table modal (AVAILABLE and capacity >= guestCount). */
    @GetMapping("/tables/assignable")
    public ApiResponse<List<DiningTableDto>> getAssignableTables(
            @RequestParam(defaultValue = "1") int guestCount) {
        return ApiResponse.ok("Assignable tables loaded", staffOpsService.getAssignableTables(guestCount));
    }

    /** Booking list, defaults to the triage queue (RES_PENDING + RES_CONFIRMED). */
    @GetMapping("/reservations")
    public ApiResponse<List<PendingReservationDto>> getReservations(
            @RequestParam(required = false) String status) {
        return ApiResponse.ok("Reservations loaded", staffOpsService.listReservations(status));
    }

    /** US-STAFF-01: RES_PENDING -> RES_CONFIRMED with a physical table. */
    @PostMapping("/reservations/{id}/assign")
    public ApiResponse<PendingReservationDto> assignTable(@PathVariable("id") Long reservationId,
                                                          @Valid @RequestBody AssignTableRequest request) {
        return ApiResponse.ok("Reservation confirmed",
                staffOpsService.assignTable(reservationId, request.tableId()));
    }

    /** US-STAFF-01: RES_PENDING -> RES_REJECTED with a reason. */
    @PostMapping("/reservations/{id}/reject")
    public ApiResponse<PendingReservationDto> rejectReservation(@PathVariable("id") Long reservationId,
                                                                @Valid @RequestBody RejectReservationRequest request) {
        return ApiResponse.ok("Reservation rejected",
                staffOpsService.rejectReservation(reservationId, request.reason()));
    }

    /** US-STAFF-01: RES_CONFIRMED -> RES_CHECKED_IN, table OCCUPIED, dine-in order activated. */
    @PostMapping("/reservations/{id}/check-in")
    public ApiResponse<ActiveOrderDto> checkIn(@PathVariable("id") Long reservationId) {
        return ApiResponse.ok("Guest checked in", staffOpsService.checkIn(reservationId));
    }

    /** US-STAFF-01 edge case: RES_CONFIRMED -> RES_NO_SHOW and the table is released. */
    @PostMapping("/reservations/{id}/no-show")
    public ApiResponse<PendingReservationDto> markNoShow(@PathVariable("id") Long reservationId) {
        return ApiResponse.ok("Reservation marked as no-show", staffOpsService.markNoShow(reservationId));
    }

    /** US-STAFF-02: PENDING -> COOKING -> SERVED, or PENDING -> CANCELLED. */
    @PatchMapping("/order-items/{id}/status")
    public ApiResponse<StaffOrderItemDto> updateItemStatus(@PathVariable("id") Long orderItemId,
                                                           @Valid @RequestBody UpdateItemStatusRequest request) {
        return ApiResponse.ok("Dish status updated",
                staffOpsService.updateItemStatus(orderItemId, request.status()));
    }

    /** US-STAFF-03: counter payment, idempotent. */
    @PostMapping("/orders/{id}/checkout")
    public ApiResponse<InvoiceDto> checkout(@PathVariable("id") Long orderId,
                                            @Valid @RequestBody CheckoutRequest request) {
        return ApiResponse.ok("Payment confirmed", staffOpsService.checkout(orderId, request.paymentMethod()));
    }

    /** Printable receipt data. */
    @GetMapping("/orders/{id}/invoice")
    public ApiResponse<InvoiceDto> getInvoice(@PathVariable("id") Long orderId) {
        return ApiResponse.ok("Invoice loaded", staffOpsService.getInvoice(orderId));
    }
}
