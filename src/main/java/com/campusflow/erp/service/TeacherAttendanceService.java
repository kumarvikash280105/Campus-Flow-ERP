package com.campusflow.erp.service;

import com.campusflow.erp.dto.TeacherAttendanceOverviewDto;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.TeacherAttendance;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.TeacherAttendanceStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.TeacherAttendanceRepository;
import com.campusflow.erp.repository.TeacherRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class TeacherAttendanceService {

    private final TeacherAttendanceRepository teacherAttendanceRepository;
    private final TeacherRepository teacherRepository;
    private final ActivityLogService activityLogService;

    public TeacherAttendanceService(TeacherAttendanceRepository teacherAttendanceRepository,
                                    TeacherRepository teacherRepository,
                                    ActivityLogService activityLogService) {
        this.teacherAttendanceRepository = teacherAttendanceRepository;
        this.teacherRepository = teacherRepository;
        this.activityLogService = activityLogService;
    }

    @Transactional
    public TeacherAttendance markOwnAttendance(Long teacherUserId, LocalDate date,
                                                 TeacherAttendanceStatus status, String remarks) {
        validateDateNotFuture(date);
        Teacher teacher = teacherRepository.findByUserId(teacherUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found"));

        TeacherAttendanceStatus effectiveStatus = status != null ? status : TeacherAttendanceStatus.PRESENT;
        TeacherAttendance saved = upsertRecord(teacher, date, effectiveStatus, remarks, "SELF", teacher.getUser());
        activityLogService.log("Teacher marked own attendance", "TeacherAttendance", OperationType.SUBMIT,
                teacher.getEmployeeId() + " (" + date + ")", "Status: " + effectiveStatus.getLabel());
        return saved;
    }

    @Transactional
    public void submitByAdmin(User adminUser, LocalDate date,
                              Map<Long, TeacherAttendanceStatus> statusByTeacherId,
                              Map<Long, String> remarksByTeacherId) {
        validateDateNotFuture(date);
        if (statusByTeacherId == null || statusByTeacherId.isEmpty()) {
            throw new BusinessValidationException("No teachers selected for attendance marking.");
        }

        int markedCount = 0;
        for (Map.Entry<Long, TeacherAttendanceStatus> entry : statusByTeacherId.entrySet()) {
            Teacher teacher = teacherRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
            TeacherAttendanceStatus status = entry.getValue() != null ? entry.getValue() : TeacherAttendanceStatus.PRESENT;
            String remark = remarksByTeacherId != null ? remarksByTeacherId.get(entry.getKey()) : null;
            upsertRecord(teacher, date, status, remark, "ADMIN", adminUser);
            markedCount++;
        }

        activityLogService.log("Admin marked teacher attendance", "TeacherAttendance", OperationType.SUBMIT,
                "Date: " + date, "Teachers updated: " + markedCount);
    }

    @Transactional
    public TeacherAttendance markSingleByAdmin(User adminUser, Long teacherId, LocalDate date,
                                                 TeacherAttendanceStatus status, String remarks) {
        validateDateNotFuture(date);
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        TeacherAttendanceStatus effectiveStatus = status != null ? status : TeacherAttendanceStatus.PRESENT;
        TeacherAttendance saved = upsertRecord(teacher, date, effectiveStatus, remarks, "ADMIN", adminUser);
        activityLogService.log("Admin updated teacher attendance", "TeacherAttendance", OperationType.UPDATE,
                teacher.getEmployeeId() + " (" + date + ")", "Status: " + effectiveStatus.getLabel());
        return saved;
    }

    private TeacherAttendance upsertRecord(Teacher teacher, LocalDate date, TeacherAttendanceStatus status,
                                           String remarks, String source, User actor) {
        TeacherAttendance record = teacherAttendanceRepository
                .findByTeacherIdAndAttendanceDate(teacher.getId(), date)
                .orElseGet(TeacherAttendance::new);
        record.setTeacher(teacher);
        record.setAttendanceDate(date);
        record.setStatus(status);
        if (status == TeacherAttendanceStatus.PRESENT || status == TeacherAttendanceStatus.HALF_DAY) {
            if (record.getCheckInTime() == null) {
                record.setCheckInTime(LocalTime.now().withSecond(0).withNano(0));
            }
        } else {
            record.setCheckInTime(null);
        }
        record.setMarkedBySource(source);
        record.setMarkedByUser(actor);
        record.setRemarks((remarks != null && !remarks.isBlank()) ? remarks.trim() : null);
        return teacherAttendanceRepository.save(record);
    }

    private void validateDateNotFuture(LocalDate date) {
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new BusinessValidationException("Attendance date must be today or an earlier date.");
        }
    }

    @Transactional(readOnly = true)
    public Optional<TeacherAttendance> findByTeacherAndDate(Long teacherId, LocalDate date) {
        return teacherAttendanceRepository.findByTeacherIdAndAttendanceDate(teacherId, date);
    }

    @Transactional(readOnly = true)
    public List<TeacherAttendance> getTeacherHistory(Long teacherId) {
        return teacherAttendanceRepository.findByTeacherIdOrderByAttendanceDateDesc(teacherId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTeacherSummary(Long teacherId) {
        long total = teacherAttendanceRepository.countByTeacherId(teacherId);
        long present = teacherAttendanceRepository.countByTeacherIdAndStatus(teacherId, TeacherAttendanceStatus.PRESENT);
        long halfDay = teacherAttendanceRepository.countByTeacherIdAndStatus(teacherId, TeacherAttendanceStatus.HALF_DAY);
        long leave = teacherAttendanceRepository.countByTeacherIdAndStatus(teacherId, TeacherAttendanceStatus.ON_LEAVE);
        long absent = teacherAttendanceRepository.countByTeacherIdAndStatus(teacherId, TeacherAttendanceStatus.ABSENT);
        double percentage = total == 0 ? 0.0 : Math.round(((present + (halfDay * 0.5)) * 1000.0) / total) / 10.0;

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", total);
        map.put("present", present);
        map.put("halfDay", halfDay);
        map.put("leave", leave);
        map.put("absent", absent);
        map.put("percentage", percentage);
        return map;
    }

    @Transactional(readOnly = true)
    public Map<Long, TeacherAttendance> getDailySheetMap(LocalDate date) {
        return teacherAttendanceRepository.findByAttendanceDateOrderByTeacherUserFullNameAsc(date).stream()
                .collect(Collectors.toMap(r -> r.getTeacher().getId(), r -> r, (a, b) -> a));
    }

    @Transactional(readOnly = true)
    public List<TeacherAttendance> filterRecords(Long departmentId, Long teacherId, LocalDate date, TeacherAttendanceStatus status) {
        return teacherAttendanceRepository.filterRecords(departmentId, teacherId, date, status);
    }

    @Transactional(readOnly = true)
    public List<TeacherAttendanceOverviewDto> getTeacherAttendanceOverview(Long departmentId, LocalDate targetDate, String keyword) {
        String cleanKw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        List<Teacher> teachers = teacherRepository.searchTeachers(departmentId, null, cleanKw, Pageable.unpaged()).getContent();
        List<TeacherAttendance> allRecords = teacherAttendanceRepository.filterRecords(departmentId, null, null, null);
        Map<Long, List<TeacherAttendance>> grouped = allRecords.stream()
                .collect(Collectors.groupingBy(r -> r.getTeacher().getId()));

        List<TeacherAttendanceOverviewDto> result = new java.util.ArrayList<>();
        for (Teacher t : teachers) {
            List<TeacherAttendance> recs = grouped.getOrDefault(t.getId(), List.of());
            long total = recs.size();
            long present = recs.stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.PRESENT).count();
            long halfDay = recs.stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.HALF_DAY).count();
            long leave = recs.stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.ON_LEAVE).count();
            long absent = recs.stream().filter(r -> r.getStatus() == TeacherAttendanceStatus.ABSENT).count();

            TeacherAttendance dateRec = recs.stream()
                    .filter(r -> r.getAttendanceDate().equals(targetDate))
                    .findFirst()
                    .orElse(null);

            result.add(new TeacherAttendanceOverviewDto(
                    t.getId(),
                    t.getEmployeeId(),
                    t.getUser().getFullName(),
                    t.getDesignation(),
                    t.getDepartment().getCode(),
                    total, present, halfDay, leave, absent,
                    dateRec != null ? dateRec.getStatus().getLabel() : "Pending",
                    dateRec != null ? dateRec.getMarkedBySource() : null
            ));
        }
        return result;
    }
}
