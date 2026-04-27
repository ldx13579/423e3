package com.lab.equipment.entity;

import javax.persistence.*;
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
    
    @Enumerated(EnumType.STRING)
    private DeviceLifecycleStatus lifecycleStatus = DeviceLifecycleStatus.NEW;
    
    private String category;
    
    private LocalDateTime purchaseDate;
    
    private BigDecimal price;
    
    private String manufacturer;
    
    private String specification;
    
    private Integer maxUsageHours;
    
    private Integer totalUsageMinutes = 0;
    
    private Integer maxContinuousUsageMinutes = 480;
    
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
        AVAILABLE("可用"),
        IN_USE("使用中"),
        RESERVED("已预约"),
        MAINTENANCE("维修中"),
        BORROWED("已借出"),
        DAMAGED("损坏");
        
        private final String description;
        
        DeviceStatus(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }
    
    public enum DeviceLifecycleStatus {
        NEW("新购"),
        IN_USE("在用"),
        IDLE("闲置"),
        SCRAPPED("报废");
        
        private final String description;
        
        DeviceLifecycleStatus(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }
}
