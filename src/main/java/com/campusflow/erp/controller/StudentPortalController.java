package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Assignment;
import com.campusflow.erp.entity.AssignmentSubmission;
import com.campusflow.erp.entity.ExamSchedule;
import com.campusflow.erp.entity.Examination;
import com.campusflow.erp.entity.Marks;
import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.enums.ExamStatus;
import com.campusflow.erp.entity.enums.MaterialCategory;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.FileStorageException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.AttendanceRepository;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AssignmentMappingService;
import com.campusflow.erp.service.AssignmentService;
import com.campusflow.erp.service.AttendanceService;
import com.campusflow.erp.service.ExaminationService;
import com.campusflow.erp.service.FileStorageService;
import com.campusflow.erp.service.MarksService;
import com.campusflow.erp.service.NoticeService;
import com.campusflow.erp.service.StudentService;
import com.campusflow.erp.service.StudyMaterialService;
import com.campusflow.erp.service.TimetableService;
import com.campusflow.erp.util.PdfGeneratorUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/student")
public class StudentPortalController {

    private final SecurityHelper securityHelper;
    private final StudentService studentService;
    private final AssignmentMappingService mappingService;
    private final TimetableService timetableService;
    private final AttendanceService attendanceService;
    private final AttendanceRepository attendanceRepository;
    private final ExaminationService examinationService;
    private final MarksService marksService;
    private final StudyMaterialService materialService;
    private final AssignmentService assignmentService;
    private final NoticeService noticeService;
    private final AcademicService academicService;
    private final FileStorageService fileStorageService;

    public StudentPortalController(SecurityHelper securityHelper,
                                   StudentService studentService,
                                   AssignmentMappingService mappingService,
                                   TimetableService timetableService,
                                   AttendanceService attendanceService,
                                   AttendanceRepository attendanceRepository,
                                   ExaminationService examinationService,
                                   MarksService marksService,
                                   StudyMaterialService materialService,
                                   AssignmentService assignmentService,
                                   NoticeService noticeService,
                                   AcademicService academicService,
                                   FileStorageService fileStorageService) {
        this.securityHelper = securityHelper;
        this.studentService = studentService;
        this.mappingService = mappingService;
        this.timetableService = timetableService;
        this.attendanceService = attendanceService;
        this.attendanceRepository = attendanceRepository;
        this.examinationService = examinationService;
        this.marksService = marksService;
        this.materialService = materialService;
        this.assignmentService = assignmentService;
        this.noticeService = noticeService;
        this.academicService = academicService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/id-card")
    public ResponseEntity<byte[]> downloadOwnIdCard() {
        Student student = currentStudent();
        byte[] photoBytes = fileStorageService.loadBytesIfPresent(student.getUser().getProfileImage());
        byte[] pdfBytes = PdfGeneratorUtil.generateStudentIdCard(student, photoBytes);
        String safeCode = student.getRollNumber().replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=student-id-" + safeCode + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @GetMapping("/profile")
    public String myProfile(Model model) {
        Student student = currentStudent();
        model.addAttribute("pageTitle", "My Profile");
        model.addAttribute("activeMenu", "profile");
        model.addAttribute("student", student);
        return "student/profile";
    }

    @PostMapping("/profile")
    public String updateOwnProfile(@RequestParam(required = false) String phone,
                                   @RequestParam(required = false) String alternatePhone,
                                   @RequestParam(required = false) String address,
                                   @RequestParam(required = false) String city,
                                   @RequestParam(required = false) String state,
                                   @RequestParam(required = false) String pincode,
                                   @RequestParam(required = false) String guardianName,
                                   @RequestParam(required = false) String guardianPhone,
                                   @RequestParam(value = "profilePicture", required = false) MultipartFile profilePicture,
                                   RedirectAttributes ra) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        try {
            studentService.updateOwnPersonalInfo(user.getId(), phone, alternatePhone, address, city, state,
                    pincode, guardianName, guardianPhone, profilePicture);
            ra.addFlashAttribute("toastSuccess", "Personal contact details updated.");
        } catch (BusinessValidationException | FileStorageException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/student/profile";
    }

    @GetMapping("/subjects")
    public String mySubjects(@RequestParam(required = false) Long semesterId, Model model) {
        Student student = currentStudent();
        model.addAttribute("pageTitle", "My Subjects & Engineering Curriculum");
        model.addAttribute("activeMenu", "subjects");
        model.addAttribute("student", student);
        model.addAttribute("enrollments", mappingService.findSubjectsForStudent(student.getId()));
        model.addAttribute("courseSemesters", academicService.findSemestersByCourse(student.getCourse().getId()));
        model.addAttribute("selectedSemesterId", semesterId);
        model.addAttribute("curriculumSubjects", semesterId != null
                ? academicService.searchSubjects(student.getCourse().getId(), semesterId, null)
                : academicService.findSubjectsByCourse(student.getCourse().getId()));
        return "student/subjects";
    }

    @GetMapping("/timetable")
    public String myTimetable(Model model) {
        Student student = currentStudent();
        model.addAttribute("pageTitle", "Class Timetable");
        model.addAttribute("activeMenu", "timetable");
        model.addAttribute("student", student);
        model.addAttribute("entries", timetableService.getSectionTimetable(student.getSection().getId()));
        return "student/timetable";
    }

    @GetMapping("/attendance")
    public String myAttendance(@RequestParam(required = false) Long subjectId, Model model) {
        Student student = currentStudent();
        long total = attendanceRepository.countByStudentId(student.getId());
        long present = attendanceRepository.countByStudentIdAndStatus(student.getId(), com.campusflow.erp.entity.enums.AttendanceStatus.PRESENT);
        double overallPct = attendanceService.getOverallPercentage(student.getId());
        double minPct = attendanceService.getMinimumPercentage();

        model.addAttribute("pageTitle", "My Attendance");
        model.addAttribute("activeMenu", "attendance");
        model.addAttribute("totalClasses", total);
        model.addAttribute("presentClasses", present);
        model.addAttribute("absentClasses", total - present);
        model.addAttribute("overallPercentage", overallPct);
        model.addAttribute("minimumPercentage", minPct);
        model.addAttribute("lowAttendanceWarning", total > 0 && overallPct < minPct);
        model.addAttribute("subjectSummaries", attendanceService.getStudentSubjectWiseSummary(student.getId()));
        model.addAttribute("selectedSubjectId", subjectId);
        model.addAttribute("selectedSubject", subjectId != null ? academicService.getSubject(subjectId) : null);
        model.addAttribute("recentRecords", subjectId != null
                ? attendanceService.getStudentSubjectHistory(student.getId(), subjectId, null)
                : attendanceRepository.findByStudentIdOrderByAttendanceDateDesc(student.getId()));
        return "student/attendance";
    }

    @GetMapping("/exams")
    public String examDateSheet(Model model) {
        Student student = currentStudent();
        List<Examination> exams = examinationService.getExaminationsForStudent(student).stream()
                .filter(e -> e.getStatus() != ExamStatus.DRAFT)
                .toList();
        Map<Long, List<ExamSchedule>> schedulesByExam = new LinkedHashMap<>();
        for (Examination ex : exams) {
            schedulesByExam.put(ex.getId(), examinationService.getSchedules(ex.getId()));
        }
        model.addAttribute("pageTitle", "Examination Date Sheet");
        model.addAttribute("activeMenu", "exams");
        model.addAttribute("exams", exams);
        model.addAttribute("schedulesByExam", schedulesByExam);
        return "student/exams";
    }

    @GetMapping("/results")
    public String myResults(Model model) {
        Student student = currentStudent();
        List<Marks> published = marksService.getPublishedResultsForStudent(student.getId());
        Map<Examination, List<Marks>> groupedResults = published.stream()
                .collect(Collectors.groupingBy(Marks::getExamination, LinkedHashMap::new, Collectors.toList()));

        model.addAttribute("pageTitle", "My Examination Results");
        model.addAttribute("activeMenu", "results");
        model.addAttribute("student", student);
        model.addAttribute("groupedResults", groupedResults);
        return "student/results";
    }

    @GetMapping("/results/{examId}/pdf")
    public ResponseEntity<byte[]> downloadMarksheetPdf(@PathVariable Long examId) {
        Student student = currentStudent();
        Examination exam = examinationService.getExamination(examId);
        List<Marks> published = marksService.getPublishedResultsForStudentAndExam(student.getId(), examId);
        if (published.isEmpty()) {
            throw new ResourceNotFoundException("No published marksheet available for this examination.");
        }
        byte[] pdfBytes = PdfGeneratorUtil.generateStudentMarksheet(student, exam, published);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=marksheet-" + student.getRollNumber() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    @GetMapping("/materials")
    public String studyMaterials(@RequestParam(required = false) Long subjectId,
                                 @RequestParam(required = false) Long semesterId,
                                 @RequestParam(required = false) MaterialCategory category,
                                 @RequestParam(required = false) String keyword,
                                 Model model) {
        Student student = currentStudent();
        model.addAttribute("pageTitle", "Study Materials");
        model.addAttribute("activeMenu", "materials");
        model.addAttribute("materials", materialService.findForStudent(
                student, subjectId, semesterId, category, keyword));
        model.addAttribute("courseSubjects", semesterId != null
                ? academicService.searchSubjects(student.getCourse().getId(), semesterId, null)
                : academicService.findSubjectsByCourse(student.getCourse().getId()));
        model.addAttribute("courseSemesters", academicService.findSemestersByCourse(student.getCourse().getId()));
        model.addAttribute("categories", MaterialCategory.values());
        model.addAttribute("selectedSubjectId", subjectId);
        model.addAttribute("selectedSemesterId", semesterId);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("keyword", keyword);
        return "student/materials";
    }

    @GetMapping("/assignments")
    public String myAssignments(Model model) {
        Student student = currentStudent();
        List<Assignment> assignments = assignmentService.findForStudent(student);
        Map<Long, AssignmentSubmission> submissionMap = new HashMap<>();
        for (Assignment a : assignments) {
            assignmentService.findStudentSubmission(a.getId(), student.getId())
                    .ifPresent(sub -> submissionMap.put(a.getId(), sub));
        }
        model.addAttribute("pageTitle", "My Assignments");
        model.addAttribute("activeMenu", "assignments");
        model.addAttribute("assignmentsList", assignments);
        model.addAttribute("submissionMap", submissionMap);
        return "student/assignments";
    }

    @PostMapping("/assignments/{id}/submit")
    public String submitAssignment(@PathVariable Long id,
                                   @RequestParam(required = false) String submissionText,
                                   @RequestParam(value = "file", required = false) MultipartFile file,
                                   RedirectAttributes ra) {
        Student student = currentStudent();
        try {
            assignmentService.submitAssignment(id, student, submissionText, file);
            ra.addFlashAttribute("toastSuccess", "Assignment submitted successfully.");
        } catch (BusinessValidationException | FileStorageException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/student/assignments";
    }

    @GetMapping("/notices")
    public String myNotices(Model model) {
        Student student = currentStudent();
        model.addAttribute("pageTitle", "Campus Notices");
        model.addAttribute("activeMenu", "notices");
        model.addAttribute("notices", noticeService.findRelevantForStudent(student));
        return "shared/notices-feed";
    }

    private Student currentStudent() {
        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        return studentService.getStudentByUserId(principal.getId());
    }
}
