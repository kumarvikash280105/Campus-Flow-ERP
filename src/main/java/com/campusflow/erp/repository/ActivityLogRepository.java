package com.campusflow.erp.repository;

import com.campusflow.erp.entity.ActivityLog;
import com.campusflow.erp.entity.enums.OperationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findTop10ByOrderByCreatedAtDesc();

    @Query("SELECT a FROM ActivityLog a WHERE " +
            "(:module IS NULL OR LOWER(a.module) = LOWER(:module)) AND " +
            "(:op IS NULL OR a.operationType = :op) AND " +
            "(:keyword IS NULL OR LOWER(a.action) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.username) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.relevantRecord) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "ORDER BY a.createdAt DESC")
    Page<ActivityLog> searchLogs(@Param("module") String module,
                                 @Param("op") OperationType op,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);
}
