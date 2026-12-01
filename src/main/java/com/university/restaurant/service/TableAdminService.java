package com.university.restaurant.service;

import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.common.exception.BusinessException;
import com.university.restaurant.dto.request.DiningTableRequest;
import com.university.restaurant.dto.request.StaffAccountRequest;
import com.university.restaurant.dto.response.DiningTableDto;
import com.university.restaurant.dto.response.StaffAccountDto;
import com.university.restaurant.entity.DiningTable;
import com.university.restaurant.entity.User;
import com.university.restaurant.repository.DiningTableRepository;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import com.university.restaurant.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * [M3] Admin back-office master data: physical dining tables (US-ADMIN-02) and staff accounts.
 *
 * <p>Guards from the PRD edge cases: a table cannot be deleted or parked in MAINTENANCE while it is
 * in service or holds an upcoming confirmed booking, and a table with history is never hard-deleted
 * (order invoices must stay intact).</p>
 */
@Service
public class TableAdminService {

    private final DiningTableRepository diningTableRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public TableAdminService(DiningTableRepository diningTableRepository,
                             ReservationRepository reservationRepository,
                             OrderRepository orderRepository,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder) {
        this.diningTableRepository = diningTableRepository;
        this.reservationRepository = reservationRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------------------------------------------------------------- dining tables

    @Transactional(readOnly = true)
    public List<DiningTableDto> listTables() {
        return diningTableRepository.findAllByOrderByTableCodeAsc().stream()
                .map(this::toTableDto)
                .toList();
    }

    @Transactional
    public DiningTableDto createTable(DiningTableRequest request) {
        String code = normalizeTableCode(request.tableCode());
        if (diningTableRepository.existsByTableCode(code)) {
            throw BusinessException.conflict("Table code " + code + " already exists.");
        }
        DiningTable table = new DiningTable();
        applyTableFields(table, code, request);
        table.setStatus(request.status() == null ? TableStatus.AVAILABLE : parseAdminStatus(request.status()));
        return toTableDto(diningTableRepository.save(table));
    }

    @Transactional
    public DiningTableDto updateTable(Long tableId, DiningTableRequest request) {
        DiningTable table = findTable(tableId);
        String code = normalizeTableCode(request.tableCode());
        if (diningTableRepository.existsByTableCodeAndIdNot(code, tableId)) {
            throw BusinessException.conflict("Table code " + code + " already exists.");
        }

        TableStatus requested = request.status() == null ? null : parseAdminStatus(request.status());
        if (requested == TableStatus.MAINTENANCE) {
            if (table.getStatus() == TableStatus.OCCUPIED || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
                throw BusinessException.conflict("Table " + table.getTableCode()
                        + " cannot go to MAINTENANCE while it is still " + table.getStatus() + ".");
            }
            if (reservationRepository.existsByDiningTableIdAndStatusIn(
                    tableId, List.of(ReservationStatus.RES_CONFIRMED))) {
                throw BusinessException.conflict("Table " + table.getTableCode()
                        + " is assigned to an upcoming confirmed booking.");
            }
        }

        applyTableFields(table, code, request);
        if (requested != null) {
            table.setStatus(requested);
        }
        return toTableDto(diningTableRepository.save(table));
    }

    @Transactional
    public void deleteTable(Long tableId) {
        DiningTable table = findTable(tableId);
        if (table.getStatus() == TableStatus.OCCUPIED || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is in service and cannot be deleted.");
        }
        if (reservationRepository.existsByDiningTableIdAndStatusIn(tableId, List.of(ReservationStatus.RES_CONFIRMED))) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is assigned to an upcoming confirmed booking.");
        }
        if (orderRepository.existsByDiningTableId(tableId) || reservationRepository.existsByDiningTableId(tableId)) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " has reservation or order history. Set it to MAINTENANCE instead of deleting it.");
        }
        diningTableRepository.delete(table);
    }

    // -------------------------------------------------------------- staff accounts

    @Transactional(readOnly = true)
    public List<StaffAccountDto> listStaff() {
        return userRepository.findByRoleOrderByCreatedAtDesc(RoleType.ROLE_STAFF).stream()
                .map(this::toStaffDto)
                .toList();
    }

    @Transactional
    public StaffAccountDto createStaff(StaffAccountRequest request) {
        String email = normalizeEmail(request.email());
        String phone = request.phone().trim();
        if (userRepository.existsByEmail(email)) {
            throw BusinessException.conflict("Email " + email + " is already registered.");
        }
        if (userRepository.existsByPhone(phone)) {
            throw BusinessException.conflict("Phone number " + phone + " is already registered.");
        }
        if (request.password() == null || request.password().isBlank()) {
            throw BusinessException.badRequest("A password is required when creating a staff account.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(RoleType.ROLE_STAFF);
        user.setStatus(UserStatus.ACTIVE);
        return toStaffDto(userRepository.save(user));
    }

    @Transactional
    public StaffAccountDto updateStaff(Long staffId, StaffAccountRequest request) {
        User user = findStaff(staffId);
        String email = normalizeEmail(request.email());
        String phone = request.phone().trim();
        if (userRepository.existsByEmailAndIdNot(email, staffId)) {
            throw BusinessException.conflict("Email " + email + " is already registered.");
        }
        if (userRepository.existsByPhoneAndIdNot(phone, staffId)) {
            throw BusinessException.conflict("Phone number " + phone + " is already registered.");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return toStaffDto(userRepository.save(user));
    }

    /** US-ADMIN-02: deactivate a staff member without deleting their history. */
    @Transactional
    public StaffAccountDto setStaffLocked(Long staffId, boolean locked, String actorEmail) {
        User user = findStaff(staffId);
        if (locked && actorEmail != null && actorEmail.equalsIgnoreCase(user.getEmail())) {
            throw BusinessException.badRequest("You cannot lock your own account.");
        }
        user.setStatus(locked ? UserStatus.LOCKED : UserStatus.ACTIVE);
        return toStaffDto(userRepository.save(user));
    }

    // --------------------------------------------------------------------- helpers

    private DiningTable findTable(Long tableId) {
        return diningTableRepository.findById(tableId)
                .orElseThrow(() -> BusinessException.notFound("Table #" + tableId + " was not found."));
    }

    private User findStaff(Long staffId) {
        User user = userRepository.findById(staffId)
                .orElseThrow(() -> BusinessException.notFound("Staff account #" + staffId + " was not found."));
        if (user.getRole() != RoleType.ROLE_STAFF) {
            throw BusinessException.notFound("Staff account #" + staffId + " was not found.");
        }
        return user;
    }

    private void applyTableFields(DiningTable table, String code, DiningTableRequest request) {
        table.setTableCode(code);
        table.setCapacity(request.capacity());
        table.setZone(request.zone() == null || request.zone().isBlank() ? null : request.zone().trim());
    }

    private String normalizeTableCode(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeEmail(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private TableStatus parseAdminStatus(String raw) {
        try {
            return TableStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ex) {
            throw BusinessException.badRequest("status must be AVAILABLE or MAINTENANCE.");
        }
    }

    private DiningTableDto toTableDto(DiningTable table) {
        return new DiningTableDto(table.getId(), table.getTableCode(), table.getCapacity(),
                table.getZone(), table.getStatus());
    }

    private StaffAccountDto toStaffDto(User user) {
        return new StaffAccountDto(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getStatus() == UserStatus.LOCKED, user.getCreatedAt());
    }
}
