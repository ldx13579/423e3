package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.Reservation;
import com.lab.equipment.entity.UsageRecord;
import com.lab.equipment.entity.UsageRecord.UsageStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.ReservationRepository;
import com.lab.equipment.repository.UsageRecordRepository;
import com.lab.equipment.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class UsageRecordService {
    
    @Autowired
    private UsageRecordRepository usageRecordRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private NotificationService notificationService;
    
    @Autowired
    private ReservationRepository reservationRepository;
    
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
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageTimeInfo {
        private Long usageRecordId;
        private Long deviceId;
        private String deviceName;
        private Long userId;
        private String userName;
        private LocalDateTime checkInTime;
        private Integer usedMinutes;
        private Integer maxContinuousMinutes;
        private Integer remainingMinutes;
        private boolean isOvertime;
        private Integer warningLevel;
    }
    
    public UsageTimeInfo getUsageTimeInfo(Long usageRecordId) {
        UsageRecord record = usageRecordRepository.findById(usageRecordId)
                .orElseThrow(() -> new RuntimeException("使用记录不存在"));
        
        if (record.getStatus() != UsageStatus.IN_PROGRESS) {
            throw new RuntimeException("该使用记录已结束");
        }
        
        LocalDateTime now = LocalDateTime.now();
        int usedMinutes = (int) Duration.between(record.getCheckInTime(), now).toMinutes();
        
        Device device = record.getDevice();
        int maxMinutes = device.getMaxContinuousUsageMinutes() != null ? 
                device.getMaxContinuousUsageMinutes() : 480;
        
        int remainingMinutes = maxMinutes - usedMinutes;
        boolean isOvertime = remainingMinutes < 0;
        
        UsageTimeInfo info = new UsageTimeInfo();
        info.setUsageRecordId(record.getId());
        info.setDeviceId(device.getId());
        info.setDeviceName(device.getName());
        info.setUserId(record.getUser().getId());
        info.setUserName(record.getUser().getName());
        info.setCheckInTime(record.getCheckInTime());
        info.setUsedMinutes(usedMinutes);
        info.setMaxContinuousMinutes(maxMinutes);
        info.setRemainingMinutes(Math.max(0, remainingMinutes));
        info.setOvertime(isOvertime);
        info.setWarningLevel(record.getWarningLevel() != null ? record.getWarningLevel() : 0);
        
        return info;
    }
    
    public List<UsageTimeInfo> getActiveUsagesInfo() {
        List<UsageRecord> activeRecords = usageRecordRepository.findAll(
                (root, query, cb) -> cb.equal(root.get("status"), UsageStatus.IN_PROGRESS)
        );
        
        List<UsageTimeInfo> infos = new ArrayList<>();
        for (UsageRecord record : activeRecords) {
            try {
                infos.add(getUsageTimeInfo(record.getId()));
            } catch (Exception e) {
                // 忽略错误的记录
            }
        }
        return infos;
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
        
        Reservation reservation = null;
        Integer reservationMinutes = null;
        
        if (reservationId != null) {
            reservation = reservationRepository.findById(reservationId)
                    .orElseThrow(() -> new RuntimeException("预约不存在"));
            
            if (!reservation.getDevice().getId().equals(deviceId)) {
                throw new RuntimeException("预约设备与当前设备不匹配");
            }
            
            if (!reservation.getUser().getId().equals(userId)) {
                throw new RuntimeException("您不是该预约的用户");
            }
            
            if (reservation.getStatus() != Reservation.ReservationStatus.APPROVED) {
                throw new RuntimeException("预约尚未通过审批");
            }
            
            LocalDateTime now = LocalDateTime.now();
            if (now.isBefore(reservation.getStartTime().minusMinutes(30))) {
                throw new RuntimeException("提前30分钟内才能签到");
            }
            if (now.isAfter(reservation.getEndTime().plusMinutes(60))) {
                throw new RuntimeException("预约已过期，无法签到");
            }
            
            Duration duration = Duration.between(reservation.getStartTime(), reservation.getEndTime());
            reservationMinutes = (int) duration.toMinutes();
        }
        
        UsageRecord usageRecord = new UsageRecord();
        usageRecord.setUser(user);
        usageRecord.setDevice(device);
        usageRecord.setReservation(reservation);
        usageRecord.setReservationMinutes(reservationMinutes);
        usageRecord.setCheckInTime(LocalDateTime.now());
        usageRecord.setStatus(UsageStatus.IN_PROGRESS);
        usageRecord.setWarningLevel(0);
        usageRecord.setIsOvertime(false);
        usageRecord.setIsLocked(false);
        
        device.setStatus(DeviceStatus.IN_USE);
        deviceRepository.save(device);
        
        return usageRecordRepository.save(usageRecord);
    }
    
    @Transactional
    public UsageRecord checkOut(Long usageRecordId, String consumablesUsed, 
                                 BigDecimal consumablesCost, String notes) {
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
        
        if (usageRecord.getReservationMinutes() != null && usageMinutes > usageRecord.getReservationMinutes()) {
            int overtimeMinutes = usageMinutes - usageRecord.getReservationMinutes();
            usageRecord.setOvertimeMinutes(overtimeMinutes);
            usageRecord.setIsOvertime(true);
        }
        
        usageRecord.setConsumablesUsed(consumablesUsed);
        if (consumablesCost != null) {
            usageRecord.setConsumablesCost(consumablesCost);
        }
        usageRecord.setNotes(notes);
        usageRecord.setStatus(UsageStatus.COMPLETED);
        usageRecord.setIsLocked(false);
        
        Device device = usageRecord.getDevice();
        int currentTotalMinutes = device.getTotalUsageMinutes() != null ? device.getTotalUsageMinutes() : 0;
        device.setTotalUsageMinutes(currentTotalMinutes + usageMinutes);
        device.setStatus(DeviceStatus.AVAILABLE);
        deviceRepository.save(device);
        
        return usageRecordRepository.save(usageRecord);
    }
    
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void checkUsageTimeouts() {
        LocalDateTime now = LocalDateTime.now();
        
        List<UsageRecord> activeRecords = usageRecordRepository.findAll(
                (root, query, cb) -> cb.equal(root.get("status"), UsageStatus.IN_PROGRESS)
        );
        
        for (UsageRecord record : activeRecords) {
            Device device = record.getDevice();
            int maxMinutes = device.getMaxContinuousUsageMinutes() != null ? 
                    device.getMaxContinuousUsageMinutes() : 480;
            
            Duration duration = Duration.between(record.getCheckInTime(), now);
            int usedMinutes = (int) duration.toMinutes();
            
            boolean hasReservationOvertime = false;
            int reservationOvertimeMinutes = 0;
            if (record.getReservationMinutes() != null && usedMinutes > record.getReservationMinutes()) {
                hasReservationOvertime = true;
                reservationOvertimeMinutes = usedMinutes - record.getReservationMinutes();
            }
            
            int continuousOvertimeMinutes = usedMinutes - maxMinutes;
            
            if (hasReservationOvertime && Boolean.FALSE.equals(record.getIsLocked())) {
                record.setIsOvertime(true);
                record.setOvertimeMinutes(reservationOvertimeMinutes);
                record.setIsLocked(true);
                
                notificationService.createNotification(
                        record.getUser(),
                        NotificationType.GENERAL,
                        "设备使用超时提醒",
                        "您使用的设备 " + device.getName() + " 已超出预约时长 " + 
                        reservationOvertimeMinutes + " 分钟，请立即结束使用！设备已被锁定。",
                        "UsageRecord",
                        record.getId()
                );
                
                User responsible = device.getResponsiblePerson();
                if (responsible != null && !responsible.getId().equals(record.getUser().getId())) {
                    notificationService.createNotification(
                            responsible,
                            NotificationType.GENERAL,
                            "设备超时使用通知",
                            "设备 " + device.getName() + " 被用户 " + record.getUser().getName() + 
                            " 超时使用 " + reservationOvertimeMinutes + " 分钟（超出预约时长），设备已锁定。",
                            "UsageRecord",
                            record.getId()
                    );
                }
                
                usageRecordRepository.save(record);
                continue;
            }
            
            if (Boolean.TRUE.equals(record.getIsLocked())) {
                continue;
            }
            
            int currentLevel = record.getWarningLevel() != null ? record.getWarningLevel() : 0;
            
            int newLevel = currentLevel;
            String warningMessage = null;
            
            if (continuousOvertimeMinutes <= -30 && currentLevel == 0) {
                newLevel = 1;
                warningMessage = "您使用的设备 " + device.getName() + " 将在30分钟后超时，请及时结束使用。";
            } else if (continuousOvertimeMinutes >= 0 && continuousOvertimeMinutes < 60 && currentLevel < 1) {
                newLevel = 1;
                warningMessage = "您使用的设备 " + device.getName() + " 已超时，请尽快结束使用。";
            } else if (continuousOvertimeMinutes >= 60 && continuousOvertimeMinutes < 180 && currentLevel < 2) {
                newLevel = 2;
                warningMessage = "您使用的设备 " + device.getName() + " 已超时超过1小时，请立即结束使用！";
            } else if (continuousOvertimeMinutes >= 180 && currentLevel < 3) {
                newLevel = 3;
                warningMessage = "您使用的设备 " + device.getName() + " 已超时超过3小时，系统将记录违规！";
            }
            
            if (newLevel > currentLevel) {
                record.setWarningLevel(newLevel);
                record.setLastWarningTime(now);
                usageRecordRepository.save(record);
                
                if (warningMessage != null) {
                    notificationService.createNotification(
                            record.getUser(),
                            NotificationType.GENERAL,
                            "设备使用超时提醒",
                            warningMessage,
                            "UsageRecord",
                            record.getId()
                    );
                    
                    User responsible = device.getResponsiblePerson();
                    if (responsible != null && !responsible.getId().equals(record.getUser().getId())) {
                        notificationService.createNotification(
                                responsible,
                                NotificationType.GENERAL,
                                "设备超时使用通知",
                                "设备 " + device.getName() + " 被用户 " + record.getUser().getName() + 
                                " 超时使用 " + continuousOvertimeMinutes + " 分钟",
                                "UsageRecord",
                                record.getId()
                        );
                    }
                }
            }
        }
    }
}
