package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.enums.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    @Override
    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    Optional<Student> findById(Long id);

    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findByRegistrationNumberIgnoreCase(String registrationNumber);
    Optional<Student> findByRollNumberIgnoreCase(String rollNumber);
    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);
    boolean existsByRollNumberIgnoreCase(String rollNumber);
    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    List<Student> findBySectionIdOrderByRollNumberAsc(Long sectionId);
    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    List<Student> findByDepartmentIdOrderByRollNumberAsc(Long departmentId);
    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    List<Student> findByCourseIdAndSemesterIdOrderByRollNumberAsc(Long courseId, Long semesterId);
    long countByDepartmentId(Long departmentId);
    long countByCourseId(Long courseId);

    @EntityGraph(attributePaths = {"user", "department", "course", "semester", "section"})
    @Query("SELECT s FROM Student s JOIN s.user u WHERE " +
            "(:deptId IS NULL OR s.department.id = :deptId) AND " +
            "(:courseId IS NULL OR s.course.id = :courseId) AND " +
            "(:semesterId IS NULL OR s.semester.id = :semesterId) AND " +
            "(:sectionId IS NULL OR s.section.id = :sectionId) AND " +
            "(:status IS NULL OR s.status = :status) AND " +
            "(:keyword IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(s.rollNumber) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(s.registrationNumber) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Student> searchStudents(@Param("deptId") Long deptId,
                                 @Param("courseId") Long courseId,
                                 @Param("semesterId") Long semesterId,
                                 @Param("sectionId") Long sectionId,
                                 @Param("status") RecordStatus status,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);

    @Query("SELECT s.department.name, COUNT(s) FROM Student s GROUP BY s.department.name ORDER BY s.department.name")
    List<Object[]> countStudentsByDepartment();

    @Query("SELECT s.semester.name, COUNT(s) FROM Student s GROUP BY s.semester.semesterNumber, s.semester.name ORDER BY s.semester.semesterNumber")
    List<Object[]> countStudentsBySemester();
}
