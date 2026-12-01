package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.enums.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
    @Override
    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Teacher> findById(Long id);

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Teacher> findByUserId(Long userId);
    Optional<Teacher> findByEmployeeIdIgnoreCase(String employeeId);
    boolean existsByEmployeeIdIgnoreCase(String employeeId);
    @EntityGraph(attributePaths = {"user", "department"})
    List<Teacher> findByDepartmentIdOrderByUserFullNameAsc(Long departmentId);
    long countByDepartmentId(Long departmentId);
    @EntityGraph(attributePaths = {"user", "department"})
    List<Teacher> findByStatusOrderByUserFullNameAsc(RecordStatus status);

    @EntityGraph(attributePaths = {"user", "department"})
    @Query("SELECT t FROM Teacher t JOIN t.user u WHERE " +
            "(:deptId IS NULL OR t.department.id = :deptId) AND " +
            "(:status IS NULL OR t.status = :status) AND " +
            "(:keyword IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(t.employeeId) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Teacher> searchTeachers(@Param("deptId") Long deptId,
                                 @Param("status") RecordStatus status,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);
}
