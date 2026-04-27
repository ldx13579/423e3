package com.lab.equipment.repository;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.MaintenanceRecord;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, Long>, 
        JpaSpecificationExecutor<MaintenanceRecord> {
    
    List<MaintenanceRecord> findByDevice(Device device);
    List<MaintenanceRecord> findByStatus(MaintenanceStatus status);
    List<MaintenanceRecord> findByDeviceId(Long deviceId);
    
    @Query("SELECT m FROM MaintenanceRecord m WHERE m.scheduledDate BETWEEN :start AND :end " +
           "AND m.status = :status")
    List<MaintenanceRecord> findByScheduledDateBetweenAndStatus(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") MaintenanceStatus status);
}
