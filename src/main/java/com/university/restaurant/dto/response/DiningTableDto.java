package com.university.restaurant.dto.response;

import com.university.restaurant.common.enums.TableStatus;

/**
 * One dining table sent to the screen.
 * Used by the admin table list and by the "pick a table" dropdown.
 */
public class DiningTableDto {

    private Long id;
    private String tableCode;
    private Integer capacity;
    private String zone;
    private TableStatus status;

    public DiningTableDto(Long id, String tableCode, Integer capacity, String zone, TableStatus status) {
        this.id = id;
        this.tableCode = tableCode;
        this.capacity = capacity;
        this.zone = zone;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getTableCode() {
        return tableCode;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public String getZone() {
        return zone;
    }

    public TableStatus getStatus() {
        return status;
    }
}
