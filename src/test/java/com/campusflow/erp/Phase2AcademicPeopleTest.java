package com.campusflow.erp;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.entity.enums.SubjectType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.service.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Phase2AcademicPeopleTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AcademicService academicService;
    @Autowired private TeacherService teacherService;
    @Autowired private StudentService studentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private AssignmentMappingService mappingService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @PersistenceContext private EntityManager entityManager;

    @Test
    void academicHierarchyStudentEnrollmentAndTeacherMappingWork() {
        Department dept = academicService.saveDepartment(null, "IT", "Information Technology", "IT Dept", null, true);
        Course course = academicService.saveCourse(null, "BTECH-IT", "B.Tech IT", dept.getId(), 4, 8, "IT UG", true);

        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        Subject sub1 = academicService.saveSubject(null, "IT101", "Discrete Math", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Vikram Rao");
        tDto.setUsername("vikram.rao");
        tDto.setEmail("vikram@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-901");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Professor");
        Teacher teacher = teacherService.createTeacher(tDto);

        mappingService.assignTeacherToSubject(teacher.getId(), sub1.getId(), secA.getId(), "2026-2027");
        assertThat(mappingService.findMappingsForTeacher(teacher.getId())).hasSize(1);

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Neha Kapoor");
        sDto.setUsername("neha.kapoor");
        sDto.setEmail("neha@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-IT-001");
        sDto.setRollNumber("26IT001");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);

        assertThat(mappingService.findSubjectsForStudent(student.getId())).hasSize(1);

        // Cannot delete department with linked course/teacher/student
        assertThatThrownBy(() -> academicService.deleteDepartment(dept.getId()))
                .isInstanceOf(BusinessValidationException.class);

        // Employee creation
        Employee emp = employeeService.saveEmployee(null, "EMP-901", "Ramesh Babu", "ramesh@campusflow.edu",
                "9876543210", dept.getId(), "Office Clerk", null, RecordStatus.ACTIVE, "Campus Block A");
        assertThat(emp.getId()).isNotNull();
    }

    @Test
    void portalsEnforceRoleIsolationAndWorkEndToEnd() throws Exception {
        Department dept = academicService.saveDepartment(null, "ECE", "Electronics", "ECE Dept", null, true);
        Course course = academicService.saveCourse(null, "BE-ECE", "BE Electronics", dept.getId(), 4, 8, "ECE", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Kiran Das");
        sDto.setUsername("kiran.das");
        sDto.setEmail("kiran@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-ECE-01");
        sDto.setRollNumber("26ECE01");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);

        User admin = new User();
        admin.setUsername("adm2");
        admin.setEmail("adm2@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Two");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        mockMvc.perform(get("/admin/students").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/students"));

        mockMvc.perform(get("/admin/students").with(user(new CustomUserDetails(student.getUser()))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/student/profile")
                        .with(user(new CustomUserDetails(student.getUser())))
                        .with(csrf())
                        .param("phone", "9998887776")
                        .param("city", "Pune"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/profile"));

        Student updated = studentService.getStudent(student.getId());
        assertThat(updated.getPhone()).isEqualTo("9998887776");
        assertThat(updated.getCity()).isEqualTo("Pune");
        assertThat(updated.getRollNumber()).isEqualTo("26ECE01");
    }

    @Test
    void adminCanPermanentlyDeleteStudentTeacherAndEmployeeWithRegisteredIds() throws Exception {
        Department dept = academicService.saveDepartment(null, "ME", "Mechanical", "ME Dept", null, true);
        Course course = academicService.saveCourse(null, "BTECH-ME", "B.Tech ME", dept.getId(), 4, 8, "ME UG", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);
        Subject sub1 = academicService.saveSubject(null, "ME101", "Engineering Mechanics", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        User admin = new User();
        admin.setUsername("adm.del");
        admin.setEmail("admdel@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Deleter");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Manoj Nair");
        tDto.setUsername("manoj.nair");
        tDto.setEmail("manoj@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-DEL-1");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Lecturer");
        Teacher teacher = teacherService.createTeacher(tDto);
        Long teacherUserId = teacher.getUser().getId();
        mappingService.assignTeacherToSubject(teacher.getId(), sub1.getId(), secA.getId(), "2026-2027");
        academicService.saveDepartment(dept.getId(), dept.getCode(), dept.getName(), dept.getDescription(), teacher.getId(), true);

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Rohan Verma");
        sDto.setUsername("rohan.verma");
        sDto.setEmail("rohan@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-ME-DEL-1");
        sDto.setRollNumber("26ME001");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);
        Long studentUserId = student.getUser().getId();

        Employee emp = employeeService.saveEmployee(null, "EMP-DEL-1", "Suresh Kumar", "suresh@campusflow.edu",
                "9876500001", dept.getId(), "Lab Assistant", null, RecordStatus.ACTIVE, "Workshop");

        // Non-admin cannot delete
        mockMvc.perform(post("/admin/students/" + student.getId() + "/delete")
                        .with(user(new CustomUserDetails(student.getUser())))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        // Admin deletes student + registered login ID
        mockMvc.perform(post("/admin/students/" + student.getId() + "/delete")
                        .with(user(new CustomUserDetails(admin)))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/students"));

        assertThatThrownBy(() -> studentService.getStudent(student.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(userRepository.findById(studentUserId)).isEmpty();

        // Admin deletes teacher (even when assigned as HOD + subject teacher) + registered login ID
        mockMvc.perform(post("/admin/teachers/" + teacher.getId() + "/delete")
                        .with(user(new CustomUserDetails(admin)))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teachers"));

        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> teacherService.getTeacher(teacher.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(userRepository.findById(teacherUserId)).isEmpty();
        assertThat(academicService.getDepartment(dept.getId()).getHeadTeacherId()).isNull();

        // Admin deletes employee
        mockMvc.perform(post("/admin/employees/" + emp.getId() + "/delete")
                        .with(user(new CustomUserDetails(admin)))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/employees"));

        assertThatThrownBy(() -> employeeService.getEmployee(emp.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cascadingDepartmentCourseSemesterFiltersAndSingleSectionPerSemesterEnforced() throws Exception {
        Department cse = academicService.saveDepartment(null, "CSE", "Computer Science", "CSE", null, true);
        Department me = academicService.saveDepartment(null, "ME", "Mechanical", "ME", null, true);
        Course cseCourse = academicService.saveCourse(null, "BTECH-CSE", "B.Tech CSE", cse.getId(), 4, 8, "CSE", true);
        Course meCourse = academicService.saveCourse(null, "BTECH-ME", "B.Tech ME", me.getId(), 4, 8, "ME", true);

        Semester cseSem1 = academicService.findSemestersByCourse(cseCourse.getId()).get(0);
        assertThat(academicService.findSectionsBySemester(cseSem1.getId())).hasSize(1);

        // Single section per semester rule prevents creating a duplicate section
        assertThatThrownBy(() -> academicService.addSection(cseSem1.getId(), "B", 60))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("only one section");

        User admin = new User();
        admin.setUsername("adm.scope");
        admin.setEmail("admscope@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Scope");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        // API cascading checks
        mockMvc.perform(get("/api/academic/courses").param("departmentId", me.getId().toString())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BTECH-ME")))
                .andExpect(content().string(not(containsString("BTECH-CSE"))));

        mockMvc.perform(get("/api/academic/semesters").param("courseId", meCourse.getId().toString())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BTECH-ME")))
                .andExpect(content().string(not(containsString("BTECH-CSE"))));

        mockMvc.perform(get("/api/academic/semesters").param("departmentId", cse.getId().toString())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BTECH-CSE")))
                .andExpect(content().string(not(containsString("BTECH-ME"))));

        // Student filter page shows only BTECH-ME semesters when courseId=BTECH-ME
        mockMvc.perform(get("/admin/students").param("courseId", meCourse.getId().toString())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BTECH-ME • Semester 1")))
                .andExpect(content().string(not(containsString("BTECH-CSE • Semester 1"))));
    }

    @Test
    void indianTenDigitPhoneValidationEnforcedForStudentTeacherAndEmployee() throws Exception {
        Department dept = academicService.saveDepartment(null, "CE", "Civil Engineering", "CE Dept", null, true);
        Course course = academicService.saveCourse(null, "BTECH-CE", "B.Tech CE", dept.getId(), 4, 8, "CE UG", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        User admin = new User();
        admin.setUsername("adm.phone");
        admin.setEmail("admphone@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Phone");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        // Reject > 10 digits and non-Indian prefixes (starting 0-5)
        TeacherFormDto badTeacher = new TeacherFormDto();
        badTeacher.setFullName("Bad Phone Teacher");
        badTeacher.setEmail("badt@campusflow.edu");
        badTeacher.setDepartmentId(dept.getId());
        badTeacher.setDesignation("Lecturer");
        badTeacher.setPhone("98765432101"); // 11 digits
        assertThatThrownBy(() -> teacherService.createTeacher(badTeacher))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("10-digit Indian mobile");

        badTeacher.setPhone("5123456789"); // starts with 5 (invalid in India)
        assertThatThrownBy(() -> teacherService.createTeacher(badTeacher))
                .isInstanceOf(BusinessValidationException.class);

        badTeacher.setPhone("8123456789"); // valid Indian mobile
        Teacher savedTeacher = teacherService.createTeacher(badTeacher);
        assertThat(savedTeacher.getPhone()).isEqualTo("8123456789");

        // Student creation & self-profile update rejects >10 digits / non-Indian numbers
        StudentFormDto stuDto = new StudentFormDto();
        stuDto.setFullName("Student Phone");
        stuDto.setEmail("stuphone@campusflow.edu");
        stuDto.setDepartmentId(dept.getId());
        stuDto.setCourseId(course.getId());
        stuDto.setSemesterId(sem1.getId());
        stuDto.setSectionId(secA.getId());
        stuDto.setAcademicYear("2026-2027");
        stuDto.setPhone("1234567890");
        assertThatThrownBy(() -> studentService.createStudent(stuDto, null))
                .isInstanceOf(BusinessValidationException.class);

        stuDto.setPhone("7890123456");
        stuDto.setGuardianPhone("987654321099"); // 12 digits
        assertThatThrownBy(() -> studentService.createStudent(stuDto, null))
                .isInstanceOf(BusinessValidationException.class);

        stuDto.setGuardianPhone("6123456789");
        Student savedStudent = studentService.createStudent(stuDto, null);
        assertThat(savedStudent.getPhone()).isEqualTo("7890123456");
        assertThat(savedStudent.getGuardianPhone()).isEqualTo("6123456789");

        // Self-profile endpoint keeps old valid number and surfaces toastError when invalid phone submitted
        mockMvc.perform(post("/student/profile")
                        .with(user(new CustomUserDetails(savedStudent.getUser())))
                        .with(csrf())
                        .param("phone", "98765432101"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/profile"))
                .andExpect(flash().attributeExists("toastError"));
        assertThat(studentService.getStudent(savedStudent.getId()).getPhone()).isEqualTo("7890123456");

        // Employee service rejects non-Indian / >10 digit phone and accepts valid Indian number
        assertThatThrownBy(() -> employeeService.saveEmployee(null, "EMP-PH-1", "Emp One", "emp1@campusflow.edu",
                "0123456789", dept.getId(), "Clerk", null, RecordStatus.ACTIVE, null))
                .isInstanceOf(BusinessValidationException.class);

        Employee savedEmp = employeeService.saveEmployee(null, "EMP-PH-1", "Emp One", "emp1@campusflow.edu",
                "9123456789", dept.getId(), "Clerk", null, RecordStatus.ACTIVE, null);
        assertThat(savedEmp.getPhone()).isEqualTo("9123456789");

        // Admin MockMvc DTO validation rejects invalid phone gracefully on student form
        mockMvc.perform(post("/admin/students/save")
                        .with(user(new CustomUserDetails(admin)))
                        .with(csrf())
                        .param("fullName", "Invalid Phone Form Student")
                        .param("email", "badformstu@campusflow.edu")
                        .param("departmentId", dept.getId().toString())
                        .param("courseId", course.getId().toString())
                        .param("semesterId", sem1.getId().toString())
                        .param("sectionId", secA.getId().toString())
                        .param("academicYear", "2026-2027")
                        .param("phone", "987654321012"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/student-form"))
                .andExpect(model().attributeExists("errorMessage"));
    }
}
