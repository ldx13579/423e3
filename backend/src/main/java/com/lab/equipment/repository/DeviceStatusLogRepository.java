package com.lab.equipment.repository;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.DeviceStatusLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeviceStatusLogRepository extends JpaRepository<DeviceStatusLog, Long> {
    
    List<DeviceStatusLog> findByDeviceOrderByChangeTimeDesc(Device device);
    
    List<DeviceStatusLog> findByDeviceIdOrderByChangeTimeDesc(Long deviceId);
    
    Page<DeviceStatusLog> findByDeviceId(Long deviceId, Pageable pageable);
}
