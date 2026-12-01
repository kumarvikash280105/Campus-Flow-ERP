package com.campusflow.erp.controller;

import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.NotificationService;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;

@ControllerAdvice(basePackages = "com.campusflow.erp.controller")
public class GlobalModelAdvice {

    private final SecurityHelper securityHelper;
    private final NotificationService notificationService;

    public GlobalModelAdvice(SecurityHelper securityHelper, NotificationService notificationService) {
        this.securityHelper = securityHelper;
        this.notificationService = notificationService;
    }

    @ModelAttribute
    public void populateCommonModel(Model model) {
        securityHelper.getCurrentPrincipal().ifPresentOrElse(principal -> {
            model.addAttribute("currentUser", principal);
            model.addAttribute("unreadNotificationCount", notificationService.getUnreadCount(principal.getId()));
            model.addAttribute("recentNotifications", notificationService.getRecentNotifications(principal.getId()));
        }, () -> {
            model.addAttribute("unreadNotificationCount", 0L);
            model.addAttribute("recentNotifications", Collections.emptyList());
        });
    }
}
