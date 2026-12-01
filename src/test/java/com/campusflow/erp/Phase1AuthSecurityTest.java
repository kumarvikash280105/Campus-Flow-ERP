package com.campusflow.erp;

import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Phase1AuthSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User adminUser;
    private User teacherUser;
    private User studentUser;
    private User inactiveUser;

    @BeforeEach
    void setupUsers() {
        adminUser = saveUser("admin_test", "admin@test.edu", "Admin@123", "Test Admin", Role.ROLE_ADMIN, true);
        teacherUser = saveUser("teacher_test", "teacher@test.edu", "Teacher@123", "Test Teacher", Role.ROLE_TEACHER, true);
        studentUser = saveUser("student_test", "student@test.edu", "Student@123", "Test Student", Role.ROLE_STUDENT, true);
        inactiveUser = saveUser("inactive_test", "inactive@test.edu", "Pass@123", "Inactive User", Role.ROLE_STUDENT, false);
    }

    private User saveUser(String username, String email, String rawPass, String name, Role role, boolean active) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(rawPass));
        u.setFullName(name);
        u.setRole(role);
        u.setActive(active);
        return userRepository.save(u);
    }

    @Test
    void unauthenticatedAccessRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void roleBasedLoginRedirectsToCorrectDashboard() throws Exception {
        mockMvc.perform(formLogin("/login").user("admin_test").password("Admin@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"));

        mockMvc.perform(formLogin("/login").user("teacher_test").password("Teacher@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/teacher/dashboard"));

        mockMvc.perform(formLogin("/login").user("student_test").password("Student@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));
    }

    @Test
    void deactivatedUserCannotLogin() throws Exception {
        mockMvc.perform(formLogin("/login").user("inactive_test").password("Pass@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));
    }

    @Test
    void crossRoleDashboardAccessIsForbidden() throws Exception {
        mockMvc.perform(get("/admin/dashboard")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(studentUser))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/teacher/dashboard")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(studentUser))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/dashboard")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(teacherUser))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/student/dashboard")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(adminUser))))
                .andExpect(status().isForbidden());
    }

    @Test
    void authorizedUserCanAccessOwnDashboard() throws Exception {
        mockMvc.perform(get("/admin/dashboard")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"));
    }

    @Test
    void passwordChangeAndForgotResetWorkflowWorks() throws Exception {
        mockMvc.perform(post("/change-password")
                        .with(user(new com.campusflow.erp.security.CustomUserDetails(studentUser)))
                        .with(csrf())
                        .param("currentPassword", "Student@123")
                        .param("newPassword", "NewStudent@999")
                        .param("confirmPassword", "NewStudent@999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/change-password"));

        User updated = userRepository.findById(studentUser.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("NewStudent@999", updated.getPassword())).isTrue();

        mockMvc.perform(post("/forgot-password")
                        .with(csrf())
                        .param("identifier", "teacher@test.edu"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("resetToken"));

        User teacherWithToken = userRepository.findById(teacherUser.getId()).orElseThrow();
        assertThat(teacherWithToken.getResetToken()).isNotBlank();

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("token", teacherWithToken.getResetToken())
                        .param("newPassword", "ResetTeacher@777")
                        .param("confirmPassword", "ResetTeacher@777"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        User resetTeacher = userRepository.findById(teacherUser.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("ResetTeacher@777", resetTeacher.getPassword())).isTrue();
        assertThat(resetTeacher.getResetToken()).isNull();
    }
}
