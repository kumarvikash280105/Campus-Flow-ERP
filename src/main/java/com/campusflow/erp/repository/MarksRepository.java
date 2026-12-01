package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Marks;
import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MarksRepository extends JpaRepository<Marks, Long> {
    Optional<Marks> findByExaminationIdAndStudentIdAndSubjectId(Long examinationId, Long studentId, Long subjectId);

    @EntityGraph(attributePaths = {"student", "student.user", "subject", "examination"})
    List<Marks> findByExaminationIdAndSubjectIdOrderByStudentRollNumberAsc(Long examinationId, Long subjectId);

    List<Marks> findByExaminationIdOrderByStudentRollNumberAscSubjectCodeAsc(Long examinationId);

    @EntityGraph(attributePaths = {"examination", "subject"})
    List<Marks> findByStudentIdAndApprovalStatusOrderByExaminationStartDateDescSubjectCodeAsc(Long studentId, MarksApprovalStatus status);

    @EntityGraph(attributePaths = {"examination", "subject"})
    List<Marks> findByStudentIdAndExaminationIdAndApprovalStatus(Long studentId, Long examinationId, MarksApprovalStatus status);
    long countByApprovalStatus(MarksApprovalStatus status);

    @Query("SELECT m FROM Marks m " +
            "JOIN FETCH m.student st JOIN FETCH st.user " +
            "JOIN FETCH m.subject subj " +
            "JOIN FETCH m.examination ex " +
            "WHERE (:examId IS NULL OR ex.id = :examId) " +
            "AND (:status IS NULL OR m.approvalStatus = :status) " +
            "ORDER BY ex.startDate DESC, st.rollNumber ASC, subj.code ASC")
    List<Marks> filterMarks(@Param("examId") Long examId, @Param("status") MarksApprovalStatus status);

    void deleteByStudentId(Long studentId);

    @Modifying
    @Query("UPDATE Marks m SET m.enteredByTeacher = null WHERE m.enteredByTeacher.id = :teacherId")
    void clearTeacherReference(@Param("teacherId") Long teacherId);
}
