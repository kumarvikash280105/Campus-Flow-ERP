package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Employee;
import com.campusflow.erp.entity.enums.RecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeIdIgnoreCase(String employeeId);
    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"department"})
    @Query("SELECT e FROM Employee e WHERE " +
            "(:deptId IS NULL OR e.department.id = :deptId) AND " +
            "(:status IS NULL OR e.status = :status) AND " +
            "(:keyword IS NULL OR LOWER(e.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(e.employeeId) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Employee> searchEmployees(@Param("deptId") Long deptId,
                                   @Param("status") RecordStatus status,
                                   @Param("keyword") String keyword,
                                   Pageable pageable);
}
