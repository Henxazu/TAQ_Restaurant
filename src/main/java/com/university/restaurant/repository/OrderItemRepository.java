package com.university.restaurant.repository;

import com.university.restaurant.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * [M2 / M3] Database access for the dish lines of a bill.
 */
@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    // All dish lines of one bill, in the order the customer added them.
    List<OrderItem> findByOrderIdOrderByIdAsc(Long orderId);
}
