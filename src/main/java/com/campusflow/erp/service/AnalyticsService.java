package com.campusflow.erp.service;

import com.campusflow.erp.entity.Department;
import com.campusflow.erp.entity.Marks;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AnalyticsService {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final AttendanceRepository attendanceRepository;
    private final MarksRepository marksRepository;

    public AnalyticsService(StudentRepository studentRepository,
                            TeacherRepository teacherRepository,
                            DepartmentRepository departmentRepository,
                            CourseRepository courseRepository,
                            AttendanceRepository attendanceRepository,
                            MarksRepository marksRepository) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.attendanceRepository = attendanceRepository;
        this.marksRepository = marksRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminAnalytics() {
        Map<String, Object> data = new LinkedHashMap<>();

        // 1. Students by Department
        List<String> deptLabels = new ArrayList<>();
        List<Long> deptCounts = new ArrayList<>();
        for (Object[] row : studentRepository.countStudentsByDepartment()) {
            deptLabels.add(String.valueOf(row[0]));
            deptCounts.add(((Number) row[1]).longValue());
        }
        data.put("studentsByDepartment", Map.of("labels", deptLabels, "values", deptCounts));

        // 2. Semester-wise Students
        List<String> semLabels = new ArrayList<>();
        List<Long> semCounts = new ArrayList<>();
        for (Object[] row : studentRepository.countStudentsBySemester()) {
            semLabels.add(String.valueOf(row[0]));
            semCounts.add(((Number) row[1]).longValue());
        }
        data.put("studentsBySemester", Map.of("labels", semLabels, "values", semCounts));

        // 3. Attendance Analytics
        long present = attendanceRepository.countByStatus(AttendanceStatus.PRESENT);
        long absent = attendanceRepository.countByStatus(AttendanceStatus.ABSENT);
        data.put("attendanceStats", Map.of(
                "labels", List.of("Present", "Absent"),
                "values", List.of(present, absent)
        ));

        // 4. Examination Performance (Grade distribution across published/approved marks)
        Map<String, Long> gradeCounts = new LinkedHashMap<>();
        for (String g : List.of("A+", "A", "B+", "B", "C", "D", "F")) {
            gradeCounts.put(g, 0L);
        }
        for (Marks m : marksRepository.filterMarks(null, MarksApprovalStatus.PUBLISHED)) {
            if (m.getGrade() != null && gradeCounts.containsKey(m.getGrade())) {
                gradeCounts.put(m.getGrade(), gradeCounts.get(m.getGrade()) + 1);
            }
        }
        data.put("examPerformance", Map.of(
                "labels", new ArrayList<>(gradeCounts.keySet()),
                "values", new ArrayList<>(gradeCounts.values())
        ));

        // 5. Department Statistics (Courses & Teachers per Dept)
        List<String> allDepts = new ArrayList<>();
        List<Long> deptCourses = new ArrayList<>();
        List<Long> deptTeachers = new ArrayList<>();
        for (Department d : departmentRepository.findAllByOrderByNameAsc()) {
            allDepts.add(d.getCode());
            deptCourses.add(courseRepository.countByDepartmentId(d.getId()));
            deptTeachers.add(teacherRepository.countByDepartmentId(d.getId()));
        }
        data.put("departmentStats", Map.of(
                "labels", allDepts,
                "courses", deptCourses,
                "teachers", deptTeachers
        ));

        return data;
    }
}
