package com.lab.equipment.entity;

import javax.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "device_status_logs")
public class DeviceStatusLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;
    
    @Enumerated(EnumType.STRING)
    private Device.DeviceLifecycleStatus oldLifecycleStatus;
    
    @Enumerated(EnumType.STRING)
    private Device.DeviceLifecycleStatus newLifecycleStatus;
    
    @Enumerated(EnumType.STRING)
    private Device.DeviceStatus oldStatus;
    
    @Enumerated(EnumType.STRING)
    private Device.DeviceStatus newStatus;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operator_id")
    private User operator;
    
    private String reason;
    
    private String notes;
    
    private LocalDateTime changeTime;
    
    @PrePersist
    protected void onCreate() {
        if (changeTime == null) {
            changeTime = LocalDateTime.now();
        }
    }
}
