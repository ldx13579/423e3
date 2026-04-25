package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.Notification;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.Reservation;
import com.lab.equipment.entity.Reservation.ReservationStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.ReservationRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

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
    
    @Transactional
    public Reservation create(Reservation reservation, Long userId, Long deviceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        if (reservation.getStartTime() == null || reservation.getEndTime() == null) {
            throw new RuntimeException("请设置预约开始和结束时间");
        }
        
        if (reservation.getStartTime().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("预约开始时间不能早于当前时间");
        }
        
        if (reservation.getEndTime().isBefore(reservation.getStartTime())) {
            throw new RuntimeException("预约结束时间不能早于开始时间");
        }
        
        List<ReservationStatus> activeStatuses = Arrays.asList(
                ReservationStatus.PENDING,
                ReservationStatus.APPROVED
        );
        
        List<Reservation> overlapping = reservationRepository.findOverlappingReservations(
                device, reservation.getStartTime(), reservation.getEndTime(), activeStatuses);
        
        if (!overlapping.isEmpty()) {
            throw new RuntimeException("该时段设备已被预约");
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
