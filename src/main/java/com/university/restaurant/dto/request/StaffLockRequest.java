package com.university.restaurant.dto.request;

/**
 * Body of PATCH /api/v1/admin/staff/{id}/lock
 * true = lock the account (cannot log in), false = unlock it.
 */
public class StaffLockRequest {

    private Boolean locked;

    public Boolean getLocked() {
        return locked;
    }

    public void setLocked(Boolean locked) {
        this.locked = locked;
    }
}
