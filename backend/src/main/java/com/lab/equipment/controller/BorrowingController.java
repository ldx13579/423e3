package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.Borrowing;
import com.lab.equipment.entity.Borrowing.BorrowingStatus;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.BorrowingService;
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

@Tag(name = "借用管理", description = "设备借用归还管理相关接口")
@RestController
@RequestMapping("/api/borrowings")
public class BorrowingController {
    
    @Autowired
    private BorrowingService borrowingService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "分页查询借用记录")
    @GetMapping
    public Result<Page<Borrowing>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) BorrowingStatus status,
            Authentication authentication) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        
        if (!isAdmin(authentication) && userId == null) {
            userId = getCurrentUserId(authentication);
        }
        
        Page<Borrowing> borrowings = borrowingService.findAll(pageable, userId, deviceId, status);
        return Result.success(borrowings);
    }
    
    @Operation(summary = "根据ID查询借用记录")
    @GetMapping("/{id}")
    public Result<Borrowing> getById(@PathVariable Long id, Authentication authentication) {
        return borrowingService.findById(id)
                .map(borrowing -> {
                    if (isAdmin(authentication) || 
                        borrowing.getUser().getId().equals(getCurrentUserId(authentication))) {
                        return Result.success(borrowing);
                    }
                    return Result.<Borrowing>error(403, "无权限访问");
                })
                .orElse(Result.error("借用记录不存在"));
    }
    
    @Operation(summary = "创建借用申请")
    @PostMapping
    public Result<Borrowing> create(@RequestBody CreateBorrowingRequest request,
                                      Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            Borrowing borrowing = new Borrowing();
            borrowing.setDueDate(request.getDueDate());
            borrowing.setPurpose(request.getPurpose());
            borrowing.setDailyLateRate(request.getDailyLateRate());
            
            Borrowing saved = borrowingService.create(borrowing, userId, request.getDeviceId());
            return Result.success("借用申请创建成功", saved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "审批借用申请")
    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Borrowing> approve(@PathVariable Long id, Authentication authentication) {
        try {
            Long approvedById = getCurrentUserId(authentication);
            Borrowing approved = borrowingService.approve(id, approvedById);
            return Result.success("借用申请已批准", approved);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "拒绝借用申请")
    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Borrowing> reject(@PathVariable Long id, @RequestBody RejectRequest request,
                                      Authentication authentication) {
        try {
            Long rejectedById = getCurrentUserId(authentication);
            Borrowing rejected = borrowingService.reject(id, rejectedById, request.getReason());
            return Result.success("借用申请已拒绝", rejected);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "领取设备（借出）")
    @PutMapping("/{id}/borrow")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Borrowing> borrowDevice(@PathVariable Long id) {
        try {
            Borrowing borrowing = borrowingService.borrowDevice(id);
            return Result.success("设备已借出", borrowing);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "归还设备")
    @PutMapping("/{id}/return")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public Result<Borrowing> returnDevice(@PathVariable Long id, 
                                            @RequestBody ReturnRequest request) {
        try {
            Borrowing borrowing = borrowingService.returnDevice(id, request.getNotes());
            return Result.success("设备已归还", borrowing);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    @Operation(summary = "取消借用申请")
    @PutMapping("/{id}/cancel")
    public Result<Borrowing> cancel(@PathVariable Long id, Authentication authentication) {
        try {
            Long userId = getCurrentUserId(authentication);
            Borrowing cancelled = borrowingService.cancel(id, userId);
            return Result.success("借用申请已取消", cancelled);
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
    public static class CreateBorrowingRequest {
        private Long deviceId;
        private java.time.LocalDate dueDate;
        private String purpose;
        private BigDecimal dailyLateRate;
    }
    
    @lombok.Data
    public static class RejectRequest {
        private String reason;
    }
    
    @lombok.Data
    public static class ReturnRequest {
        private String notes;
    }
}
