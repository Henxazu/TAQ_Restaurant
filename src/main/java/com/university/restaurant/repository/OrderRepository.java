package com.university.restaurant.repository;

import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** [M2 / M3] (history query added by M1) */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    /** A customer's own orders, newest first, with items, dishes and table loaded. */
    @Query("""
            SELECT DISTINCT o FROM Order o
            LEFT JOIN FETCH o.items i
            LEFT JOIN FETCH i.menuItem
            LEFT JOIN FETCH o.diningTable
            WHERE o.customer.id = :userId
            ORDER BY o.createdAt DESC, o.id DESC
            """)
    List<Order> findHistoryByCustomerId(@Param("userId") Long userId);

    // ------------------------------------------------------------------ [M3] staff POS

    /** Open bills for the dashboard queue (ACTIVE + PAYMENT_REQUESTED), oldest first. */
    List<Order> findByStatusInOrderByCreatedAtAsc(Collection<OrderStatus> statuses);

    /** The live bill of a reservation - one order per table session. */
    Optional<Order> findFirstByReservationIdOrderByIdDesc(Long reservationId);

    /** The live bill of a reservation, only while it is still open. */
    Optional<Order> findFirstByReservationIdAndStatusInOrderByIdDesc(Long reservationId,
                                                                    Collection<OrderStatus> statuses);

    /** Admin guard: a table with order history is never hard-deleted. */
    boolean existsByDiningTableId(Long tableId);

    // --------------------------------------------------------------------- [M3] analytics

    long countByStatusAndPaidAtBetween(OrderStatus status, LocalDateTime from, LocalDateTime to);

    @Query("select sum(o.totalAmount) from Order o where o.status = :status and o.paidAt between :from and :to")
    BigDecimal sumRevenueBetween(@Param("status") OrderStatus status,
                                 @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to);
}
