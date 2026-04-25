package com.lab.equipment.repository;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Reservation;
import com.lab.equipment.entity.Reservation.ReservationStatus;
import com.lab.equipment.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long>, 
        JpaSpecificationExecutor<Reservation> {
    
    List<Reservation> findByUser(User user);
    List<Reservation> findByDevice(Device device);
    List<Reservation> findByStatus(ReservationStatus status);
    List<Reservation> findByUserId(Long userId);
    
    @Query("SELECT r FROM Reservation r WHERE r.device = :device " +
           "AND r.status IN (:statuses) " +
           "AND ((r.startTime <= :endTime AND r.endTime >= :startTime))")
    List<Reservation> findOverlappingReservations(
            @Param("device") Device device,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<ReservationStatus> statuses);
}
