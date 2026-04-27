package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.UsageRecord;
import com.lab.equipment.entity.UsageRecord.UsageStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.UsageRecordService;
import com.lab.equipment.service.UsageRecordService.UsageTimeInfo;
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
import java.util.List;

@Tag(name = "使用登记", description = "设备使用登记相关接口")
@RestController
@RequestMapping("/api/usage")
public class UsageRecordController {
    
    @Autowired
    private UsageRecordService usageRecordService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "分页查询使用记录")
    @GetMapping
    public Result<Page<UsageRecord>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) UsageStatus status,
            Authentication authentication) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("checkInTime").descending());
        
        if (!isAdmin(authentication) && userId == null) {
            userId = getCurrentUserId(authentication);
        }
        
        Page<UsageRecord> records = usageRecordService.findAll(pageable, userId, deviceId, status);
        return Result.success(records);
    }
    
    @Operation(summary = "根据ID查询使用记录")
    @GetMapping("/{id}")
    public Result<UsageRecord> getById(@PathVariable Long id, Authentication authentication) {
        return usageRecordService.findById(id)
                .map(record -> {
                    if (isAdmin(authentication) || 
                        record.getUser().getId().equals(getCurrentUserId(authentication))) {
                        return Result.success(record);
                    }
                    return Result.<UsageRecord>error(403, "无权限访问");
                })
                .orElse(Result.error("使用记录不存在"));
    }
    
    @Operation(summary = "查询设备当前使用状态")
    @GetMapping("/device/{deviceId}/active")
    public Result<UsageRecord> getActiveUsage(@PathVariable Long deviceId) {
        return usageRecordService.findActiveUsageByDeviceId(deviceId)
                .map(Result::success)
                .orElse(Result.success(null));
    }
    
    @Operation(summary = "获取使用记录的时长信息")
    @GetMapping("/{id}/time-info")
    public Result<UsageTimeInfo> getUsageTimeInfo(@PathVariable Long id) {
        try {
            UsageTimeInfo info = usageRecordService.getUsageTimeInfo(id);
            return Result.success(info);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "获取所有活跃使用的时长信息")
    @GetMapping("/active/time-info")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<List<UsageTimeInfo>> getActiveUsagesTimeInfo() {
        List<UsageTimeInfo> infos = usageRecordService.getActiveUsagesInfo();
        return Result.success(infos);
    }
    
    @Operation(summary = "设备签到")
    @PostMapping("/check-in")
    public Result<UsageRecord> checkIn(@RequestBody CheckInRequest request,
                                         Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            UsageRecord record = usageRecordService.checkIn(userId, request.getDeviceId(), request.getReservationId());
            return Result.success("签到成功", record);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "设备签出")
    @PostMapping("/check-out/{id}")
    public Result<UsageRecord> checkOut(@PathVariable Long id, 
                                          @RequestBody CheckOutRequest request) {
        try {
            UsageRecord record = usageRecordService.checkOut(
                    id, 
                    request.getConsumablesUsed(), 
                    request.getConsumablesCost(), 
                    request.getNotes());
            return Result.success("签出成功", record);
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
    
    private boolean isAdmin(Authentication authentication) {
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || 
                               a.getAuthority().equals("ROLE_MANAGER"));
    }
    
    @lombok.Data
    public static class CheckInRequest {
        private Long deviceId;
        private Long reservationId;
    }
    
    @lombok.Data
    public static class CheckOutRequest {
        private String consumablesUsed;
        private BigDecimal consumablesCost;
        private String notes;
    }
}
