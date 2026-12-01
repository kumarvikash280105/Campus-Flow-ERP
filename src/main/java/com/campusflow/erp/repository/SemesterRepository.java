package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Semester;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SemesterRepository extends JpaRepository<Semester, Long> {
    @EntityGraph(attributePaths = {"course"})
    List<Semester> findByCourseIdOrderBySemesterNumberAsc(Long courseId);
    @EntityGraph(attributePaths = {"course"})
    List<Semester> findByCourseDepartmentIdOrderByCourseNameAscSemesterNumberAsc(Long departmentId);
    Optional<Semester> findByCourseIdAndSemesterNumber(Long courseId, int semesterNumber);
    @EntityGraph(attributePaths = {"course"})
    List<Semester> findAllByOrderByCourseNameAscSemesterNumberAsc();
}
