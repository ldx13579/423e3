package com.lab.equipment.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
    
    @Enumerated(EnumType.STRING)
    private NotificationType type;
    
    private String title;
    
    private String message;
    
    private String relatedEntityType;
    
    private Long relatedEntityId;
    
    private Boolean isRead = false;
    
    private LocalDateTime sentAt;
    
    private LocalDateTime readAt;
    
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (sentAt == null) {
            sentAt = LocalDateTime.now();
        }
    }
    
    public enum NotificationType {
        MAINTENANCE_REMINDER,
        RESERVATION_APPROVED,
        RESERVATION_REJECTED,
        BORROWING_OVERDUE,
        BORROWING_APPROVED,
        BORROWING_REJECTED,
        EQUIPMENT_DAMAGED,
        GENERAL
    }
}
