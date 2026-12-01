package com.campusflow.erp.controller;

import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.Subject;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.TeacherAttendance;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.entity.enums.TeacherAttendanceStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AttendanceService;
import com.campusflow.erp.service.StudentService;
import com.campusflow.erp.service.TeacherAttendanceService;
import com.campusflow.erp.service.TeacherService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AdminAttendanceController {

    private final AttendanceService attendanceService;
    private final AcademicService academicService;
    private final StudentService studentService;
    private final TeacherAttendanceService teacherAttendanceService;
    private final TeacherService teacherService;
    private final SecurityHelper securityHelper;

    public AdminAttendanceController(AttendanceService attendanceService,
                                     AcademicService academicService,
                                     StudentService studentService,
                                     TeacherAttendanceService teacherAttendanceService,
                                     TeacherService teacherService,
                                     SecurityHelper securityHelper) {
        this.attendanceService = attendanceService;
        this.academicService = academicService;
        this.studentService = studentService;
        this.teacherAttendanceService = teacherAttendanceService;
        this.teacherService = teacherService;
        this.securityHelper = securityHelper;
    }

    // --- STUDENT ATTENDANCE: LEVEL 1 (Per-Student Overall Percentage) ---
    @GetMapping("/admin/attendance")
    public String viewAttendance(@RequestParam(required = false) Long departmentId,
                                 @RequestParam(required = false) Long semesterId,
                                 @RequestParam(required = false) Long subjectId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @RequestParam(required = false) String keyword,
                                 Model model) {
        if (departmentId != null && semesterId != null) {
            var sem = academicService.getSemester(semesterId);
            if (!sem.getCourse().getDepartment().getId().equals(departmentId)) {
                semesterId = null;
                subjectId = null;
            }
        }
        model.addAttribute("pageTitle", "Student Attendance Overview");
        model.addAttribute("activeMenu", "attendance");
        model.addAttribute("studentSummaries",
                attendanceService.getStudentAttendanceOverview(departmentId, semesterId, subjectId, date, keyword));
        model.addAttribute("globalRate", attendanceService.getGlobalAttendanceRate());
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("semesters", academicService.findSemestersFiltered(departmentId, null));
        model.addAttribute("subjects", academicService.searchSubjectsFiltered(departmentId, null, semesterId, null));
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("semesterId", semesterId);
        model.addAttribute("subjectId", subjectId);
        model.addAttribute("date", date);
        model.addAttribute("keyword", keyword);
        return "admin/attendance";
    }

    // --- STUDENT ATTENDANCE: LEVEL 2 (Subject-Wise % for Selected Student) ---
    @GetMapping("/admin/attendance/student/{studentId}")
    public String viewStudentSubjectAttendance(@PathVariable Long studentId, Model model) {
        Student student = studentService.getStudent(studentId);
        model.addAttribute("pageTitle", "Student Subject-Wise Attendance");
        model.addAttribute("activeMenu", "attendance");
        model.addAttribute("student", student);
        model.addAttribute("overallPercentage", attendanceService.getOverallPercentage(studentId));
        model.addAttribute("minimumPercentage", attendanceService.getMinimumPercentage());
        model.addAttribute("subjectSummaries", attendanceService.getStudentSubjectWiseSummary(studentId));
        return "admin/attendance-student";
    }

    // --- STUDENT ATTENDANCE: LEVEL 3 (Date-Wise Present/Absent for Selected Student & Subject) ---
    @GetMapping("/admin/attendance/student/{studentId}/subject/{subjectId}")
    public String viewStudentSubjectDates(@PathVariable Long studentId,
                                          @PathVariable Long subjectId,
                                          @RequestParam(required = false) AttendanceStatus status,
                                          Model model) {
        Student student = studentService.getStudent(studentId);
        Subject subject = academicService.getSubject(subjectId);
        var records = attendanceService.getStudentSubjectHistory(studentId, subjectId, null);
        long presentCount = records.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT).count();
        long absentCount = records.size() - presentCount;
        double pct = records.isEmpty() ? 0.0 : Math.round((presentCount * 1000.0 / records.size())) / 10.0;

        var filteredRecords = status != null
                ? records.stream().filter(a -> a.getStatus() == status).toList()
                : records;

        model.addAttribute("pageTitle", "Subject Attendance History");
        model.addAttribute("activeMenu", "attendance");
        model.addAttribute("student", student);
        model.addAttribute("subject", subject);
        model.addAttribute("records", filteredRecords);
        model.addAttribute("totalCount", records.size());
        model.addAttribute("presentCount", presentCount);
        model.addAttribute("absentCount", absentCount);
        model.addAttribute("percentage", pct);
        model.addAttribute("filterStatus", status);
        model.addAttribute("statuses", AttendanceStatus.values());
        return "admin/attendance-student-subject";
    }

    // --- TEACHER ATTENDANCE: LEVEL 1 (Per-Teacher Overall % + Daily Marking Sheet) ---
    @GetMapping("/admin/teacher-attendance")
    public String teacherAttendancePage(@RequestParam(required = false) Long departmentId,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                        @RequestParam(required = false) TeacherAttendanceStatus status,
                                        @RequestParam(required = false) String keyword,
                                        Model model) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now();
        List<Teacher> teachers = teacherService.searchTeachers(departmentId, RecordStatus.ACTIVE, keyword, Pageable.unpaged())
                .getContent();
        Map<Long, TeacherAttendance> dailyMap = teacherAttendanceService.getDailySheetMap(targetDate);
        var teacherSummaries = teacherAttendanceService.getTeacherAttendanceOverview(departmentId, targetDate, keyword);

        long presentCount = dailyMap.values().stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.PRESENT).count();
        long halfDayCount = dailyMap.values().stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.HALF_DAY).count();
        long leaveCount = dailyMap.values().stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.ON_LEAVE).count();
        long absentCount = dailyMap.values().stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.ABSENT).count();

        model.addAttribute("pageTitle", "Teacher Attendance Overview");
        model.addAttribute("activeMenu", "teacher-attendance");
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("statuses", TeacherAttendanceStatus.values());
        model.addAttribute("teachers", teachers);
        model.addAttribute("dailyMap", dailyMap);
        model.addAttribute("teacherSummaries", teacherSummaries);
        model.addAttribute("selectedDate", targetDate);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("filterStatus", status);
        model.addAttribute("keyword", keyword);
        model.addAttribute("presentCount", presentCount);
        model.addAttribute("halfDayCount", halfDayCount);
        model.addAttribute("leaveCount", leaveCount);
        model.addAttribute("absentCount", absentCount);
        return "admin/teacher-attendance";
    }

    // --- TEACHER ATTENDANCE: LEVEL 2 (Selected Teacher Date-Wise History + Taught Subjects %) ---
    @GetMapping("/admin/teacher-attendance/teacher/{teacherId}")
    public String viewTeacherAttendanceDetail(@PathVariable Long teacherId,
                                              @RequestParam(required = false) TeacherAttendanceStatus status,
                                              Model model) {
        Teacher teacher = teacherService.getTeacher(teacherId);
        model.addAttribute("pageTitle", "Teacher Attendance Details");
        model.addAttribute("activeMenu", "teacher-attendance");
        model.addAttribute("teacher", teacher);
        model.addAttribute("summary", teacherAttendanceService.getTeacherSummary(teacherId));
        model.addAttribute("history", teacherAttendanceService.filterRecords(null, teacherId, null, status));
        model.addAttribute("subjectSummaries", attendanceService.getTeacherTaughtSubjectSummaries(teacherId));
        model.addAttribute("filterStatus", status);
        model.addAttribute("statuses", TeacherAttendanceStatus.values());
        return "admin/teacher-attendance-detail";
    }

    // --- TEACHER ATTENDANCE: LEVEL 3 (Date-Wise Subject Attendance Taken by Selected Teacher) ---
    @GetMapping("/admin/teacher-attendance/teacher/{teacherId}/subject/{subjectId}")
    public String viewTeacherSubjectAttendanceDates(@PathVariable Long teacherId,
                                                    @PathVariable Long subjectId,
                                                    Model model) {
        Teacher teacher = teacherService.getTeacher(teacherId);
        Subject subject = academicService.getSubject(subjectId);
        var records = attendanceService.getTeacherSubjectDateHistory(teacherId, subjectId);
        model.addAttribute("pageTitle", "Teacher Subject Attendance Log");
        model.addAttribute("activeMenu", "teacher-attendance");
        model.addAttribute("teacher", teacher);
        model.addAttribute("subject", subject);
        model.addAttribute("records", records);
        return "admin/teacher-attendance-subject";
    }

    @PostMapping("/admin/teacher-attendance/submit")
    public String submitTeacherAttendance(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate attendanceDate,
                                          @RequestParam(required = false) Long departmentId,
                                          HttpServletRequest request,
                                          RedirectAttributes ra) {
        List<Teacher> teachers = teacherService.searchTeachers(departmentId, RecordStatus.ACTIVE, null, Pageable.unpaged())
                .getContent();
        Map<Long, TeacherAttendanceStatus> statusMap = new LinkedHashMap<>();
        Map<Long, String> remarksMap = new LinkedHashMap<>();

        for (Teacher t : teachers) {
            String raw = request.getParameter("status_" + t.getId());
            if (raw != null && !raw.isBlank()) {
                statusMap.put(t.getId(), TeacherAttendanceStatus.valueOf(raw.trim().toUpperCase()));
                remarksMap.put(t.getId(), request.getParameter("remarks_" + t.getId()));
            }
        }

        try {
            teacherAttendanceService.submitByAdmin(securityHelper.requireCurrentUser(), attendanceDate, statusMap, remarksMap);
            ra.addFlashAttribute("toastSuccess", "Teacher attendance saved for " + attendanceDate + ".");
        } catch (BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        String deptQuery = departmentId != null ? ("&departmentId=" + departmentId) : "";
        return "redirect:/admin/teacher-attendance?date=" + attendanceDate + deptQuery;
    }
}
