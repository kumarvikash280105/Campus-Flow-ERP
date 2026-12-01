package com.campusflow.erp.controller;

import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.service.AuthService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private final UserRepository userRepository;
    private final AuthService authService;

    public AdminUserController(UserRepository userRepository, AuthService authService) {
        this.userRepository = userRepository;
        this.authService = authService;
    }

    @GetMapping
    public String listUsers(@RequestParam(required = false) Role role,
                            @RequestParam(required = false) Boolean active,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(defaultValue = "0") int page,
                            Model model) {
        model.addAttribute("pageTitle", "User Accounts");
        model.addAttribute("activeMenu", "users");
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        model.addAttribute("usersPage", userRepository.searchUsers(
                role, active, kw, PageRequest.of(page, 15, Sort.by("createdAt").descending())));
        model.addAttribute("roles", Role.values());
        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedActive", active);
        model.addAttribute("keyword", keyword);
        return "admin/users";
    }

    @PostMapping("/{id}/toggle")
    public String toggleUser(@PathVariable Long id, RedirectAttributes ra) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        authService.toggleUserStatus(id, !user.isActive());
        ra.addFlashAttribute("toastSuccess", "Account status updated for " + user.getUsername());
        return "redirect:/admin/users";
    }
}
