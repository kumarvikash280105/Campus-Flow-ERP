package com.campusflow.erp;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.entity.enums.SubjectType;
import com.campusflow.erp.entity.enums.TeacherAttendanceStatus;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.UserRepository;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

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
class Phase3TimetableAttendanceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AcademicService academicService;
    @Autowired private TeacherService teacherService;
    @Autowired private StudentService studentService;
    @Autowired private AssignmentMappingService mappingService;
    @Autowired private TimetableService timetableService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private TeacherAttendanceService teacherAttendanceService;
    @Autowired private NotificationService notificationService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void timetableConflictDetectionAndAttendanceWarningsWork() {
        Department dept = academicService.saveDepartment(null, "ME", "Mechanical", "ME", null, true);
        Course course = academicService.saveCourse(null, "BTECH-ME", "B.Tech ME", dept.getId(), 4, 8, "ME", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Semester sem2 = academicService.findSemestersByCourse(course.getId()).get(1);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);
        Section secB = academicService.findSectionsBySemester(sem2.getId()).get(0);
        Subject thermo = academicService.saveSubject(null, "ME101", "Thermodynamics", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);
        Subject thermoLab = academicService.saveSubject(null, "ME103", "Applied Mechanics", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);
        Subject fluid = academicService.saveSubject(null, "ME201", "Fluid Mechanics", course.getId(), sem2.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. A. Sen");
        tDto.setUsername("a.sen");
        tDto.setEmail("asen@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-ME1");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Professor");
        Teacher t1 = teacherService.createTeacher(tDto);

        TeacherFormDto tDto2 = new TeacherFormDto();
        tDto2.setFullName("Prof. B. Roy");
        tDto2.setUsername("b.roy");
        tDto2.setEmail("broy@campusflow.edu");
        tDto2.setPassword("Pass@123");
        tDto2.setEmployeeId("FAC-ME2");
        tDto2.setDepartmentId(dept.getId());
        tDto2.setDesignation("Lecturer");
        Teacher t2 = teacherService.createTeacher(tDto2);

        // Schedule t1 in Room R101 for Sec A
        timetableService.createEntry(secA.getId(), thermo.getId(), t1.getId(),
                DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "R101", "2026-2027");

        // Teacher conflict
        assertThatThrownBy(() -> timetableService.createEntry(secB.getId(), fluid.getId(), t1.getId(),
                DayOfWeek.MONDAY, LocalTime.of(9, 30), LocalTime.of(10, 30), "R102", "2026-2027"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Teacher conflict");

        // Room conflict
        assertThatThrownBy(() -> timetableService.createEntry(secB.getId(), fluid.getId(), t2.getId(),
                DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "R101", "2026-2027"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Room conflict");

        // Section conflict
        assertThatThrownBy(() -> timetableService.createEntry(secA.getId(), thermoLab.getId(), t2.getId(),
                DayOfWeek.MONDAY, LocalTime.of(9, 15), LocalTime.of(9, 45), "R103", "2026-2027"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Section conflict");

        // Attendance permission & low attendance warning check
        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Dev Kumar");
        sDto.setUsername("dev.kumar");
        sDto.setEmail("dev@campusflow.edu");
        sDto.setPassword("Pass@123");
        sDto.setRegistrationNumber("REG-ME-01");
        sDto.setRollNumber("26ME01");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);

        // Unassigned teacher t2 cannot mark attendance
        assertThatThrownBy(() -> attendanceService.submitAttendance(t2.getId(), secA.getId(), thermo.getId(),
                LocalDate.now(), Map.of(student.getId(), AttendanceStatus.PRESENT), Map.of()))
                .isInstanceOf(UnauthorizedActionException.class);

        mappingService.assignTeacherToSubject(t1.getId(), thermo.getId(), secA.getId(), "2026-2027");
        attendanceService.submitAttendance(t1.getId(), secA.getId(), thermo.getId(),
                LocalDate.now().minusDays(1), Map.of(student.getId(), AttendanceStatus.ABSENT), Map.of());

        assertThat(attendanceService.getOverallPercentage(student.getId())).isEqualTo(0.0);
        assertThat(notificationService.getUnreadCount(student.getUser().getId())).isGreaterThanOrEqualTo(1);
    }

    @Test
    void teacherSelfAttendanceAndAdminTeacherAttendanceSlotWorkEndToEnd() throws Exception {
        Department dept = academicService.saveDepartment(null, "CSX", "CS Faculty", "CS", null, true);
        Course course = academicService.saveCourse(null, "BTECH-CSX", "B.Tech CSX", dept.getId(), 4, 8, "CSX", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        User admin = new User();
        admin.setUsername("adm.tatt");
        admin.setEmail("admtatt@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Attendance");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Kavita Verma");
        tDto.setEmail("kavita@campusflow.edu");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Assistant Professor");
        Teacher teacher = teacherService.createTeacher(tDto);

        StudentFormDto sDto = new StudentFormDto();
        sDto.setFullName("Aman Singh");
        sDto.setEmail("aman.tatt@campusflow.edu");
        sDto.setDepartmentId(dept.getId());
        sDto.setCourseId(course.getId());
        sDto.setSemesterId(sem1.getId());
        sDto.setSectionId(secA.getId());
        sDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(sDto, null);

        String today = LocalDate.now().toString();

        // Student cannot access Teacher Self-Attendance or Admin Teacher Attendance
        mockMvc.perform(get("/teacher/self-attendance").with(user(new CustomUserDetails(student.getUser()))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/teacher-attendance").with(user(new CustomUserDetails(student.getUser()))))
                .andExpect(status().isForbidden());

        // Teacher logs in and marks own attendance
        mockMvc.perform(get("/teacher/self-attendance").with(user(new CustomUserDetails(teacher.getUser()))))
                .andExpect(status().isOk())
                .andExpect(view().name("teacher/self-attendance"));

        mockMvc.perform(post("/teacher/self-attendance")
                        .with(user(new CustomUserDetails(teacher.getUser())))
                        .with(csrf())
                        .param("attendanceDate", today)
                        .param("status", "PRESENT")
                        .param("remarks", "Checked in on time"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/teacher/self-attendance?date=" + today));

        var selfRecord = teacherAttendanceService.findByTeacherAndDate(teacher.getId(), LocalDate.now()).orElseThrow();
        assertThat(selfRecord.getStatus()).isEqualTo(TeacherAttendanceStatus.PRESENT);
        assertThat(selfRecord.getMarkedBySource()).isEqualTo("SELF");
        assertThat(selfRecord.getCheckInTime()).isNotNull();

        // College Admin reviews and updates Teacher Attendance
        mockMvc.perform(get("/admin/teacher-attendance").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/teacher-attendance"));

        mockMvc.perform(post("/admin/teacher-attendance/submit")
                        .with(user(new CustomUserDetails(admin)))
                        .with(csrf())
                        .param("attendanceDate", today)
                        .param("status_" + teacher.getId(), "HALF_DAY")
                        .param("remarks_" + teacher.getId(), "Approved half-day schedule"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/teacher-attendance?date=" + today));

        var adminUpdated = teacherAttendanceService.findByTeacherAndDate(teacher.getId(), LocalDate.now()).orElseThrow();
        assertThat(adminUpdated.getStatus()).isEqualTo(TeacherAttendanceStatus.HALF_DAY);
        assertThat(adminUpdated.getMarkedBySource()).isEqualTo("ADMIN");

        // Deleting teacher cleans up teacher attendance records too
        teacherService.deleteTeacher(teacher.getId(), admin);
        assertThat(teacherAttendanceService.getTeacherHistory(teacher.getId())).isEmpty();
    }

    @Test
    void threeLevelDrillDownWorksForStudentAndTeacherAttendanceOverview() throws Exception {
        Department dept = academicService.saveDepartment(null, "DRL", "Drill Engineering", "DRL", null, true);
        Course course = academicService.saveCourse(null, "BTECH-DRL", "B.Tech DRL", dept.getId(), 4, 8, "DRL", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);
        Subject s1 = academicService.saveSubject(null, "DR101", "Algorithms", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);
        Subject s2 = academicService.saveSubject(null, "DR102", "Databases", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        User admin = new User();
        admin.setUsername("adm.drill");
        admin.setEmail("admdrill@campusflow.edu");
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Admin Drill");
        admin.setRole(Role.ROLE_ADMIN);
        admin.setActive(true);
        admin = userRepository.save(admin);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. Arjun Rao");
        tDto.setEmail("arjun.drill@campusflow.edu");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Professor");
        Teacher teacher = teacherService.createTeacher(tDto);
        mappingService.assignTeacherToSubject(teacher.getId(), s1.getId(), secA.getId(), "2026-2027");
        mappingService.assignTeacherToSubject(teacher.getId(), s2.getId(), secA.getId(), "2026-2027");

        StudentFormDto stuDto1 = new StudentFormDto();
        stuDto1.setFullName("Riya Sharma");
        stuDto1.setEmail("riya.drill@campusflow.edu");
        stuDto1.setDepartmentId(dept.getId());
        stuDto1.setCourseId(course.getId());
        stuDto1.setSemesterId(sem1.getId());
        stuDto1.setSectionId(secA.getId());
        stuDto1.setAcademicYear("2026-2027");
        Student riya = studentService.createStudent(stuDto1, null);

        StudentFormDto stuDto2 = new StudentFormDto();
        stuDto2.setFullName("Kabir Mehta");
        stuDto2.setEmail("kabir.drill@campusflow.edu");
        stuDto2.setDepartmentId(dept.getId());
        stuDto2.setCourseId(course.getId());
        stuDto2.setSemesterId(sem1.getId());
        stuDto2.setSectionId(secA.getId());
        stuDto2.setAcademicYear("2026-2027");
        Student kabir = studentService.createStudent(stuDto2, null);

        LocalDate d1 = LocalDate.now().minusDays(1);
        LocalDate d2 = LocalDate.now();
        attendanceService.submitAttendance(teacher.getId(), secA.getId(), s1.getId(), d1,
                Map.of(riya.getId(), AttendanceStatus.PRESENT, kabir.getId(), AttendanceStatus.ABSENT), Map.of());
        attendanceService.submitAttendance(teacher.getId(), secA.getId(), s1.getId(), d2,
                Map.of(riya.getId(), AttendanceStatus.ABSENT, kabir.getId(), AttendanceStatus.PRESENT), Map.of());
        attendanceService.submitAttendance(teacher.getId(), secA.getId(), s2.getId(), d2,
                Map.of(riya.getId(), AttendanceStatus.PRESENT, kabir.getId(), AttendanceStatus.PRESENT), Map.of());

        teacherAttendanceService.markOwnAttendance(teacher.getUser().getId(), d1, TeacherAttendanceStatus.PRESENT, "On time");
        teacherAttendanceService.markSingleByAdmin(admin, teacher.getId(), d2, TeacherAttendanceStatus.ABSENT, "Medical leave");

        // Student Level 1: /admin/attendance lists students with overall %
        mockMvc.perform(get("/admin/attendance").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/attendance"))
                .andExpect(content().string(containsString("Riya Sharma")))
                .andExpect(content().string(containsString("66.7%")));

        // Student Level 2: /admin/attendance/student/{id} shows only that student's subject %
        mockMvc.perform(get("/admin/attendance/student/" + riya.getId()).with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/attendance-student"))
                .andExpect(content().string(containsString("DR101")))
                .andExpect(content().string(containsString("50.0%")))
                .andExpect(content().string(containsString("DR102")))
                .andExpect(content().string(containsString("100.0%")))
                .andExpect(content().string(not(containsString("Kabir Mehta"))));

        // Student Level 3: /admin/attendance/student/{id}/subject/{subId} shows date-wise Present / Absent
        mockMvc.perform(get("/admin/attendance/student/" + riya.getId() + "/subject/" + s1.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/attendance-student-subject"))
                .andExpect(content().string(containsString(d1.toString())))
                .andExpect(content().string(containsString(d2.toString())))
                .andExpect(content().string(containsString("PRESENT")))
                .andExpect(content().string(containsString("ABSENT")));

        // Teacher Level 1 -> Level 2 -> Level 3
        mockMvc.perform(get("/admin/teacher-attendance").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prof. Arjun Rao")))
                .andExpect(content().string(containsString("50.0%")));

        mockMvc.perform(get("/admin/teacher-attendance/teacher/" + teacher.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/teacher-attendance-detail"))
                .andExpect(content().string(containsString(d1.toString())))
                .andExpect(content().string(containsString(d2.toString())))
                .andExpect(content().string(containsString("DR101")));

        mockMvc.perform(get("/admin/teacher-attendance/teacher/" + teacher.getId() + "/subject/" + s1.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/teacher-attendance-subject"))
                .andExpect(content().string(containsString("Riya Sharma")))
                .andExpect(content().string(containsString(d1.toString())));
    }
}
