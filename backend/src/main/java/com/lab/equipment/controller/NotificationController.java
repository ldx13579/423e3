package com.lab.equipment.controller;

import com.lab.equipment.common.Result;
import com.lab.equipment.entity.Notification;
import com.lab.equipment.entity.User;
import com.lab.equipment.service.NotificationService;
import com.lab.equipment.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "通知管理", description = "系统通知相关接口")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    
    @Autowired
    private NotificationService notificationService;
    
    @Autowired
    private UserService userService;
    
    @Operation(summary = "获取当前用户的通知列表")
    @GetMapping
    public Result<List<Notification>> getNotifications(Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        User user = userService.findById(userId).orElse(null);
        if (user == null) {
            return Result.error("用户不存在");
        }
        
        List<Notification> notifications = notificationService.findByUser(user);
        return Result.success(notifications);
    }
    
    @Operation(summary = "获取未读通知数量")
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> getUnreadCount(Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        long count = notificationService.countUnreadByUserId(userId);
        Map<String, Long> result = new HashMap<>();
        result.put("count", count);
        return Result.success(result);
    }
    
    @Operation(summary = "获取未读通知列表")
    @GetMapping("/unread")
    public Result<List<Notification>> getUnread(Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        List<Notification> notifications = notificationService.findUnreadByUserId(userId);
        return Result.success(notifications);
    }
    
    @Operation(summary = "标记通知为已读")
    @PutMapping("/{id}/read")
    public Result<Notification> markAsRead(@PathVariable Long id) {
        Notification notification = notificationService.markAsRead(id);
        if (notification != null) {
            return Result.success(notification);
        }
        return Result.error("通知不存在");
    }
    
    @Operation(summary = "标记所有通知为已读")
    @PutMapping("/read-all")
    public Result<Void> markAllAsRead(Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        notificationService.markAllAsRead(userId);
        return Result.success();
    }
    
    private Long getCurrentUserId(Authentication authentication) {
        if (authentication == null) return null;
        String username = authentication.getName();
        return userService.findByUsername(username)
                .map(User::getId)
                .orElse(null);
    }
}
