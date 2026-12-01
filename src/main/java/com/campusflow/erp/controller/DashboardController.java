package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.TeacherSubjectAssignment;
import com.campusflow.erp.entity.enums.AssignmentStatus;
import com.campusflow.erp.entity.enums.ExamStatus;
import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.repository.*;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.RoleBasedAuthSuccessHandler;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.ActivityLogService;
import com.campusflow.erp.service.AttendanceService;
import com.campusflow.erp.service.NoticeService;
import com.campusflow.erp.service.TeacherAttendanceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
public class DashboardController {

    private final SecurityHelper securityHelper;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentSubjectAssignmentRepository ssaRepository;
    private final TimetableEntryRepository timetableRepository;
    private final ExaminationRepository examinationRepository;
    private final MarksRepository marksRepository;
    private final AssignmentRepository assignmentRepository;
    private final StudyMaterialRepository materialRepository;
    private final AttendanceService attendanceService;
    private final TeacherAttendanceService teacherAttendanceService;
    private final NoticeService noticeService;
    private final ActivityLogService activityLogService;

    public DashboardController(SecurityHelper securityHelper,
                               StudentRepository studentRepository,
                               TeacherRepository teacherRepository,
                               EmployeeRepository employeeRepository,
                               DepartmentRepository departmentRepository,
                               CourseRepository courseRepository,
                               TeacherSubjectAssignmentRepository tsaRepository,
                               StudentSubjectAssignmentRepository ssaRepository,
                               TimetableEntryRepository timetableRepository,
                               ExaminationRepository examinationRepository,
                               MarksRepository marksRepository,
                               AssignmentRepository assignmentRepository,
                               StudyMaterialRepository materialRepository,
                               AttendanceService attendanceService,
                               TeacherAttendanceService teacherAttendanceService,
                               NoticeService noticeService,
                               ActivityLogService activityLogService) {
        this.securityHelper = securityHelper;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.tsaRepository = tsaRepository;
        this.ssaRepository = ssaRepository;
        this.timetableRepository = timetableRepository;
        this.examinationRepository = examinationRepository;
        this.marksRepository = marksRepository;
        this.assignmentRepository = assignmentRepository;
        this.materialRepository = materialRepository;
        this.attendanceService = attendanceService;
        this.teacherAttendanceService = teacherAttendanceService;
        this.noticeService = noticeService;
        this.activityLogService = activityLogService;
    }

    @GetMapping({"/", "/dashboard"})
    public String rootRedirect() {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        return "redirect:" + RoleBasedAuthSuccessHandler.resolveDashboardUrl(user.getRole());
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {
        model.addAttribute("pageTitle", "Admin Dashboard");
        model.addAttribute("activeMenu", "dashboard");

        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("totalStudents", studentRepository.count());
        stats.put("totalTeachers", teacherRepository.count());
        stats.put("totalEmployees", employeeRepository.count());
        stats.put("totalDepartments", departmentRepository.count());
        stats.put("totalCourses", courseRepository.count());
        stats.put("upcomingExams", examinationRepository.countByStartDateGreaterThanEqual(LocalDate.now()));
        stats.put("pendingResults", marksRepository.countByApprovalStatus(MarksApprovalStatus.SUBMITTED));
        stats.put("attendanceRate", attendanceService.getGlobalAttendanceRate());

        model.addAttribute("stats", stats);
        model.addAttribute("recentActivities", activityLogService.getRecentLogs());
        model.addAttribute("latestNotices", noticeService.findLatestForAdmin());
        model.addAttribute("upcomingExamsList", examinationRepository.findByStatusInOrderByStartDateAsc(
                List.of(ExamStatus.DRAFT, ExamStatus.SCHEDULE_PUBLISHED, ExamStatus.MARKS_ENTRY)));
        return "admin/dashboard";
    }

    @GetMapping("/teacher/dashboard")
    public String teacherDashboard(Model model) {
        model.addAttribute("pageTitle", "Teacher Dashboard");
        model.addAttribute("activeMenu", "dashboard");

        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        Teacher teacher = teacherRepository.findByUserId(principal.getId()).orElse(null);
        int assignedSubjectsCount = 0;
        int totalStudentsCount = 0;
        int todaysClassesCount = 0;
        long activeAssignmentsCount = 0;
        if (teacher != null) {
            List<TeacherSubjectAssignment> mappings = tsaRepository.findByTeacherIdAndActiveTrue(teacher.getId());
            assignedSubjectsCount = mappings.size();
            Set<Long> sectionIds = new HashSet<>();
            for (TeacherSubjectAssignment m : mappings) {
                if (sectionIds.add(m.getSection().getId())) {
                    totalStudentsCount += studentRepository.findBySectionIdOrderByRollNumberAsc(m.getSection().getId()).size();
                }
            }
            todaysClassesCount = timetableRepository
                    .findByTeacherIdAndDayOfWeekAndActiveTrueOrderByStartTimeAsc(teacher.getId(), LocalDate.now().getDayOfWeek())
                    .size();
            activeAssignmentsCount = assignmentRepository.countByTeacherIdAndStatus(teacher.getId(), AssignmentStatus.ACTIVE);
            model.addAttribute("relevantNotices", noticeService.findRelevantForTeacher(teacher));
            model.addAttribute("todaySelfAttendance",
                    teacherAttendanceService.findByTeacherAndDate(teacher.getId(), LocalDate.now()).orElse(null));
        }
        model.addAttribute("assignedSubjectsCount", assignedSubjectsCount);
        model.addAttribute("totalStudentsCount", totalStudentsCount);
        model.addAttribute("todaysClassesCount", todaysClassesCount);
        model.addAttribute("pendingAssignmentsCount", activeAssignmentsCount);
        model.addAttribute("pendingMarksCount", marksRepository.countByApprovalStatus(MarksApprovalStatus.DRAFT));
        model.addAttribute("upcomingExamsCount", examinationRepository.countByStartDateGreaterThanEqual(LocalDate.now()));
        return "teacher/dashboard";
    }

    @GetMapping("/student/dashboard")
    public String studentDashboard(Model model) {
        model.addAttribute("pageTitle", "Student Dashboard");
        model.addAttribute("activeMenu", "dashboard");

        CustomUserDetails principal = securityHelper.requireCurrentPrincipal();
        Student student = studentRepository.findByUserId(principal.getId()).orElse(null);
        int subjectsCount = student != null ? ssaRepository.findByStudentIdOrderBySubjectCodeAsc(student.getId()).size() : 0;
        double attendancePct = student != null ? attendanceService.getOverallPercentage(student.getId()) : 0.0;
        int upcomingExams = student != null ? examinationRepository.findByCourseIdAndSemesterIdOrderByStartDateDesc(
                student.getCourse().getId(), student.getSemester().getId()).stream()
                .filter(e -> e.getStatus() != ExamStatus.DRAFT).toList().size() : 0;
        int publishedResults = student != null ? marksRepository
                .findByStudentIdAndApprovalStatusOrderByExaminationStartDateDescSubjectCodeAsc(student.getId(), MarksApprovalStatus.PUBLISHED).size() : 0;
        long pendingAssignments = student != null
                ? assignmentRepository.countBySectionIdAndStatus(student.getSection().getId(), AssignmentStatus.ACTIVE) : 0;
        long materialsCount = materialRepository.count();

        if (student != null) {
            model.addAttribute("relevantNotices", noticeService.findRelevantForStudent(student));
        }

        model.addAttribute("attendancePercentage", attendancePct);
        model.addAttribute("totalSubjectsCount", subjectsCount);
        model.addAttribute("upcomingExamsCount", upcomingExams);
        model.addAttribute("pendingAssignmentsCount", pendingAssignments);
        model.addAttribute("recentMaterialsCount", materialsCount);
        model.addAttribute("latestResultsCount", publishedResults);
        return "student/dashboard";
    }
}
