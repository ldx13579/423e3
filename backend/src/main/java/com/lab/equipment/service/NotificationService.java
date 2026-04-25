package com.lab.equipment.service;

import com.lab.equipment.entity.Notification;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {
    
    @Autowired
    private NotificationRepository notificationRepository;
    
    @Autowired(required = false)
    private JavaMailSender mailSender;
    
    public List<Notification> findByUser(User user) {
        return notificationRepository.findByUserOrderByCreatedAtDesc(user);
    }
    
    public List<Notification> findUnreadByUserId(Long userId) {
        return notificationRepository.findByUserIdAndIsReadFalse(userId);
    }
    
    public long countUnreadByUserId(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }
    
    public Notification createNotification(User user, NotificationType type, 
                                            String title, String message,
                                            String relatedEntityType, Long relatedEntityId) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRelatedEntityType(relatedEntityType);
        notification.setRelatedEntityId(relatedEntityId);
        notification.setIsRead(false);
        notification.setSentAt(LocalDateTime.now());
        
        Notification saved = notificationRepository.save(notification);
        
        sendEmailNotification(user, title, message);
        
        return saved;
    }
    
    @Async
    public void sendEmailNotification(User user, String title, String message) {
        if (mailSender == null || user.getEmail() == null || user.getEmail().isEmpty()) {
            return;
        }
        
        try {
            SimpleMailMessage email = new SimpleMailMessage();
            email.setTo(user.getEmail());
            email.setSubject("实验室设备管理系统通知: " + title);
            email.setText(message);
            mailSender.send(email);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public Notification markAsRead(Long id) {
        return notificationRepository.findById(id)
                .map(notification -> {
                    notification.setIsRead(true);
                    notification.setReadAt(LocalDateTime.now());
                    return notificationRepository.save(notification);
                })
                .orElse(null);
    }
    
    public void markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndIsReadFalse(userId);
        unread.forEach(notification -> {
            notification.setIsRead(true);
            notification.setReadAt(LocalDateTime.now());
        });
        notificationRepository.saveAll(unread);
    }
}
