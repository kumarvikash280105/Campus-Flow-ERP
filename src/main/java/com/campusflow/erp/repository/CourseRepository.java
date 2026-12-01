package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {
    boolean existsByCodeIgnoreCase(String code);
    @EntityGraph(attributePaths = {"department"})
    List<Course> findByDepartmentIdOrderByNameAsc(Long departmentId);
    @EntityGraph(attributePaths = {"department"})
    List<Course> findByActiveTrueOrderByNameAsc();
    @EntityGraph(attributePaths = {"department"})
    List<Course> findAllByOrderByNameAsc();
    long countByDepartmentId(Long departmentId);
}
