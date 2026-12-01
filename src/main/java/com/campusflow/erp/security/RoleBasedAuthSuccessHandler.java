package com.campusflow.erp.security;

import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.service.ActivityLogService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

@Component
public class RoleBasedAuthSuccessHandler implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    public RoleBasedAuthSuccessHandler(UserRepository userRepository, ActivityLogService activityLogService) {
        this.userRepository = userRepository;
        this.activityLogService = activityLogService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();

        String portal = request.getParameter("portal");
        if (portal != null && !portal.isBlank() && !matchesPortal(portal, principal.getRole())) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.sendRedirect(request.getContextPath() + "/login?portalMismatch=true&portal=" + portal);
            return;
        }

        userRepository.findById(principal.getId()).ifPresent(user -> {
            user.setLastLogin(LocalDateTime.now());
            userRepository.save(user);
        });
        activityLogService.logForUser(
                principal.getId(),
                principal.getUsername(),
                principal.getRole().name(),
                "User logged in",
                "Authentication",
                OperationType.LOGIN,
                principal.getUsername(),
                "Successful portal login"
        );

        String targetUrl = resolveDashboardUrl(principal.getRole());
        response.sendRedirect(request.getContextPath() + targetUrl);
    }

    public static boolean matchesPortal(String portal, Role role) {
        if (portal == null || portal.isBlank() || role == null) return true;
        return switch (portal.toUpperCase()) {
            case "COLLEGE", "ADMIN" -> role == Role.ROLE_ADMIN;
            case "TEACHER" -> role == Role.ROLE_TEACHER;
            case "STUDENT" -> role == Role.ROLE_STUDENT;
            default -> false;
        };
    }

    public static String resolveDashboardUrl(Role role) {
        if (role == null) {
            return "/login";
        }
        return switch (role) {
            case ROLE_ADMIN -> "/admin/dashboard";
            case ROLE_TEACHER -> "/teacher/dashboard";
            case ROLE_STUDENT -> "/student/dashboard";
        };
    }
}
