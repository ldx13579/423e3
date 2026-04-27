package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.Device.DeviceLifecycleStatus;
import com.lab.equipment.entity.Device.DeviceStatus;
import com.lab.equipment.entity.DeviceStatusLog;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.DeviceService;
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

import java.util.List;

@Tag(name = "设备管理", description = "设备档案管理相关接口")
@RestController
@RequestMapping("/api/devices")
public class DeviceController {
    
    @Autowired
    private DeviceService deviceService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "分页查询设备列表")
    @GetMapping
    public Result<Page<Device>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) DeviceStatus status,
            @RequestParam(required = false) DeviceLifecycleStatus lifecycleStatus,
            @RequestParam(required = false) Long responsiblePersonId) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Device> devices = deviceService.findAll(pageable, name, model, deviceCode, 
                category, status, lifecycleStatus, responsiblePersonId);
        return Result.success(devices);
    }
    
    @Operation(summary = "根据ID查询设备")
    @GetMapping("/{id}")
    public Result<Device> getById(@PathVariable Long id) {
        return deviceService.findById(id)
                .map(Result::success)
                .orElse(Result.error("设备不存在"));
    }
    
    @Operation(summary = "根据设备编号查询设备")
    @GetMapping("/code/{deviceCode}")
    public Result<Device> getByDeviceCode(@PathVariable String deviceCode) {
        return deviceService.findByDeviceCode(deviceCode)
                .map(Result::success)
                .orElse(Result.error("设备不存在"));
    }
    
    @Operation(summary = "创建设备")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Device> create(@RequestBody Device device) {
        try {
            Device saved = deviceService.save(device);
            return Result.success("设备创建成功", saved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "更新设备")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Device> update(@PathVariable Long id, @RequestBody Device device) {
        return deviceService.findById(id)
                .map(existing -> {
                    device.setId(id);
                    try {
                        Device saved = deviceService.save(device);
                        return Result.success("设备更新成功", saved);
                    } catch (RuntimeException e) {
                        return Result.<Device>error(e.getMessage());
                    }
                })
                .orElse(Result.error("设备不存在"));
    }
    
    @Operation(summary = "删除设备")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        if (deviceService.findById(id).isPresent()) {
            deviceService.deleteById(id);
            return Result.success();
        }
        return Result.error("设备不存在");
    }
    
    @Operation(summary = "更新设备状态")
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Device> updateStatus(@PathVariable Long id, 
                                        @RequestParam DeviceStatus status,
                                        @RequestParam(required = false) String reason,
                                        Authentication authentication) {
        try {
            Long operatorId = getCurrentUserId(authentication);
            Device updated = deviceService.updateStatus(id, status, operatorId, reason);
            return Result.success("状态更新成功", updated);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "更新设备生命周期状态")
    @PutMapping("/{id}/lifecycle-status")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Device> updateLifecycleStatus(@PathVariable Long id,
                                                  @RequestParam DeviceLifecycleStatus lifecycleStatus,
                                                  @RequestParam(required = false) String reason,
                                                  Authentication authentication) {
        try {
            Long operatorId = getCurrentUserId(authentication);
            Device updated = deviceService.updateLifecycleStatus(id, lifecycleStatus, operatorId, reason);
            return Result.success("生命周期状态更新成功", updated);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "查询设备状态变更记录")
    @GetMapping("/{id}/status-logs")
    public Result<List<DeviceStatusLog>> getStatusLogs(@PathVariable Long id) {
        List<DeviceStatusLog> logs = deviceService.getStatusLogsByDeviceId(id);
        return Result.success(logs);
    }
    
    @Operation(summary = "分页查询设备状态变更记录")
    @GetMapping("/{id}/status-logs/page")
    public Result<Page<DeviceStatusLog>> getStatusLogsPage(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("changeTime").descending());
        Page<DeviceStatusLog> logs = deviceService.getStatusLogsByDeviceId(id, pageable);
        return Result.success(logs);
    }
    
    @Operation(summary = "查询可用设备")
    @GetMapping("/available")
    public Result<List<Device>> getAvailable() {
        List<Device> devices = deviceService.findByStatus(DeviceStatus.AVAILABLE);
        return Result.success(devices);
    }
    
    @Operation(summary = "获取生命周期状态枚举")
    @GetMapping("/lifecycle-statuses")
    public Result<DeviceLifecycleStatus[]> getLifecycleStatuses() {
        return Result.success(DeviceLifecycleStatus.values());
    }
    
    private Long getCurrentUserId(Authentication authentication) {
        if (authentication == null) return null;
        String username = authentication.getName();
        return userService.findByUsername(username)
                .map(User::getId)
                .orElse(null);
    }
}
