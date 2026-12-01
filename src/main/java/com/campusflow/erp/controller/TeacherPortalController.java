package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Assignment;
import com.campusflow.erp.entity.Attendance;
import com.campusflow.erp.entity.Examination;
import com.campusflow.erp.entity.Marks;
import com.campusflow.erp.entity.Section;
import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.TeacherSubjectAssignment;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.MaterialCategory;
import com.campusflow.erp.entity.enums.MaterialVisibility;
import com.campusflow.erp.entity.enums.TeacherAttendanceStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.FileStorageException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.StudentRepository;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AssignmentMappingService;
import com.campusflow.erp.service.AssignmentService;
import com.campusflow.erp.service.AttendanceService;
import com.campusflow.erp.service.ExaminationService;
import com.campusflow.erp.service.FileStorageService;
import com.campusflow.erp.service.MarksService;
import com.campusflow.erp.service.NoticeService;
import com.campusflow.erp.service.StudyMaterialService;
import com.campusflow.erp.service.TeacherAttendanceService;
import com.campusflow.erp.service.TeacherService;
import com.campusflow.erp.service.TimetableService;
import com.campusflow.erp.util.PdfGeneratorUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/teacher")
public class TeacherPortalController {

    private final SecurityHelper securityHelper;
    private final TeacherService teacherService;
    private final AssignmentMappingService mappingService;
    private final StudentRepository studentRepository;
    private final TimetableService timetableService;
    private final AttendanceService attendanceService;
    private final TeacherAttendanceService teacherAttendanceService;
    private final ExaminationService examinationService;
    private final MarksService marksService;
    private final StudyMaterialService materialService;
    private final AssignmentService assignmentService;
    private final NoticeService noticeService;
    private final FileStorageService fileStorageService;

    public TeacherPortalController(SecurityHelper securityHelper,
                                   TeacherService teacherService,
                                   AssignmentMappingService mappingService,
                                   StudentRepository studentRepository,
                                   TimetableService timetableService,
                                   AttendanceService attendanceService,
                                   TeacherAttendanceService teacherAttendanceService,
                                   ExaminationService examinationService,
                                   MarksService marksService,
                                   StudyMaterialService materialService,
                                   AssignmentService assignmentService,
                                   NoticeService noticeService,
                                   FileStorageService fileStorageService) {
        this.securityHelper = securityHelper;
        this.teacherService = teacherService;
        this.mappingService = mappingService;
        this.studentRepository = studentRepository;
        this.timetableService = timetableService;
        this.attendanceService = attendanceService;
        this.teacherAttendanceService = teacherAttendanceService;
        this.examinationService = examinationService;
        this.marksService = marksService;
        this.materialService = materialService;
        this.assignmentService = assignmentService;
        this.noticeService = noticeService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/id-card")
    public ResponseEntity<byte[]> downloadOwnIdCard() {
        Teacher teacher = currentTeacher();
        byte[] photoBytes = fileStorageService.loadBytesIfPresent(teacher.getUser().getProfileImage());
        byte[] pdfBytes = PdfGeneratorUtil.generateTeacherIdCard(teacher, photoBytes);
        String safeCode = teacher.getEmployeeId().replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=teacher-id-" + safeCode + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @GetMapping("/profile")
    public String myProfile(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "My Profile");
        model.addAttribute("activeMenu", "profile");
        model.addAttribute("teacher", teacher);
        model.addAttribute("assignments", mappingService.findMappingsForTeacher(teacher.getId()));
        return "teacher/profile";
    }

    @PostMapping("/profile")
    public String updateOwnProfile(@RequestParam(required = false) String phone,
                                   @RequestParam(required = false) String address,
                                   @RequestParam(required = false) String qualification,
                                   @RequestParam(required = false) String specialization,
                                   RedirectAttributes ra) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        try {
            teacherService.updateOwnProfile(user.getId(), phone, address, qualification, specialization);
            ra.addFlashAttribute("toastSuccess", "Profile updated successfully.");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/teacher/profile";
    }

    @GetMapping("/subjects")
    public String mySubjects(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "My Assigned Subjects");
        model.addAttribute("activeMenu", "subjects");
        model.addAttribute("assignments", mappingService.findMappingsForTeacher(teacher.getId()));
        return "teacher/subjects";
    }

    @GetMapping("/classes")
    public String myClasses(Model model) {
        Teacher teacher = currentTeacher();
        List<TeacherSubjectAssignment> assignments = mappingService.findMappingsForTeacher(teacher.getId());
        Map<Long, Section> distinctSections = new LinkedHashMap<>();
        Map<Long, Long> studentCounts = new HashMap<>();
        for (TeacherSubjectAssignment a : assignments) {
            Section sec = a.getSection();
            if (distinctSections.putIfAbsent(sec.getId(), sec) == null) {
                studentCounts.put(sec.getId(), (long) studentRepository.findBySectionIdOrderByRollNumberAsc(sec.getId()).size());
            }
        }
        model.addAttribute("pageTitle", "My Assigned Classes");
        model.addAttribute("activeMenu", "classes");
        model.addAttribute("sections", distinctSections.values());
        model.addAttribute("studentCounts", studentCounts);
        return "teacher/classes";
    }

    @GetMapping("/students")
    public String myStudents(@RequestParam(required = false) Long sectionId,
                             @RequestParam(required = false) String keyword,
                             Model model) {
        Teacher teacher = currentTeacher();
        List<TeacherSubjectAssignment> assignments = mappingService.findMappingsForTeacher(teacher.getId());
        Set<Long> allowedSectionIds = assignments.stream()
                .map(a -> a.getSection().getId())
                .collect(Collectors.toSet());

        Map<Long, Section> allowedSections = new LinkedHashMap<>();
        for (TeacherSubjectAssignment a : assignments) {
            allowedSections.putIfAbsent(a.getSection().getId(), a.getSection());
        }

        List<Student> students = new ArrayList<>();
        if (sectionId != null && allowedSectionIds.contains(sectionId)) {
            students.addAll(studentRepository.findBySectionIdOrderByRollNumberAsc(sectionId));
        } else {
            for (Long secId : allowedSectionIds) {
                students.addAll(studentRepository.findBySectionIdOrderByRollNumberAsc(secId));
            }
        }

        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim().toLowerCase();
            students = students.stream()
                    .filter(s -> s.getUser().getFullName().toLowerCase().contains(kw)
                            || s.getRollNumber().toLowerCase().contains(kw)
                            || s.getRegistrationNumber().toLowerCase().contains(kw))
                    .toList();
        }

        model.addAttribute("pageTitle", "Assigned Student List");
        model.addAttribute("activeMenu", "students");
        model.addAttribute("students", students);
        model.addAttribute("allowedSections", allowedSections.values());
        model.addAttribute("selectedSectionId", sectionId);
        model.addAttribute("keyword", keyword);
        return "teacher/students";
    }

    @GetMapping("/timetable")
    public String myTimetable(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "My Teaching Timetable");
        model.addAttribute("activeMenu", "timetable");
        model.addAttribute("entries", timetableService.getTeacherTimetable(teacher.getId()));
        return "teacher/timetable";
    }

    @GetMapping("/self-attendance")
    public String mySelfAttendance(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                   Model model) {
        Teacher teacher = currentTeacher();
        LocalDate targetDate = date != null ? date : LocalDate.now();
        model.addAttribute("pageTitle", "My Attendance Slot");
        model.addAttribute("activeMenu", "self-attendance");
        model.addAttribute("teacher", teacher);
        model.addAttribute("selectedDate", targetDate);
        model.addAttribute("statuses", TeacherAttendanceStatus.values());
        model.addAttribute("todayRecord", teacherAttendanceService.findByTeacherAndDate(teacher.getId(), targetDate).orElse(null));
        model.addAttribute("summary", teacherAttendanceService.getTeacherSummary(teacher.getId()));
        model.addAttribute("history", teacherAttendanceService.getTeacherHistory(teacher.getId()));
        return "teacher/self-attendance";
    }

    @PostMapping("/self-attendance")
    public String submitOwnAttendance(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate attendanceDate,
                                      @RequestParam TeacherAttendanceStatus status,
                                      @RequestParam(required = false) String remarks,
                                      @RequestParam(defaultValue = "false") boolean fromDashboard,
                                      RedirectAttributes ra) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        try {
            teacherAttendanceService.markOwnAttendance(user.getId(), attendanceDate, status, remarks);
            ra.addFlashAttribute("toastSuccess", "Your attendance for " + attendanceDate + " marked as " + status.getLabel() + ".");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return fromDashboard ? "redirect:/teacher/dashboard" : ("redirect:/teacher/self-attendance?date=" + attendanceDate);
    }

    @GetMapping("/attendance")
    public String attendancePage(@RequestParam(required = false) Long mappingId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 Model model) {
        Teacher teacher = currentTeacher();
        List<TeacherSubjectAssignment> assignments = mappingService.findMappingsForTeacher(teacher.getId());
        LocalDate targetDate = date != null ? date : LocalDate.now();

        model.addAttribute("pageTitle", "Mark Attendance");
        model.addAttribute("activeMenu", "attendance");
        model.addAttribute("assignments", assignments);
        model.addAttribute("selectedMappingId", mappingId);
        model.addAttribute("selectedDate", targetDate);

        if (mappingId != null) {
            TeacherSubjectAssignment selected = assignments.stream()
                    .filter(a -> a.getId().equals(mappingId))
                    .findFirst()
                    .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this class/subject."));
            List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(selected.getSection().getId());
            List<Attendance> existing = attendanceService.getAttendanceSheet(
                    selected.getSection().getId(), selected.getSubject().getId(), targetDate);
            Map<Long, Attendance> existingMap = existing.stream()
                    .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a));

            model.addAttribute("selectedMapping", selected);
            model.addAttribute("students", students);
            model.addAttribute("existingMap", existingMap);
        }
        return "teacher/attendance";
    }

    @PostMapping("/attendance/submit")
    public String submitAttendance(@RequestParam Long mappingId,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate attendanceDate,
                                   HttpServletRequest request,
                                   RedirectAttributes ra) {
        Teacher teacher = currentTeacher();
        TeacherSubjectAssignment selected = mappingService.findMappingsForTeacher(teacher.getId()).stream()
                .filter(a -> a.getId().equals(mappingId))
                .findFirst()
                .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this class/subject."));

        List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(selected.getSection().getId());
        Map<Long, AttendanceStatus> statusMap = new HashMap<>();
        Map<Long, String> remarksMap = new HashMap<>();
        for (Student s : students) {
            String rawStatus = request.getParameter("status_" + s.getId());
            statusMap.put(s.getId(), "ABSENT".equalsIgnoreCase(rawStatus) ? AttendanceStatus.ABSENT : AttendanceStatus.PRESENT);
            remarksMap.put(s.getId(), request.getParameter("remarks_" + s.getId()));
        }

        try {
            attendanceService.submitAttendance(teacher.getId(), selected.getSection().getId(),
                    selected.getSubject().getId(), attendanceDate, statusMap, remarksMap);
            ra.addFlashAttribute("toastSuccess", "Attendance submitted for " + attendanceDate);
        } catch (BusinessValidationException | UnauthorizedActionException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/teacher/attendance?mappingId=" + mappingId + "&date=" + attendanceDate;
    }

    @GetMapping("/marks")
    public String marksEntryPage(@RequestParam(required = false) Long mappingId,
                                 @RequestParam(required = false) Long examId,
                                 Model model) {
        Teacher teacher = currentTeacher();
        List<TeacherSubjectAssignment> assignments = mappingService.findMappingsForTeacher(teacher.getId());
        List<Examination> exams = examinationService.findAll();

        model.addAttribute("pageTitle", "Marks Management");
        model.addAttribute("activeMenu", "marks");
        model.addAttribute("assignments", assignments);
        model.addAttribute("exams", exams);
        model.addAttribute("selectedMappingId", mappingId);
        model.addAttribute("selectedExamId", examId);

        if (mappingId != null && examId != null) {
            TeacherSubjectAssignment selected = assignments.stream()
                    .filter(a -> a.getId().equals(mappingId))
                    .findFirst()
                    .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this subject/section."));
            Examination exam = examinationService.getExamination(examId);
            List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(selected.getSection().getId());
            List<Marks> existing = marksService.getMarksForExamAndSubject(examId, selected.getSubject().getId());
            Map<Long, Marks> existingMap = existing.stream()
                    .collect(Collectors.toMap(m -> m.getStudent().getId(), m -> m));

            model.addAttribute("selectedMapping", selected);
            model.addAttribute("selectedExam", exam);
            model.addAttribute("students", students);
            model.addAttribute("existingMap", existingMap);
        }
        return "teacher/marks";
    }

    @PostMapping("/marks/save")
    public String saveMarks(@RequestParam Long mappingId,
                            @RequestParam Long examId,
                            @RequestParam(defaultValue = "false") boolean submitForApproval,
                            HttpServletRequest request,
                            RedirectAttributes ra) {
        Teacher teacher = currentTeacher();
        TeacherSubjectAssignment selected = mappingService.findMappingsForTeacher(teacher.getId()).stream()
                .filter(a -> a.getId().equals(mappingId))
                .findFirst()
                .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this subject/section."));

        List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(selected.getSection().getId());
        Map<Long, MarksService.MarksEntryInput> entries = new HashMap<>();
        for (Student s : students) {
            double internal = parseDouble(request.getParameter("internal_" + s.getId()));
            double practical = parseDouble(request.getParameter("practical_" + s.getId()));
            double assignment = parseDouble(request.getParameter("assignment_" + s.getId()));
            double examMarks = parseDouble(request.getParameter("exam_" + s.getId()));
            String remarks = request.getParameter("remarks_" + s.getId());
            entries.put(s.getId(), new MarksService.MarksEntryInput(internal, practical, assignment, examMarks, remarks));
        }

        try {
            marksService.saveOrSubmitMarks(teacher.getId(), examId, selected.getSubject().getId(),
                    selected.getSection().getId(), entries, submitForApproval);
            ra.addFlashAttribute("toastSuccess", submitForApproval ? "Marks submitted for Admin approval." : "Marks saved as draft.");
        } catch (BusinessValidationException | UnauthorizedActionException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/teacher/marks?mappingId=" + mappingId + "&examId=" + examId;
    }

    @GetMapping("/materials")
    public String myMaterials(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "Study Materials");
        model.addAttribute("activeMenu", "materials");
        model.addAttribute("materials", materialService.findUploadedByUser(teacher.getUser().getId()));
        model.addAttribute("assignments", mappingService.findMappingsForTeacher(teacher.getId()));
        model.addAttribute("categories", MaterialCategory.values());
        return "teacher/materials";
    }

    @PostMapping("/materials/upload")
    public String uploadMaterial(@RequestParam Long mappingId,
                                 @RequestParam String title,
                                 @RequestParam(required = false) String description,
                                 @RequestParam MaterialCategory category,
                                 @RequestParam(defaultValue = "SECTION_ONLY") MaterialVisibility visibility,
                                 @RequestParam("file") MultipartFile file,
                                 RedirectAttributes ra) {
        Teacher teacher = currentTeacher();
        TeacherSubjectAssignment selected = mappingService.findMappingsForTeacher(teacher.getId()).stream()
                .filter(a -> a.getId().equals(mappingId))
                .findFirst()
                .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this subject/section."));
        try {
            User uploader = teacher.getUser();
            Long sectionId = visibility == MaterialVisibility.PUBLIC_COURSE ? null : selected.getSection().getId();
            materialService.uploadMaterial(uploader, title, description, category,
                    selected.getSubject().getId(), sectionId, visibility, file);
            ra.addFlashAttribute("toastSuccess", "Study material uploaded.");
        } catch (FileStorageException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/teacher/materials";
    }

    @PostMapping("/materials/{id}/delete")
    public String deleteOwnMaterial(@PathVariable Long id, RedirectAttributes ra) {
        User actor = securityHelper.requireCurrentUser();
        materialService.deleteMaterial(id, actor);
        ra.addFlashAttribute("toastSuccess", "Study material deleted.");
        return "redirect:/teacher/materials";
    }

    @GetMapping("/assignments")
    public String myAssignments(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "Assignment Management");
        model.addAttribute("activeMenu", "assignments");
        model.addAttribute("assignmentsList", assignmentService.findByTeacher(teacher.getId()));
        model.addAttribute("mappings", mappingService.findMappingsForTeacher(teacher.getId()));
        return "teacher/assignments";
    }

    @PostMapping("/assignments/create")
    public String createAssignment(@RequestParam Long mappingId,
                                   @RequestParam String title,
                                   @RequestParam(required = false) String description,
                                   @RequestParam(defaultValue = "100") int maxMarks,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueDate,
                                   @RequestParam(value = "attachment", required = false) MultipartFile attachment,
                                   RedirectAttributes ra) {
        Teacher teacher = currentTeacher();
        TeacherSubjectAssignment selected = mappingService.findMappingsForTeacher(teacher.getId()).stream()
                .filter(a -> a.getId().equals(mappingId))
                .findFirst()
                .orElseThrow(() -> new UnauthorizedActionException("You are not assigned to this subject/section."));
        try {
            assignmentService.createAssignment(teacher.getId(), selected.getSubject().getId(),
                    selected.getSection().getId(), title, description, maxMarks, dueDate, attachment);
            ra.addFlashAttribute("toastSuccess", "Assignment published to section.");
        } catch (BusinessValidationException | FileStorageException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/teacher/assignments";
    }

    @GetMapping("/assignments/{id}/submissions")
    public String viewSubmissions(@PathVariable Long id, Model model) {
        Teacher teacher = currentTeacher();
        Assignment assignment = assignmentService.getAssignment(id);
        if (!assignment.getTeacher().getId().equals(teacher.getId())) {
            throw new UnauthorizedActionException("You cannot view submissions for another teacher's assignment.");
        }
        model.addAttribute("pageTitle", "Submissions: " + assignment.getTitle());
        model.addAttribute("activeMenu", "assignments");
        model.addAttribute("assignment", assignment);
        model.addAttribute("submissions", assignmentService.getSubmissionsForAssignment(id));
        return "teacher/assignment-submissions";
    }

    @PostMapping("/assignments/submissions/{submissionId}/evaluate")
    public String evaluateSubmission(@PathVariable Long submissionId,
                                     @RequestParam double marksObtained,
                                     @RequestParam(required = false) String feedback,
                                     RedirectAttributes ra) {
        Teacher teacher = currentTeacher();
        try {
            var evaluated = assignmentService.evaluateSubmission(submissionId, teacher, marksObtained, feedback);
            ra.addFlashAttribute("toastSuccess", "Submission evaluated.");
            return "redirect:/teacher/assignments/" + evaluated.getAssignment().getId() + "/submissions";
        } catch (BusinessValidationException | UnauthorizedActionException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
            return "redirect:/teacher/assignments";
        }
    }

    @GetMapping("/notices")
    public String notices(Model model) {
        Teacher teacher = currentTeacher();
        model.addAttribute("pageTitle", "Campus Notices");
        model.addAttribute("activeMenu", "notices");
        model.addAttribute("notices", noticeService.findRelevantForTeacher(teacher));
        return "shared/notices-feed";
    }

    private double parseDouble(String val) {
        if (val == null || val.isBlank()) return 0.0;
        return Double.parseDouble(val.trim());
    }

    private Teacher currentTeacher() {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        return teacherService.getTeacherByUserId(principal.getId());
    }
}
