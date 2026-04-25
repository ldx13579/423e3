package com.lab.equipment.repository;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceRepository extends JpaRepository<Device, Long>, JpaSpecificationExecutor<Device> {
    Optional<Device> findByDeviceCode(String deviceCode);
    List<Device> findByStatus(DeviceStatus status);
    List<Device> findByResponsiblePersonId(Long responsiblePersonId);
    boolean existsByDeviceCode(String deviceCode);
}
