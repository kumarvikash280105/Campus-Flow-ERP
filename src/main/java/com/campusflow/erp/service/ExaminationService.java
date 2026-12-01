package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.ExamStatus;
import com.campusflow.erp.entity.enums.ExamType;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class ExaminationService {

    private final ExaminationRepository examinationRepository;
    private final ExamScheduleRepository scheduleRepository;
    private final CourseRepository courseRepository;
    private final SemesterRepository semesterRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public ExaminationService(ExaminationRepository examinationRepository,
                              ExamScheduleRepository scheduleRepository,
                              CourseRepository courseRepository,
                              SemesterRepository semesterRepository,
                              SubjectRepository subjectRepository,
                              TeacherRepository teacherRepository,
                              StudentRepository studentRepository,
                              NotificationService notificationService,
                              ActivityLogService activityLogService) {
        this.examinationRepository = examinationRepository;
        this.scheduleRepository = scheduleRepository;
        this.courseRepository = courseRepository;
        this.semesterRepository = semesterRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<Examination> findAll() {
        return examinationRepository.findAllByOrderByStartDateDesc();
    }

    @Transactional(readOnly = true)
    public Examination getExamination(Long id) {
        return examinationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Examination not found"));
    }

    @Transactional(readOnly = true)
    public List<ExamSchedule> getSchedules(Long examId) {
        return scheduleRepository.findByExaminationIdOrderByExamDateAscStartTimeAsc(examId);
    }

    @Transactional(readOnly = true)
    public List<Examination> getExaminationsForStudent(Student student) {
        return examinationRepository.findByCourseIdAndSemesterIdOrderByStartDateDesc(
                student.getCourse().getId(), student.getSemester().getId());
    }

    @Transactional
    public Examination createOrUpdateExam(Long id, String name, ExamType examType, Long courseId, Long semesterId,
                                          String academicYear, LocalDate startDate, LocalDate endDate,
                                          String description, Long createdByUserId) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new BusinessValidationException("Invalid examination dates: end date must be on or after start date.");
        }
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found"));
        if (!semester.getCourse().getId().equals(course.getId())) {
            throw new BusinessValidationException("Selected semester does not belong to the chosen course.");
        }

        // Duplicate schedule guard for same course/semester/type/year overlapping dates
        if (id == null) {
            List<Examination> existingExams = examinationRepository.findByCourseIdAndSemesterIdOrderByStartDateDesc(courseId, semesterId);
            for (Examination ex : existingExams) {
                if (ex.getExamType() == examType
                        && ex.getAcademicYear().equalsIgnoreCase(academicYear.trim())
                        && !endDate.isBefore(ex.getStartDate()) && !startDate.isAfter(ex.getEndDate())) {
                    throw new ConflictException("Duplicate examination schedule overlaps with existing " + ex.getName());
                }
            }
        }

        Examination exam = (id != null) ? getExamination(id) : new Examination();
        exam.setName(name.trim());
        exam.setExamType(examType);
        exam.setCourse(course);
        exam.setSemester(semester);
        exam.setAcademicYear(academicYear.trim());
        exam.setStartDate(startDate);
        exam.setEndDate(endDate);
        exam.setDescription(description);
        if (id == null) {
            exam.setCreatedByUserId(createdByUserId);
            exam.setStatus(ExamStatus.DRAFT);
        }

        Examination saved = examinationRepository.save(exam);
        activityLogService.log((id == null ? "Created" : "Updated") + " examination",
                "Examination", id == null ? OperationType.CREATE : OperationType.UPDATE,
                saved.getName(), course.getCode() + " " + semester.getName());
        return saved;
    }

    @Transactional
    public ExamSchedule addSchedule(Long examId, Long subjectId, LocalDate examDate,
                                    LocalTime startTime, LocalTime endTime, String roomNumber,
                                    int maxMarks, int passingMarks, Long invigilatorId) {
        Examination exam = getExamination(examId);
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        if (!subject.getCourse().getId().equals(exam.getCourse().getId())
                || !subject.getSemester().getId().equals(exam.getSemester().getId())) {
            throw new BusinessValidationException("Subject does not belong to the examination's course and semester.");
        }
        if (examDate == null || examDate.isBefore(exam.getStartDate()) || examDate.isAfter(exam.getEndDate())) {
            throw new BusinessValidationException("Exam date must fall between " + exam.getStartDate() + " and " + exam.getEndDate());
        }
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new BusinessValidationException("Start time must be strictly before end time.");
        }
        if (passingMarks > maxMarks || maxMarks <= 0) {
            throw new BusinessValidationException("Invalid max/passing marks configuration.");
        }
        String cleanRoom = roomNumber == null ? "" : roomNumber.trim().toUpperCase();
        if (cleanRoom.isBlank()) {
            throw new BusinessValidationException("Examination room is required.");
        }

        if (scheduleRepository.existsByExaminationIdAndSubjectId(examId, subjectId)) {
            throw new ConflictException("Subject conflict: " + subject.getCode() + " is already scheduled in this examination.");
        }

        // Check room & course/semester time conflicts on the same examDate
        List<ExamSchedule> sameDaySchedules = scheduleRepository.findByExamDate(examDate);
        for (ExamSchedule existing : sameDaySchedules) {
            if (startTime.isBefore(existing.getEndTime()) && endTime.isAfter(existing.getStartTime())) {
                if (existing.getRoomNumber().equalsIgnoreCase(cleanRoom)) {
                    throw new ConflictException("Room conflict: Room " + cleanRoom + " is already booked on "
                            + examDate + " (" + existing.getStartTime() + " - " + existing.getEndTime() + ").");
                }
                if (existing.getExamination().getCourse().getId().equals(exam.getCourse().getId())
                        && existing.getExamination().getSemester().getId().equals(exam.getSemester().getId())) {
                    throw new ConflictException("Time conflict: Students in " + exam.getCourse().getCode() + " "
                            + exam.getSemester().getName() + " already have " + existing.getSubject().getCode()
                            + " scheduled at that time.");
                }
            }
        }

        ExamSchedule schedule = new ExamSchedule();
        schedule.setExamination(exam);
        schedule.setSubject(subject);
        schedule.setExamDate(examDate);
        schedule.setStartTime(startTime);
        schedule.setEndTime(endTime);
        schedule.setRoomNumber(cleanRoom);
        schedule.setMaxMarks(maxMarks);
        schedule.setPassingMarks(passingMarks);
        if (invigilatorId != null) {
            Teacher invig = teacherRepository.findById(invigilatorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Invigilator teacher not found"));
            schedule.setInvigilator(invig);
        }

        ExamSchedule saved = scheduleRepository.save(schedule);
        activityLogService.log("Scheduled exam paper", "Examination", OperationType.CREATE,
                exam.getName() + " - " + subject.getCode(), examDate + " " + cleanRoom);
        return saved;
    }

    @Transactional
    public void deleteSchedule(Long scheduleId) {
        ExamSchedule sch = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule entry not found"));
        scheduleRepository.delete(sch);
    }

    @Transactional
    public void publishSchedule(Long examId) {
        Examination exam = getExamination(examId);
        List<ExamSchedule> schedules = getSchedules(examId);
        if (schedules.isEmpty()) {
            throw new BusinessValidationException("Add at least one subject to the date sheet before publishing.");
        }
        exam.setStatus(ExamStatus.SCHEDULE_PUBLISHED);
        examinationRepository.save(exam);

        List<Student> students = studentRepository.findByCourseIdAndSemesterIdOrderByRollNumberAsc(
                exam.getCourse().getId(), exam.getSemester().getId());
        for (Student s : students) {
            notificationService.notifyUser(s.getUser(),
                    "Exam Date Sheet Published",
                    exam.getName() + " schedule is now available (" + exam.getStartDate() + " to " + exam.getEndDate() + ").",
                    NotificationType.EXAM, "/student/exams");
        }
        activityLogService.log("Published exam schedule", "Examination", OperationType.PUBLISH, exam.getName(), null);
    }
}
