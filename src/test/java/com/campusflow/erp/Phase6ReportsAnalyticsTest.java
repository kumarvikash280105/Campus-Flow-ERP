package com.campusflow.erp;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.StudentService;
import com.campusflow.erp.service.TeacherService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Phase6ReportsAnalyticsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AcademicService academicService;
    @Autowired private StudentService studentService;
    @Autowired private TeacherService teacherService;

    private User adminUser;
    private User studentUser;

    @BeforeEach
    void init() {
        adminUser = new User();
        adminUser.setUsername("adm6");
        adminUser.setEmail("adm6@campusflow.edu");
        adminUser.setPassword(passwordEncoder.encode("Pass@123"));
        adminUser.setFullName("Admin Six");
        adminUser.setRole(Role.ROLE_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        studentUser = new User();
        studentUser.setUsername("stu6");
        studentUser.setEmail("stu6@campusflow.edu");
        studentUser.setPassword(passwordEncoder.encode("Pass@123"));
        studentUser.setFullName("Student Six");
        studentUser.setRole(Role.ROLE_STUDENT);
        studentUser.setActive(true);
        studentUser = userRepository.save(studentUser);
    }

    @Test
    void analyticsEndpointAndExportsWorkForAdminOnly() throws Exception {
        mockMvc.perform(get("/api/admin/analytics")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentsByDepartment").exists())
                .andExpect(jsonPath("$.studentsBySemester").exists())
                .andExpect(jsonPath("$.attendanceStats").exists())
                .andExpect(jsonPath("$.examPerformance").exists())
                .andExpect(jsonPath("$.departmentStats").exists());

        mockMvc.perform(get("/api/admin/analytics")
                        .with(user(new CustomUserDetails(studentUser))))
                .andExpect(status().isForbidden());

        for (String type : new String[]{"students", "teachers", "departments", "attendance", "exams", "results", "subject-performance"}) {
            mockMvc.perform(get("/admin/reports").param("type", type)
                            .with(user(new CustomUserDetails(adminUser))))
                    .andExpect(status().isOk())
                    .andExpect(view().name("admin/reports"));
        }

        mockMvc.perform(get("/admin/reports/export")
                        .param("type", "students")
                        .param("format", "xlsx")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        mockMvc.perform(get("/admin/reports/export")
                        .param("type", "departments")
                        .param("format", "pdf")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        mockMvc.perform(get("/admin/activity-logs")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/activity-logs"));
    }

    @Test
    void idCardDownloadEndpointsWorkForAdminStudentAndTeacher() throws Exception {
        var dept = academicService.saveDepartment(null, "IDCSE", "Computer Science", "CS", null, true);
        var course = academicService.saveCourse(null, "ID-BTECH", "B.Tech CSE", dept.getId(), 4, 8, "UG", true);
        var sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        var secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Rohan Sharma");
        sDto.setUsername("rohan.login");
        sDto.setEmail("rohan.id@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-ID-001");
        sDto.setRollNumber("26ID001");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        sDto.setPhone("9876543210");
        var createdStudent = studentService.createStudent(sDto, null);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Kavita Rao");
        tDto.setUsername("kavita.login");
        tDto.setEmail("kavita.id@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-ID-001");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Assistant Professor");
        tDto.setQualification("Ph.D.");
        tDto.setPhone("9876501234");
        var createdTeacher = teacherService.createTeacher(tDto);

        // Admin downloading Student & Teacher ID Cards
        mockMvc.perform(get("/admin/students/" + createdStudent.getId() + "/id-card")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        mockMvc.perform(get("/admin/teachers/" + createdTeacher.getId() + "/id-card")
                        .with(user(new CustomUserDetails(adminUser))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        // Student downloading own ID Card (and blocked from Teacher endpoint)
        byte[] studentCardBytes = mockMvc.perform(get("/student/id-card")
                        .with(user(new CustomUserDetails(createdStudent.getUser()))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();

        try (PdfReader reader = new PdfReader(studentCardBytes)) {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            assertThat(text).contains("2026-2030 (4 Years)");
            assertThat(text).doesNotContain("Semester");
            assertThat(text).doesNotContain("Login ID");
            assertThat(text).doesNotContain("rohan.login");
        }

        mockMvc.perform(get("/teacher/id-card")
                        .with(user(new CustomUserDetails(createdStudent.getUser()))))
                .andExpect(status().isForbidden());

        // Teacher downloading own ID Card (and blocked from Admin endpoint)
        byte[] teacherCardBytes = mockMvc.perform(get("/teacher/id-card")
                        .with(user(new CustomUserDetails(createdTeacher.getUser()))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();

        try (PdfReader reader = new PdfReader(teacherCardBytes)) {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            assertThat(text).contains("FAC-ID-001");
            assertThat(text).doesNotContain("Login ID");
            assertThat(text).doesNotContain("kavita.login");
        }

        mockMvc.perform(get("/admin/students/" + createdStudent.getId() + "/id-card")
                        .with(user(new CustomUserDetails(createdTeacher.getUser()))))
                .andExpect(status().isForbidden());
    }
}
