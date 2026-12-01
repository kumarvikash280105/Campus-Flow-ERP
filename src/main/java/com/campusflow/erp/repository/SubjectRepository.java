package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Subject;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Long> {
    boolean existsByCodeIgnoreCase(String code);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Subject> findByCourseIdAndSemesterIdOrderByCodeAsc(Long courseId, Long semesterId);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Subject> findByCourseIdOrderBySemesterSemesterNumberAscCodeAsc(Long courseId);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Subject> findBySemesterIdOrderByCodeAsc(Long semesterId);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Subject> findAllByOrderByCourseCodeAscSemesterSemesterNumberAscCodeAsc();

    @EntityGraph(attributePaths = {"course", "semester"})
    @Query("SELECT s FROM Subject s WHERE " +
            "(:deptId IS NULL OR s.course.department.id = :deptId) AND " +
            "(:courseId IS NULL OR s.course.id = :courseId) AND " +
            "(:semesterId IS NULL OR s.semester.id = :semesterId) AND " +
            "(:keyword IS NULL OR LOWER(s.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(s.code) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "ORDER BY s.course.code ASC, s.semester.semesterNumber ASC, s.code ASC")
    List<Subject> searchSubjects(@Param("deptId") Long deptId,
                                 @Param("courseId") Long courseId,
                                 @Param("semesterId") Long semesterId,
                                 @Param("keyword") String keyword);

    default List<Subject> searchSubjects(Long courseId, Long semesterId, String keyword) {
        return searchSubjects(null, courseId, semesterId, keyword);
    }
}
