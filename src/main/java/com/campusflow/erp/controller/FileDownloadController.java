package com.campusflow.erp.controller;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.MaterialVisibility;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.security.SecurityHelper;
import com.campusflow.erp.service.*;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/files")
public class FileDownloadController {

    private final FileStorageService fileStorageService;
    private final StudyMaterialService materialService;
    private final AssignmentService assignmentService;
    private final NoticeService noticeService;
    private final StudentService studentService;
    private final SecurityHelper securityHelper;

    public FileDownloadController(FileStorageService fileStorageService,
                                  StudyMaterialService materialService,
                                  AssignmentService assignmentService,
                                  NoticeService noticeService,
                                  StudentService studentService,
                                  SecurityHelper securityHelper) {
        this.fileStorageService = fileStorageService;
        this.materialService = materialService;
        this.assignmentService = assignmentService;
        this.noticeService = noticeService;
        this.studentService = studentService;
        this.securityHelper = securityHelper;
    }

    @GetMapping("/material/{id}")
    public ResponseEntity<Resource> downloadMaterial(@PathVariable Long id) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        StudyMaterial mat = materialService.getMaterial(id);
        if (user.getRole() == Role.ROLE_STUDENT) {
            Student student = studentService.getStudentByUserId(user.getId());
            if (mat.getVisibility() == MaterialVisibility.HIDDEN
                    || !mat.getCourse().getId().equals(student.getCourse().getId())
                    || (mat.getSection() != null && !mat.getSection().getId().equals(student.getSection().getId()))) {
                throw new UnauthorizedActionException("You are not authorized to download this study material.");
            }
        }
        return downloadResponse(mat.getFilePath(), mat.getFileName());
    }

    @GetMapping("/assignment/{id}")
    public ResponseEntity<Resource> downloadAssignmentAttachment(@PathVariable Long id) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        Assignment assignment = assignmentService.getAssignment(id);
        if (assignment.getAttachmentPath() == null) {
            throw new ResourceNotFoundException("No attachment available for this assignment.");
        }
        if (user.getRole() == Role.ROLE_STUDENT) {
            Student student = studentService.getStudentByUserId(user.getId());
            if (!assignment.getSection().getId().equals(student.getSection().getId())) {
                throw new UnauthorizedActionException("Unauthorized assignment access.");
            }
        }
        return downloadResponse(assignment.getAttachmentPath(), assignment.getAttachmentName());
    }

    @GetMapping("/submission/{id}")
    public ResponseEntity<Resource> downloadSubmission(@PathVariable Long id) {
        CustomUserDetails user = securityHelper.requireCurrentPrincipal();
        AssignmentSubmission sub = assignmentService.getSubmission(id);
        if (sub.getFilePath() == null) {
            throw new ResourceNotFoundException("No file uploaded for this submission.");
        }
        if (user.getRole() == Role.ROLE_STUDENT && !sub.getStudent().getUser().getId().equals(user.getId())) {
            throw new UnauthorizedActionException("Cannot download another student's submission.");
        }
        if (user.getRole() == Role.ROLE_TEACHER && !sub.getAssignment().getTeacher().getUser().getId().equals(user.getId())) {
            throw new UnauthorizedActionException("Unauthorized submission access.");
        }
        return downloadResponse(sub.getFilePath(), sub.getFileName());
    }

    @GetMapping("/notice/{id}")
    public ResponseEntity<Resource> downloadNoticeAttachment(@PathVariable Long id) {
        securityHelper.requireCurrentPrincipal();
        Notice notice = noticeService.getNotice(id);
        if (notice.getAttachmentPath() == null) {
            throw new ResourceNotFoundException("No attachment on this notice.");
        }
        return downloadResponse(notice.getAttachmentPath(), notice.getAttachmentName());
    }

    private ResponseEntity<Resource> downloadResponse(String path, String originalFilename) {
        Resource resource = fileStorageService.loadAsResource(path);
        String name = originalFilename != null ? originalFilename : "download";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name.replace("\"", "") + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }
}
