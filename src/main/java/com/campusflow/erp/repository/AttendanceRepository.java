package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Attendance;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    Optional<Attendance> findByStudentIdAndSubjectIdAndAttendanceDate(Long studentId, Long subjectId, LocalDate attendanceDate);
    @EntityGraph(attributePaths = {"student", "student.user", "subject", "section"})
    List<Attendance> findBySectionIdAndSubjectIdAndAttendanceDateOrderByStudentRollNumberAsc(Long sectionId, Long subjectId, LocalDate date);
    @EntityGraph(attributePaths = {"subject", "section"})
    List<Attendance> findByStudentIdOrderByAttendanceDateDesc(Long studentId);
    @EntityGraph(attributePaths = {"subject", "section", "teacher", "teacher.user"})
    List<Attendance> findByStudentIdAndSubjectIdOrderByAttendanceDateDesc(Long studentId, Long subjectId);
    @EntityGraph(attributePaths = {"student", "student.user", "subject", "section"})
    List<Attendance> findByTeacherIdOrderByAttendanceDateDesc(Long teacherId);
    @EntityGraph(attributePaths = {"student", "student.user", "subject", "section"})
    List<Attendance> findByTeacherIdAndSubjectIdOrderByAttendanceDateDesc(Long teacherId, Long subjectId);
    long countByStudentId(Long studentId);
    long countByStudentIdAndStatus(Long studentId, AttendanceStatus status);
    long countByStatus(AttendanceStatus status);

    @Query("SELECT a FROM Attendance a " +
            "JOIN FETCH a.student st JOIN FETCH st.user " +
            "JOIN FETCH a.subject subj " +
            "JOIN FETCH a.section sec " +
            "WHERE (:deptId IS NULL OR st.department.id = :deptId) " +
            "AND (:semesterId IS NULL OR st.semester.id = :semesterId) " +
            "AND (:subjectId IS NULL OR a.subject.id = :subjectId) " +
            "AND (:date IS NULL OR a.attendanceDate = :date) " +
            "ORDER BY a.attendanceDate DESC, st.rollNumber ASC")
    List<Attendance> filterAttendance(@Param("deptId") Long deptId,
                                      @Param("semesterId") Long semesterId,
                                      @Param("subjectId") Long subjectId,
                                      @Param("date") LocalDate date);

    void deleteByStudentId(Long studentId);

    @Modifying
    @Query("UPDATE Attendance a SET a.teacher = null WHERE a.teacher.id = :teacherId")
    void clearTeacherReference(@Param("teacherId") Long teacherId);
}
