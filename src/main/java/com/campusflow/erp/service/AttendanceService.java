package com.campusflow.erp.service;

import com.campusflow.erp.dto.StudentAttendanceOverviewDto;
import com.campusflow.erp.dto.SubjectAttendanceSummaryDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentSubjectAssignmentRepository ssaRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    @Value("${app.attendance.minimum-percentage:75.0}")
    private double minimumPercentage;

    public AttendanceService(AttendanceRepository attendanceRepository,
                             StudentRepository studentRepository,
                             SubjectRepository subjectRepository,
                             SectionRepository sectionRepository,
                             TeacherRepository teacherRepository,
                             TeacherSubjectAssignmentRepository tsaRepository,
                             StudentSubjectAssignmentRepository ssaRepository,
                             NotificationService notificationService,
                             ActivityLogService activityLogService) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.teacherRepository = teacherRepository;
        this.tsaRepository = tsaRepository;
        this.ssaRepository = ssaRepository;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<Attendance> getAttendanceSheet(Long sectionId, Long subjectId, LocalDate date) {
        return attendanceRepository.findBySectionIdAndSubjectIdAndAttendanceDateOrderByStudentRollNumberAsc(sectionId, subjectId, date);
    }

    @Transactional
    public void submitAttendance(Long teacherId, Long sectionId, Long subjectId, LocalDate date,
                                 Map<Long, AttendanceStatus> statusByStudentId,
                                 Map<Long, String> remarksByStudentId) {
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new BusinessValidationException("Attendance date must be today or an earlier date.");
        }
        if (!tsaRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndActiveTrue(teacherId, subjectId, sectionId)) {
            throw new UnauthorizedActionException("You are not assigned to teach this subject for the selected section.");
        }

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(sectionId);
        if (students.isEmpty()) {
            throw new BusinessValidationException("No students found in section " + section.getName());
        }

        for (Student student : students) {
            AttendanceStatus status = statusByStudentId.getOrDefault(student.getId(), AttendanceStatus.PRESENT);
            String remark = remarksByStudentId != null ? remarksByStudentId.get(student.getId()) : null;

            Attendance att = attendanceRepository
                    .findByStudentIdAndSubjectIdAndAttendanceDate(student.getId(), subjectId, date)
                    .orElseGet(Attendance::new);
            att.setStudent(student);
            att.setSubject(subject);
            att.setSection(section);
            att.setTeacher(teacher);
            att.setAttendanceDate(date);
            att.setStatus(status);
            att.setRemarks(remark);
            attendanceRepository.save(att);

            if (status == AttendanceStatus.ABSENT) {
                double pct = getOverallPercentage(student.getId());
                if (pct < minimumPercentage) {
                    notificationService.notifyUser(
                            student.getUser(),
                            "Low Attendance Warning",
                            String.format("Your overall attendance is %.1f%%, which is below the minimum %.0f%% requirement.",
                                    pct, minimumPercentage),
                            NotificationType.ATTENDANCE,
                            "/student/attendance"
                    );
                }
            }
        }

        activityLogService.log("Attendance submitted", "Attendance", OperationType.SUBMIT,
                subject.getCode() + " Sec " + section.getName() + " (" + date + ")",
                "Students marked: " + students.size());
    }

    @Transactional(readOnly = true)
    public double getOverallPercentage(Long studentId) {
        long total = attendanceRepository.countByStudentId(studentId);
        if (total == 0) return 0.0;
        long present = attendanceRepository.countByStudentIdAndStatus(studentId, AttendanceStatus.PRESENT);
        return Math.round((present * 1000.0 / total)) / 10.0;
    }

    @Transactional(readOnly = true)
    public List<SubjectAttendanceSummaryDto> getStudentSubjectWiseSummary(Long studentId) {
        List<Attendance> records = attendanceRepository.findByStudentIdOrderByAttendanceDateDesc(studentId);
        Map<Long, List<Attendance>> grouped = records.stream()
                .collect(Collectors.groupingBy(a -> a.getSubject().getId(), LinkedHashMap::new, Collectors.toList()));

        Map<Long, SubjectAttendanceSummaryDto> bySubject = new LinkedHashMap<>();
        for (List<Attendance> list : grouped.values()) {
            Subject subj = list.get(0).getSubject();
            long present = list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT).count();
            bySubject.put(subj.getId(), new SubjectAttendanceSummaryDto(
                    subj.getId(), subj.getCode(), subj.getName(), list.size(), present, minimumPercentage));
        }

        for (StudentSubjectAssignment ssa : ssaRepository.findByStudentIdOrderBySubjectCodeAsc(studentId)) {
            Subject subj = ssa.getSubject();
            bySubject.putIfAbsent(subj.getId(), new SubjectAttendanceSummaryDto(
                    subj.getId(), subj.getCode(), subj.getName(), 0, 0, minimumPercentage));
        }
        return new ArrayList<>(bySubject.values());
    }

    @Transactional(readOnly = true)
    public List<StudentAttendanceOverviewDto> getStudentAttendanceOverview(Long deptId, Long semesterId,
                                                                           Long subjectId, LocalDate date, String keyword) {
        String cleanKw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        List<Student> students = studentRepository.searchStudents(
                deptId, null, semesterId, null, null, cleanKw, Pageable.unpaged()).getContent();
        List<Attendance> records = attendanceRepository.filterAttendance(deptId, semesterId, subjectId, date);
        Map<Long, List<Attendance>> groupedByStudent = records.stream()
                .collect(Collectors.groupingBy(a -> a.getStudent().getId()));

        List<StudentAttendanceOverviewDto> result = new ArrayList<>();
        for (Student st : students) {
            List<Attendance> stRecords = groupedByStudent.getOrDefault(st.getId(), List.of());
            long total = stRecords.size();
            long present = stRecords.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT).count();
            result.add(new StudentAttendanceOverviewDto(
                    st.getId(),
                    st.getRollNumber(),
                    st.getRegistrationNumber(),
                    st.getUser().getFullName(),
                    st.getUser().getEmail(),
                    st.getDepartment().getCode(),
                    st.getCourse().getCode(),
                    st.getSemester().getName(),
                    total,
                    present,
                    minimumPercentage
            ));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Attendance> getStudentSubjectHistory(Long studentId, Long subjectId, AttendanceStatus statusFilter) {
        List<Attendance> list = attendanceRepository.findByStudentIdAndSubjectIdOrderByAttendanceDateDesc(studentId, subjectId);
        if (statusFilter != null) {
            return list.stream().filter(a -> a.getStatus() == statusFilter).toList();
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<SubjectAttendanceSummaryDto> getTeacherTaughtSubjectSummaries(Long teacherId) {
        List<Attendance> records = attendanceRepository.findByTeacherIdOrderByAttendanceDateDesc(teacherId);
        Map<Long, List<Attendance>> grouped = records.stream()
                .collect(Collectors.groupingBy(a -> a.getSubject().getId(), LinkedHashMap::new, Collectors.toList()));
        List<SubjectAttendanceSummaryDto> result = new ArrayList<>();
        for (List<Attendance> list : grouped.values()) {
            Subject subj = list.get(0).getSubject();
            long present = list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT).count();
            result.add(new SubjectAttendanceSummaryDto(
                    subj.getId(), subj.getCode(), subj.getName(), list.size(), present, minimumPercentage));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Attendance> getTeacherSubjectDateHistory(Long teacherId, Long subjectId) {
        return attendanceRepository.findByTeacherIdAndSubjectIdOrderByAttendanceDateDesc(teacherId, subjectId);
    }

    @Transactional(readOnly = true)
    public List<Attendance> filterAttendance(Long deptId, Long semesterId, Long subjectId, LocalDate date) {
        return attendanceRepository.filterAttendance(deptId, semesterId, subjectId, date);
    }

    @Transactional(readOnly = true)
    public long getGlobalAttendanceRate() {
        long total = attendanceRepository.count();
        if (total == 0) return 0;
        long present = attendanceRepository.countByStatus(AttendanceStatus.PRESENT);
        return Math.round((present * 100.0) / total);
    }

    public double getMinimumPercentage() {
        return minimumPercentage;
    }
}
