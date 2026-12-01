package com.campusflow.erp;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.*;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.security.CustomUserDetails;
import com.campusflow.erp.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Phase4ExamMarksTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AcademicService academicService;
    @Autowired private TeacherService teacherService;
    @Autowired private StudentService studentService;
    @Autowired private AssignmentMappingService mappingService;
    @Autowired private ExaminationService examinationService;
    @Autowired private MarksService marksService;

    @Test
    void examScheduleConflictsAndMarksPublicationWorkflowWork() throws Exception {
        Department dept = academicService.saveDepartment(null, "CHEM", "Chemical", "Chem", null, true);
        Course course = academicService.saveCourse(null, "BTECH-CH", "B.Tech Chem", dept.getId(), 4, 8, "Chem", true);
        Semester sem1 = academicService.findSemestersByCourse(course.getId()).get(0);
        Section secA = academicService.findSectionsBySemester(sem1.getId()).get(0);

        Subject s1 = academicService.saveSubject(null, "CH101", "Organic Chemistry", course.getId(), sem1.getId(), 4, SubjectType.BOTH, 20, 20, 10, 50, true);
        Subject s2 = academicService.saveSubject(null, "CH102", "Inorganic Chemistry", course.getId(), sem1.getId(), 4, SubjectType.THEORY, 20, 0, 10, 70, true);

        TeacherFormDto tDto = new TeacherFormDto();
        tDto.setFullName("Prof. S. Iyer");
        tDto.setUsername("s.iyer");
        tDto.setEmail("siyer@campusflow.edu");
        tDto.setPassword("Pass@123");
        tDto.setEmployeeId("FAC-CH1");
        tDto.setDepartmentId(dept.getId());
        tDto.setDesignation("Professor");
        Teacher teacher = teacherService.createTeacher(tDto);
        mappingService.assignTeacherToSubject(teacher.getId(), s1.getId(), secA.getId(), "2026-2027");

        TeacherFormDto tDto2 = new TeacherFormDto();
        tDto2.setFullName("Prof. Unassigned");
        tDto2.setUsername("unassigned.t");
        tDto2.setEmail("unassigned@campusflow.edu");
        tDto2.setPassword("Pass@123");
        tDto2.setEmployeeId("FAC-CH2");
        tDto2.setDepartmentId(dept.getId());
        tDto2.setDesignation("Lecturer");
        Teacher otherTeacher = teacherService.createTeacher(tDto2);

        StudentFormDto stDto = new StudentFormDto();
        stDto.setFullName("Riya Verma");
        stDto.setUsername("riya.verma");
        stDto.setEmail("riya@campusflow.edu");
        stDto.setPassword("Pass@123");
        stDto.setRegistrationNumber("REG-CH-01");
        stDto.setRollNumber("26CH01");
        stDto.setDepartmentId(dept.getId());
        stDto.setCourseId(course.getId());
        stDto.setSemesterId(sem1.getId());
        stDto.setSectionId(secA.getId());
        stDto.setAcademicYear("2026-2027");
        Student student = studentService.createStudent(stDto, null);

        LocalDate start = LocalDate.now().plusDays(5);
        LocalDate end = LocalDate.now().plusDays(10);
        Examination exam = examinationService.createOrUpdateExam(null, "End-Term Sem 1", ExamType.END_TERM,
                course.getId(), sem1.getId(), "2026-2027", start, end, "Final exam", 1L);

        examinationService.addSchedule(exam.getId(), s1.getId(), start,
                LocalTime.of(10, 0), LocalTime.of(13, 0), "HALL-A", 100, 40, teacher.getId());

        // Duplicate subject conflict
        assertThatThrownBy(() -> examinationService.addSchedule(exam.getId(), s1.getId(), start.plusDays(1),
                LocalTime.of(10, 0), LocalTime.of(13, 0), "HALL-B", 100, 40, null))
                .isInstanceOf(ConflictException.class);

        // Room/Time conflict
        assertThatThrownBy(() -> examinationService.addSchedule(exam.getId(), s2.getId(), start,
                LocalTime.of(11, 0), LocalTime.of(14, 0), "HALL-A", 100, 40, null))
                .isInstanceOf(ConflictException.class);

        examinationService.publishSchedule(exam.getId());

        // Unassigned teacher rejected
        assertThatThrownBy(() -> marksService.saveOrSubmitMarks(otherTeacher.getId(), exam.getId(), s1.getId(), secA.getId(),
                Map.of(student.getId(), new MarksService.MarksEntryInput(15, 15, 8, 40, "ok")), true))
                .isInstanceOf(UnauthorizedActionException.class);

        // Exceeds max marks rejected
        assertThatThrownBy(() -> marksService.saveOrSubmitMarks(teacher.getId(), exam.getId(), s1.getId(), secA.getId(),
                Map.of(student.getId(), new MarksService.MarksEntryInput(25, 15, 8, 40, "too high")), true))
                .isInstanceOf(BusinessValidationException.class);

        // Save & Submit valid marks (18 + 18 + 9 + 45 = 90 -> 90% A+ PASS)
        marksService.saveOrSubmitMarks(teacher.getId(), exam.getId(), s1.getId(), secA.getId(),
                Map.of(student.getId(), new MarksService.MarksEntryInput(18, 18, 9, 45, "Excellent")), true);

        // Before publishing, student sees 0 published results
        assertThat(marksService.getPublishedResultsForStudent(student.getId())).isEmpty();

        // Admin approves & publishes
        marksService.approveAllSubmittedForExam(exam.getId());
        marksService.publishResults(exam.getId());

        var published = marksService.getPublishedResultsForStudent(student.getId());
        assertThat(published).hasSize(1);
        assertThat(published.get(0).getTotalMarks()).isEqualTo(90.0);
        assertThat(published.get(0).getGrade()).isEqualTo("A+");
        assertThat(published.get(0).getResultStatus()).isEqualTo(ResultStatus.PASS);

        // PDF Marksheet download works
        mockMvc.perform(get("/student/results/" + exam.getId() + "/pdf")
                        .with(user(new CustomUserDetails(student.getUser()))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }
}
