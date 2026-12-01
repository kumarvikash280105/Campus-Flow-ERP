package com.campusflow.erp.repository;

import com.campusflow.erp.entity.TimetableEntry;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.util.List;

public interface TimetableEntryRepository extends JpaRepository<TimetableEntry, Long> {
    List<TimetableEntry> findByActiveTrueOrderByDayOfWeekAscStartTimeAsc();
    @EntityGraph(attributePaths = {"course", "semester", "section", "subject", "teacher", "teacher.user"})
    List<TimetableEntry> findBySectionIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(Long sectionId);
    @EntityGraph(attributePaths = {"course", "semester", "section", "subject", "teacher", "teacher.user"})
    List<TimetableEntry> findByTeacherIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(Long teacherId);
    List<TimetableEntry> findByTeacherIdAndDayOfWeekAndActiveTrueOrderByStartTimeAsc(Long teacherId, DayOfWeek dayOfWeek);
    List<TimetableEntry> findByDayOfWeekAndActiveTrue(DayOfWeek dayOfWeek);

    @Query("SELECT t FROM TimetableEntry t " +
            "JOIN FETCH t.course JOIN FETCH t.semester JOIN FETCH t.section " +
            "JOIN FETCH t.subject JOIN FETCH t.teacher tr JOIN FETCH tr.user " +
            "WHERE t.active = true AND (:sectionId IS NULL OR t.section.id = :sectionId) " +
            "AND (:teacherId IS NULL OR t.teacher.id = :teacherId) " +
            "ORDER BY t.dayOfWeek, t.startTime")
    List<TimetableEntry> searchTimetable(@Param("sectionId") Long sectionId,
                                         @Param("teacherId") Long teacherId);

    void deleteByTeacherId(Long teacherId);
}
