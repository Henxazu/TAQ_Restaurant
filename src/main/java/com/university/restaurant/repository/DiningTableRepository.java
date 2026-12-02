package com.university.restaurant.repository;

import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.entity.DiningTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * [M3] Database access for dining tables.
 *
 * Spring writes the SQL for us: the method name says what to do.
 * Example: findByStatusOrderByCapacityAsc means
 * "find rows where status = ?, sort by capacity from small to big".
 */
@Repository
public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    // All tables, sorted by table code (T01, T02, ...).
    List<DiningTable> findAllByOrderByTableCodeAsc();

    // Free tables, smallest first, so the smallest table that fits is offered first.
    List<DiningTable> findByStatusOrderByCapacityAsc(TableStatus status);

    // Only the tables of one zone (Zone A, Zone B, ...).
    List<DiningTable> findByZoneOrderByTableCodeAsc(String zone);

    // Find one table by its code, e.g. "T01".
    Optional<DiningTable> findByTableCode(String tableCode);

    // Is this code already used?
    boolean existsByTableCode(String tableCode);

    // Is this code used by a different table? (used when editing a table)
    boolean existsByTableCodeAndIdNot(String tableCode, Long id);
}
