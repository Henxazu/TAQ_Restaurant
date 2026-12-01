package com.university.restaurant.dto.request;

/**
 * Body of POST /api/v1/staff/orders/{id}/checkout
 * Allowed values: CASH, BANK_TRANSFER.
 */
public class CheckoutRequest {

    private String paymentMethod;

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
