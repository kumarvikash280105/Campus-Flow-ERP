package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Assignment;
import com.campusflow.erp.entity.enums.AssignmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    @EntityGraph(attributePaths = {"subject", "course", "semester", "section", "teacher", "teacher.user"})
    List<Assignment> findByTeacherIdOrderByDueDateDesc(Long teacherId);
    @EntityGraph(attributePaths = {"subject", "course", "semester", "section", "teacher", "teacher.user"})
    List<Assignment> findBySectionIdOrderByDueDateDesc(Long sectionId);
    long countBySectionIdAndStatus(Long sectionId, AssignmentStatus status);
    long countByTeacherIdAndStatus(Long teacherId, AssignmentStatus status);
}
