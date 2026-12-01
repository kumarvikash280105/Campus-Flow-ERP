package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

@Service
public class TimetableService {

    private final TimetableEntryRepository timetableRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;
    private final ActivityLogService activityLogService;

    public TimetableService(TimetableEntryRepository timetableRepository,
                            SectionRepository sectionRepository,
                            SubjectRepository subjectRepository,
                            TeacherRepository teacherRepository,
                            ActivityLogService activityLogService) {
        this.timetableRepository = timetableRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<TimetableEntry> searchTimetable(Long sectionId, Long teacherId) {
        return timetableRepository.searchTimetable(sectionId, teacherId);
    }

    @Transactional(readOnly = true)
    public List<TimetableEntry> getTeacherTimetable(Long teacherId) {
        return timetableRepository.findByTeacherIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(teacherId);
    }

    @Transactional(readOnly = true)
    public List<TimetableEntry> getSectionTimetable(Long sectionId) {
        return timetableRepository.findBySectionIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(sectionId);
    }

    @Transactional
    public TimetableEntry createEntry(Long sectionId, Long subjectId, Long teacherId,
                                      DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
                                      String roomNumber, String academicYear) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new BusinessValidationException("Start time must be strictly before end time.");
        }
        String cleanRoom = roomNumber == null ? "" : roomNumber.trim().toUpperCase();
        if (cleanRoom.isBlank()) {
            throw new BusinessValidationException("Room number is required.");
        }

        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));

        if (!section.getSemester().getId().equals(subject.getSemester().getId())) {
            throw new BusinessValidationException("Selected section does not belong to the subject's semester.");
        }

        // Conflict Detection
        List<TimetableEntry> sameDayEntries = timetableRepository.findByDayOfWeekAndActiveTrue(dayOfWeek);
        for (TimetableEntry existing : sameDayEntries) {
            if (timesOverlap(startTime, endTime, existing.getStartTime(), existing.getEndTime())) {
                if (existing.getTeacher().getId().equals(teacherId)) {
                    throw new ConflictException("Teacher conflict: " + teacher.getUser().getFullName() +
                            " is already scheduled on " + dayOfWeek + " from " + existing.getStartTime() + " to " + existing.getEndTime());
                }
                if (existing.getRoomNumber().equalsIgnoreCase(cleanRoom)) {
                    throw new ConflictException("Room conflict: Room " + cleanRoom +
                            " is already occupied on " + dayOfWeek + " from " + existing.getStartTime() + " to " + existing.getEndTime());
                }
                if (existing.getSection().getId().equals(sectionId)) {
                    throw new ConflictException("Section conflict: Section " + section.getName() +
                            " already has a class scheduled on " + dayOfWeek + " from " + existing.getStartTime() + " to " + existing.getEndTime());
                }
            }
        }

        TimetableEntry entry = new TimetableEntry();
        entry.setCourse(section.getSemester().getCourse());
        entry.setSemester(section.getSemester());
        entry.setSection(section);
        entry.setSubject(subject);
        entry.setTeacher(teacher);
        entry.setDayOfWeek(dayOfWeek);
        entry.setStartTime(startTime);
        entry.setEndTime(endTime);
        entry.setRoomNumber(cleanRoom);
        entry.setAcademicYear((academicYear == null || academicYear.isBlank()) ? "2026-2027" : academicYear.trim());
        entry.setActive(true);

        TimetableEntry saved = timetableRepository.save(entry);
        activityLogService.log("Created timetable slot", "Timetable", OperationType.CREATE,
                subject.getCode() + " (" + dayOfWeek + " " + startTime + ")", "Room " + cleanRoom);
        return saved;
    }

    @Transactional
    public void deleteEntry(Long id) {
        TimetableEntry entry = timetableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable slot not found"));
        timetableRepository.delete(entry);
        activityLogService.log("Deleted timetable slot", "Timetable", OperationType.DELETE,
                entry.getSubject().getCode() + " (" + entry.getDayOfWeek() + ")", null);
    }

    private boolean timesOverlap(LocalTime s1, LocalTime e1, LocalTime s2, LocalTime e2) {
        return s1.isBefore(e2) && e1.isAfter(s2);
    }
}
