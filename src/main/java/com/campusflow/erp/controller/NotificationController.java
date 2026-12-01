package com.campusflow.erp.controller;

import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.NotificationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
public class NotificationController {

    private final NotificationService notificationService;
    private final SecurityHelper securityHelper;

    public NotificationController(NotificationService notificationService, SecurityHelper securityHelper) {
        this.notificationService = notificationService;
        this.securityHelper = securityHelper;
    }

    @GetMapping("/notifications")
    public String notificationsPage(@RequestParam(defaultValue = "0") int page, Model model) {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        model.addAttribute("pageTitle", "Notifications");
        model.addAttribute("activeMenu", "notifications");
        model.addAttribute("notificationsPage", notificationService.getNotifications(principal.getId(), PageRequest.of(page, 15)));
        return "shared/notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markReadAndRedirect(@PathVariable Long id,
                                      @RequestParam(required = false) String redirectUrl) {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        notificationService.markAsRead(id, principal.getId());
        if (redirectUrl != null && !redirectUrl.isBlank() && redirectUrl.startsWith("/")) {
            return "redirect:" + redirectUrl;
        }
        return "redirect:/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead() {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        notificationService.markAllAsRead(principal.getId());
        return "redirect:/notifications";
    }

    @PostMapping("/api/notifications/{id}/read")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiMarkRead(@PathVariable Long id) {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        notificationService.markAsRead(id, principal.getId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "unreadCount", notificationService.getUnreadCount(principal.getId())
        ));
    }

    @PostMapping("/api/notifications/read-all")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiMarkAllRead() {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        int updated = notificationService.markAllAsRead(principal.getId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "updated", updated,
                "unreadCount", 0
        ));
    }
}
