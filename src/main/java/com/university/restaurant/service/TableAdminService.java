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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * [M3] Admin back-office: dining tables and staff accounts.
 *
 * Simple rules:
 * - a table code must be unique
 * - a table that is in use, or has an upcoming booking, cannot be deleted or
 *   put in maintenance
 * - a table that already has history is never deleted (old invoices must stay)
 * - a locked staff account cannot log in (AuthService checks UserStatus)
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

    // =====================================================================
    // TABLES
    // =====================================================================

    @Transactional(readOnly = true)
    public List<DiningTableDto> listTables() {
        List<DiningTableDto> result = new ArrayList<>();
        for (DiningTable table : diningTableRepository.findAllByOrderByTableCodeAsc()) {
            result.add(toDiningTableDto(table));
        }
        return result;
    }

    @Transactional
    public DiningTableDto createTable(DiningTableRequest request) {
        String code = readTableCode(request.getTableCode());
        int capacity = readCapacity(request.getCapacity());

        if (diningTableRepository.existsByTableCode(code)) {
            throw BusinessException.conflict("Table code " + code + " already exists.");
        }

        DiningTable table = new DiningTable();
        table.setTableCode(code);
        table.setCapacity(capacity);
        table.setZone(readZone(request.getZone()));

        if (request.getStatus() == null || request.getStatus().trim().isEmpty()) {
            table.setStatus(TableStatus.AVAILABLE);
        } else {
            table.setStatus(readTableStatus(request.getStatus()));
        }

        return toDiningTableDto(diningTableRepository.save(table));
    }

    @Transactional
    public DiningTableDto updateTable(Long tableId, DiningTableRequest request) {
        DiningTable table = findTable(tableId);

        String code = readTableCode(request.getTableCode());
        int capacity = readCapacity(request.getCapacity());

        if (diningTableRepository.existsByTableCodeAndIdNot(code, tableId)) {
            throw BusinessException.conflict("Table code " + code + " already exists.");
        }

        // Going to maintenance is only allowed when the table is really free.
        if (request.getStatus() != null && !request.getStatus().trim().isEmpty()) {
            TableStatus wanted = readTableStatus(request.getStatus());

            if (wanted == TableStatus.MAINTENANCE) {
                if (table.getStatus() == TableStatus.OCCUPIED
                        || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
                    throw BusinessException.conflict("Table " + table.getTableCode()
                            + " still has guests. It cannot go to maintenance now.");
                }
                boolean hasUpcomingBooking = reservationRepository.existsByDiningTableIdAndStatusIn(
                        tableId, Arrays.asList(ReservationStatus.RES_CONFIRMED));
                if (hasUpcomingBooking) {
                    throw BusinessException.conflict("Table " + table.getTableCode()
                            + " has an upcoming confirmed booking.");
                }
            }
            table.setStatus(wanted);
        }

        table.setTableCode(code);
        table.setCapacity(capacity);
        table.setZone(readZone(request.getZone()));

        return toDiningTableDto(diningTableRepository.save(table));
    }

    @Transactional
    public void deleteTable(Long tableId) {
        DiningTable table = findTable(tableId);

        if (table.getStatus() == TableStatus.OCCUPIED
                || table.getStatus() == TableStatus.PAYMENT_REQUESTED) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " is being used and cannot be deleted.");
        }

        boolean hasUpcomingBooking = reservationRepository.existsByDiningTableIdAndStatusIn(
                tableId, Arrays.asList(ReservationStatus.RES_CONFIRMED));
        if (hasUpcomingBooking) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " has an upcoming confirmed booking.");
        }

        // Old bills and bookings must keep pointing to this table.
        boolean hasHistory = orderRepository.existsByDiningTableId(tableId)
                || reservationRepository.existsByDiningTableId(tableId);
        if (hasHistory) {
            throw BusinessException.conflict("Table " + table.getTableCode()
                    + " has order history. Set it to MAINTENANCE instead of deleting it.");
        }

        diningTableRepository.delete(table);
    }

    // =====================================================================
    // STAFF ACCOUNTS
    // =====================================================================

    @Transactional(readOnly = true)
    public List<StaffAccountDto> listStaff() {
        List<StaffAccountDto> result = new ArrayList<>();
        for (User user : userRepository.findByRoleOrderByCreatedAtDesc(RoleType.ROLE_STAFF)) {
            result.add(toStaffAccountDto(user));
        }
        return result;
    }

    @Transactional
    public StaffAccountDto createStaff(StaffAccountRequest request) {
        String email = readEmail(request.getEmail());
        String phone = readPhone(request.getPhone());
        String fullName = readFullName(request.getFullName());

        if (request.getPassword() == null || request.getPassword().trim().isEmpty()) {
            throw BusinessException.badRequest("A password is required when creating a staff account.");
        }
        if (userRepository.existsByEmail(email)) {
            throw BusinessException.conflict("Email " + email + " is already used.");
        }
        if (userRepository.existsByPhone(phone)) {
            throw BusinessException.conflict("Phone number " + phone + " is already used.");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(RoleType.ROLE_STAFF);
        user.setStatus(UserStatus.ACTIVE);

        return toStaffAccountDto(userRepository.save(user));
    }

    @Transactional
    public StaffAccountDto updateStaff(Long staffId, StaffAccountRequest request) {
        User user = findStaff(staffId);

        String email = readEmail(request.getEmail());
        String phone = readPhone(request.getPhone());
        String fullName = readFullName(request.getFullName());

        if (userRepository.existsByEmailAndIdNot(email, staffId)) {
            throw BusinessException.conflict("Email " + email + " is already used.");
        }
        if (userRepository.existsByPhoneAndIdNot(phone, staffId)) {
            throw BusinessException.conflict("Phone number " + phone + " is already used.");
        }

        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);

        // The password only changes when a new one is sent.
        if (request.getPassword() != null && !request.getPassword().trim().isEmpty()) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }

        return toStaffAccountDto(userRepository.save(user));
    }

    /**
     * Lock or unlock a staff account.
     * A locked account has UserStatus.LOCKED, and AuthService refuses to log it in.
     */
    @Transactional
    public StaffAccountDto setStaffLocked(Long staffId, Boolean locked, String adminEmail) {
        if (locked == null) {
            throw BusinessException.badRequest("Please send locked = true or false.");
        }

        User user = findStaff(staffId);

        // An admin must not lock their own account.
        if (locked && adminEmail != null && adminEmail.equalsIgnoreCase(user.getEmail())) {
            throw BusinessException.badRequest("You cannot lock your own account.");
        }

        if (locked) {
            user.setStatus(UserStatus.LOCKED);
        } else {
            user.setStatus(UserStatus.ACTIVE);
        }

        return toStaffAccountDto(userRepository.save(user));
    }

    // =====================================================================
    // HELPERS
    // =====================================================================

    private DiningTable findTable(Long tableId) {
        return diningTableRepository.findById(tableId)
                .orElseThrow(() -> BusinessException.notFound("Table " + tableId + " was not found."));
    }

    private User findStaff(Long staffId) {
        User user = userRepository.findById(staffId)
                .orElseThrow(() -> BusinessException.notFound("Staff account " + staffId + " was not found."));

        if (user.getRole() != RoleType.ROLE_STAFF) {
            throw BusinessException.notFound("Staff account " + staffId + " was not found.");
        }
        return user;
    }

    private String readTableCode(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw BusinessException.badRequest("Table code is required.");
        }
        String code = text.trim().toUpperCase(Locale.ROOT);
        if (code.length() > 20) {
            throw BusinessException.badRequest("Table code must be 20 characters or less.");
        }
        return code;
    }

    private int readCapacity(Integer capacity) {
        if (capacity == null) {
            throw BusinessException.badRequest("Capacity is required.");
        }
        if (capacity < 1 || capacity > 50) {
            throw BusinessException.badRequest("Capacity must be between 1 and 50.");
        }
        return capacity;
    }

    private String readZone(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String zone = text.trim();
        if (zone.length() > 50) {
            throw BusinessException.badRequest("Zone must be 50 characters or less.");
        }
        return zone;
    }

    private TableStatus readTableStatus(String text) {
        String value = text.trim().toUpperCase(Locale.ROOT);
        if (value.equals("AVAILABLE")) {
            return TableStatus.AVAILABLE;
        }
        if (value.equals("MAINTENANCE")) {
            return TableStatus.MAINTENANCE;
        }
        throw BusinessException.badRequest("Status must be AVAILABLE or MAINTENANCE.");
    }

    private String readFullName(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw BusinessException.badRequest("Full name is required.");
        }
        String name = text.trim();
        if (name.length() > 100) {
            throw BusinessException.badRequest("Full name must be 100 characters or less.");
        }
        return name;
    }

    private String readEmail(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw BusinessException.badRequest("Email is required.");
        }
        String email = text.trim().toLowerCase(Locale.ROOT);
        if (!email.contains("@") || email.length() > 120) {
            throw BusinessException.badRequest("Email is not valid.");
        }
        return email;
    }

    private String readPhone(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw BusinessException.badRequest("Phone number is required.");
        }
        String phone = text.trim();
        if (phone.length() != 10) {
            throw BusinessException.badRequest("Phone number must have exactly 10 digits.");
        }
        for (int i = 0; i < phone.length(); i++) {
            if (!Character.isDigit(phone.charAt(i))) {
                throw BusinessException.badRequest("Phone number must contain digits only.");
            }
        }
        return phone;
    }

    private DiningTableDto toDiningTableDto(DiningTable table) {
        return new DiningTableDto(table.getId(), table.getTableCode(), table.getCapacity(),
                table.getZone(), table.getStatus());
    }

    private StaffAccountDto toStaffAccountDto(User user) {
        boolean locked = user.getStatus() == UserStatus.LOCKED;
        return new StaffAccountDto(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhone(), locked, user.getCreatedAt());
    }
}
