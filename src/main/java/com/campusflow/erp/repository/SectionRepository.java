package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Section;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {
    @EntityGraph(attributePaths = {"semester", "semester.course"})
    List<Section> findBySemesterIdOrderByNameAsc(Long semesterId);
    @EntityGraph(attributePaths = {"semester", "semester.course"})
    List<Section> findBySemesterCourseIdOrderBySemesterSemesterNumberAscNameAsc(Long courseId);
    @EntityGraph(attributePaths = {"semester", "semester.course"})
    List<Section> findBySemesterCourseDepartmentIdOrderBySemesterCourseNameAscSemesterSemesterNumberAscNameAsc(Long departmentId);
    Optional<Section> findBySemesterIdAndNameIgnoreCase(Long semesterId, String name);
    @EntityGraph(attributePaths = {"semester", "semester.course"})
    List<Section> findAllByOrderBySemesterCourseNameAscSemesterSemesterNumberAscNameAsc();
}
