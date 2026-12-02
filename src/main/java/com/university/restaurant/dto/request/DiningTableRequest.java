package com.university.restaurant.dto.request;

/**
 * Body of POST /api/v1/admin/tables and PUT /api/v1/admin/tables/{id}
 * "status" is optional: AVAILABLE or MAINTENANCE.
 */
public class DiningTableRequest {

    private String tableCode;
    private Integer capacity;
    private String zone;
    private String status;

    public String getTableCode() {
        return tableCode;
    }

    public void setTableCode(String tableCode) {
        this.tableCode = tableCode;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
