package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.UsageRecord;
import com.lab.equipment.entity.UsageRecord.UsageStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.UsageRecordRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class UsageRecordService {
    
    @Autowired
    private UsageRecordRepository usageRecordRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    public Page<UsageRecord> findAll(Pageable pageable, Long userId, Long deviceId, UsageStatus status) {
        Specification<UsageRecord> spec = Specification.where(null);
        
        if (userId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("user").get("id"), userId));
        }
        
        if (deviceId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("device").get("id"), deviceId));
        }
        
        if (status != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("status"), status));
        }
        
        return usageRecordRepository.findAll(spec, pageable);
    }
    
    public Optional<UsageRecord> findById(Long id) {
        return usageRecordRepository.findById(id);
    }
    
    public Optional<UsageRecord> findActiveUsageByDeviceId(Long deviceId) {
        return deviceRepository.findById(deviceId)
                .flatMap(device -> usageRecordRepository.findByDeviceAndStatus(device, UsageStatus.IN_PROGRESS));
    }
    
    @Transactional
    public UsageRecord checkIn(Long userId, Long deviceId, Long reservationId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        Optional<UsageRecord> activeUsage = usageRecordRepository.findByDeviceAndStatus(device, UsageStatus.IN_PROGRESS);
        if (activeUsage.isPresent()) {
            throw new RuntimeException("设备正在使用中");
        }
        
        if (device.getStatus() != DeviceStatus.AVAILABLE && 
            device.getStatus() != DeviceStatus.RESERVED) {
            throw new RuntimeException("设备当前不可用");
        }
        
        UsageRecord usageRecord = new UsageRecord();
        usageRecord.setUser(user);
        usageRecord.setDevice(device);
        usageRecord.setCheckInTime(LocalDateTime.now());
        usageRecord.setStatus(UsageStatus.IN_PROGRESS);
        
        device.setStatus(DeviceStatus.IN_USE);
        deviceRepository.save(device);
        
        return usageRecordRepository.save(usageRecord);
    }
    
    @Transactional
    public UsageRecord checkOut(Long usageRecordId, String consumablesUsed, 
                                 java.math.BigDecimal consumablesCost, String notes) {
        UsageRecord usageRecord = usageRecordRepository.findById(usageRecordId)
                .orElseThrow(() -> new RuntimeException("使用记录不存在"));
        
        if (usageRecord.getStatus() != UsageStatus.IN_PROGRESS) {
            throw new RuntimeException("该使用记录已结束");
        }
        
        LocalDateTime checkOutTime = LocalDateTime.now();
        usageRecord.setCheckOutTime(checkOutTime);
        
        Duration duration = Duration.between(usageRecord.getCheckInTime(), checkOutTime);
        int usageMinutes = (int) duration.toMinutes();
        usageRecord.setUsageMinutes(usageMinutes);
        
        usageRecord.setConsumablesUsed(consumablesUsed);
        if (consumablesCost != null) {
            usageRecord.setConsumablesCost(consumablesCost);
        }
        usageRecord.setNotes(notes);
        usageRecord.setStatus(UsageStatus.COMPLETED);
        
        Device device = usageRecord.getDevice();
        int currentTotalMinutes = device.getTotalUsageMinutes() != null ? device.getTotalUsageMinutes() : 0;
        device.setTotalUsageMinutes(currentTotalMinutes + usageMinutes);
        device.setStatus(DeviceStatus.AVAILABLE);
        deviceRepository.save(device);
        
        return usageRecordRepository.save(usageRecord);
    }
}
