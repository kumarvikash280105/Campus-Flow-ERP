package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.AssignmentStatus;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.SubmissionStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final TeacherRepository teacherRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentRepository studentRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             AssignmentSubmissionRepository submissionRepository,
                             TeacherRepository teacherRepository,
                             SubjectRepository subjectRepository,
                             SectionRepository sectionRepository,
                             TeacherSubjectAssignmentRepository tsaRepository,
                             StudentRepository studentRepository,
                             FileStorageService fileStorageService,
                             NotificationService notificationService,
                             ActivityLogService activityLogService) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.teacherRepository = teacherRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.tsaRepository = tsaRepository;
        this.studentRepository = studentRepository;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<Assignment> findByTeacher(Long teacherId) {
        return assignmentRepository.findByTeacherIdOrderByDueDateDesc(teacherId);
    }

    @Transactional(readOnly = true)
    public List<Assignment> findForStudent(Student student) {
        return assignmentRepository.findBySectionIdOrderByDueDateDesc(student.getSection().getId());
    }

    @Transactional(readOnly = true)
    public Assignment getAssignment(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));
    }

    @Transactional(readOnly = true)
    public AssignmentSubmission getSubmission(Long id) {
        return submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment submission not found"));
    }

    @Transactional(readOnly = true)
    public List<AssignmentSubmission> getSubmissionsForAssignment(Long assignmentId) {
        return submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId);
    }

    @Transactional(readOnly = true)
    public Optional<AssignmentSubmission> findStudentSubmission(Long assignmentId, Long studentId) {
        return submissionRepository.findByAssignmentIdAndStudentId(assignmentId, studentId);
    }

    @Transactional
    public Assignment createAssignment(Long teacherId, Long subjectId, Long sectionId,
                                       String title, String description, int maxMarks,
                                       LocalDateTime dueDate, MultipartFile attachment) {
        if (!tsaRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndActiveTrue(teacherId, subjectId, sectionId)) {
            throw new UnauthorizedActionException("You are not assigned to this subject and section.");
        }
        if (dueDate == null) {
            throw new BusinessValidationException("Submission deadline is required.");
        }
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        Assignment assignment = new Assignment();
        assignment.setTitle(title.trim());
        assignment.setDescription(description);
        assignment.setSubject(subject);
        assignment.setCourse(section.getSemester().getCourse());
        assignment.setSemester(section.getSemester());
        assignment.setSection(section);
        assignment.setTeacher(teacher);
        assignment.setMaxMarks(maxMarks > 0 ? maxMarks : 100);
        assignment.setDueDate(dueDate);
        assignment.setStatus(AssignmentStatus.ACTIVE);

        if (attachment != null && !attachment.isEmpty()) {
            assignment.setAttachmentPath(fileStorageService.storeDocument(attachment, "assignments"));
            assignment.setAttachmentName(attachment.getOriginalFilename());
        }

        Assignment saved = assignmentRepository.save(assignment);

        List<Student> students = studentRepository.findBySectionIdOrderByRollNumberAsc(sectionId);
        for (Student s : students) {
            notificationService.notifyUser(s.getUser(),
                    "New Assignment Posted",
                    subject.getCode() + ": " + saved.getTitle() + " (Due: " + dueDate.toLocalDate() + ")",
                    NotificationType.ASSIGNMENT, "/student/assignments");
        }

        activityLogService.log("Created assignment", "Assignments", OperationType.CREATE,
                subject.getCode() + " - " + saved.getTitle(), "Sec " + section.getName());
        return saved;
    }

    @Transactional
    public AssignmentSubmission submitAssignment(Long assignmentId, Student student,
                                                 String submissionText, MultipartFile file) {
        Assignment assignment = getAssignment(assignmentId);
        if (!assignment.getSection().getId().equals(student.getSection().getId())) {
            throw new UnauthorizedActionException("This assignment is not assigned to your class section.");
        }
        if (assignment.getStatus() == AssignmentStatus.CLOSED) {
            throw new BusinessValidationException("This assignment is closed for submissions.");
        }
        if ((submissionText == null || submissionText.isBlank()) && (file == null || file.isEmpty())) {
            throw new BusinessValidationException("Provide submission notes or attach a file.");
        }

        AssignmentSubmission submission = submissionRepository
                .findByAssignmentIdAndStudentId(assignmentId, student.getId())
                .orElseGet(AssignmentSubmission::new);

        if (submission.getStatus() == SubmissionStatus.EVALUATED) {
            throw new BusinessValidationException("This submission has already been evaluated and locked.");
        }

        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setSubmissionText(submissionText);
        submission.setSubmittedAt(LocalDateTime.now());
        submission.setStatus(LocalDateTime.now().isAfter(assignment.getDueDate())
                ? SubmissionStatus.LATE : SubmissionStatus.SUBMITTED);

        if (file != null && !file.isEmpty()) {
            fileStorageService.deleteQuietly(submission.getFilePath());
            submission.setFilePath(fileStorageService.storeDocument(file, "submissions"));
            submission.setFileName(file.getOriginalFilename());
        }

        AssignmentSubmission saved = submissionRepository.save(submission);

        notificationService.notifyUser(assignment.getTeacher().getUser(),
                "New Assignment Submission",
                student.getUser().getFullName() + " (" + student.getRollNumber() + ") submitted " + assignment.getTitle(),
                NotificationType.ASSIGNMENT, "/teacher/assignments/" + assignmentId + "/submissions");

        activityLogService.log("Submitted assignment", "Assignments", OperationType.SUBMIT,
                assignment.getTitle() + " by " + student.getRollNumber(), null);
        return saved;
    }

    @Transactional
    public AssignmentSubmission evaluateSubmission(Long submissionId, Teacher teacher, double marksObtained, String feedback) {
        AssignmentSubmission sub = getSubmission(submissionId);
        Assignment assignment = sub.getAssignment();
        if (!assignment.getTeacher().getId().equals(teacher.getId())) {
            throw new UnauthorizedActionException("Only the assigning teacher can evaluate this submission.");
        }
        if (marksObtained < 0 || marksObtained > assignment.getMaxMarks()) {
            throw new BusinessValidationException("Marks must be between 0 and " + assignment.getMaxMarks());
        }

        sub.setMarksObtained(marksObtained);
        sub.setFeedback(feedback);
        sub.setStatus(SubmissionStatus.EVALUATED);
        sub.setEvaluatedAt(LocalDateTime.now());
        sub.setEvaluatedByTeacher(teacher);
        AssignmentSubmission saved = submissionRepository.save(sub);

        notificationService.notifyUser(sub.getStudent().getUser(),
                "Assignment Evaluated",
                assignment.getTitle() + " evaluated: " + marksObtained + "/" + assignment.getMaxMarks(),
                NotificationType.ASSIGNMENT, "/student/assignments");

        activityLogService.log("Evaluated assignment submission", "Assignments", OperationType.UPDATE,
                assignment.getTitle() + " (" + sub.getStudent().getRollNumber() + ")", "Score: " + marksObtained);
        return saved;
    }
}
