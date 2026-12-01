package com.campusflow.erp.controller;

import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.service.ExaminationService;
import com.campusflow.erp.service.MarksService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/marks")
public class AdminMarksController {

    private final MarksService marksService;
    private final ExaminationService examinationService;

    public AdminMarksController(MarksService marksService, ExaminationService examinationService) {
        this.marksService = marksService;
        this.examinationService = examinationService;
    }

    @GetMapping
    public String reviewMarks(@RequestParam(required = false) Long examId,
                              @RequestParam(required = false) MarksApprovalStatus status,
                              Model model) {
        model.addAttribute("pageTitle", "Marks Approval & Result Publication");
        model.addAttribute("activeMenu", "marks");
        model.addAttribute("marksList", marksService.filterMarks(examId, status));
        model.addAttribute("exams", examinationService.findAll());
        model.addAttribute("statuses", MarksApprovalStatus.values());
        model.addAttribute("selectedExamId", examId);
        model.addAttribute("selectedStatus", status);
        return "admin/marks";
    }

    @PostMapping("/{id}/approve")
    public String approveSingle(@PathVariable Long id, RedirectAttributes ra) {
        marksService.approveMarks(id);
        ra.addFlashAttribute("toastSuccess", "Marks approved.");
        return "redirect:/admin/marks";
    }

    @PostMapping("/{id}/reject")
    public String rejectSingle(@PathVariable Long id,
                               @RequestParam(defaultValue = "Needs verification") String reason,
                               RedirectAttributes ra) {
        marksService.rejectMarks(id, reason);
        ra.addFlashAttribute("toastSuccess", "Marks returned to teacher for correction.");
        return "redirect:/admin/marks";
    }

    @PostMapping("/exam/{examId}/approve-all")
    public String approveAllForExam(@PathVariable Long examId, RedirectAttributes ra) {
        marksService.approveAllSubmittedForExam(examId);
        ra.addFlashAttribute("toastSuccess", "All submitted marks approved for this examination.");
        return "redirect:/admin/marks?examId=" + examId;
    }

    @PostMapping("/exam/{examId}/publish")
    public String publishResults(@PathVariable Long examId, RedirectAttributes ra) {
        try {
            int count = marksService.publishResults(examId);
            ra.addFlashAttribute("toastSuccess", "Published " + count + " student result records.");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/marks?examId=" + examId;
    }
}
