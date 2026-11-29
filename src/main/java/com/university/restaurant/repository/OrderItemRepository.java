package com.university.restaurant.repository;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.dto.response.TopDishDto;
import com.university.restaurant.entity.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** [M2 / M3] */
@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderIdOrderByIdAsc(Long orderId);

    long countByOrderIdAndStatusIn(Long orderId, List<OrderItemStatus> statuses);

    /** US-ADMIN-03: Top 5 best-selling dishes (quantity sold) inside a paid-date range. */
    @Query("""
            select new com.university.restaurant.dto.response.TopDishDto(
                       oi.menuItem.id,
                       oi.menuItem.name,
                       sum(oi.quantity),
                       sum(oi.quantity * oi.unitPrice))
            from OrderItem oi
            where oi.order.status = :orderStatus
              and oi.status <> :excludedItemStatus
              and oi.order.paidAt between :from and :to
            group by oi.menuItem.id, oi.menuItem.name
            order by sum(oi.quantity) desc
            """)
    List<TopDishDto> findTopSellingDishes(@Param("orderStatus") OrderStatus orderStatus,
                                          @Param("excludedItemStatus") OrderItemStatus excludedItemStatus,
                                          @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to,
                                          Pageable pageable);
}
