package com.university.restaurant.dto.response;

import java.time.LocalDateTime;

/**
 * One staff account shown in the admin staff list.
 * "locked" is true when the account status in the database is LOCKED.
 */
public class StaffAccountDto {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private boolean locked;
    private LocalDateTime createdAt;

    public StaffAccountDto(Long id, String fullName, String email, String phone,
                           boolean locked, LocalDateTime createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.locked = locked;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public boolean isLocked() {
        return locked;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
