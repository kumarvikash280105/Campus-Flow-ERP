package com.campusflow.erp;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.*;
import com.campusflow.erp.exception.FileStorageException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.NotificationRepository;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Phase5ContentTest {

    @Autowired private AcademicService academicService;
    @Autowired private TeacherService teacherService;
    @Autowired private StudentService studentService;
    @Autowired private AssignmentMappingService mappingService;
    @Autowired private StudyMaterialService materialService;
    @Autowired private AssignmentService assignmentService;
    @Autowired private NoticeService noticeService;
    @Autowired private NotificationService notificationService;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void materialsAssignmentsAndNoticesWorkflowsWork() {
        Department dept = academicService.saveDepartment(null, "BIO", "Biotechnology", "Bio", null, true);
        Course course = academicService.saveCourse(null, "BSC-BIO", "B.Sc Bio", dept.getId(), 3, 6, "Bio", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);
        Subject subj = academicService.saveSubject(null, "BIO101", "Genetics", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Bio");
        tDto.setUsername("prof.bio");
        tDto.setEmail("bio@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-BIO1");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Professor");
        Teacher teacher = teacherService.createTeacher(tDto);
        mappingService.assignTeacherToSubject(teacher.getId(), subj.getId(), secA.getId(), "2026-2027");

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Megha Roy");
        sDto.setUsername("megha.roy");
        sDto.setEmail("megha@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-BIO-01");
        sDto.setRollNumber("26BIO01");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);

        // Unsupported file extension rejected
        MockMultipartFile exeFile = new MockMultipartFile("file", "virus.exe", "application/octet-stream", "bad".getBytes());
        assertThatThrownBy(() -> materialService.uploadMaterial(teacher.getUser(), "Bad", "desc",
                MaterialCategory.NOTES, subj.getId(), secA.getId(), MaterialVisibility.SECTION_ONLY, exeFile))
                .isInstanceOf(FileStorageException.class);

        // Valid PDF material uploaded & visible to student
        MockMultipartFile pdfFile = new MockMultipartFile("file", "notes.pdf", "application/pdf", "PDF content".getBytes());
        StudyMaterial mat = materialService.uploadMaterial(teacher.getUser(), "Unit 1 Notes", "Intro",
                MaterialCategory.NOTES, subj.getId(), secA.getId(), MaterialVisibility.SECTION_ONLY, pdfFile);
        assertThat(mat.getId()).isNotNull();
        assertThat(materialService.findForStudent(student, subj.getId(), sem1.getId(), MaterialCategory.NOTES, "Unit")).hasSize(1);

        // Assignment create -> submit -> evaluate
        Assignment assignment = assignmentService.createAssignment(teacher.getId(), subj.getId(), secA.getId(),
                "Lab Report 1", "Write summary", 25, LocalDateTime.now().plusDays(3), null);

        MockMultipartFile subFile = new MockMultipartFile("file", "report.docx", "application/msword", "Answer".getBytes());
        AssignmentSubmission submission = assignmentService.submitAssignment(assignment.getId(), student, "Completed report", subFile);
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.SUBMITTED);

        AssignmentSubmission evaluated = assignmentService.evaluateSubmission(submission.getId(), teacher, 23.0, "Well written");
        assertThat(evaluated.getStatus()).isEqualTo(SubmissionStatus.EVALUATED);
        assertThat(evaluated.getMarksObtained()).isEqualTo(23.0);

        // Notice targeted to students
        User admin = new User();
        admin.setUsername("adm5");
        admin.setEmail("adm5@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Pass@123"));
        admin.setFullName("Admin Five");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        noticeService.saveNotice(null, "Bio Dept Seminar", "Room 201", NoticeCategory.ACADEMIC,
                NoticeAudience.STUDENTS, dept.getId(), sem1.getId(), LocalDate.now(), LocalDate.now().plusDays(5), true, admin, null);
        assertThat(noticeService.findRelevantForStudent(student)).hasSize(1);
    }

    @Test
    void studentNotificationsOlderThan48HoursAreAutomaticallyRemoved() {
        User stuUser = new User();
        stuUser.setUsername("stu.ttl48");
        stuUser.setEmail("stuttl48@campusflow.edu");
        stuUser.setPassword(passwordEncoder.encode("Pass@123"));
        stuUser.setFullName("Student TTL");
        stuUser.setRole(Role.ROLE_STUDENT);
        stuUser.setActive(true);
        stuUser = userRepository.save(stuUser);

        User teacherUser = new User();
        teacherUser.setUsername("tchr.ttl48");
        teacherUser.setEmail("tchrttl48@campusflow.edu");
        teacherUser.setPassword(passwordEncoder.encode("Pass@123"));
        teacherUser.setFullName("Teacher TTL");
        teacherUser.setRole(Role.ROLE_TEACHER);
        teacherUser.setActive(true);
        teacherUser = userRepository.save(teacherUser);

        // Old student notification (49h ago) -> should be auto-removed
        Notification oldStuNotif = new Notification();
        oldStuNotif.setRecipient(stuUser);
        oldStuNotif.setTitle("Expired Notice");
        oldStuNotif.setMessage("Older than 48 hours");
        oldStuNotif.setType(NotificationType.INFO);
        oldStuNotif.setCreatedAt(LocalDateTime.now().minusHours(49));
        notificationRepository.save(oldStuNotif);

        // Recent student notification (12h ago) -> should remain
        Notification recentStuNotif = new Notification();
        recentStuNotif.setRecipient(stuUser);
        recentStuNotif.setTitle("Active Notice");
        recentStuNotif.setMessage("Within 48 hours");
        recentStuNotif.setType(NotificationType.INFO);
        recentStuNotif.setCreatedAt(LocalDateTime.now().minusHours(12));
        notificationRepository.save(recentStuNotif);

        // Old teacher notification (49h ago) -> must NOT be deleted by student cleanup
        Notification oldTeacherNotif = new Notification();
        oldTeacherNotif.setRecipient(teacherUser);
        oldTeacherNotif.setTitle("Faculty Notice");
        oldTeacherNotif.setMessage("Teacher notification retained");
        oldTeacherNotif.setType(NotificationType.INFO);
        oldTeacherNotif.setCreatedAt(LocalDateTime.now().minusHours(49));
        notificationRepository.save(oldTeacherNotif);

        var activePage = notificationService.getNotifications(stuUser.getId(), PageRequest.of(0, 10));
        assertThat(activePage.getContent())
                .extracting(Notification::getTitle)
                .containsExactly("Active Notice");

        // Scheduled background purge also keeps teacher notifications untouched
        notificationService.purgeExpiredStudentNotifications();
        assertThat(notificationService.getRecentNotifications(teacherUser.getId()))
                .extracting(Notification::getTitle)
                .containsExactly("Faculty Notice");
    }
}
