package com.campusflow.erp.service;

import com.campusflow.erp.dto.PasswordChangeRequest;
import com.campusflow.erp.dto.ResetPasswordRequest;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.security.CustomUserDetailsService;
import com.campusflow.erp.security.RoleBasedAuthSuccessHandler;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogService activityLogService;

    public AuthService(UserRepository userRepository,
                       CustomUserDetailsService userDetailsService,
                       PasswordEncoder passwordEncoder,
                       ActivityLogService activityLogService) {
        this.userRepository = userRepository;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> checkLoginIdentifier(String identifier, String portal) {
        Map<String, Object> res = new LinkedHashMap<>();
        User user = userDetailsService.resolveUserByIdentifier(identifier).orElse(null);
        if (user == null) {
            res.put("found", false);
            res.put("message", "No account found with ID / Email: " + (identifier == null ? "" : identifier.trim()));
            return res;
        }
        res.put("found", true);
        res.put("active", user.isActive());
        res.put("loginId", user.getUsername());
        res.put("displayName", user.getFullName());
        res.put("roleLabel", user.getRole().getDisplayName());

        if (!user.isActive()) {
            res.put("roleMatch", false);
            res.put("message", "This account is currently deactivated. Contact College Admin.");
            return res;
        }

        boolean roleMatch = RoleBasedAuthSuccessHandler.matchesPortal(portal, user.getRole());
        res.put("roleMatch", roleMatch);
        if (!roleMatch) {
            res.put("message", "This ID belongs to " + user.getRole().getDisplayName() + ". Please switch to the matching login tab.");
            return res;
        }

        res.put("passwordSetupRequired", user.isPasswordSetupRequired());
        res.put("message", user.isPasswordSetupRequired()
                ? "Welcome " + user.getFullName() + "! Please create your password to activate sign-in."
                : "Account verified for " + user.getFullName() + ". Enter your password to sign in.");
        return res;
    }

    @Transactional
    public void setupFirstTimePassword(String identifier, String portal, String newPassword, String confirmPassword) {
        User user = userDetailsService.resolveUserByIdentifier(identifier)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found for ID: " + identifier));

        if (!user.isActive()) {
            throw new BusinessValidationException("This account is deactivated. Contact College Admin.");
        }
        if (!RoleBasedAuthSuccessHandler.matchesPortal(portal, user.getRole())) {
            throw new BusinessValidationException("Selected portal does not match your account role.");
        }
        if (!user.isPasswordSetupRequired()) {
            throw new BusinessValidationException("Password is already configured for this account. Use Sign In or Forgot Password.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new BusinessValidationException("Password must be at least 6 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new BusinessValidationException("New password and confirm password do not match.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordSetupRequired(false);
        userRepository.save(user);

        activityLogService.logForUser(user.getId(), user.getUsername(), user.getRole().name(),
                "First-time password created", "Authentication", OperationType.UPDATE, user.getUsername(),
                "User set initial portal password");
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessValidationException("Current password is incorrect.");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessValidationException("New password and confirm password do not match.");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BusinessValidationException("New password must differ from current password.");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordSetupRequired(false);
        userRepository.save(user);
        activityLogService.log("Password changed", "Authentication", OperationType.UPDATE, user.getUsername(), "User updated account password");
    }

    @Transactional
    public String initiatePasswordReset(String emailOrId) {
        User user = userDetailsService.resolveUserByIdentifier(emailOrId)
                .orElseThrow(() -> new ResourceNotFoundException("No active account found for: " + emailOrId));

        if (!user.isActive()) {
            throw new BusinessValidationException("Account is deactivated. Contact College Admin.");
        }

        String token = UUID.randomUUID().toString();
        user.setResetToken(token);
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(30));
        userRepository.save(user);

        activityLogService.logForUser(user.getId(), user.getUsername(), user.getRole().name(),
                "Password reset requested", "Authentication", OperationType.UPDATE, user.getUsername(),
                "Generated 30-minute password reset token");
        return token;
    }

    @Transactional(readOnly = true)
    public User validateResetToken(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessValidationException("Reset token is missing.");
        }
        User user = userRepository.findByResetToken(token.trim())
                .orElseThrow(() -> new BusinessValidationException("Invalid password reset token."));
        if (user.getResetTokenExpiry() == null || user.getResetTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new BusinessValidationException("Password reset token has expired. Please request a new one.");
        }
        return user;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = validateResetToken(request.getToken());
        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            throw new BusinessValidationException("Password must be at least 6 characters.");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessValidationException("New password and confirm password do not match.");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordSetupRequired(false);
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);
        activityLogService.logForUser(user.getId(), user.getUsername(), user.getRole().name(),
                "Password reset completed", "Authentication", OperationType.UPDATE, user.getUsername(),
                "Password reset via token");
    }

    @Transactional
    public void toggleUserStatus(Long userId, boolean active) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setActive(active);
        userRepository.save(user);
        activityLogService.log(active ? "Activated user account" : "Deactivated user account",
                "User Management", OperationType.UPDATE, user.getUsername(),
                "Role: " + user.getRole().name());
    }
}
