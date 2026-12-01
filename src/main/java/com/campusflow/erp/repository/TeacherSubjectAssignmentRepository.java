package com.campusflow.erp.repository;

import com.campusflow.erp.entity.TeacherSubjectAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeacherSubjectAssignmentRepository extends JpaRepository<TeacherSubjectAssignment, Long> {
    @EntityGraph(attributePaths = {"teacher", "teacher.user", "subject", "section", "section.semester", "section.semester.course"})
    List<TeacherSubjectAssignment> findByTeacherIdAndActiveTrue(Long teacherId);
    List<TeacherSubjectAssignment> findBySubjectIdAndActiveTrue(Long subjectId);
    List<TeacherSubjectAssignment> findBySectionIdAndActiveTrue(Long sectionId);
    boolean existsByTeacherIdAndSubjectIdAndSectionIdAndActiveTrue(Long teacherId, Long subjectId, Long sectionId);
    boolean existsByTeacherIdAndSubjectIdAndActiveTrue(Long teacherId, Long subjectId);
    Optional<TeacherSubjectAssignment> findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYear(
            Long teacherId, Long subjectId, Long sectionId, String academicYear);

    @Query("SELECT tsa FROM TeacherSubjectAssignment tsa " +
            "JOIN FETCH tsa.teacher t JOIN FETCH t.user " +
            "JOIN FETCH tsa.subject subj " +
            "JOIN FETCH tsa.section sec JOIN FETCH sec.semester sem JOIN FETCH sem.course " +
            "WHERE tsa.active = true ORDER BY t.user.fullName, subj.code")
    List<TeacherSubjectAssignment> findAllActiveDetailed();
    void deleteByTeacherId(Long teacherId);
}
