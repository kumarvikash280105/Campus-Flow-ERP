package com.campusflow.erp.security;

import com.campusflow.erp.entity.User;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SecurityHelper {

    private final UserRepository userRepository;

    public SecurityHelper(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<CustomUserDetails> getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CustomUserDetails details)) {
            return Optional.empty();
        }
        return Optional.of(details);
    }

    public CustomUserDetails requireCurrentPrincipal() {
        return getCurrentPrincipal()
                .orElseThrow(() -> new UnauthorizedActionException("Authentication is required."));
    }

    public User requireCurrentUser() {
        CustomUserDetails principal = requireCurrentPrincipal();
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new UnauthorizedActionException("Authenticated user no longer exists."));
    }
}
