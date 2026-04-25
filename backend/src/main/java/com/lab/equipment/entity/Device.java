package com.lab.equipment.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "devices")
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String name;
    
    private String model;
    
    @Column(unique = true, nullable = false)
    private String deviceCode;
    
    private String location;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_person_id")
    private User responsiblePerson;
    
    @Enumerated(EnumType.STRING)
    private DeviceStatus status = DeviceStatus.AVAILABLE;
    
    private String category;
    
    private LocalDateTime purchaseDate;
    
    private BigDecimal price;
    
    private String manufacturer;
    
    private String specification;
    
    private Integer maxUsageHours;
    
    private Integer totalUsageMinutes = 0;
    
    private LocalDateTime lastMaintenanceDate;
    
    private Integer maintenanceIntervalDays;
    
    private String qrCode;
    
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
    
    public enum DeviceStatus {
        AVAILABLE,
        IN_USE,
        RESERVED,
        MAINTENANCE,
        BORROWED,
        DAMAGED
    }
}
