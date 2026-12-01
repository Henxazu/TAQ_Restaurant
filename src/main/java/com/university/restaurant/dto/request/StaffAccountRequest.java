package com.university.restaurant.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * [M3] US-ADMIN-02 - Admin creates or edits a Staff account.
 * <p>{@code password} is required on create; on update it is optional and only present when the
 * admin resets it.</p>
 */
public record StaffAccountRequest(
        @NotBlank(message = "fullName is required")
        @Size(max = 100, message = "fullName must be at most 100 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        @Size(max = 120, message = "email must be at most 120 characters")
        String email,

        @NotBlank(message = "phone is required")
        @Pattern(regexp = "\\d{10}", message = "phone must be exactly 10 digits")
        String phone,

        @Size(min = 6, max = 72, message = "password must be between 6 and 72 characters")
        String password) {
}
