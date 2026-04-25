package com.lab.equipment.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "borrowings")
public class Borrowing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    private LocalDate borrowDate;
    
    private LocalDate dueDate;
    
    private LocalDate returnDate;
    
    private String purpose;
    
    @Enumerated(EnumType.STRING)
    private BorrowingStatus status = BorrowingStatus.PENDING;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User approvedBy;
    
    private String rejectReason;
    
    private BigDecimal lateFee = BigDecimal.ZERO;
    
    private BigDecimal dailyLateRate = BigDecimal.TEN;
    
    private String notes;
    
    private Integer overdueDays = 0;
    
    private LocalDateTime lastReminderSent;
    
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
    
    public enum BorrowingStatus {
        PENDING,
        APPROVED,
        BORROWED,
        RETURNED,
        OVERDUE,
        REJECTED,
        CANCELLED
    }
}
