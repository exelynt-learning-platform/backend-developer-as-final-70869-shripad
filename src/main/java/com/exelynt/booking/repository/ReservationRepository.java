package com.exelynt.booking.repository;

import com.exelynt.booking.entity.Reservation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ReservationRepository
        extends JpaRepository<Reservation, Long>,
                JpaSpecificationExecutor<Reservation> {

    boolean existsByResourceIdAndStartTimeLessThanAndEndTimeGreaterThan(
            Long resourceId,
            java.time.LocalDateTime endTime,
            java.time.LocalDateTime startTime
    );

    boolean existsByResourceIdAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
            Long resourceId,
            java.time.LocalDateTime endTime,
            java.time.LocalDateTime startTime,
            Long id
    );
}