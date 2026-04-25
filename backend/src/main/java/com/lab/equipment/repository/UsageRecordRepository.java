package com.lab.equipment.repository;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.UsageRecord;
import com.lab.equipment.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsageRecordRepository extends JpaRepository<UsageRecord, Long>, 
        JpaSpecificationExecutor<UsageRecord> {
    
    List<UsageRecord> findByDevice(Device device);
    List<UsageRecord> findByUser(User user);
    List<UsageRecord> findByDeviceId(Long deviceId);
    List<UsageRecord> findByUserId(Long userId);
    Optional<UsageRecord> findByDeviceAndStatus(Device device, UsageRecord.UsageStatus status);
}
