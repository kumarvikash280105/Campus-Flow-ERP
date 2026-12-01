package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.*;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class StudyMaterialService {

    private final StudyMaterialRepository materialRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentRepository studentRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public StudyMaterialService(StudyMaterialRepository materialRepository,
                                SubjectRepository subjectRepository,
                                SectionRepository sectionRepository,
                                TeacherRepository teacherRepository,
                                TeacherSubjectAssignmentRepository tsaRepository,
                                StudentRepository studentRepository,
                                FileStorageService fileStorageService,
                                NotificationService notificationService,
                                ActivityLogService activityLogService) {
        this.materialRepository = materialRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.teacherRepository = teacherRepository;
        this.tsaRepository = tsaRepository;
        this.studentRepository = studentRepository;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<StudyMaterial> findAll() {
        return materialRepository.findAllByOrderByUploadDateDesc();
    }

    @Transactional(readOnly = true)
    public List<StudyMaterial> findUploadedByUser(Long userId) {
        return materialRepository.findByUploadedByUserIdOrderByUploadDateDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<StudyMaterial> findForStudent(Student student, Long subjectId, Long semesterId,
                                              MaterialCategory category, String keyword) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return materialRepository.findVisibleForStudent(
                student.getCourse().getId(),
                semesterId,
                student.getSection().getId(),
                subjectId,
                category,
                kw);
    }

    @Transactional(readOnly = true)
    public StudyMaterial getMaterial(Long id) {
        return materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study material not found"));
    }

    @Transactional
    public StudyMaterial uploadMaterial(User uploader, String title, String description,
                                        MaterialCategory category, Long subjectId, Long sectionId,
                                        MaterialVisibility visibility, MultipartFile file) {
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        Section section = null;
        if (sectionId != null) {
            section = sectionRepository.findById(sectionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        }

        if (uploader.getRole() == Role.ROLE_TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(uploader.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found"));
            boolean allowed = section != null
                    ? tsaRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndActiveTrue(teacher.getId(), subjectId, section.getId())
                    : tsaRepository.existsByTeacherIdAndSubjectIdAndActiveTrue(teacher.getId(), subjectId);
            if (!allowed) {
                throw new UnauthorizedActionException("You are only permitted to upload materials for your assigned subjects/sections.");
            }
        }

        String storedPath = fileStorageService.storeDocument(file, "materials");
        StudyMaterial material = new StudyMaterial();
        material.setTitle(title.trim());
        material.setDescription(description);
        material.setCategory(category);
        material.setSubject(subject);
        material.setCourse(subject.getCourse());
        material.setSemester(subject.getSemester());
        material.setSection(section);
        material.setDepartment(subject.getCourse().getDepartment());
        material.setUploadedByUser(uploader);
        material.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "material");
        material.setFilePath(storedPath);
        material.setFileType(file.getContentType());
        material.setFileSize(file.getSize());
        material.setVisibility(visibility != null ? visibility : MaterialVisibility.PUBLIC_COURSE);

        StudyMaterial saved = materialRepository.save(material);

        if (saved.getVisibility() != MaterialVisibility.HIDDEN) {
            List<Student> recipients = section != null
                    ? studentRepository.findBySectionIdOrderByRollNumberAsc(section.getId())
                    : studentRepository.findByCourseIdAndSemesterIdOrderByRollNumberAsc(
                    subject.getCourse().getId(), subject.getSemester().getId());
            for (Student st : recipients) {
                notificationService.notifyUser(st.getUser(),
                        "New Study Material",
                        subject.getCode() + ": " + saved.getTitle() + " (" + category.getLabel() + ")",
                        NotificationType.MATERIAL, "/student/materials");
            }
        }

        activityLogService.log("Study material uploaded", "Study Materials", OperationType.UPLOAD,
                subject.getCode() + " - " + saved.getTitle(), saved.getFileName());
        return saved;
    }

    @Transactional
    public void deleteMaterial(Long id, User actor) {
        StudyMaterial mat = getMaterial(id);
        if (actor.getRole() != Role.ROLE_ADMIN && !mat.getUploadedByUser().getId().equals(actor.getId())) {
            throw new UnauthorizedActionException("You cannot delete another user's study material.");
        }
        fileStorageService.deleteQuietly(mat.getFilePath());
        materialRepository.delete(mat);
        activityLogService.log("Deleted study material", "Study Materials", OperationType.DELETE, mat.getTitle(), null);
    }
}
