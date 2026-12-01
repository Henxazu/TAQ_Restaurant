package com.university.restaurant.controller;

import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.common.response.ApiResponse;
import com.university.restaurant.dto.request.DiningTableRequest;
import com.university.restaurant.dto.request.StaffAccountRequest;
import com.university.restaurant.dto.request.StaffLockRequest;
import com.university.restaurant.dto.response.DiningTableDto;
import com.university.restaurant.dto.response.RevenueSummaryDto;
import com.university.restaurant.dto.response.StaffAccountDto;
import com.university.restaurant.service.ReportService;
import com.university.restaurant.service.TableAdminService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * [M3] The admin door: /api/v1/admin/**
 *
 * SecurityConfig already limits this path to ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminPortalController {

    private final TableAdminService tableAdminService;
    private final ReportService reportService;

    public AdminPortalController(TableAdminService tableAdminService,
                                 ReportService reportService) {
        this.tableAdminService = tableAdminService;
        this.reportService = reportService;
    }

    // ------------------------------------------------------------ tables

    @GetMapping("/tables")
    public ApiResponse<List<DiningTableDto>> listTables() {
        return ApiResponse.ok("Tables loaded", tableAdminService.listTables());
    }

    @PostMapping("/tables")
    public ApiResponse<DiningTableDto> createTable(@RequestBody(required = false) DiningTableRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with tableCode and capacity.");
        }
        return ApiResponse.ok("Table created", tableAdminService.createTable(request));
    }

    @PutMapping("/tables/{id}")
    public ApiResponse<DiningTableDto> updateTable(@PathVariable Long id,
                                                   @RequestBody(required = false) DiningTableRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with tableCode and capacity.");
        }
        return ApiResponse.ok("Table updated", tableAdminService.updateTable(id, request));
    }

    @DeleteMapping("/tables/{id}")
    public ApiResponse<Void> deleteTable(@PathVariable Long id) {
        tableAdminService.deleteTable(id);
        return ApiResponse.ok("Table deleted", null);
    }

    // ------------------------------------------------------------ staff

    @GetMapping("/staff")
    public ApiResponse<List<StaffAccountDto>> listStaff() {
        return ApiResponse.ok("Staff accounts loaded", tableAdminService.listStaff());
    }

    @PostMapping("/staff")
    public ApiResponse<StaffAccountDto> createStaff(@RequestBody(required = false) StaffAccountRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with fullName, email, phone and password.");
        }
        return ApiResponse.ok("Staff account created", tableAdminService.createStaff(request));
    }

    @PutMapping("/staff/{id}")
    public ApiResponse<StaffAccountDto> updateStaff(@PathVariable Long id,
                                                    @RequestBody(required = false) StaffAccountRequest request) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with fullName, email and phone.");
        }
        return ApiResponse.ok("Staff account updated", tableAdminService.updateStaff(id, request));
    }

    // US-ADMIN-02: lock / unlock an account.
    @PatchMapping("/staff/{id}/lock")
    public ApiResponse<StaffAccountDto> setStaffLocked(@PathVariable Long id,
                                                       @RequestBody(required = false) StaffLockRequest request,
                                                       Authentication authentication) {
        if (request == null) {
            throw BusinessException.badRequest("Please send a JSON body with locked = true or false.");
        }
        String adminEmail = (authentication == null) ? null : authentication.getName();
        StaffAccountDto result = tableAdminService.setStaffLocked(id, request.getLocked(), adminEmail);

        String message = Boolean.TRUE.equals(request.getLocked())
                ? "Staff account locked"
                : "Staff account unlocked";
        return ApiResponse.ok(message, result);
    }

    // ---------------------------------------------------------- reports

    // US-ADMIN-03: revenue + Top-5 dishes (defaults to the last 30 days).
    @GetMapping("/reports")
    public ApiResponse<RevenueSummaryDto> getRevenueReport(
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.ok("Report loaded", reportService.getSummary(startDate, endDate));
    }
}
