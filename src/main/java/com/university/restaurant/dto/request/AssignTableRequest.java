package com.university.restaurant.dto.request;

/**
 * Body of POST /api/v1/staff/reservations/{id}/assign
 * Only one value is needed: which table the staff member picked.
 */
public class AssignTableRequest {

    private Long tableId;

    public Long getTableId() {
        return tableId;
    }

    public void setTableId(Long tableId) {
        this.tableId = tableId;
    }
}
