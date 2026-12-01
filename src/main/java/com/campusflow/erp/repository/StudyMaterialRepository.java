package com.campusflow.erp.repository;

import com.campusflow.erp.entity.StudyMaterial;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.MaterialCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudyMaterialRepository extends JpaRepository<StudyMaterial, Long> {
    @Override
    @EntityGraph(attributePaths = {"subject", "course", "semester", "section", "uploadedByUser"})
    Optional<StudyMaterial> findById(Long id);

    @EntityGraph(attributePaths = {"subject", "course", "semester", "section", "uploadedByUser"})
    List<StudyMaterial> findAllByOrderByUploadDateDesc();
    @EntityGraph(attributePaths = {"subject", "course", "semester", "section", "uploadedByUser"})
    List<StudyMaterial> findByUploadedByUserIdOrderByUploadDateDesc(Long userId);

    @Query("SELECT m FROM StudyMaterial m " +
            "JOIN FETCH m.subject JOIN FETCH m.course JOIN FETCH m.semester LEFT JOIN FETCH m.section JOIN FETCH m.uploadedByUser " +
            "WHERE m.visibility <> com.campusflow.erp.entity.enums.MaterialVisibility.HIDDEN " +
            "AND m.course.id = :courseId " +
            "AND (:semesterId IS NULL OR m.semester.id = :semesterId) " +
            "AND (:subjectId IS NULL OR m.subject.id = :subjectId) " +
            "AND (:category IS NULL OR m.category = :category) " +
            "AND (m.section IS NULL OR m.section.id = :sectionId) " +
            "AND (:keyword IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(m.subject.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "ORDER BY m.uploadDate DESC")
    List<StudyMaterial> findVisibleForStudent(@Param("courseId") Long courseId,
                                              @Param("semesterId") Long semesterId,
                                              @Param("sectionId") Long sectionId,
                                              @Param("subjectId") Long subjectId,
                                              @Param("category") MaterialCategory category,
                                              @Param("keyword") String keyword);

    @Modifying
    @Query("UPDATE StudyMaterial m SET m.uploadedByUser = :newOwner WHERE m.uploadedByUser.id = :oldUserId")
    void reassignUploader(@Param("oldUserId") Long oldUserId, @Param("newOwner") User newOwner);
}
