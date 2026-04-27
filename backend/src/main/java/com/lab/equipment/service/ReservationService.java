package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.Notification;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.Reservation;
import com.lab.equipment.entity.Reservation.ReservationStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.entity.UsageRecord;
import com.lab.equipment.entity.UsageRecord.UsageStatus;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class ReservationService {
    
    @Autowired
    private ReservationRepository reservationRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private NotificationService notificationService;
    
    @Autowired
    private UsageRecordRepository usageRecordRepository;
    
    public Page<Reservation> findAll(Pageable pageable, Long userId, Long deviceId,
                                      ReservationStatus status) {
        Specification<Reservation> spec = Specification.where(null);
        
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
        
        return reservationRepository.findAll(spec, pageable);
    }
    
    public Optional<Reservation> findById(Long id) {
        return reservationRepository.findById(id);
    }
    
    public List<Reservation> findByUserId(Long userId) {
        return reservationRepository.findByUserId(userId);
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConflictCheckResult {
        private boolean hasConflict;
        private List<Reservation> conflictingReservations;
        private String message;
    }
    
    public ConflictCheckResult checkConflict(Long deviceId, LocalDateTime startTime, LocalDateTime endTime,
                                               Long excludeReservationId) {
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        if (startTime == null || endTime == null) {
            return new ConflictCheckResult(true, Collections.emptyList(), "时间参数不能为空");
        }
        
        if (endTime.isBefore(startTime)) {
            return new ConflictCheckResult(true, Collections.emptyList(), "结束时间不能早于开始时间");
        }
        
        if (startTime.isBefore(LocalDateTime.now())) {
            return new ConflictCheckResult(true, Collections.emptyList(), "预约开始时间不能早于当前时间");
        }
        
        if (device.getStatus() == DeviceStatus.IN_USE) {
            return new ConflictCheckResult(true, Collections.emptyList(), "设备当前正在使用中，无法预约该时段");
        }
        
        if (device.getStatus() == DeviceStatus.BORROWED) {
            return new ConflictCheckResult(true, Collections.emptyList(), "设备已被借出，无法预约该时段");
        }
        
        Duration duration = Duration.between(startTime, endTime);
        if (duration.toMinutes() < 30) {
            return new ConflictCheckResult(true, Collections.emptyList(), "预约时长至少需要30分钟");
        }
        if (duration.toHours() > 8) {
            return new ConflictCheckResult(true, Collections.emptyList(), "单次预约时长不能超过8小时");
        }
        
        if (startTime.toLocalDate().isBefore(endTime.toLocalDate())) {
            return new ConflictCheckResult(true, Collections.emptyList(), "预约不能跨天");
        }
        
        LocalTime startTimeOfDay = startTime.toLocalTime();
        LocalTime endTimeOfDay = endTime.toLocalTime();
        if (startTimeOfDay.isBefore(LocalTime.of(8, 0)) || 
            endTimeOfDay.isAfter(LocalTime.of(22, 0))) {
            return new ConflictCheckResult(true, Collections.emptyList(), "预约时间只能在8:00-22:00之间");
        }
        
        List<ReservationStatus> activeStatuses = Arrays.asList(
                ReservationStatus.PENDING,
                ReservationStatus.APPROVED
        );
        
        List<Reservation> overlapping = reservationRepository.findOverlappingReservations(
                device, startTime, endTime, activeStatuses);
        
        if (excludeReservationId != null) {
            overlapping.removeIf(r -> r.getId().equals(excludeReservationId));
        }
        
        if (!overlapping.isEmpty()) {
            StringBuilder message = new StringBuilder("该时段设备已被预约，冲突时段：");
            for (Reservation r : overlapping) {
                message.append("\n").append(formatTime(r.getStartTime()))
                       .append(" - ").append(formatTime(r.getEndTime()));
            }
            return new ConflictCheckResult(true, overlapping, message.toString());
        }
        
        return new ConflictCheckResult(false, Collections.emptyList(), "时段可用");
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimeSlot {
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String status;
        private String user;
        private Long reservationId;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DaySchedule {
        private LocalDate date;
        private List<TimeSlot> slots;
        private List<TimeSlot> availableSlots;
    }
    
    public DaySchedule getDeviceDaySchedule(Long deviceId, LocalDate date) {
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        LocalDateTime startOfDay = date.atTime(8, 0);
        LocalDateTime endOfDay = date.atTime(22, 0);
        LocalDateTime now = LocalDateTime.now();
        
        List<TimeSlot> occupiedSlots = new ArrayList<>();
        
        Optional<UsageRecord> activeUsage = usageRecordRepository.findByDeviceAndStatus(device, UsageStatus.IN_PROGRESS);
        if (activeUsage.isPresent()) {
            UsageRecord usage = activeUsage.get();
            LocalDateTime usageStart = usage.getCheckInTime();
            LocalDateTime usageEnd = now;
            
            if (usageStart.isBefore(endOfDay) && usageEnd.isAfter(startOfDay)) {
                TimeSlot slot = new TimeSlot();
                slot.setStartTime(usageStart.isAfter(startOfDay) ? usageStart : startOfDay);
                slot.setEndTime(usageEnd.isBefore(endOfDay) ? usageEnd : endOfDay);
                slot.setStatus("IN_USE");
                slot.setUser(usage.getUser() != null ? usage.getUser().getName() : null);
                slot.setReservationId(null);
                occupiedSlots.add(slot);
            }
        }
        
        if (device.getStatus() == DeviceStatus.BORROWED) {
            TimeSlot slot = new TimeSlot();
            slot.setStartTime(startOfDay);
            slot.setEndTime(endOfDay);
            slot.setStatus("BORROWED");
            slot.setUser(null);
            slot.setReservationId(null);
            occupiedSlots.add(slot);
        }
        
        List<ReservationStatus> activeStatuses = Arrays.asList(
                ReservationStatus.PENDING,
                ReservationStatus.APPROVED
        );
        
        List<Reservation> reservations = reservationRepository.findOverlappingReservations(
                device, startOfDay, endOfDay, activeStatuses);
        
        for (Reservation r : reservations) {
            TimeSlot slot = new TimeSlot();
            slot.setStartTime(r.getStartTime());
            slot.setEndTime(r.getEndTime());
            slot.setStatus(r.getStatus().name());
            slot.setUser(r.getUser() != null ? r.getUser().getName() : null);
            slot.setReservationId(r.getId());
            occupiedSlots.add(slot);
        }
        
        occupiedSlots.sort(Comparator.comparing(TimeSlot::getStartTime));
        
        List<TimeSlot> availableSlots = new ArrayList<>();
        LocalDateTime currentTime = startOfDay;
        
        for (TimeSlot occupied : occupiedSlots) {
            if (currentTime.isBefore(occupied.getStartTime())) {
                TimeSlot available = new TimeSlot();
                available.setStartTime(currentTime);
                available.setEndTime(occupied.getStartTime());
                available.setStatus("AVAILABLE");
                availableSlots.add(available);
            }
            if (currentTime.isBefore(occupied.getEndTime())) {
                currentTime = occupied.getEndTime();
            }
        }
        
        if (currentTime.isBefore(endOfDay)) {
            TimeSlot available = new TimeSlot();
            available.setStartTime(currentTime);
            available.setEndTime(endOfDay);
            available.setStatus("AVAILABLE");
            availableSlots.add(available);
        }
        
        return new DaySchedule(date, occupiedSlots, availableSlots);
    }
    
    public Map<String, Object> getDeviceAvailabilityOverview(Long deviceId, LocalDate startDate, int days) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> dailyStatus = new ArrayList<>();
        
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            DaySchedule schedule = getDeviceDaySchedule(deviceId, date);
            
            Map<String, Object> dayMap = new LinkedHashMap<>();
            dayMap.put("date", date);
            dayMap.put("weekday", getWeekDay(date));
            
            int occupiedHours = schedule.getSlots().stream()
                    .mapToInt(slot -> (int) Duration.between(slot.getStartTime(), slot.getEndTime()).toHours())
                    .sum();
            int availableHours = 14 - occupiedHours;
            
            dayMap.put("occupiedSlots", schedule.getSlots().size());
            dayMap.put("availableSlots", schedule.getAvailableSlots().size());
            dayMap.put("occupiedHours", occupiedHours);
            dayMap.put("availableHours", availableHours);
            dayMap.put("isFullyAvailable", schedule.getSlots().isEmpty() && date.isAfter(LocalDate.now().minusDays(1)));
            
            dailyStatus.add(dayMap);
        }
        
        result.put("deviceId", deviceId);
        result.put("dailyStatus", dailyStatus);
        return result;
    }
    
    private String getWeekDay(LocalDate date) {
        String[] weekdays = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        return weekdays[date.getDayOfWeek().getValue() % 7];
    }
    
    private String formatTime(LocalDateTime time) {
        if (time == null) return "";
        return time.getHour() + ":" + String.format("%02d", time.getMinute());
    }
    
    @Transactional
    public Reservation create(Reservation reservation, Long userId, Long deviceId) {
        ConflictCheckResult checkResult = checkConflict(deviceId, 
                reservation.getStartTime(), reservation.getEndTime(), null);
        
        if (checkResult.isHasConflict()) {
            throw new RuntimeException(checkResult.getMessage());
        }
        
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        if (device.getStatus() != DeviceStatus.AVAILABLE) {
            throw new RuntimeException("设备当前不可用");
        }
        
        reservation.setUser(user);
        reservation.setDevice(device);
        reservation.setStatus(ReservationStatus.PENDING);
        
        return reservationRepository.save(reservation);
    }
    
    @Transactional
    public Reservation approve(Long id, Long approvedById) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("预约不存在"));
        
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new RuntimeException("只能审批待审核的预约");
        }
        
        ConflictCheckResult checkResult = checkConflict(
                reservation.getDevice().getId(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getId());
        
        if (checkResult.isHasConflict()) {
            throw new RuntimeException("预约时间已与其他预约冲突，无法批准：" + checkResult.getMessage());
        }
        
        User approvedBy = userRepository.findById(approvedById)
                .orElseThrow(() -> new RuntimeException("审批人不存在"));
        
        reservation.setStatus(ReservationStatus.APPROVED);
        reservation.setApprovedBy(approvedBy);
        reservation.setApprovedAt(LocalDateTime.now());
        
        Reservation saved = reservationRepository.save(reservation);
        
        notificationService.createNotification(
                reservation.getUser(),
                NotificationType.RESERVATION_APPROVED,
                "预约已批准",
                "您预约的设备 " + reservation.getDevice().getName() + " 已被批准",
                "Reservation",
                reservation.getId()
        );
        
        return saved;
    }
    
    @Transactional
    public Reservation reject(Long id, Long rejectedById, String reason) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("预约不存在"));
        
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new RuntimeException("只能拒绝待审核的预约");
        }
        
        User rejectedBy = userRepository.findById(rejectedById)
                .orElseThrow(() -> new RuntimeException("审批人不存在"));
        
        reservation.setStatus(ReservationStatus.REJECTED);
        reservation.setApprovedBy(rejectedBy);
        reservation.setRejectReason(reason);
        reservation.setApprovedAt(LocalDateTime.now());
        
        Reservation saved = reservationRepository.save(reservation);
        
        notificationService.createNotification(
                reservation.getUser(),
                NotificationType.RESERVATION_REJECTED,
                "预约被拒绝",
                "您预约的设备 " + reservation.getDevice().getName() + " 被拒绝，原因：" + reason,
                "Reservation",
                reservation.getId()
        );
        
        return saved;
    }
    
    @Transactional
    public Reservation cancel(Long id, Long userId) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("预约不存在"));
        
        if (!reservation.getUser().getId().equals(userId) && 
            !hasAdminRole(userId)) {
            throw new RuntimeException("您没有权限取消该预约");
        }
        
        if (reservation.getStatus() != ReservationStatus.PENDING && 
            reservation.getStatus() != ReservationStatus.APPROVED) {
            throw new RuntimeException("该预约状态不可取消");
        }
        
        reservation.setStatus(ReservationStatus.CANCELLED);
        return reservationRepository.save(reservation);
    }
    
    private boolean hasAdminRole(Long userId) {
        return userRepository.findById(userId)
                .map(user -> user.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("ADMIN") || 
                                          role.getName().equals("MANAGER")))
                .orElse(false);
    }
}
