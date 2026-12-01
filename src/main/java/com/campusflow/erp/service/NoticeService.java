package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.*;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@Service
public class NoticeService {

    private final NoticeRepository noticeRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public NoticeService(NoticeRepository noticeRepository,
                         DepartmentRepository departmentRepository,
                         SemesterRepository semesterRepository,
                         UserRepository userRepository,
                         FileStorageService fileStorageService,
                         NotificationService notificationService,
                         ActivityLogService activityLogService) {
        this.noticeRepository = noticeRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<Notice> findAll() {
        return noticeRepository.findAllByOrderByPublishDateDescCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<Notice> findLatestForAdmin() {
        return noticeRepository.findTop5ByActiveTrueOrderByPublishDateDescCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<Notice> findRelevantForStudent(Student student) {
        return noticeRepository.findRelevantNotices(
                LocalDate.now(), NoticeAudience.STUDENTS,
                student.getDepartment().getId(), student.getSemester().getId());
    }

    @Transactional(readOnly = true)
    public List<Notice> findRelevantForTeacher(Teacher teacher) {
        return noticeRepository.findRelevantNotices(
                LocalDate.now(), NoticeAudience.TEACHERS,
                teacher.getDepartment().getId(), null);
    }

    @Transactional(readOnly = true)
    public Notice getNotice(Long id) {
        return noticeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notice not found"));
    }

    @Transactional
    public Notice saveNotice(Long id, String title, String content, NoticeCategory category,
                             NoticeAudience audience, Long departmentId, Long semesterId,
                             LocalDate publishDate, LocalDate expiryDate, boolean active,
                             User creator, MultipartFile attachment) {
        if (expiryDate != null && publishDate != null && expiryDate.isBefore(publishDate)) {
            throw new BusinessValidationException("Expiry date cannot be before publish date.");
        }

        Notice notice = (id != null) ? getNotice(id) : new Notice();
        notice.setTitle(title.trim());
        notice.setContent(content.trim());
        notice.setCategory(category);
        notice.setAudience(audience != null ? audience : NoticeAudience.ALL);
        notice.setDepartment(departmentId != null ? departmentRepository.findById(departmentId).orElse(null) : null);
        notice.setSemester(semesterId != null ? semesterRepository.findById(semesterId).orElse(null) : null);
        notice.setPublishDate(publishDate != null ? publishDate : LocalDate.now());
        notice.setExpiryDate(expiryDate);
        notice.setActive(active);
        if (id == null) {
            notice.setCreatedByUser(creator);
        }

        if (attachment != null && !attachment.isEmpty()) {
            fileStorageService.deleteQuietly(notice.getAttachmentPath());
            notice.setAttachmentPath(fileStorageService.storeDocument(attachment, "notices"));
            notice.setAttachmentName(attachment.getOriginalFilename());
        }

        Notice saved = noticeRepository.save(notice);

        if (id == null && active) {
            if (audience == NoticeAudience.ALL || audience == NoticeAudience.STUDENTS) {
                notificationService.notifyUsers(
                        userRepository.findByRoleAndActiveTrue(Role.ROLE_STUDENT),
                        "Notice: " + saved.getTitle(),
                        "Category: " + category.name(),
                        NotificationType.NOTICE, "/student/notices");
            }
            if (audience == NoticeAudience.ALL || audience == NoticeAudience.TEACHERS) {
                notificationService.notifyUsers(
                        userRepository.findByRoleAndActiveTrue(Role.ROLE_TEACHER),
                        "Notice: " + saved.getTitle(),
                        "Category: " + category.name(),
                        NotificationType.NOTICE, "/teacher/notices");
            }
        }

        activityLogService.log((id == null ? "Published" : "Updated") + " notice",
                "Notices", id == null ? OperationType.PUBLISH : OperationType.UPDATE,
                saved.getTitle(), "Audience: " + saved.getAudience());
        return saved;
    }

    @Transactional
    public void deleteNotice(Long id) {
        Notice notice = getNotice(id);
        fileStorageService.deleteQuietly(notice.getAttachmentPath());
        noticeRepository.delete(notice);
        activityLogService.log("Deleted notice", "Notices", OperationType.DELETE, notice.getTitle(), null);
    }
}
