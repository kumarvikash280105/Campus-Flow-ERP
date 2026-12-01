package com.campusflow.erp.controller;

import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.MaterialCategory;
import com.campusflow.erp.entity.enums.MaterialVisibility;
import com.campusflow.erp.entity.enums.NoticeAudience;
import com.campusflow.erp.entity.enums.NoticeCategory;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.FileStorageException;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.NoticeService;
import com.campusflow.erp.service.StudyMaterialService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class AdminContentController {

    private final StudyMaterialService materialService;
    private final NoticeService noticeService;
    private final AcademicService academicService;
    private final SecurityHelper securityHelper;

    public AdminContentController(StudyMaterialService materialService,
                                  NoticeService noticeService,
                                  AcademicService academicService,
                                  SecurityHelper securityHelper) {
        this.materialService = materialService;
        this.noticeService = noticeService;
        this.academicService = academicService;
        this.securityHelper = securityHelper;
    }

    // --- Study Materials ---
    @GetMapping("/admin/materials")
    public String materialsPage(Model model) {
        model.addAttribute("pageTitle", "Study Materials");
        model.addAttribute("activeMenu", "materials");
        model.addAttribute("materials", materialService.findAll());
        model.addAttribute("semesters", academicService.findAllSemesters());
        model.addAttribute("subjects", academicService.findAllSubjects());
        model.addAttribute("sections", academicService.findAllSections());
        model.addAttribute("categories", MaterialCategory.values());
        model.addAttribute("visibilities", MaterialVisibility.values());
        return "admin/materials";
    }

    @PostMapping("/admin/materials/upload")
    public String uploadMaterial(@RequestParam String title,
                                 @RequestParam(required = false) String description,
                                 @RequestParam MaterialCategory category,
                                 @RequestParam Long subjectId,
                                 @RequestParam(required = false) Long sectionId,
                                 @RequestParam(defaultValue = "PUBLIC_COURSE") MaterialVisibility visibility,
                                 @RequestParam("file") MultipartFile file,
                                 RedirectAttributes ra) {
        try {
            User uploader = securityHelper.requireCurrentUser();
            materialService.uploadMaterial(uploader, title, description, category, subjectId, sectionId, visibility, file);
            ra.addFlashAttribute("toastSuccess", "Study material uploaded.");
        } catch (FileStorageException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/materials";
    }

    @PostMapping("/admin/materials/{id}/delete")
    public String deleteMaterial(@PathVariable Long id, RedirectAttributes ra) {
        User actor = securityHelper.requireCurrentUser();
        materialService.deleteMaterial(id, actor);
        ra.addFlashAttribute("toastSuccess", "Study material removed.");
        return "redirect:/admin/materials";
    }

    // --- Notices ---
    @GetMapping("/admin/notices")
    public String noticesPage(Model model) {
        model.addAttribute("pageTitle", "Notice & Announcements");
        model.addAttribute("activeMenu", "notices");
        model.addAttribute("notices", noticeService.findAll());
        model.addAttribute("categories", NoticeCategory.values());
        model.addAttribute("audiences", NoticeAudience.values());
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("semesters", academicService.findAllSemesters());
        return "admin/notices";
    }

    @PostMapping("/admin/notices/save")
    public String saveNotice(@RequestParam(required = false) Long id,
                             @RequestParam String title,
                             @RequestParam String content,
                             @RequestParam NoticeCategory category,
                             @RequestParam(defaultValue = "ALL") NoticeAudience audience,
                             @RequestParam(required = false) Long departmentId,
                             @RequestParam(required = false) Long semesterId,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate publishDate,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
                             @RequestParam(defaultValue = "true") boolean active,
                             @RequestParam(value = "attachment", required = false) MultipartFile attachment,
                             RedirectAttributes ra) {
        try {
            User creator = securityHelper.requireCurrentUser();
            noticeService.saveNotice(id, title, content, category, audience, departmentId, semesterId,
                    publishDate, expiryDate, active, creator, attachment);
            ra.addFlashAttribute("toastSuccess", "Notice published successfully.");
        } catch (BusinessValidationException | FileStorageException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/notices";
    }

    @PostMapping("/admin/notices/{id}/delete")
    public String deleteNotice(@PathVariable Long id, RedirectAttributes ra) {
        noticeService.deleteNotice(id);
        ra.addFlashAttribute("toastSuccess", "Notice deleted.");
        return "redirect:/admin/notices";
    }
}
