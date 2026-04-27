package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceLifecycleStatus;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.DeviceStatusLog;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.DeviceStatusLogRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class DeviceService {
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private DeviceStatusLogRepository statusLogRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    public Page<Device> findAll(Pageable pageable, String name, String model, String deviceCode,
                                  String category, DeviceStatus status, 
                                  DeviceLifecycleStatus lifecycleStatus, Long responsiblePersonId) {
        Specification<Device> spec = Specification.where(null);
        
        if (name != null && !name.isEmpty()) {
            spec = spec.and((root, query, cb) -> 
                cb.like(root.get("name"), "%" + name + "%"));
        }
        
        if (model != null && !model.isEmpty()) {
            spec = spec.and((root, query, cb) -> 
                cb.like(root.get("model"), "%" + model + "%"));
        }
        
        if (deviceCode != null && !deviceCode.isEmpty()) {
            spec = spec.and((root, query, cb) -> 
                cb.like(root.get("deviceCode"), "%" + deviceCode + "%"));
        }
        
        if (category != null && !category.isEmpty()) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("category"), category));
        }
        
        if (status != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("status"), status));
        }
        
        if (lifecycleStatus != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("lifecycleStatus"), lifecycleStatus));
        }
        
        if (responsiblePersonId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("responsiblePerson").get("id"), responsiblePersonId));
        }
        
        return deviceRepository.findAll(spec, pageable);
    }
    
    public Optional<Device> findById(Long id) {
        return deviceRepository.findById(id);
    }
    
    public Optional<Device> findByDeviceCode(String deviceCode) {
        return deviceRepository.findByDeviceCode(deviceCode);
    }
    
    @Transactional
    public Device save(Device device) {
        if (device.getId() == null && deviceRepository.existsByDeviceCode(device.getDeviceCode())) {
            throw new RuntimeException("设备编号已存在");
        }
        
        boolean isNew = device.getId() == null;
        DeviceLifecycleStatus originalLifecycle = null;
        
        if (isNew) {
            if (device.getLifecycleStatus() == null) {
                device.setLifecycleStatus(DeviceLifecycleStatus.NEW);
            }
            originalLifecycle = device.getLifecycleStatus();
        }
        
        Device saved = deviceRepository.save(device);
        
        if (isNew) {
            createStatusLog(saved, null, saved.getStatus(), 
                    null, originalLifecycle, 
                    null, "设备新购入库", "设备初始化");
        }
        
        return saved;
    }
    
    @Transactional
    public void deleteById(Long id) {
        deviceRepository.deleteById(id);
    }
    
    @Transactional
    public Device updateStatus(Long id, DeviceStatus status, Long operatorId, String reason) {
        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        DeviceStatus oldStatus = device.getStatus();
        
        if (oldStatus == status) {
            return device;
        }
        
        if (status == DeviceStatus.MAINTENANCE) {
            if (oldStatus != DeviceStatus.AVAILABLE && oldStatus != DeviceStatus.DAMAGED) {
                throw new RuntimeException("设备当前状态不允许进行维修");
            }
        }
        
        device.setStatus(status);
        Device saved = deviceRepository.save(device);
        
        createStatusLog(device, oldStatus, status, null, null, operatorId, reason, null);
        
        return saved;
    }
    
    @Transactional
    public Device updateLifecycleStatus(Long id, DeviceLifecycleStatus lifecycleStatus, 
                                         Long operatorId, String reason) {
        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        DeviceLifecycleStatus oldLifecycleStatus = device.getLifecycleStatus();
        
        if (oldLifecycleStatus == lifecycleStatus) {
            return device;
        }
        
        if (lifecycleStatus == DeviceLifecycleStatus.SCRAPPED) {
            if (device.getStatus() != DeviceStatus.AVAILABLE) {
                throw new RuntimeException("设备当前状态不允许报废");
            }
        }
        
        if (lifecycleStatus == DeviceLifecycleStatus.IN_USE) {
            if (oldLifecycleStatus != DeviceLifecycleStatus.NEW && 
                oldLifecycleStatus != DeviceLifecycleStatus.IDLE) {
                throw new RuntimeException("只能从新购或闲置状态转为在用状态");
            }
        }
        
        if (lifecycleStatus == DeviceLifecycleStatus.IDLE) {
            if (oldLifecycleStatus != DeviceLifecycleStatus.IN_USE) {
                throw new RuntimeException("只能从在用状态转为闲置状态");
            }
            if (device.getStatus() != DeviceStatus.AVAILABLE) {
                throw new RuntimeException("设备正在使用中，无法转为闲置");
            }
        }
        
        device.setLifecycleStatus(lifecycleStatus);
        Device saved = deviceRepository.save(device);
        
        createStatusLog(device, null, null, oldLifecycleStatus, lifecycleStatus, 
                operatorId, reason, null);
        
        return saved;
    }
    
    @Transactional
    public void createStatusLog(Device device, 
                                 DeviceStatus oldStatus, DeviceStatus newStatus,
                                 DeviceLifecycleStatus oldLifecycle, DeviceLifecycleStatus newLifecycle,
                                 Long operatorId, String reason, String notes) {
        DeviceStatusLog log = new DeviceStatusLog();
        log.setDevice(device);
        log.setOldStatus(oldStatus);
        log.setNewStatus(newStatus);
        log.setOldLifecycleStatus(oldLifecycle);
        log.setNewLifecycleStatus(newLifecycle);
        log.setReason(reason);
        log.setNotes(notes);
        log.setChangeTime(LocalDateTime.now());
        
        if (operatorId != null) {
            userRepository.findById(operatorId).ifPresent(log::setOperator);
        }
        
        statusLogRepository.save(log);
    }
    
    public List<DeviceStatusLog> getStatusLogsByDeviceId(Long deviceId) {
        return statusLogRepository.findByDeviceIdOrderByChangeTimeDesc(deviceId);
    }
    
    public Page<DeviceStatusLog> getStatusLogsByDeviceId(Long deviceId, Pageable pageable) {
        return statusLogRepository.findByDeviceId(deviceId, pageable);
    }
    
    public List<Device> findByStatus(DeviceStatus status) {
        return deviceRepository.findByStatus(status);
    }
    
    public List<Device> findByLifecycleStatus(DeviceLifecycleStatus lifecycleStatus) {
        return deviceRepository.findAll((root, query, cb) -> 
            cb.equal(root.get("lifecycleStatus"), lifecycleStatus));
    }
    
    public List<Device> findByResponsiblePersonId(Long responsiblePersonId) {
        return deviceRepository.findByResponsiblePersonId(responsiblePersonId);
    }
}
