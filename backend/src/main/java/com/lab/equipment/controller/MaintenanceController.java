package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.MaintenanceRecord;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceStatus;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceType;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.MaintenanceService;
import com.lab.equipment.service.MaintenanceService.CostAnalysisReport;
import com.lab.equipment.service.MaintenanceService.MaintenanceCostSummary;
import com.lab.equipment.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "维修保养", description = "设备维修保养管理相关接口")
@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceController {
    
    @Autowired
    private MaintenanceService maintenanceService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "分页查询维修保养记录")
    @GetMapping
    public Result<Page<MaintenanceRecord>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) MaintenanceStatus status,
            @RequestParam(required = false) MaintenanceType type) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("scheduledDate").descending());
        Page<MaintenanceRecord> records = maintenanceService.findAll(pageable, deviceId, status, type);
        return Result.success(records);
    }
    
    @Operation(summary = "根据ID查询维修保养记录")
    @GetMapping("/{id}")
    public Result<MaintenanceRecord> getById(@PathVariable Long id) {
        return maintenanceService.findById(id)
                .map(Result::success)
                .orElse(Result.error("维修记录不存在"));
    }
    
    @Operation(summary = "查询设备的维修保养历史")
    @GetMapping("/device/{deviceId}")
    public Result<List<MaintenanceRecord>> getByDeviceId(@PathVariable Long deviceId) {
        List<MaintenanceRecord> records = maintenanceService.getMaintenanceHistory(deviceId);
        return Result.success(records);
    }
    
    @Operation(summary = "获取设备的维护成本统计")
    @GetMapping("/device/{deviceId}/cost-summary")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceCostSummary> getDeviceCostSummary(@PathVariable Long deviceId) {
        MaintenanceCostSummary summary = maintenanceService.getDeviceCostSummary(deviceId);
        return Result.success(summary);
    }
    
    @Operation(summary = "生成维护成本分析报告")
    @GetMapping("/cost-analysis-report")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<CostAnalysisReport> generateCostAnalysisReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        
        if (year == null) {
            year = LocalDate.now().getYear();
        }
        
        CostAnalysisReport report = maintenanceService.generateCostAnalysisReport(year, month);
        return Result.success(report);
    }
    
    @Operation(summary = "创建维修保养计划")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceRecord> create(@RequestBody CreateMaintenanceRequest request) {
        try {
            MaintenanceRecord record = new MaintenanceRecord();
            record.setType(request.getType());
            record.setScheduledDate(request.getScheduledDate());
            record.setDescription(request.getDescription());
            
            MaintenanceRecord saved = maintenanceService.create(record, request.getDeviceId());
            return Result.success("保养计划创建成功", saved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "更新维修保养计划")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceRecord> update(@PathVariable Long id, 
                                              @RequestBody UpdateMaintenanceRequest request) {
        try {
            MaintenanceRecord record = new MaintenanceRecord();
            record.setScheduledDate(request.getScheduledDate());
            record.setType(request.getType());
            record.setDescription(request.getDescription());
            record.setNotes(request.getNotes());
            
            MaintenanceRecord updated = maintenanceService.update(id, record);
            return Result.success("保养计划更新成功", updated);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "开始维修保养")
    @PutMapping("/{id}/start")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceRecord> startMaintenance(@PathVariable Long id,
                                                        Authentication authentication) {
        try {
            Long performedById = getCurrentUserId(authentication);
            MaintenanceRecord record = maintenanceService.startMaintenance(id, performedById);
            return Result.success("保养已开始", record);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "完成维修保养")
    @PutMapping("/{id}/complete")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceRecord> completeMaintenance(@PathVariable Long id,
                                                           @RequestBody CompleteMaintenanceRequest request) {
        try {
            MaintenanceRecord record = maintenanceService.completeMaintenance(
                    id, request.getDescription(), request.getCost(), request.getNotes());
            return Result.success("保养已完成", record);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "取消维修保养")
    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<MaintenanceRecord> cancel(@PathVariable Long id, 
                                              @RequestBody CancelMaintenanceRequest request) {
        try {
            MaintenanceRecord record = maintenanceService.cancel(id, request.getReason());
            return Result.success("保养计划已取消", record);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    private Long getCurrentUserId(Authentication authentication) {
        if (authentication == null) return null;
        String username = authentication.getName();
        return userService.findByUsername(username)
                .map(User::getId)
                .orElse(null);
    }
    
    @lombok.Data
    public static class CreateMaintenanceRequest {
        private Long deviceId;
        private MaintenanceType type;
        private java.time.LocalDateTime scheduledDate;
        private String description;
    }
    
    @lombok.Data
    public static class UpdateMaintenanceRequest {
        private MaintenanceType type;
        private java.time.LocalDateTime scheduledDate;
        private String description;
        private String notes;
    }
    
    @lombok.Data
    public static class CompleteMaintenanceRequest {
        private String description;
        private BigDecimal cost;
        private String notes;
    }
    
    @lombok.Data
    public static class CancelMaintenanceRequest {
        private String reason;
    }
}
