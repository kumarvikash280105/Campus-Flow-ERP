package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Examination;
import com.campusflow.erp.entity.enums.ExamStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExaminationRepository extends JpaRepository<Examination, Long> {
    @Override
    @EntityGraph(attributePaths = {"course", "semester"})
    Optional<Examination> findById(Long id);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Examination> findAllByOrderByStartDateDesc();

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Examination> findByCourseIdAndSemesterIdOrderByStartDateDesc(Long courseId, Long semesterId);

    @EntityGraph(attributePaths = {"course", "semester"})
    List<Examination> findByStatusInOrderByStartDateAsc(List<ExamStatus> statuses);

    long countByStartDateGreaterThanEqual(LocalDate date);
    long countByStatusNot(ExamStatus status);
}
