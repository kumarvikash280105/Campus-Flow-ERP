package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Course;
import com.campusflow.erp.entity.Department;
import com.campusflow.erp.entity.Section;
import com.campusflow.erp.entity.Semester;
import com.campusflow.erp.entity.enums.SubjectType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.repository.CourseRepository;
import com.campusflow.erp.repository.StudentRepository;
import com.campusflow.erp.repository.TeacherRepository;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AssignmentMappingService;
import com.campusflow.erp.service.TeacherService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AdminAcademicController {

    private final AcademicService academicService;
    private final TeacherService teacherService;
    private final AssignmentMappingService mappingService;
    private final CourseRepository courseRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;

    public AdminAcademicController(AcademicService academicService,
                                   TeacherService teacherService,
                                   AssignmentMappingService mappingService,
                                   CourseRepository courseRepository,
                                   StudentRepository studentRepository,
                                   TeacherRepository teacherRepository) {
        this.academicService = academicService;
        this.teacherService = teacherService;
        this.mappingService = mappingService;
        this.courseRepository = courseRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
    }

    // --- Departments ---
    @GetMapping("/admin/departments")
    public String departmentsPage(Model model) {
        List<Department> departments = academicService.findAllDepartments();
        var activeTeachers = teacherService.findAllActive();
        Map<Long, String> headNames = new HashMap<>();
        for (var t : activeTeachers) {
            headNames.put(t.getId(), t.getUser().getFullName());
        }
        Map<Long, Long> deptCourseCounts = new HashMap<>();
        Map<Long, Long> deptTeacherCounts = new HashMap<>();
        Map<Long, Long> deptStudentCounts = new HashMap<>();
        for (Department d : departments) {
            deptCourseCounts.put(d.getId(), courseRepository.countByDepartmentId(d.getId()));
            deptTeacherCounts.put(d.getId(), teacherRepository.countByDepartmentId(d.getId()));
            deptStudentCounts.put(d.getId(), studentRepository.countByDepartmentId(d.getId()));
        }
        long activeCount = departments.stream().filter(Department::isActive).count();

        model.addAttribute("pageTitle", "Departments");
        model.addAttribute("activeMenu", "departments");
        model.addAttribute("departments", departments);
        model.addAttribute("teachers", activeTeachers);
        model.addAttribute("headNames", headNames);
        model.addAttribute("deptCourseCounts", deptCourseCounts);
        model.addAttribute("deptTeacherCounts", deptTeacherCounts);
        model.addAttribute("deptStudentCounts", deptStudentCounts);
        model.addAttribute("activeDeptCount", activeCount);
        return "admin/departments";
    }

    @GetMapping("/admin/departments/{id}")
    public String departmentDetails(@PathVariable Long id, Model model) {
        Department dept = academicService.getDepartment(id);
        model.addAttribute("pageTitle", dept.getName());
        model.addAttribute("activeMenu", "departments");
        model.addAttribute("department", dept);
        model.addAttribute("allTeachers", teacherService.findAllActive());
        model.addAttribute("courses", courseRepository.findByDepartmentIdOrderByNameAsc(id));
        model.addAttribute("teachers", teacherRepository.findByDepartmentIdOrderByUserFullNameAsc(id));
        model.addAttribute("students", studentRepository.findByDepartmentIdOrderByRollNumberAsc(id));
        return "admin/department-detail";
    }

    @PostMapping("/admin/departments/save")
    public String saveDepartment(@RequestParam(required = false) Long id,
                                 @RequestParam String code,
                                 @RequestParam String name,
                                 @RequestParam(required = false) String description,
                                 @RequestParam(required = false) Long headTeacherId,
                                 @RequestParam(defaultValue = "true") boolean active,
                                 RedirectAttributes ra) {
        try {
            academicService.saveDepartment(id, code, name, description, headTeacherId, active);
            ra.addFlashAttribute("toastSuccess", "Department saved successfully.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    @PostMapping("/admin/departments/{id}/delete")
    public String deleteDepartment(@PathVariable Long id, RedirectAttributes ra) {
        try {
            academicService.deleteDepartment(id);
            ra.addFlashAttribute("toastSuccess", "Department deleted.");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    // --- Courses, Semesters & Sections ---
    @GetMapping("/admin/courses")
    public String coursesPage(Model model) {
        model.addAttribute("pageTitle", "Courses, Semesters & Sections");
        model.addAttribute("activeMenu", "courses");
        model.addAttribute("courses", academicService.findAllCourses());
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("semesters", academicService.findAllSemesters());
        model.addAttribute("sections", academicService.findAllSections());
        return "admin/courses";
    }

    @PostMapping("/admin/courses/save")
    public String saveCourse(@RequestParam(required = false) Long id,
                             @RequestParam String code,
                             @RequestParam String name,
                             @RequestParam Long departmentId,
                             @RequestParam(defaultValue = "3") int durationYears,
                             @RequestParam(defaultValue = "6") int totalSemesters,
                             @RequestParam(required = false) String description,
                             @RequestParam(defaultValue = "true") boolean active,
                             RedirectAttributes ra) {
        try {
            academicService.saveCourse(id, code, name, departmentId, durationYears, totalSemesters, description, active);
            ra.addFlashAttribute("toastSuccess", "Course & semesters saved successfully.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/courses";
    }

    @PostMapping("/admin/sections/add")
    public String addSection(@RequestParam Long semesterId,
                             @RequestParam String name,
                             @RequestParam(defaultValue = "60") int capacity,
                             RedirectAttributes ra) {
        try {
            academicService.addSection(semesterId, name, capacity);
            ra.addFlashAttribute("toastSuccess", "Section added successfully.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/courses";
    }

    @PostMapping("/admin/sections/update")
    public String updateSingleSection(@RequestParam Long semesterId,
                                      @RequestParam(defaultValue = "A") String name,
                                      @RequestParam(defaultValue = "60") int capacity,
                                      RedirectAttributes ra) {
        try {
            academicService.updateSingleSection(semesterId, name, capacity);
            ra.addFlashAttribute("toastSuccess", "Semester section updated (1 section per semester).");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/courses";
    }

    // --- Subjects ---
    @GetMapping("/admin/subjects")
    public String subjectsPage(@RequestParam(required = false) Long courseId,
                               @RequestParam(required = false) Long semesterId,
                               @RequestParam(required = false) String keyword,
                               Model model) {
        if (courseId != null && semesterId != null) {
            var sem = academicService.getSemester(semesterId);
            if (!sem.getCourse().getId().equals(courseId)) {
                semesterId = null;
            }
        }
        model.addAttribute("pageTitle", "Subject Management");
        model.addAttribute("activeMenu", "subjects");
        model.addAttribute("subjects", academicService.searchSubjects(courseId, semesterId, keyword));
        model.addAttribute("courses", academicService.findAllCourses());
        model.addAttribute("semesters", academicService.findSemestersFiltered(null, courseId));
        model.addAttribute("subjectTypes", SubjectType.values());
        model.addAttribute("selectedCourseId", courseId);
        model.addAttribute("selectedSemesterId", semesterId);
        model.addAttribute("keyword", keyword);
        return "admin/subjects";
    }

    @PostMapping("/admin/subjects/save")
    public String saveSubject(@RequestParam(required = false) Long id,
                              @RequestParam String code,
                              @RequestParam String name,
                              @RequestParam Long courseId,
                              @RequestParam Long semesterId,
                              @RequestParam(defaultValue = "4") int credits,
                              @RequestParam(defaultValue = "THEORY") SubjectType subjectType,
                              @RequestParam(defaultValue = "20") int maxInternalMarks,
                              @RequestParam(defaultValue = "20") int maxPracticalMarks,
                              @RequestParam(defaultValue = "10") int maxAssignmentMarks,
                              @RequestParam(defaultValue = "50") int maxExamMarks,
                              @RequestParam(defaultValue = "true") boolean active,
                              RedirectAttributes ra) {
        try {
            var subject = academicService.saveSubject(id, code, name, courseId, semesterId, credits, subjectType,
                    maxInternalMarks, maxPracticalMarks, maxAssignmentMarks, maxExamMarks, active);
            mappingService.syncSemesterStudentsToSubject(subject.getId());
            ra.addFlashAttribute("toastSuccess", "Subject saved & students synced.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/subjects";
    }

    // --- Teacher-Subject Assignments ---
    @GetMapping("/admin/assignments-mapping")
    public String teacherSubjectMappingsPage(Model model) {
        model.addAttribute("pageTitle", "Faculty Subject Assignments");
        model.addAttribute("activeMenu", "mappings");
        model.addAttribute("mappings", mappingService.findAllActiveMappings());
        model.addAttribute("teachers", teacherService.findAllActive());
        model.addAttribute("semesters", academicService.findAllSemesters());
        model.addAttribute("subjects", academicService.findAllSubjects());
        model.addAttribute("sections", academicService.findAllSections());
        return "admin/assignments-mapping";
    }

    @PostMapping("/admin/assignments-mapping/assign")
    public String assignTeacher(@RequestParam Long teacherId,
                                @RequestParam Long subjectId,
                                @RequestParam Long sectionId,
                                @RequestParam(defaultValue = "2026-2027") String academicYear,
                                RedirectAttributes ra) {
        try {
            mappingService.assignTeacherToSubject(teacherId, subjectId, sectionId, academicYear);
            ra.addFlashAttribute("toastSuccess", "Teacher assigned to subject & section.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/assignments-mapping";
    }

    @PostMapping("/admin/assignments-mapping/{id}/remove")
    public String removeTeacherAssignment(@PathVariable Long id, RedirectAttributes ra) {
        mappingService.removeTeacherAssignment(id);
        ra.addFlashAttribute("toastSuccess", "Assignment removed.");
        return "redirect:/admin/assignments-mapping";
    }

    // --- Cascading Dropdown APIs ---
    @GetMapping("/api/academic/courses")
    @ResponseBody
    public List<Map<String, Object>> getCoursesByDept(@RequestParam(required = false) Long departmentId) {
        return academicService.findCoursesByDepartment(departmentId).stream()
                .map(c -> Map.<String, Object>of(
                        "id", c.getId(),
                        "code", c.getCode(),
                        "name", c.getName(),
                        "departmentId", c.getDepartment().getId()))
                .toList();
    }

    @GetMapping("/api/academic/semesters")
    @ResponseBody
    public List<Map<String, Object>> getSemestersByCourse(@RequestParam(required = false) Long departmentId,
                                                          @RequestParam(required = false) Long courseId) {
        return academicService.findSemestersFiltered(departmentId, courseId).stream()
                .map(s -> Map.<String, Object>of(
                        "id", s.getId(),
                        "number", s.getSemesterNumber(),
                        "name", s.getName(),
                        "courseId", s.getCourse().getId(),
                        "courseCode", s.getCourse().getCode()))
                .toList();
    }

    @GetMapping("/api/academic/sections")
    @ResponseBody
    public List<Map<String, Object>> getSectionsBySemester(@RequestParam(required = false) Long departmentId,
                                                           @RequestParam(required = false) Long courseId,
                                                           @RequestParam(required = false) Long semesterId) {
        return academicService.findSectionsFiltered(departmentId, courseId, semesterId).stream()
                .map(sec -> Map.<String, Object>of(
                        "id", sec.getId(),
                        "name", sec.getName(),
                        "capacity", sec.getCapacity(),
                        "semesterId", sec.getSemester().getId(),
                        "courseCode", sec.getSemester().getCourse().getCode(),
                        "semesterName", sec.getSemester().getName()))
                .toList();
    }

    @GetMapping("/api/academic/subjects")
    @ResponseBody
    public List<Map<String, Object>> getSubjectsByFilter(@RequestParam(required = false) Long departmentId,
                                                         @RequestParam(required = false) Long courseId,
                                                         @RequestParam(required = false) Long semesterId) {
        return academicService.searchSubjectsFiltered(departmentId, courseId, semesterId, null).stream()
                .map(s -> Map.<String, Object>of(
                        "id", s.getId(),
                        "code", s.getCode(),
                        "name", s.getName(),
                        "courseCode", s.getCourse().getCode(),
                        "semesterId", s.getSemester().getId(),
                        "semesterNumber", s.getSemester().getSemesterNumber(),
                        "semesterName", s.getSemester().getName()
                ))
                .toList();
    }
}
