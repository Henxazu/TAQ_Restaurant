package com.university.restaurant.repository;

import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * [M2 / M3] Database access for bills.
 *
 * The findHistoryByCustomerId query belongs to M1 and must stay as it is.
 * The methods below it were added for the staff dashboard, checkout and reports.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    /** M1: a customer's own orders, newest first, with items and dishes loaded. */
    @Query("""
            SELECT DISTINCT o FROM Order o
            LEFT JOIN FETCH o.items i
            LEFT JOIN FETCH i.menuItem
            LEFT JOIN FETCH o.diningTable
            WHERE o.customer.id = :userId
            ORDER BY o.createdAt DESC, o.id DESC
            """)
    List<Order> findHistoryByCustomerId(@Param("userId") Long userId);

    // Open bills (ACTIVE or PAYMENT_REQUESTED), oldest first, for the dashboard queue.
    List<Order> findByStatusInOrderByCreatedAtAsc(Collection<OrderStatus> statuses);

    // The newest bill of a booking (one booking has at most one dine-in bill).
    Optional<Order> findFirstByReservationIdOrderByIdDesc(Long reservationId);

    // Has this table ever had a bill? (a table with history may not be deleted)
    boolean existsByDiningTableId(Long tableId);

    // Paid bills between two moments, used by the revenue report and Top-5 dishes.
    List<Order> findByStatusAndPaidAtBetween(OrderStatus status, LocalDateTime from, LocalDateTime to);

    // M2: a customer's open bills, newest first.
    List<Order> findByCustomerIdAndStatusInOrderByIdDesc(Long customerId, Collection<OrderStatus> statuses);

    // M2: one order, only if it belongs to this customer (strict ownership isolation).
    Optional<Order> findByIdAndCustomerId(Long id, Long customerId);
}
