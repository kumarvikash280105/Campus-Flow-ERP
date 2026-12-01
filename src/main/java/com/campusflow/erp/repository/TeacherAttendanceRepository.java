package com.campusflow.erp.repository;

import com.campusflow.erp.entity.TeacherAttendance;
import com.campusflow.erp.entity.enums.TeacherAttendanceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TeacherAttendanceRepository extends JpaRepository<TeacherAttendance, Long> {

    @EntityGraph(attributePaths = {"teacher", "teacher.user", "teacher.department", "markedByUser"})
    Optional<TeacherAttendance> findByTeacherIdAndAttendanceDate(Long teacherId, LocalDate attendanceDate);

    @EntityGraph(attributePaths = {"teacher", "teacher.user", "teacher.department", "markedByUser"})
    List<TeacherAttendance> findByTeacherIdOrderByAttendanceDateDesc(Long teacherId);

    @EntityGraph(attributePaths = {"teacher", "teacher.user", "teacher.department", "markedByUser"})
    List<TeacherAttendance> findByAttendanceDateOrderByTeacherUserFullNameAsc(LocalDate attendanceDate);

    @EntityGraph(attributePaths = {"teacher", "teacher.user", "teacher.department", "markedByUser"})
    @Query("SELECT ta FROM TeacherAttendance ta WHERE " +
            "(:deptId IS NULL OR ta.teacher.department.id = :deptId) AND " +
            "(:teacherId IS NULL OR ta.teacher.id = :teacherId) AND " +
            "(:date IS NULL OR ta.attendanceDate = :date) AND " +
            "(:status IS NULL OR ta.status = :status) " +
            "ORDER BY ta.attendanceDate DESC, ta.teacher.user.fullName ASC")
    List<TeacherAttendance> filterRecords(@Param("deptId") Long deptId,
                                          @Param("teacherId") Long teacherId,
                                          @Param("date") LocalDate date,
                                          @Param("status") TeacherAttendanceStatus status);

    long countByTeacherId(Long teacherId);
    long countByTeacherIdAndStatus(Long teacherId, TeacherAttendanceStatus status);
    void deleteByTeacherId(Long teacherId);

    @Modifying
    @Query("UPDATE TeacherAttendance ta SET ta.markedByUser = null WHERE ta.markedByUser.id = :userId")
    void clearMarkedByUser(@Param("userId") Long userId);
}
