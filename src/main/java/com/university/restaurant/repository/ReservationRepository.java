package com.university.restaurant.repository;

import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** [M2] */
@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByStatusOrderByReservationDateTimeAsc(ReservationStatus status);

    List<Reservation> findByStatusInOrderByReservationDateTimeAsc(Collection<ReservationStatus> statuses);

    List<Reservation> findByStatusInAndReservationDateTimeBetweenOrderByReservationDateTimeAsc(
            Collection<ReservationStatus> statuses, LocalDateTime from, LocalDateTime to);

    boolean existsByDiningTableIdAndStatusIn(Long tableId, Collection<ReservationStatus> statuses);

    boolean existsByDiningTableId(Long tableId);

    long countByStatusAndCreatedAtBetween(ReservationStatus status, LocalDateTime from, LocalDateTime to);

    long countByStatusInAndCreatedAtBetween(Collection<ReservationStatus> statuses, LocalDateTime from, LocalDateTime to);

    /** Two active bookings of the same table inside a 2-hour window would collide. */
    @Query("""
            select case when count(r) > 0 then true else false end
            from Reservation r
            where r.diningTable.id = :tableId
              and r.id <> :reservationId
              and r.status in :statuses
              and r.reservationDateTime between :from and :to
            """)
    boolean existsOverlappingBooking(@Param("tableId") Long tableId,
                                     @Param("reservationId") Long reservationId,
                                     @Param("statuses") Collection<ReservationStatus> statuses,
                                     @Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);
}
