package com.campusflow.erp.controller;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AssignmentMappingService;
import com.campusflow.erp.service.FileStorageService;
import com.campusflow.erp.service.StudentService;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/students")
public class AdminStudentController {

    private final StudentService studentService;
    private final AcademicService academicService;
    private final AssignmentMappingService mappingService;
    private final FileStorageService fileStorageService;

    public AdminStudentController(StudentService studentService,
                                  AcademicService academicService,
                                  AssignmentMappingService mappingService,
                                  FileStorageService fileStorageService) {
        this.studentService = studentService;
        this.academicService = academicService;
        this.mappingService = mappingService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public String listStudents(@RequestParam(required = false) Long departmentId,
                               @RequestParam(required = false) Long courseId,
                               @RequestParam(required = false) Long semesterId,
                               @RequestParam(required = false) Long sectionId,
                               @RequestParam(required = false) RecordStatus status,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "0") int page,
                               Model model) {
        if (departmentId != null && courseId != null) {
            if (!academicService.getCourse(courseId).getDepartment().getId().equals(departmentId)) {
                courseId = null;
                semesterId = null;
                sectionId = null;
            }
        }
        if (semesterId != null) {
            var sem = academicService.getSemester(semesterId);
            if ((courseId != null && !sem.getCourse().getId().equals(courseId))
                    || (departmentId != null && !sem.getCourse().getDepartment().getId().equals(departmentId))) {
                semesterId = null;
                sectionId = null;
            }
        }

        model.addAttribute("pageTitle", "Student Management");
        model.addAttribute("activeMenu", "students");
        var studentsPage = studentService.searchStudents(
                departmentId, courseId, semesterId, sectionId, status, keyword,
                PageRequest.of(page, 12, Sort.by("rollNumber").ascending()));

        model.addAttribute("studentsPage", studentsPage);
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("courses", academicService.findCoursesByDepartment(departmentId));
        model.addAttribute("semesters", academicService.findSemestersFiltered(departmentId, courseId));
        model.addAttribute("sections", academicService.findSectionsFiltered(departmentId, courseId, semesterId));
        model.addAttribute("statuses", RecordStatus.values());
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("courseId", courseId);
        model.addAttribute("semesterId", semesterId);
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        return "admin/students";
    }

    @GetMapping("/new")
    public String newStudentForm(Model model) {
        model.addAttribute("pageTitle", "Add Student");
        model.addAttribute("activeMenu", "students");
        model.addAttribute("studentForm", new StudentFormDto());
        populateDropdowns(model, null, null, null);
        return "admin/student-form";
    }

    @GetMapping("/{id}/edit")
    public String editStudentForm(@PathVariable Long id, Model model) {
        Student s = studentService.getStudent(id);
        StudentFormDto dto = toDto(s);
        model.addAttribute("pageTitle", "Edit Student");
        model.addAttribute("activeMenu", "students");
        model.addAttribute("studentForm", dto);
        populateDropdowns(model, dto.getDepartmentId(), dto.getCourseId(), dto.getSemesterId());
        return "admin/student-form";
    }

    @PostMapping("/save")
    public String saveStudent(@Valid @ModelAttribute("studentForm") StudentFormDto dto,
                              BindingResult result,
                              @RequestParam(value = "profilePicture", required = false) MultipartFile profilePicture,
                              Model model,
                              RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("errorMessage", result.getAllErrors().get(0).getDefaultMessage());
            model.addAttribute("pageTitle", dto.getId() == null ? "Add Student" : "Edit Student");
            model.addAttribute("activeMenu", "students");
            populateDropdowns(model, dto.getDepartmentId(), dto.getCourseId(), dto.getSemesterId());
            return "admin/student-form";
        }
        try {
            if (dto.getId() == null) {
                Student created = studentService.createStudent(dto, profilePicture);
                String pwdNote = created.getUser().isPasswordSetupRequired()
                        ? " Student must create their password on first login."
                        : "";
                ra.addFlashAttribute("toastSuccess", "Student registered! Login ID: " + created.getUser().getUsername()
                        + " (Roll: " + created.getRollNumber() + ")." + pwdNote);
            } else {
                studentService.updateStudent(dto.getId(), dto, profilePicture);
                ra.addFlashAttribute("toastSuccess", "Student updated successfully.");
            }
            return "redirect:/admin/students";
        } catch (ConflictException | BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pageTitle", dto.getId() == null ? "Add Student" : "Edit Student");
            model.addAttribute("activeMenu", "students");
            populateDropdowns(model, dto.getDepartmentId(), dto.getCourseId(), dto.getSemesterId());
            return "admin/student-form";
        }
    }

    @GetMapping("/{id}")
    public String viewProfile(@PathVariable Long id, Model model) {
        Student student = studentService.getStudent(id);
        model.addAttribute("pageTitle", "Student Profile");
        model.addAttribute("activeMenu", "students");
        model.addAttribute("student", student);
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("enrolledSubjects", mappingService.findSubjectsForStudent(id));
        return "admin/student-profile";
    }

    @GetMapping("/{id}/id-card")
    public ResponseEntity<byte[]> downloadStudentIdCard(@PathVariable Long id) {
        Student student = studentService.getStudent(id);
        byte[] photoBytes = fileStorageService.loadBytesIfPresent(student.getUser().getProfileImage());
        byte[] pdfBytes = PdfGeneratorUtil.generateStudentIdCard(student, photoBytes);
        String safeCode = student.getRollNumber().replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=student-id-" + safeCode + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @PostMapping("/{id}/toggle")
    public String toggleStatus(@PathVariable Long id, RedirectAttributes ra) {
        studentService.toggleStudentStatus(id);
        ra.addFlashAttribute("toastSuccess", "Student account status updated.");
        return "redirect:/admin/students";
    }

    @PostMapping("/{id}/delete")
    public String deleteStudent(@PathVariable Long id, RedirectAttributes ra) {
        studentService.deleteStudent(id);
        ra.addFlashAttribute("toastSuccess", "Student and registered login ID permanently deleted.");
        return "redirect:/admin/students";
    }

    private void populateDropdowns(Model model, Long departmentId, Long courseId, Long semesterId) {
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("courses", departmentId != null ? academicService.findCoursesByDepartment(departmentId) : List.of());
        model.addAttribute("semesters", courseId != null ? academicService.findSemestersByCourse(courseId) : List.of());
        model.addAttribute("sections", semesterId != null ? academicService.findSectionsBySemester(semesterId) : List.of());
    }

    private StudentFormDto toDto(Student s) {
        StudentFormDto dto = new StudentFormDto();
        dto.setId(s.getId());
        dto.setFullName(s.getUser().getFullName());
        dto.setUsername(s.getUser().getUsername());
        dto.setEmail(s.getUser().getEmail());
        dto.setRegistrationNumber(s.getRegistrationNumber());
        dto.setRollNumber(s.getRollNumber());
        dto.setDepartmentId(s.getDepartment().getId());
        dto.setCourseId(s.getCourse().getId());
        dto.setSemesterId(s.getSemester().getId());
        dto.setSectionId(s.getSection().getId());
        dto.setAcademicYear(s.getAcademicYear());
        dto.setAdmissionDate(s.getAdmissionDate());
        dto.setPhone(s.getPhone());
        dto.setAlternatePhone(s.getAlternatePhone());
        dto.setAddress(s.getAddress());
        dto.setCity(s.getCity());
        dto.setState(s.getState());
        dto.setPincode(s.getPincode());
        dto.setGender(s.getGender());
        dto.setDateOfBirth(s.getDateOfBirth());
        dto.setGuardianName(s.getGuardianName());
        dto.setGuardianPhone(s.getGuardianPhone());
        dto.setBloodGroup(s.getBloodGroup());
        return dto;
    }
}
