package com.campusflow.erp.controller;

import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.TeacherService;
import com.campusflow.erp.service.TimetableService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

@Controller
@RequestMapping("/admin/timetable")
public class AdminTimetableController {

    private final TimetableService timetableService;
    private final AcademicService academicService;
    private final TeacherService teacherService;

    public AdminTimetableController(TimetableService timetableService,
                                    AcademicService academicService,
                                    TeacherService teacherService) {
        this.timetableService = timetableService;
        this.academicService = academicService;
        this.teacherService = teacherService;
    }

    @GetMapping
    public String timetablePage(@RequestParam(required = false) Long sectionId,
                                @RequestParam(required = false) Long teacherId,
                                Model model) {
        model.addAttribute("pageTitle", "Timetable Management");
        model.addAttribute("activeMenu", "timetable");
        model.addAttribute("entries", timetableService.searchTimetable(sectionId, teacherId));
        model.addAttribute("semesters", academicService.findAllSemesters());
        model.addAttribute("sections", academicService.findAllSections());
        model.addAttribute("subjects", academicService.findAllSubjects());
        model.addAttribute("teachers", teacherService.findAllActive());
        model.addAttribute("days", List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY));
        model.addAttribute("selectedSectionId", sectionId);
        model.addAttribute("selectedTeacherId", teacherId);
        return "admin/timetable";
    }

    @PostMapping("/create")
    public String createEntry(@RequestParam Long sectionId,
                              @RequestParam Long subjectId,
                              @RequestParam Long teacherId,
                              @RequestParam DayOfWeek dayOfWeek,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime endTime,
                              @RequestParam String roomNumber,
                              @RequestParam(defaultValue = "2026-2027") String academicYear,
                              RedirectAttributes ra) {
        try {
            timetableService.createEntry(sectionId, subjectId, teacherId, dayOfWeek, startTime, endTime, roomNumber, academicYear);
            ra.addFlashAttribute("toastSuccess", "Timetable slot scheduled.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/timetable";
    }

    @PostMapping("/{id}/delete")
    public String deleteEntry(@PathVariable Long id, RedirectAttributes ra) {
        timetableService.deleteEntry(id);
        ra.addFlashAttribute("toastSuccess", "Timetable slot deleted.");
        return "redirect:/admin/timetable";
    }
}
