package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AssignmentMappingService {

    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentSubjectAssignmentRepository ssaRepository;
    private final TeacherRepository teacherRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public AssignmentMappingService(TeacherSubjectAssignmentRepository tsaRepository,
                                    StudentSubjectAssignmentRepository ssaRepository,
                                    TeacherRepository teacherRepository,
                                    SubjectRepository subjectRepository,
                                    SectionRepository sectionRepository,
                                    StudentRepository studentRepository,
                                    NotificationService notificationService,
                                    ActivityLogService activityLogService) {
        this.tsaRepository = tsaRepository;
        this.ssaRepository = ssaRepository;
        this.teacherRepository = teacherRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<TeacherSubjectAssignment> findAllActiveMappings() {
        return tsaRepository.findAllActiveDetailed();
    }

    @Transactional(readOnly = true)
    public List<TeacherSubjectAssignment> findMappingsForTeacher(Long teacherId) {
        return tsaRepository.findByTeacherIdAndActiveTrue(teacherId);
    }

    @Transactional(readOnly = true)
    public List<StudentSubjectAssignment> findSubjectsForStudent(Long studentId) {
        return ssaRepository.findByStudentIdOrderBySubjectCodeAsc(studentId);
    }

    @Transactional
    public TeacherSubjectAssignment assignTeacherToSubject(Long teacherId, Long subjectId, Long sectionId, String academicYear) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        if (!section.getSemester().getId().equals(subject.getSemester().getId())) {
            throw new BusinessValidationException("Section semester must match the subject's semester.");
        }

        String year = (academicYear == null || academicYear.isBlank()) ? "2026-2027" : academicYear.trim();
        var existing = tsaRepository.findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYear(teacherId, subjectId, sectionId, year);
        if (existing.isPresent()) {
            TeacherSubjectAssignment m = existing.get();
            if (m.isActive()) {
                throw new ConflictException("This teacher is already assigned to this subject and section for " + year);
            }
            m.setActive(true);
            return tsaRepository.save(m);
        }

        TeacherSubjectAssignment mapping = new TeacherSubjectAssignment();
        mapping.setTeacher(teacher);
        mapping.setSubject(subject);
        mapping.setSection(section);
        mapping.setAcademicYear(year);
        mapping.setActive(true);
        TeacherSubjectAssignment saved = tsaRepository.save(mapping);

        notificationService.notifyUser(teacher.getUser(),
                "New Class Assignment",
                "You have been assigned " + subject.getCode() + " (" + subject.getName() + ") for " +
                        section.getSemester().getCourse().getCode() + " " + section.getSemester().getName() + " Sec " + section.getName(),
                NotificationType.INFO, "/teacher/subjects");

        activityLogService.log("Assigned teacher to subject", "Academic Mapping", OperationType.CREATE,
                teacher.getEmployeeId() + " -> " + subject.getCode() + " (Sec " + section.getName() + ")", null);
        return saved;
    }

    @Transactional
    public void removeTeacherAssignment(Long mappingId) {
        TeacherSubjectAssignment mapping = tsaRepository.findById(mappingId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment mapping not found"));
        mapping.setActive(false);
        tsaRepository.save(mapping);
        activityLogService.log("Removed teacher assignment", "Academic Mapping", OperationType.DELETE,
                mapping.getTeacher().getEmployeeId() + " -> " + mapping.getSubject().getCode(), null);
    }

    @Transactional
    public int syncSemesterStudentsToSubject(Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
        List<Student> students = studentRepository.findByCourseIdAndSemesterIdOrderByRollNumberAsc(
                subject.getCourse().getId(), subject.getSemester().getId());
        int count = 0;
        for (Student s : students) {
            if (!ssaRepository.existsByStudentIdAndSubjectIdAndAcademicYear(s.getId(), subject.getId(), s.getAcademicYear())) {
                StudentSubjectAssignment ssa = new StudentSubjectAssignment();
                ssa.setStudent(s);
                ssa.setSubject(subject);
                ssa.setSemester(s.getSemester());
                ssa.setAcademicYear(s.getAcademicYear());
                ssaRepository.save(ssa);
                count++;
            }
        }
        return count;
    }
}
