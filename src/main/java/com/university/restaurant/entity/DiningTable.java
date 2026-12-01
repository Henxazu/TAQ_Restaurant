package com.university.restaurant.entity;

import com.university.restaurant.common.enums.TableStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * [M3] [Shared JPA Entity - Locked Week 1]
 * Maps to the `dining_tables` table. {@code version} gives optimistic locking so
 * two staff members cannot assign the same table at once (US-STAFF-01 edge case).
 */
@Entity
@Table(name = "dining_tables", indexes = {
        @Index(name = "idx_tables_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DiningTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_code", nullable = false, unique = true, length = 20)
    private String tableCode;

    /** Seat capacity, must be >= 1 (US-ADMIN-02). */
    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Column(name = "zone", length = 50)
    private String zone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private TableStatus status = TableStatus.AVAILABLE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}