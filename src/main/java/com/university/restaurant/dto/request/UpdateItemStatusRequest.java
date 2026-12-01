package com.university.restaurant.dto.request;

/**
 * Body of PATCH /api/v1/staff/order-items/{id}/status
 * Allowed values: COOKING, SERVED, CANCELLED.
 */
public class UpdateItemStatusRequest {

    private String status;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
