package com.campusflow.erp.controller;

import com.campusflow.erp.dto.PasswordChangeRequest;
import com.campusflow.erp.dto.ResetPasswordRequest;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.RoleBasedAuthSuccessHandler;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
public class AuthController {

    private final AuthService authService;
    private final SecurityHelper securityHelper;

    public AuthController(AuthService authService, SecurityHelper securityHelper) {
        this.authService = authService;
        this.securityHelper = securityHelper;
    }

    @GetMapping("/login")
    public String loginPage() {
        return securityHelper.getCurrentPrincipal()
                .map(user -> "redirect:" + RoleBasedAuthSuccessHandler.resolveDashboardUrl(user.getRole()))
                .orElse("auth/login");
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String handleForgotPassword(@RequestParam("identifier") String identifier,
                                       Model model) {
        try {
            String token = authService.initiatePasswordReset(identifier);
            model.addAttribute("successMessage", "Password reset link generated. Use the reset link below within 30 minutes.");
            model.addAttribute("resetToken", token);
        } catch (ResourceNotFoundException | BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "auth/forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage(@RequestParam("token") String token, Model model) {
        try {
            authService.validateResetToken(token);
            ResetPasswordRequest req = new ResetPasswordRequest();
            req.setToken(token);
            model.addAttribute("resetRequest", req);
        } catch (BusinessValidationException ex) {
            model.addAttribute("tokenError", ex.getMessage());
        }
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String handleResetPassword(@Valid @ModelAttribute("resetRequest") ResetPasswordRequest request,
                                      BindingResult bindingResult,
                                      RedirectAttributes redirectAttributes,
                                      Model model) {
        if (bindingResult.hasErrors()) {
            return "auth/reset-password";
        }
        try {
            authService.resetPassword(request);
            redirectAttributes.addFlashAttribute("successMessage", "Your password has been reset. You can now sign in.");
            return "redirect:/login";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/reset-password";
        }
    }

    @GetMapping("/change-password")
    public String changePasswordPage(Model model) {
        model.addAttribute("pageTitle", "Change Password");
        model.addAttribute("activeMenu", "settings");
        model.addAttribute("passwordRequest", new PasswordChangeRequest());
        return "auth/change-password";
    }

    @PostMapping("/change-password")
    public String handleChangePassword(@Valid @ModelAttribute("passwordRequest") PasswordChangeRequest request,
                                       BindingResult bindingResult,
                                       RedirectAttributes redirectAttributes,
                                       Model model) {
        model.addAttribute("pageTitle", "Change Password");
        model.addAttribute("activeMenu", "settings");
        if (bindingResult.hasErrors()) {
            return "auth/change-password";
        }
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        try {
            authService.changePassword(principal.getId(), request);
            redirectAttributes.addFlashAttribute("toastSuccess", "Password updated successfully.");
            return "redirect:/change-password";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/change-password";
        }
    }

    @GetMapping("/access-denied")
    public String accessDenied(Model model) {
        model.addAttribute("statusCode", 403);
        model.addAttribute("errorTitle", "Access Denied");
        model.addAttribute("errorMessage", "You are not authorized to access that page.");
        return "error/access-denied";
    }

    // --- Interactive Popup Auth APIs ---

    @GetMapping("/api/auth/check-id")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkId(@RequestParam String identifier,
                                                       @RequestParam(required = false) String portal) {
        return ResponseEntity.ok(authService.checkLoginIdentifier(identifier, portal));
    }

    @PostMapping("/api/auth/setup-password")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> setupFirstPassword(@RequestBody Map<String, String> body) {
        String identifier = body.get("identifier");
        String portal = body.get("portal");
        String newPassword = body.get("newPassword");
        String confirmPassword = body.get("confirmPassword");
        authService.setupFirstTimePassword(identifier, portal, newPassword, confirmPassword);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Password created successfully! You can now sign in with your ID and new password."
        ));
    }

    @PostMapping("/api/auth/forgot-password")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiForgotPassword(@RequestBody Map<String, String> body) {
        String identifier = body.get("identifier");
        String token = authService.initiatePasswordReset(identifier);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "token", token,
                "message", "Reset token verified! Enter your new password below."
        ));
    }

    @PostMapping("/api/auth/reset-password")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> apiResetPassword(@RequestBody Map<String, String> body) {
        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setToken(body.get("token"));
        req.setNewPassword(body.get("newPassword"));
        req.setConfirmPassword(body.get("confirmPassword"));
        authService.resetPassword(req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Password has been reset! Sign in with your new password."
        ));
    }
}
