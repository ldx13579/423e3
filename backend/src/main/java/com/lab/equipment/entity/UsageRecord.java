package com.lab.equipment.entity;

import javax.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "usage_records")
public class UsageRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;
    
    private LocalDateTime checkInTime;
    
    private LocalDateTime checkOutTime;
    
    private Integer usageMinutes;
    
    private Integer reservationMinutes;
    
    private Integer overtimeMinutes;
    
    private Boolean isOvertime = false;
    
    private Boolean isLocked = false;
    
    private String consumablesUsed;
    
    private BigDecimal consumablesCost = BigDecimal.ZERO;
    
    private String notes;
    
    @Enumerated(EnumType.STRING)
    private UsageStatus status = UsageStatus.IN_PROGRESS;
    
    private Integer warningLevel = 0;
    
    private LocalDateTime lastWarningTime;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    public enum UsageStatus {
        IN_PROGRESS,
        COMPLETED
    }
    
    public enum WarningLevel {
        NONE(0),
        FIRST_WARNING(1),
        SECOND_WARNING(2),
        URGENT(3);
        
        private final int level;
        
        WarningLevel(int level) {
            this.level = level;
        }
        
        public int getLevel() {
            return level;
        }
    }
}
