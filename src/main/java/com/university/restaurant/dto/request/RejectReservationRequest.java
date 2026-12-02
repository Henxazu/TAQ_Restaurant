package com.university.restaurant.dto.request;

/**
 * Body of POST /api/v1/staff/reservations/{id}/reject
 * Staff must write why the booking is refused.
 */
public class RejectReservationRequest {

    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
