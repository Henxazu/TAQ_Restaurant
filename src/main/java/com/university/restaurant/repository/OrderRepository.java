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

/** [M2 / M3] */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByStatusInOrderByCreatedAtAsc(Collection<OrderStatus> statuses);

    Optional<Order> findFirstByReservationIdOrderByIdDesc(Long reservationId);

    Optional<Order> findFirstByReservationIdAndStatusInOrderByIdDesc(Long reservationId, Collection<OrderStatus> statuses);

    Optional<Order> findFirstByDiningTableIdAndStatusInOrderByIdDesc(Long tableId, Collection<OrderStatus> statuses);

    boolean existsByDiningTableId(Long tableId);

    long countByStatus(OrderStatus status);

    long countByStatusAndPaidAtBetween(OrderStatus status, LocalDateTime from, LocalDateTime to);

    @Query("select sum(o.totalAmount) from Order o where o.status = :status and o.paidAt between :from and :to")
    BigDecimal sumRevenueBetween(@Param("status") OrderStatus status,
                                 @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to);
}
