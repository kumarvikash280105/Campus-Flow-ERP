package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.ExamStatus;
import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.*;
import com.campusflow.erp.util.GradeCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class MarksService {

    public record MarksEntryInput(double internalMarks, double practicalMarks,
                                  double assignmentMarks, double examMarks, String remarks) {}

    private final MarksRepository marksRepository;
    private final ExaminationRepository examinationRepository;
    private final StudentRepository studentRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public MarksService(MarksRepository marksRepository,
                        ExaminationRepository examinationRepository,
                        StudentRepository studentRepository,
                        SubjectRepository subjectRepository,
                        TeacherRepository teacherRepository,
                        TeacherSubjectAssignmentRepository tsaRepository,
                        NotificationService notificationService,
                        ActivityLogService activityLogService) {
        this.marksRepository = marksRepository;
        this.examinationRepository = examinationRepository;
        this.studentRepository = studentRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.tsaRepository = tsaRepository;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<Marks> getMarksForExamAndSubject(Long examId, Long subjectId) {
        return marksRepository.findByExaminationIdAndSubjectIdOrderByStudentRollNumberAsc(examId, subjectId);
    }

    @Transactional(readOnly = true)
    public List<Marks> filterMarks(Long examId, MarksApprovalStatus status) {
        return marksRepository.filterMarks(examId, status);
    }

    @Transactional(readOnly = true)
    public List<Marks> getPublishedResultsForStudent(Long studentId) {
        return marksRepository.findByStudentIdAndApprovalStatusOrderByExaminationStartDateDescSubjectCodeAsc(
                studentId, MarksApprovalStatus.PUBLISHED);
    }

    @Transactional(readOnly = true)
    public List<Marks> getPublishedResultsForStudentAndExam(Long studentId, Long examId) {
        return marksRepository.findByStudentIdAndExaminationIdAndApprovalStatus(
                studentId, examId, MarksApprovalStatus.PUBLISHED);
    }

    @Transactional
    public void saveOrSubmitMarks(Long teacherId, Long examId, Long subjectId, Long sectionId,
                                  Map<Long, MarksEntryInput> entries, boolean submitForApproval) {
        if (!tsaRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndActiveTrue(teacherId, subjectId, sectionId)) {
            throw new UnauthorizedActionException("You are not authorized to enter marks for this subject/section.");
        }

        Examination exam = examinationRepository.findById(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination not found"));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));

        if (exam.getStatus() == ExamStatus.RESULTS_PUBLISHED) {
            throw new BusinessValidationException("Results for this examination are already published and locked.");
        }

        List<Student> sectionStudents = studentRepository.findBySectionIdOrderByRollNumberAsc(sectionId);
        double maxTotal = subject.getTotalMaxMarks() > 0 ? subject.getTotalMaxMarks() : 100.0;

        for (Student student : sectionStudents) {
            MarksEntryInput input = entries.get(student.getId());
            if (input == null) continue;

            validateComponent("Internal", input.internalMarks(), subject.getMaxInternalMarks());
            validateComponent("Practical", input.practicalMarks(), subject.getMaxPracticalMarks());
            validateComponent("Assignment", input.assignmentMarks(), subject.getMaxAssignmentMarks());
            validateComponent("Examination", input.examMarks(), subject.getMaxExamMarks());

            Marks marks = marksRepository
                    .findByExaminationIdAndStudentIdAndSubjectId(examId, student.getId(), subjectId)
                    .orElseGet(Marks::new);

            if (marks.getApprovalStatus() == MarksApprovalStatus.APPROVED
                    || marks.getApprovalStatus() == MarksApprovalStatus.PUBLISHED) {
                continue;
            }

            double total = input.internalMarks() + input.practicalMarks() + input.assignmentMarks() + input.examMarks();
            double pct = GradeCalculator.calculatePercentage(total, maxTotal);

            marks.setExamination(exam);
            marks.setStudent(student);
            marks.setSubject(subject);
            marks.setEnteredByTeacher(teacher);
            marks.setInternalMarks(input.internalMarks());
            marks.setPracticalMarks(input.practicalMarks());
            marks.setAssignmentMarks(input.assignmentMarks());
            marks.setExamMarks(input.examMarks());
            marks.setTotalMarks(total);
            marks.setMaxTotalMarks(maxTotal);
            marks.setPercentage(pct);
            marks.setGrade(GradeCalculator.calculateGrade(pct));
            marks.setResultStatus(GradeCalculator.calculateResultStatus(pct));
            marks.setRemarks(input.remarks());
            marks.setApprovalStatus(submitForApproval ? MarksApprovalStatus.SUBMITTED : MarksApprovalStatus.DRAFT);
            if (submitForApproval) {
                marks.setSubmittedAt(LocalDateTime.now());
            }
            marksRepository.save(marks);
        }

        if (submitForApproval) {
            exam.setStatus(ExamStatus.MARKS_ENTRY);
            examinationRepository.save(exam);
            notificationService.notifyAdmins(
                    "Marks Submitted for Approval",
                    teacher.getUser().getFullName() + " submitted marks for " + subject.getCode() + " (" + exam.getName() + ").",
                    NotificationType.EXAM,
                    "/admin/marks?examId=" + examId + "&status=SUBMITTED"
            );
            activityLogService.log("Marks submitted", "Marks", OperationType.SUBMIT,
                    exam.getName() + " - " + subject.getCode(), "Submitted for admin approval");
        } else {
            activityLogService.log("Marks draft saved", "Marks", OperationType.UPDATE,
                    exam.getName() + " - " + subject.getCode(), null);
        }
    }

    @Transactional
    public void approveMarks(Long marksId) {
        Marks marks = marksRepository.findById(marksId)
                .orElseThrow(() -> new ResourceNotFoundException("Marks record not found"));
        marks.setApprovalStatus(MarksApprovalStatus.APPROVED);
        marks.setApprovedAt(LocalDateTime.now());
        marksRepository.save(marks);
        if (marks.getEnteredByTeacher() != null) {
            notificationService.notifyUser(marks.getEnteredByTeacher().getUser(),
                    "Marks Approved",
                    "Marks for " + marks.getSubject().getCode() + " (" + marks.getStudent().getRollNumber() + ") were approved.",
                    NotificationType.SUCCESS, "/teacher/marks");
        }
        activityLogService.log("Marks approved", "Marks", OperationType.APPROVE,
                marks.getSubject().getCode() + " - " + marks.getStudent().getRollNumber(), null);
    }

    @Transactional
    public void approveAllSubmittedForExam(Long examId) {
        List<Marks> submitted = marksRepository.filterMarks(examId, MarksApprovalStatus.SUBMITTED);
        for (Marks m : submitted) {
            m.setApprovalStatus(MarksApprovalStatus.APPROVED);
            m.setApprovedAt(LocalDateTime.now());
            marksRepository.save(m);
        }
        activityLogService.log("Approved all submitted marks", "Marks", OperationType.APPROVE,
                "Exam #" + examId, "Records approved: " + submitted.size());
    }

    @Transactional
    public void rejectMarks(Long marksId, String reason) {
        Marks marks = marksRepository.findById(marksId)
                .orElseThrow(() -> new ResourceNotFoundException("Marks record not found"));
        marks.setApprovalStatus(MarksApprovalStatus.REJECTED);
        marks.setRemarks(reason);
        marksRepository.save(marks);
        if (marks.getEnteredByTeacher() != null) {
            notificationService.notifyUser(marks.getEnteredByTeacher().getUser(),
                    "Marks Returned for Correction",
                    "Marks for " + marks.getSubject().getCode() + " (" + marks.getStudent().getRollNumber() + ") were rejected: " + reason,
                    NotificationType.WARNING, "/teacher/marks");
        }
        activityLogService.log("Marks rejected", "Marks", OperationType.REJECT,
                marks.getSubject().getCode() + " - " + marks.getStudent().getRollNumber(), reason);
    }

    @Transactional
    public int publishResults(Long examId) {
        Examination exam = examinationRepository.findById(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination not found"));
        List<Marks> approved = marksRepository.filterMarks(examId, MarksApprovalStatus.APPROVED);
        if (approved.isEmpty()) {
            throw new BusinessValidationException("No approved marks available to publish for this examination.");
        }

        LocalDateTime now = LocalDateTime.now();
        for (Marks m : approved) {
            m.setApprovalStatus(MarksApprovalStatus.PUBLISHED);
            m.setPublishedAt(now);
            marksRepository.save(m);
        }
        exam.setStatus(ExamStatus.RESULTS_PUBLISHED);
        examinationRepository.save(exam);

        approved.stream()
                .map(Marks::getStudent)
                .distinct()
                .forEach(student -> notificationService.notifyUser(
                        student.getUser(),
                        "Exam Results Published",
                        "Results for " + exam.getName() + " are now published. View and download your marksheet.",
                        NotificationType.RESULT,
                        "/student/results"));

        activityLogService.log("Result published", "Marks", OperationType.PUBLISH,
                exam.getName(), "Published records: " + approved.size());
        return approved.size();
    }

    private void validateComponent(String label, double value, int maxAllowed) {
        if (value < 0) {
            throw new BusinessValidationException(label + " marks cannot be negative.");
        }
        if (value > maxAllowed) {
            throw new BusinessValidationException(label + " marks (" + value + ") exceed maximum allowed (" + maxAllowed + ").");
        }
    }
}
