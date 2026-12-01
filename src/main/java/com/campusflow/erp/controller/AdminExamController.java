package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Examination;
import com.campusflow.erp.entity.enums.ExamType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.ExaminationService;
import com.campusflow.erp.service.TeacherService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;

@Controller
@RequestMapping("/admin/exams")
public class AdminExamController {

    private final ExaminationService examinationService;
    private final AcademicService academicService;
    private final TeacherService teacherService;
    private final SecurityHelper securityHelper;

    public AdminExamController(ExaminationService examinationService,
                               AcademicService academicService,
                               TeacherService teacherService,
                               SecurityHelper securityHelper) {
        this.examinationService = examinationService;
        this.academicService = academicService;
        this.teacherService = teacherService;
        this.securityHelper = securityHelper;
    }

    @GetMapping
    public String listExams(Model model) {
        model.addAttribute("pageTitle", "Examination Management");
        model.addAttribute("activeMenu", "exams");
        model.addAttribute("exams", examinationService.findAll());
        model.addAttribute("courses", academicService.findAllCourses());
        model.addAttribute("semesters", academicService.findAllSemesters());
        model.addAttribute("examTypes", ExamType.values());
        return "admin/exams";
    }

    @PostMapping("/save")
    public String saveExam(@RequestParam(required = false) Long id,
                           @RequestParam String name,
                           @RequestParam ExamType examType,
                           @RequestParam Long courseId,
                           @RequestParam Long semesterId,
                           @RequestParam(defaultValue = "2026-2027") String academicYear,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                           @RequestParam(required = false) String description,
                           RedirectAttributes ra) {
        try {
            Long userId = securityHelper.requireCurrentPrincipal().getId();
            examinationService.createOrUpdateExam(id, name, examType, courseId, semesterId, academicYear, startDate, endDate, description, userId);
            ra.addFlashAttribute("toastSuccess", "Examination saved successfully.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/exams";
    }

    @GetMapping("/{id}/schedule")
    public String schedulePage(@PathVariable Long id, Model model) {
        Examination exam = examinationService.getExamination(id);
        model.addAttribute("pageTitle", "Exam Date Sheet: " + exam.getName());
        model.addAttribute("activeMenu", "exams");
        model.addAttribute("exam", exam);
        model.addAttribute("schedules", examinationService.getSchedules(id));
        model.addAttribute("subjects", academicService.searchSubjects(exam.getCourse().getId(), exam.getSemester().getId(), null));
        model.addAttribute("teachers", teacherService.findAllActive());
        return "admin/exam-schedule";
    }

    @PostMapping("/{id}/schedule/add")
    public String addSchedule(@PathVariable Long id,
                              @RequestParam Long subjectId,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate examDate,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime endTime,
                              @RequestParam String roomNumber,
                              @RequestParam(defaultValue = "100") int maxMarks,
                              @RequestParam(defaultValue = "40") int passingMarks,
                              @RequestParam(required = false) Long invigilatorId,
                              RedirectAttributes ra) {
        try {
            examinationService.addSchedule(id, subjectId, examDate, startTime, endTime, roomNumber, maxMarks, passingMarks, invigilatorId);
            ra.addFlashAttribute("toastSuccess", "Date sheet entry added.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/exams/" + id + "/schedule";
    }

    @PostMapping("/{examId}/schedule/{scheduleId}/delete")
    public String deleteSchedule(@PathVariable Long examId, @PathVariable Long scheduleId, RedirectAttributes ra) {
        examinationService.deleteSchedule(scheduleId);
        ra.addFlashAttribute("toastSuccess", "Schedule entry removed.");
        return "redirect:/admin/exams/" + examId + "/schedule";
    }

    @PostMapping("/{id}/publish-schedule")
    public String publishSchedule(@PathVariable Long id, RedirectAttributes ra) {
        try {
            examinationService.publishSchedule(id);
            ra.addFlashAttribute("toastSuccess", "Date sheet published to students.");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/exams/" + id + "/schedule";
    }
}
