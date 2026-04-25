package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.MaintenanceRecord;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceStatus;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceType;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.MaintenanceRecordRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class MaintenanceService {
    
    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private NotificationService notificationService;
    
    public Page<MaintenanceRecord> findAll(Pageable pageable, Long deviceId, 
                                             MaintenanceStatus status, MaintenanceType type) {
        Specification<MaintenanceRecord> spec = Specification.where(null);
        
        if (deviceId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("device").get("id"), deviceId));
        }
        
        if (status != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("status"), status));
        }
        
        if (type != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("type"), type));
        }
        
        return maintenanceRecordRepository.findAll(spec, pageable);
    }
    
    public Optional<MaintenanceRecord> findById(Long id) {
        return maintenanceRecordRepository.findById(id);
    }
    
    public List<MaintenanceRecord> findByDeviceId(Long deviceId) {
        return maintenanceRecordRepository.findByDeviceId(deviceId);
    }
    
    @Transactional
    public MaintenanceRecord create(MaintenanceRecord record, Long deviceId) {
        if (record.getScheduledDate() == null) {
            throw new RuntimeException("计划时间不能为空");
        }
        
        if (record.getScheduledDate().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("计划时间必须在当前时间之后");
        }
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        record.setDevice(device);
        record.setStatus(MaintenanceStatus.SCHEDULED);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord update(Long id, MaintenanceRecord updated) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (updated.getScheduledDate() != null) {
            if (updated.getScheduledDate().isBefore(LocalDateTime.now())) {
                throw new RuntimeException("计划时间必须在当前时间之后");
            }
            record.setScheduledDate(updated.getScheduledDate());
        }
        if (updated.getType() != null) {
            record.setType(updated.getType());
        }
        if (updated.getDescription() != null) {
            record.setDescription(updated.getDescription());
        }
        if (updated.getNotes() != null) {
            record.setNotes(updated.getNotes());
        }
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord startMaintenance(Long id, Long performedById) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (record.getStatus() != MaintenanceStatus.SCHEDULED) {
            throw new RuntimeException("该维修计划状态不允许开始");
        }
        
        User performedBy = userRepository.findById(performedById)
                .orElseThrow(() -> new RuntimeException("执行人不存在"));
        
        Device device = record.getDevice();
        record.setPreviousDeviceStatus(device.getStatus());
        record.setStatus(MaintenanceStatus.IN_PROGRESS);
        record.setPerformedBy(performedBy);
        record.setActualDate(LocalDateTime.now());
        
        device.setStatus(Device.DeviceStatus.MAINTENANCE);
        deviceRepository.save(device);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord completeMaintenance(Long id, String description, 
                                                   BigDecimal cost, String notes) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (record.getStatus() != MaintenanceStatus.IN_PROGRESS) {
            throw new RuntimeException("该维修计划状态不允许完成");
        }
        
        record.setStatus(MaintenanceStatus.COMPLETED);
        record.setDescription(description);
        if (cost != null) {
            record.setCost(cost);
        }
        record.setNotes(notes);
        
        Device device = record.getDevice();
        device.setLastMaintenanceDate(LocalDateTime.now());
        device.setStatus(record.getPreviousDeviceStatus() != null ? 
                record.getPreviousDeviceStatus() : Device.DeviceStatus.AVAILABLE);
        deviceRepository.save(device);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord cancel(Long id, String reason) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        MaintenanceStatus oldStatus = record.getStatus();
        
        if (oldStatus != MaintenanceStatus.SCHEDULED && 
            oldStatus != MaintenanceStatus.IN_PROGRESS) {
            throw new RuntimeException("该维修计划状态不允许取消");
        }
        
        record.setStatus(MaintenanceStatus.CANCELLED);
        record.setNotes(reason);
        
        if (oldStatus == MaintenanceStatus.IN_PROGRESS) {
            Device device = record.getDevice();
            device.setStatus(record.getPreviousDeviceStatus() != null ? 
                    record.getPreviousDeviceStatus() : Device.DeviceStatus.AVAILABLE);
            deviceRepository.save(device);
        }
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Scheduled(cron = "0 0 8 * * ?")
    @Transactional
    public void checkMaintenanceReminders() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(3);
        
        List<MaintenanceRecord> upcoming = maintenanceRecordRepository
                .findByScheduledDateBetweenAndStatus(start, end, MaintenanceStatus.SCHEDULED);
        
        for (MaintenanceRecord record : upcoming) {
            if (record.getScheduledDate().isBefore(LocalDateTime.now())) {
                continue;
            }
            
            Device device = record.getDevice();
            User responsiblePerson = device.getResponsiblePerson();
            
            if (responsiblePerson != null) {
                notificationService.createNotification(
                        responsiblePerson,
                        NotificationType.MAINTENANCE_REMINDER,
                        "设备保养提醒",
                        "设备 " + device.getName() + " 计划于 " + record.getScheduledDate() + " 进行保养",
                        "MaintenanceRecord",
                        record.getId()
                );
            }
        }
    }
}
