package com.university.restaurant.repository;

import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.entity.DiningTable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** [M3] */
@Repository
public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    List<DiningTable> findAllByOrderByTableCodeAsc();

    List<DiningTable> findByStatusOrderByCapacityAsc(TableStatus status);

    List<DiningTable> findByZoneOrderByTableCodeAsc(String zone);

    Optional<DiningTable> findByTableCode(String tableCode);

    boolean existsByTableCode(String tableCode);

    boolean existsByTableCodeAndIdNot(String tableCode, Long id);

    /**
     * Row lock for the assign-table / check-in flow: a second concurrent request waits, then sees
     * the committed status and is rejected with 409 instead of double-booking the table.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from DiningTable t where t.id = :id")
    Optional<DiningTable> findWithLockById(@Param("id") Long id);
}
