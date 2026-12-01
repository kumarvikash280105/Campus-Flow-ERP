package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.repository.*;
import com.campusflow.erp.util.ExcelExportUtil;
import com.campusflow.erp.util.PdfGeneratorUtil;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportService {

    public record ReportTable(String title, List<String> headers, List<List<String>> rows) {}

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final AttendanceRepository attendanceRepository;
    private final ExaminationRepository examinationRepository;
    private final MarksRepository marksRepository;
    private final ActivityLogService activityLogService;

    public ReportService(StudentRepository studentRepository,
                         TeacherRepository teacherRepository,
                         DepartmentRepository departmentRepository,
                         CourseRepository courseRepository,
                         AttendanceRepository attendanceRepository,
                         ExaminationRepository examinationRepository,
                         MarksRepository marksRepository,
                         ActivityLogService activityLogService) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.attendanceRepository = attendanceRepository;
        this.examinationRepository = examinationRepository;
        this.marksRepository = marksRepository;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public ReportTable buildReport(String type, Long departmentId, String keyword) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim().toLowerCase();
        return switch (type == null ? "students" : type) {
            case "teachers" -> buildTeacherReport(departmentId, kw);
            case "departments" -> buildDepartmentReport();
            case "attendance" -> buildAttendanceReport(departmentId, kw);
            case "exams" -> buildExamReport();
            case "results" -> buildResultReport(kw);
            case "subject-performance" -> buildSubjectPerformanceReport();
            default -> buildStudentReport(departmentId, kw);
        };
    }

    @Transactional
    public byte[] exportExcel(String type, Long departmentId, String keyword) {
        ReportTable table = buildReport(type, departmentId, keyword);
        activityLogService.log("Exported Excel report", "Reports", OperationType.EXPORT, table.title(), null);
        return ExcelExportUtil.generateExcel(table.title(), table.headers(), table.rows());
    }

    @Transactional
    public byte[] exportPdf(String type, Long departmentId, String keyword) {
        ReportTable table = buildReport(type, departmentId, keyword);
        activityLogService.log("Exported PDF report", "Reports", OperationType.EXPORT, table.title(), null);
        return PdfGeneratorUtil.generateSimpleTableReport(table.title(), table.headers(), table.rows());
    }

    private ReportTable buildStudentReport(Long deptId, String kw) {
        List<Student> students = studentRepository.searchStudents(deptId, null, null, null, null, kw, PageRequest.of(0, 500)).getContent();
        List<String> headers = List.of("Roll No", "Reg No", "Full Name", "Department", "Course", "Semester", "Section", "Status");
        List<List<String>> rows = students.stream()
                .map(s -> List.of(
                        s.getRollNumber(),
                        s.getRegistrationNumber(),
                        s.getUser().getFullName(),
                        s.getDepartment().getCode(),
                        s.getCourse().getCode(),
                        s.getSemester().getName(),
                        s.getSection().getName(),
                        s.getStatus().name()))
                .toList();
        return new ReportTable("Student Report", headers, rows);
    }

    private ReportTable buildTeacherReport(Long deptId, String kw) {
        List<Teacher> teachers = teacherRepository.searchTeachers(deptId, null, kw, PageRequest.of(0, 500)).getContent();
        List<String> headers = List.of("Employee ID", "Full Name", "Email", "Department", "Designation", "Qualification", "Status");
        List<List<String>> rows = teachers.stream()
                .map(t -> List.of(
                        t.getEmployeeId(),
                        t.getUser().getFullName(),
                        t.getUser().getEmail(),
                        t.getDepartment().getCode(),
                        t.getDesignation(),
                        t.getQualification() != null ? t.getQualification() : "-",
                        t.getStatus().name()))
                .toList();
        return new ReportTable("Teacher Report", headers, rows);
    }

    private ReportTable buildDepartmentReport() {
        List<Department> depts = departmentRepository.findAllByOrderByNameAsc();
        List<String> headers = List.of("Code", "Department Name", "Courses", "Teachers", "Students", "Status");
        List<List<String>> rows = depts.stream()
                .map(d -> List.of(
                        d.getCode(),
                        d.getName(),
                        String.valueOf(courseRepository.countByDepartmentId(d.getId())),
                        String.valueOf(teacherRepository.countByDepartmentId(d.getId())),
                        String.valueOf(studentRepository.countByDepartmentId(d.getId())),
                        d.isActive() ? "Active" : "Inactive"))
                .toList();
        return new ReportTable("Department Report", headers, rows);
    }

    private ReportTable buildAttendanceReport(Long deptId, String kw) {
        List<Attendance> records = attendanceRepository.filterAttendance(deptId, null, null, null);
        List<String> headers = List.of("Date", "Roll No", "Student", "Subject", "Section", "Status");
        List<List<String>> rows = records.stream()
                .filter(a -> kw == null || a.getStudent().getUser().getFullName().toLowerCase().contains(kw)
                        || a.getStudent().getRollNumber().toLowerCase().contains(kw)
                        || a.getSubject().getCode().toLowerCase().contains(kw))
                .limit(500)
                .map(a -> List.of(
                        a.getAttendanceDate().toString(),
                        a.getStudent().getRollNumber(),
                        a.getStudent().getUser().getFullName(),
                        a.getSubject().getCode(),
                        a.getSection().getName(),
                        a.getStatus().name()))
                .toList();
        return new ReportTable("Attendance Report", headers, rows);
    }

    private ReportTable buildExamReport() {
        List<Examination> exams = examinationRepository.findAllByOrderByStartDateDesc();
        List<String> headers = List.of("Examination", "Type", "Course", "Semester", "Start Date", "End Date", "Status");
        List<List<String>> rows = exams.stream()
                .map(e -> List.of(
                        e.getName(),
                        e.getExamType().getLabel(),
                        e.getCourse().getCode(),
                        e.getSemester().getName(),
                        e.getStartDate().toString(),
                        e.getEndDate().toString(),
                        e.getStatus().name()))
                .toList();
        return new ReportTable("Examination Report", headers, rows);
    }

    private ReportTable buildResultReport(String kw) {
        List<Marks> marks = marksRepository.filterMarks(null, MarksApprovalStatus.PUBLISHED);
        List<String> headers = List.of("Exam", "Roll No", "Student", "Subject", "Total", "Percentage", "Grade", "Result");
        List<List<String>> rows = marks.stream()
                .filter(m -> kw == null || m.getStudent().getUser().getFullName().toLowerCase().contains(kw)
                        || m.getStudent().getRollNumber().toLowerCase().contains(kw)
                        || m.getSubject().getCode().toLowerCase().contains(kw))
                .map(m -> List.of(
                        m.getExamination().getName(),
                        m.getStudent().getRollNumber(),
                        m.getStudent().getUser().getFullName(),
                        m.getSubject().getCode(),
                        m.getTotalMarks() + "/" + m.getMaxTotalMarks(),
                        m.getPercentage() + "%",
                        m.getGrade(),
                        m.getResultStatus().name()))
                .toList();
        return new ReportTable("Published Result Report", headers, rows);
    }

    private ReportTable buildSubjectPerformanceReport() {
        List<Marks> marks = marksRepository.filterMarks(null, MarksApprovalStatus.PUBLISHED);
        Map<String, List<Marks>> bySubject = marks.stream()
                .collect(Collectors.groupingBy(m -> m.getSubject().getCode() + " - " + m.getSubject().getName(),
                        LinkedHashMap::new, Collectors.toList()));
        List<String> headers = List.of("Subject", "Students Evaluated", "Average %", "Highest %", "Pass Count");
        List<List<String>> rows = new ArrayList<>();
        for (var entry : bySubject.entrySet()) {
            List<Marks> list = entry.getValue();
            double avg = list.stream().mapToDouble(Marks::getPercentage).average().orElse(0.0);
            double max = list.stream().mapToDouble(Marks::getPercentage).max().orElse(0.0);
            long pass = list.stream().filter(m -> "PASS".equals(m.getResultStatus().name())).count();
            rows.add(List.of(
                    entry.getKey(),
                    String.valueOf(list.size()),
                    String.format("%.1f%%", avg),
                    String.format("%.1f%%", max),
                    pass + " / " + list.size()
            ));
        }
        return new ReportTable("Subject Performance Report", headers, rows);
    }
}
