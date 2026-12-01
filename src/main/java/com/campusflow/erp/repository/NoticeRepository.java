package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Notice;
import com.campusflow.erp.entity.enums.NoticeAudience;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    @EntityGraph(attributePaths = {"department", "semester", "semester.course"})
    List<Notice> findAllByOrderByPublishDateDescCreatedAtDesc();

    @EntityGraph(attributePaths = {"department", "semester", "semester.course"})
    List<Notice> findTop5ByActiveTrueOrderByPublishDateDescCreatedAtDesc();

    @EntityGraph(attributePaths = {"department", "semester", "semester.course"})
    @Query("SELECT n FROM Notice n WHERE n.active = true " +
            "AND n.publishDate <= :today " +
            "AND (n.expiryDate IS NULL OR n.expiryDate >= :today) " +
            "AND (n.audience = com.campusflow.erp.entity.enums.NoticeAudience.ALL OR n.audience = :audience) " +
            "AND (:deptId IS NULL OR n.department IS NULL OR n.department.id = :deptId) " +
            "AND (:semesterId IS NULL OR n.semester IS NULL OR n.semester.id = :semesterId) " +
            "ORDER BY n.publishDate DESC, n.createdAt DESC")
    List<Notice> findRelevantNotices(@Param("today") LocalDate today,
                                     @Param("audience") NoticeAudience audience,
                                     @Param("deptId") Long deptId,
                                     @Param("semesterId") Long semesterId);
}
