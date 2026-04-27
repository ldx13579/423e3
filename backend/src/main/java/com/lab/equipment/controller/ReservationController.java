package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.Reservation;
import com.lab.equipment.entity.Reservation.ReservationStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.ReservationService;
import com.lab.equipment.service.ReservationService.ConflictCheckResult;
import com.lab.equipment.service.ReservationService.DaySchedule;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Tag(name = "预约管理", description = "设备预约审批相关接口")
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    
    @Autowired
    private ReservationService reservationService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "分页查询预约列表")
    @GetMapping
    public Result<Page<Reservation>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) ReservationStatus status,
            Authentication authentication) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        
        if (!isAdmin(authentication) && userId == null) {
            userId = getCurrentUserId(authentication);
        }
        
        Page<Reservation> reservations = reservationService.findAll(pageable, userId, deviceId, status);
        return Result.success(reservations);
    }
    
    @Operation(summary = "根据ID查询预约")
    @GetMapping("/{id}")
    public Result<Reservation> getById(@PathVariable Long id, Authentication authentication) {
        return reservationService.findById(id)
                .map(reservation -> {
                    if (isAdmin(authentication) || 
                        reservation.getUser().getId().equals(getCurrentUserId(authentication))) {
                        return Result.success(reservation);
                    }
                    return Result.<Reservation>error(403, "无权限访问");
                })
                .orElse(Result.error("预约不存在"));
    }
    
    @Operation(summary = "检查预约时间冲突")
    @GetMapping("/check-conflict")
    public Result<ConflictCheckResult> checkConflict(
            @RequestParam Long deviceId,
            @RequestParam LocalDateTime startTime,
            @RequestParam LocalDateTime endTime,
            @RequestParam(required = false) Long excludeReservationId) {
        
        ConflictCheckResult result = reservationService.checkConflict(
                deviceId, startTime, endTime, excludeReservationId);
        return Result.success(result);
    }
    
    @Operation(summary = "获取设备某日的预约时段分布")
    @GetMapping("/device/{deviceId}/day-schedule")
    public Result<DaySchedule> getDaySchedule(
            @PathVariable Long deviceId,
            @RequestParam LocalDate date) {
        
        DaySchedule schedule = reservationService.getDeviceDaySchedule(deviceId, date);
        return Result.success(schedule);
    }
    
    @Operation(summary = "获取设备多日的可用时段概览")
    @GetMapping("/device/{deviceId}/availability-overview")
    public Result<Map<String, Object>> getAvailabilityOverview(
            @PathVariable Long deviceId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(defaultValue = "7") int days) {
        
        if (startDate == null) {
            startDate = LocalDate.now();
        }
        
        Map<String, Object> result = reservationService.getDeviceAvailabilityOverview(
                deviceId, startDate, days);
        return Result.success(result);
    }
    
    @Operation(summary = "创建预约")
    @PostMapping
    public Result<Reservation> create(@RequestBody CreateReservationRequest request, 
                                        Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            Reservation reservation = new Reservation();
            reservation.setStartTime(request.getStartTime());
            reservation.setEndTime(request.getEndTime());
            reservation.setPurpose(request.getPurpose());
            
            Reservation saved = reservationService.create(reservation, userId, request.getDeviceId());
            return Result.success("预约创建成功", saved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "审批预约")
    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Reservation> approve(@PathVariable Long id, Authentication authentication) {
        try {
            Long approvedById = getCurrentUserId(authentication);
            Reservation approved = reservationService.approve(id, approvedById);
            return Result.success("预约已批准", approved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "拒绝预约")
    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Reservation> reject(@PathVariable Long id, @RequestBody RejectRequest request,
                                        Authentication authentication) {
        try {
            Long rejectedById = getCurrentUserId(authentication);
            Reservation rejected = reservationService.reject(id, rejectedById, request.getReason());
            return Result.success("预约已拒绝", rejected);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "取消预约")
    @PutMapping("/{id}/cancel")
    public Result<Reservation> cancel(@PathVariable Long id, Authentication authentication) {
        try {
            Long userId = getCurrentUserId(authentication);
            Reservation cancelled = reservationService.cancel(id, userId);
            return Result.success("预约已取消", cancelled);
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
    public static class CreateReservationRequest {
        private Long deviceId;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String purpose;
    }
    
    @lombok.Data
    public static class RejectRequest {
        private String reason;
    }
}
