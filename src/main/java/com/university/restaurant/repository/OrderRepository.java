package com.university.restaurant.repository;

import com.university.restaurant.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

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
}
