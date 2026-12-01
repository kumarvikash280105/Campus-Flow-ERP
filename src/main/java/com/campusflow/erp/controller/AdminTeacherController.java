package com.campusflow.erp.controller;

import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AssignmentMappingService;
import com.campusflow.erp.service.FileStorageService;
import com.campusflow.erp.service.TeacherService;
import com.campusflow.erp.util.PdfGeneratorUtil;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/teachers")
public class AdminTeacherController {

    private final TeacherService teacherService;
    private final AcademicService academicService;
    private final AssignmentMappingService mappingService;
    private final SecurityHelper securityHelper;
    private final FileStorageService fileStorageService;

    public AdminTeacherController(TeacherService teacherService,
                                  AcademicService academicService,
                                  AssignmentMappingService mappingService,
                                  SecurityHelper securityHelper,
                                  FileStorageService fileStorageService) {
        this.teacherService = teacherService;
        this.academicService = academicService;
        this.mappingService = mappingService;
        this.securityHelper = securityHelper;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public String listTeachers(@RequestParam(required = false) Long departmentId,
                               @RequestParam(required = false) RecordStatus status,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "0") int page,
                               Model model) {
        model.addAttribute("pageTitle", "Teacher Management");
        model.addAttribute("activeMenu", "teachers");
        model.addAttribute("teachersPage", teacherService.searchTeachers(
                departmentId, status, keyword, PageRequest.of(page, 12, Sort.by("employeeId").ascending())));
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("statuses", RecordStatus.values());
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        return "admin/teachers";
    }

    @GetMapping("/new")
    public String newTeacherForm(Model model) {
        model.addAttribute("pageTitle", "Add Teacher");
        model.addAttribute("activeMenu", "teachers");
        model.addAttribute("teacherForm", new TeacherFormDto());
        model.addAttribute("departments", academicService.findAllDepartments());
        return "admin/teacher-form";
    }

    @GetMapping("/{id}/edit")
    public String editTeacherForm(@PathVariable Long id, Model model) {
        Teacher t = teacherService.getTeacher(id);
        TeacherFormDto dto = new TeacherFormDto();
        dto.setId(t.getId());
        dto.setFullName(t.getUser().getFullName());
        dto.setUsername(t.getUser().getUsername());
        dto.setEmail(t.getUser().getEmail());
        dto.setEmployeeId(t.getEmployeeId());
        dto.setDepartmentId(t.getDepartment().getId());
        dto.setDesignation(t.getDesignation());
        dto.setQualification(t.getQualification());
        dto.setSpecialization(t.getSpecialization());
        dto.setPhone(t.getPhone());
        dto.setAddress(t.getAddress());
        dto.setGender(t.getGender());
        dto.setDateOfBirth(t.getDateOfBirth());
        dto.setJoiningDate(t.getJoiningDate());
        dto.setMaxWeeklyHours(t.getMaxWeeklyHours());

        model.addAttribute("pageTitle", "Edit Teacher");
        model.addAttribute("activeMenu", "teachers");
        model.addAttribute("teacherForm", dto);
        model.addAttribute("departments", academicService.findAllDepartments());
        return "admin/teacher-form";
    }

    @PostMapping("/save")
    public String saveTeacher(@Valid @ModelAttribute("teacherForm") TeacherFormDto dto,
                              BindingResult result,
                              Model model,
                              RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("errorMessage", result.getAllErrors().get(0).getDefaultMessage());
            model.addAttribute("pageTitle", dto.getId() == null ? "Add Teacher" : "Edit Teacher");
            model.addAttribute("activeMenu", "teachers");
            model.addAttribute("departments", academicService.findAllDepartments());
            return "admin/teacher-form";
        }
        try {
            if (dto.getId() == null) {
                Teacher created = teacherService.createTeacher(dto);
                String pwdNote = created.getUser().isPasswordSetupRequired()
                        ? " Teacher must create their password on first login."
                        : "";
                ra.addFlashAttribute("toastSuccess", "Teacher registered! Login ID: " + created.getUser().getUsername() + "." + pwdNote);
            } else {
                teacherService.updateTeacher(dto.getId(), dto);
                ra.addFlashAttribute("toastSuccess", "Teacher updated successfully.");
            }
            return "redirect:/admin/teachers";
        } catch (ConflictException | BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pageTitle", dto.getId() == null ? "Add Teacher" : "Edit Teacher");
            model.addAttribute("activeMenu", "teachers");
            model.addAttribute("departments", academicService.findAllDepartments());
            return "admin/teacher-form";
        }
    }

    @GetMapping("/{id}")
    public String viewTeacherProfile(@PathVariable Long id, Model model) {
        Teacher teacher = teacherService.getTeacher(id);
        model.addAttribute("pageTitle", "Teacher Profile & Workload");
        model.addAttribute("activeMenu", "teachers");
        model.addAttribute("teacher", teacher);
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("assignedMappings", mappingService.findMappingsForTeacher(id));
        return "admin/teacher-profile";
    }

    @GetMapping("/{id}/id-card")
    public ResponseEntity<byte[]> downloadTeacherIdCard(@PathVariable Long id) {
        Teacher teacher = teacherService.getTeacher(id);
        byte[] photoBytes = fileStorageService.loadBytesIfPresent(teacher.getUser().getProfileImage());
        byte[] pdfBytes = PdfGeneratorUtil.generateTeacherIdCard(teacher, photoBytes);
        String safeCode = teacher.getEmployeeId().replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=teacher-id-" + safeCode + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @PostMapping("/{id}/toggle")
    public String toggleStatus(@PathVariable Long id, RedirectAttributes ra) {
        teacherService.toggleTeacherStatus(id);
        ra.addFlashAttribute("toastSuccess", "Teacher account status updated.");
        return "redirect:/admin/teachers";
    }

    @PostMapping("/{id}/delete")
    public String deleteTeacher(@PathVariable Long id, RedirectAttributes ra) {
        teacherService.deleteTeacher(id, securityHelper.requireCurrentUser());
        ra.addFlashAttribute("toastSuccess", "Teacher and registered login ID permanently deleted.");
        return "redirect:/admin/teachers";
    }
}
