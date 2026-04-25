package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class DeviceService {
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    public Page<Device> findAll(Pageable pageable, String name, String model, String deviceCode,
                                  String category, DeviceStatus status, Long responsiblePersonId) {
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
        return deviceRepository.save(device);
    }
    
    @Transactional
    public void deleteById(Long id) {
        deviceRepository.deleteById(id);
    }
    
    @Transactional
    public Device updateStatus(Long id, DeviceStatus status) {
        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        device.setStatus(status);
        return deviceRepository.save(device);
    }
    
    public List<Device> findByStatus(DeviceStatus status) {
        return deviceRepository.findByStatus(status);
    }
    
    public List<Device> findByResponsiblePersonId(Long responsiblePersonId) {
        return deviceRepository.findByResponsiblePersonId(responsiblePersonId);
    }
}
