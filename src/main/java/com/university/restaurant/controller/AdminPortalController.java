package com.university.restaurant.controller;

import com.university.restaurant.common.response.ApiResponse;
import com.university.restaurant.dto.request.DiningTableRequest;
import com.university.restaurant.dto.request.StaffAccountRequest;
import com.university.restaurant.dto.request.StaffLockRequest;
import com.university.restaurant.dto.response.DiningTableDto;
import com.university.restaurant.dto.response.RevenueSummaryDto;
import com.university.restaurant.dto.response.StaffAccountDto;
import com.university.restaurant.service.ReportService;
import com.university.restaurant.service.TableAdminService;
import jakarta.validation.Valid;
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
 * [M3] /api/v1/admin/** - Admin portal: dining tables (US-ADMIN-02), staff accounts (US-ADMIN-02)
 * and revenue analytics (US-ADMIN-03). SecurityConfig restricts this prefix to ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminPortalController {

    private final TableAdminService tableAdminService;
    private final ReportService reportService;

    public AdminPortalController(TableAdminService tableAdminService, ReportService reportService) {
        this.tableAdminService = tableAdminService;
        this.reportService = reportService;
    }

    // ---------------------------------------------------------------- dining tables

    @GetMapping("/tables")
    public ApiResponse<List<DiningTableDto>> listTables() {
        return ApiResponse.ok("Tables loaded", tableAdminService.listTables());
    }

    @PostMapping("/tables")
    public ApiResponse<DiningTableDto> createTable(@Valid @RequestBody DiningTableRequest request) {
        return ApiResponse.ok("Table created", tableAdminService.createTable(request));
    }

    @PutMapping("/tables/{id}")
    public ApiResponse<DiningTableDto> updateTable(@PathVariable Long id,
                                                   @Valid @RequestBody DiningTableRequest request) {
        return ApiResponse.ok("Table updated", tableAdminService.updateTable(id, request));
    }

    @DeleteMapping("/tables/{id}")
    public ApiResponse<Void> deleteTable(@PathVariable Long id) {
        tableAdminService.deleteTable(id);
        return ApiResponse.ok("Table deleted", null);
    }

    // -------------------------------------------------------------- staff accounts

    @GetMapping("/staff")
    public ApiResponse<List<StaffAccountDto>> listStaff() {
        return ApiResponse.ok("Staff accounts loaded", tableAdminService.listStaff());
    }

    @PostMapping("/staff")
    public ApiResponse<StaffAccountDto> createStaff(@Valid @RequestBody StaffAccountRequest request) {
        return ApiResponse.ok("Staff account created", tableAdminService.createStaff(request));
    }

    @PutMapping("/staff/{id}")
    public ApiResponse<StaffAccountDto> updateStaff(@PathVariable Long id,
                                                    @Valid @RequestBody StaffAccountRequest request) {
        return ApiResponse.ok("Staff account updated", tableAdminService.updateStaff(id, request));
    }

    /** US-ADMIN-02: lock / unlock a staff account (prevents sign-in and staff actions). */
    @PatchMapping("/staff/{id}/lock")
    public ApiResponse<StaffAccountDto> setStaffLocked(@PathVariable Long id,
                                                       @Valid @RequestBody StaffLockRequest request,
                                                       Authentication authentication) {
        String actorEmail = authentication == null ? null : authentication.getName();
        String message = Boolean.TRUE.equals(request.locked()) ? "Staff account locked" : "Staff account unlocked";
        return ApiResponse.ok(message, tableAdminService.setStaffLocked(id, request.locked(), actorEmail));
    }

    // -------------------------------------------------------------------- analytics

    /** US-ADMIN-03: KPI cards + Top 5 dishes for [startDate, endDate]; defaults to the last 30 days. */
    @GetMapping("/reports")
    public ApiResponse<RevenueSummaryDto> getRevenueReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.ok("Report loaded", reportService.getSummary(startDate, endDate));
    }
}
