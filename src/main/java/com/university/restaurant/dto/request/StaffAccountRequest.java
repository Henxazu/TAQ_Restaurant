package com.university.restaurant.dto.request;

/**
 * Body of POST /api/v1/admin/staff and PUT /api/v1/admin/staff/{id}
 * "password" is required when creating, optional when editing (only used to reset it).
 */
public class StaffAccountRequest {

    private String fullName;
    private String email;
    private String phone;
    private String password;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
