package com.university.restaurant.controller;

import com.university.restaurant.common.response.ApiResponse;
import com.university.restaurant.dto.request.BookingRequest;
import com.university.restaurant.dto.response.ReservationDto;
import com.university.restaurant.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * [M2] /api/v1/customer/reservations/** (create, history, cancel).
 * SecurityConfig limits this path to ROLE_CUSTOMER.
 */
@RestController
@RequestMapping("/api/v1/customer/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    public ResponseEntity<ApiResponse<ReservationDto>> create(@Valid @RequestBody BookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Reservation submitted", reservationService.create(request)));
    }

    @GetMapping
    public ApiResponse<List<ReservationDto>> listMine() {
        return ApiResponse.ok("Reservations loaded", reservationService.listMine());
    }

    @PatchMapping("/{id}/cancel")
    public ApiResponse<ReservationDto> cancel(@PathVariable Long id) {
        return ApiResponse.ok("Reservation cancelled", reservationService.cancel(id));
    }
}
