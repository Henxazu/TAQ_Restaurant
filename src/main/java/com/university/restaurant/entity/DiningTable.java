package com.university.restaurant.entity;

import com.university.restaurant.common.enums.TableStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * [M3] [Shared JPA Entity - Locked Week 1]
 * Physical table of the dining room. {@code version} adds optimistic locking so two staff members
 * cannot assign the same table to two bookings at once (US-STAFF-01 edge case).
 */
@Entity
@Table(name = "dining_tables",
        uniqueConstraints = @UniqueConstraint(name = "uk_dining_tables_code", columnNames = "table_code"))
@Getter
@Setter
@NoArgsConstructor
public class DiningTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business code shown on the staff grid, e.g. T-01. */
    @Column(name = "table_code", nullable = false, length = 20)
    private String tableCode;

    @Column(nullable = false)
    private Integer capacity;

    @Column(length = 30)
    private String zone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TableStatus status = TableStatus.AVAILABLE;

    @Version
    @Column(nullable = false)
    private Integer version = 0;
}
