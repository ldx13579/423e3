package com.lab.equipment.service;

import com.lab.equipment.entity.Borrowing;
import com.lab.equipment.entity.Borrowing.BorrowingStatus;
import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.BorrowingRepository;
import com.lab.equipment.repository.DeviceRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class BorrowingService {
    
    @Autowired
    private BorrowingRepository borrowingRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private NotificationService notificationService;
    
    public Page<Borrowing> findAll(Pageable pageable, Long userId, Long deviceId, BorrowingStatus status) {
        Specification<Borrowing> spec = Specification.where(null);
        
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
        
        return borrowingRepository.findAll(spec, pageable);
    }
    
    public Optional<Borrowing> findById(Long id) {
        return borrowingRepository.findById(id);
    }
    
    public List<Borrowing> findByUserId(Long userId) {
        return borrowingRepository.findByUserId(userId);
    }
    
    @Transactional
    public Borrowing create(Borrowing borrowing, Long userId, Long deviceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        if (device.getStatus() != DeviceStatus.AVAILABLE) {
            throw new RuntimeException("设备当前不可借用");
        }
        
        List<Borrowing> activeBorrowings = borrowingRepository.findByDeviceId(deviceId);
        boolean hasActive = activeBorrowings.stream()
                .anyMatch(b -> b.getStatus() == BorrowingStatus.PENDING || 
                               b.getStatus() == BorrowingStatus.APPROVED ||
                               b.getStatus() == BorrowingStatus.BORROWED);
        
        if (hasActive) {
            throw new RuntimeException("该设备已有未完成的借用申请");
        }
        
        if (borrowing.getDueDate() == null) {
            throw new RuntimeException("请设置预计归还日期");
        }
        
        if (borrowing.getDueDate().isBefore(LocalDate.now())) {
            throw new RuntimeException("预计归还日期不能早于当前日期");
        }
        
        borrowing.setUser(user);
        borrowing.setDevice(device);
        borrowing.setStatus(BorrowingStatus.PENDING);
        borrowing.setBorrowDate(LocalDate.now());
        
        return borrowingRepository.save(borrowing);
    }
    
    @Transactional
    public Borrowing approve(Long id, Long approvedById) {
        Borrowing borrowing = borrowingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("借用申请不存在"));
        
        if (borrowing.getStatus() != BorrowingStatus.PENDING) {
            throw new RuntimeException("只能审批待审核的借用申请");
        }
        
        User approvedBy = userRepository.findById(approvedById)
                .orElseThrow(() -> new RuntimeException("审批人不存在"));
        
        borrowing.setStatus(BorrowingStatus.APPROVED);
        borrowing.setApprovedBy(approvedBy);
        
        Borrowing saved = borrowingRepository.save(borrowing);
        
        notificationService.createNotification(
                borrowing.getUser(),
                NotificationType.BORROWING_APPROVED,
                "借用申请已批准",
                "您申请借用的设备 " + borrowing.getDevice().getName() + " 已被批准，请及时领取",
                "Borrowing",
                borrowing.getId()
        );
        
        return saved;
    }
    
    @Transactional
    public Borrowing reject(Long id, Long rejectedById, String reason) {
        Borrowing borrowing = borrowingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("借用申请不存在"));
        
        if (borrowing.getStatus() != BorrowingStatus.PENDING) {
            throw new RuntimeException("只能拒绝待审核的借用申请");
        }
        
        User rejectedBy = userRepository.findById(rejectedById)
                .orElseThrow(() -> new RuntimeException("审批人不存在"));
        
        borrowing.setStatus(BorrowingStatus.REJECTED);
        borrowing.setApprovedBy(rejectedBy);
        borrowing.setRejectReason(reason);
        
        Borrowing saved = borrowingRepository.save(borrowing);
        
        notificationService.createNotification(
                borrowing.getUser(),
                NotificationType.BORROWING_REJECTED,
                "借用申请被拒绝",
                "您申请借用的设备 " + borrowing.getDevice().getName() + " 被拒绝，原因：" + reason,
                "Borrowing",
                borrowing.getId()
        );
        
        return saved;
    }
    
    @Transactional
    public Borrowing borrowDevice(Long id) {
        Borrowing borrowing = borrowingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("借用申请不存在"));
        
        if (borrowing.getStatus() != BorrowingStatus.APPROVED) {
            throw new RuntimeException("只有已批准的借用申请才能领取设备");
        }
        
        Device device = borrowing.getDevice();
        if (device.getStatus() != DeviceStatus.AVAILABLE) {
            throw new RuntimeException("设备当前不可用");
        }
        
        borrowing.setStatus(BorrowingStatus.BORROWED);
        borrowing.setBorrowDate(LocalDate.now());
        
        device.setStatus(DeviceStatus.BORROWED);
        deviceRepository.save(device);
        
        return borrowingRepository.save(borrowing);
    }
    
    @Transactional
    public Borrowing returnDevice(Long id, String notes) {
        Borrowing borrowing = borrowingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("借用记录不存在"));
        
        if (borrowing.getStatus() != BorrowingStatus.BORROWED && 
            borrowing.getStatus() != BorrowingStatus.OVERDUE) {
            throw new RuntimeException("该借用记录状态不允许归还");
        }
        
        borrowing.setStatus(BorrowingStatus.RETURNED);
        borrowing.setReturnDate(LocalDate.now());
        borrowing.setNotes(notes);
        
        if (borrowing.getDueDate() != null && borrowing.getReturnDate().isAfter(borrowing.getDueDate())) {
            long overdueDays = ChronoUnit.DAYS.between(borrowing.getDueDate(), borrowing.getReturnDate());
            borrowing.setOverdueDays((int) overdueDays);
            
            BigDecimal dailyRate = borrowing.getDailyLateRate() != null ? 
                    borrowing.getDailyLateRate() : BigDecimal.TEN;
            BigDecimal lateFee = dailyRate.multiply(BigDecimal.valueOf(overdueDays));
            borrowing.setLateFee(lateFee);
        }
        
        Device device = borrowing.getDevice();
        device.setStatus(DeviceStatus.AVAILABLE);
        deviceRepository.save(device);
        
        return borrowingRepository.save(borrowing);
    }
    
    @Transactional
    public Borrowing cancel(Long id, Long userId) {
        Borrowing borrowing = borrowingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("借用申请不存在"));
        
        if (!borrowing.getUser().getId().equals(userId) && !hasAdminRole(userId)) {
            throw new RuntimeException("您没有权限取消该借用申请");
        }
        
        if (borrowing.getStatus() != BorrowingStatus.PENDING && 
            borrowing.getStatus() != BorrowingStatus.APPROVED) {
            throw new RuntimeException("该借用申请状态不可取消");
        }
        
        borrowing.setStatus(BorrowingStatus.CANCELLED);
        return borrowingRepository.save(borrowing);
    }
    
    private boolean hasAdminRole(Long userId) {
        return userRepository.findById(userId)
                .map(user -> user.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("ADMIN") || 
                                          role.getName().equals("MANAGER")))
                .orElse(false);
    }
    
    @Scheduled(cron = "0 0 9 * * ?")
    @Transactional
    public void checkOverdueBorrowings() {
        LocalDate today = LocalDate.now();
        
        List<Borrowing> overdue = borrowingRepository.findOverdueBorrowings(today, BorrowingStatus.BORROWED);
        
        for (Borrowing borrowing : overdue) {
            borrowing.setStatus(BorrowingStatus.OVERDUE);
            long overdueDays = ChronoUnit.DAYS.between(borrowing.getDueDate(), today);
            borrowing.setOverdueDays((int) overdueDays);
            
            BigDecimal dailyRate = borrowing.getDailyLateRate() != null ? 
                    borrowing.getDailyLateRate() : BigDecimal.TEN;
            BigDecimal lateFee = dailyRate.multiply(BigDecimal.valueOf(overdueDays));
            borrowing.setLateFee(lateFee);
            
            if (borrowing.getLastReminderSent() == null ||
                borrowing.getLastReminderSent().plusDays(1).isBefore(LocalDateTime.now())) {
                
                notificationService.createNotification(
                        borrowing.getUser(),
                        NotificationType.BORROWING_OVERDUE,
                        "设备逾期提醒",
                        "您借用的设备 " + borrowing.getDevice().getName() + " 已逾期 " + overdueDays + " 天，请尽快归还，逾期费用：" + lateFee + " 元",
                        "Borrowing",
                        borrowing.getId()
                );
                
                borrowing.setLastReminderSent(LocalDateTime.now());
            }
            
            borrowingRepository.save(borrowing);
        }
    }
}
