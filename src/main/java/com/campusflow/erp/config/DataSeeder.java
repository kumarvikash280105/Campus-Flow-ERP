package com.campusflow.erp.config;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.AttendanceStatus;
import com.campusflow.erp.entity.enums.ExamType;
import com.campusflow.erp.entity.enums.NoticeAudience;
import com.campusflow.erp.entity.enums.NoticeCategory;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.entity.enums.SubjectType;
import com.campusflow.erp.repository.*;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.AssignmentService;
import com.campusflow.erp.service.AttendanceService;
import com.campusflow.erp.service.ExaminationService;
import com.campusflow.erp.service.MarksService;
import com.campusflow.erp.service.NoticeService;
import com.campusflow.erp.service.NotificationService;
import com.campusflow.erp.service.TimetableService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AcademicService academicService;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final EmployeeRepository employeeRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final StudentSubjectAssignmentRepository ssaRepository;
    private final TimetableService timetableService;
    private final AttendanceService attendanceService;
    private final ExaminationService examinationService;
    private final MarksService marksService;
    private final AssignmentService assignmentService;
    private final NoticeService noticeService;
    private final NotificationService notificationService;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    public DataSeeder(UserRepository userRepository,
                      PasswordEncoder passwordEncoder,
                      AcademicService academicService,
                      TeacherRepository teacherRepository,
                      StudentRepository studentRepository,
                      EmployeeRepository employeeRepository,
                      TeacherSubjectAssignmentRepository tsaRepository,
                      StudentSubjectAssignmentRepository ssaRepository,
                      TimetableService timetableService,
                      AttendanceService attendanceService,
                      ExaminationService examinationService,
                      MarksService marksService,
                      AssignmentService assignmentService,
                      NoticeService noticeService,
                      NotificationService notificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.academicService = academicService;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.employeeRepository = employeeRepository;
        this.tsaRepository = tsaRepository;
        this.ssaRepository = ssaRepository;
        this.timetableService = timetableService;
        this.attendanceService = attendanceService;
        this.examinationService = examinationService;
        this.marksService = marksService;
        this.assignmentService = assignmentService;
        this.noticeService = noticeService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) {
            return;
        }
        if (userRepository.count() > 0) {
            academicService.consolidateSingleSectionPerSemester();
            return;
        }

        // 1. Admin User
        User admin = createUser("admin", "admin@campusflow.edu", "Admin@123", "Dr. Rajesh Verma", Role.ROLE_ADMIN);

        // 2. Engineering & Management Departments
        Department cse = academicService.saveDepartment(null, "CSE", "Computer Science & Engineering",
                "Department of Computer Science, AI, and Software Engineering", null, true);
        Department ece = academicService.saveDepartment(null, "ECE", "Electronics & Communication Engineering",
                "Department of Embedded Systems, Signal Processing & VLSI", null, true);
        Department me = academicService.saveDepartment(null, "ME", "Mechanical Engineering",
                "Department of Thermal, Design & Manufacturing Engineering", null, true);
        Department mgmt = academicService.saveDepartment(null, "MGMT", "Management Studies",
                "School of Business Administration", null, true);

        // 3. Engineering Courses (8 Semesters each) + BCA/BBA
        Course btechCse = academicService.saveCourse(null, "BTECH-CSE", "B.Tech Computer Science & Engineering", cse.getId(), 4, 8, "4-year UG Engineering program", true);
        Course btechEce = academicService.saveCourse(null, "BTECH-ECE", "B.Tech Electronics & Communication Engineering", ece.getId(), 4, 8, "4-year UG ECE Engineering program", true);
        Course btechMe = academicService.saveCourse(null, "BTECH-ME", "B.Tech Mechanical Engineering", me.getId(), 4, 8, "4-year UG Mechanical Engineering program", true);
        academicService.saveCourse(null, "BCA", "Bachelor of Computer Applications", cse.getId(), 3, 6, "3-year UG Computer Applications", true);
        academicService.saveCourse(null, "BBA", "Bachelor of Business Administration", mgmt.getId(), 3, 6, "3-year UG Business Management", true);

        List<Semester> cseSems = academicService.findSemestersByCourse(btechCse.getId());
        List<Semester> eceSems = academicService.findSemestersByCourse(btechEce.getId());
        List<Semester> meSems = academicService.findSemestersByCourse(btechMe.getId());

        Semester btechSem1 = cseSems.get(0);
        Semester btechSem3 = cseSems.get(2);
        Section sem3SecA = academicService.findSectionsBySemester(btechSem3.getId()).get(0);
        Section sem1SecA = academicService.findSectionsBySemester(btechSem1.getId()).get(0);

        // 4. Complete Semester-Wise Engineering Subjects (Semesters 1 to 8)
        // B.Tech CSE Semesters 1-8
        Subject javaProg = addSub("CS101", "Programming in Java & C", btechCse, cseSems.get(0), 4, SubjectType.BOTH);
        addSub("MA101", "Engineering Mathematics-I", btechCse, cseSems.get(0), 4, SubjectType.THEORY);
        addSub("PH101", "Engineering Physics", btechCse, cseSems.get(0), 4, SubjectType.BOTH);
        addSub("EE101", "Basic Electrical Engineering", btechCse, cseSems.get(0), 3, SubjectType.BOTH);
        addSub("ME101", "Engineering Graphics & CAD", btechCse, cseSems.get(0), 3, SubjectType.PRACTICAL);

        addSub("CS201", "Object Oriented Programming", btechCse, cseSems.get(1), 4, SubjectType.BOTH);
        addSub("MA201", "Engineering Mathematics-II", btechCse, cseSems.get(1), 4, SubjectType.THEORY);
        addSub("CH201", "Engineering Chemistry", btechCse, cseSems.get(1), 4, SubjectType.BOTH);
        addSub("EC201", "Digital Logic & Circuit Design", btechCse, cseSems.get(1), 4, SubjectType.BOTH);
        addSub("HS201", "Professional Communication & Ethics", btechCse, cseSems.get(1), 2, SubjectType.THEORY);

        Subject dsa = addSub("CS301", "Data Structures & Algorithms", btechCse, cseSems.get(2), 4, SubjectType.BOTH);
        Subject dbms = addSub("CS302", "Database Management Systems", btechCse, cseSems.get(2), 4, SubjectType.BOTH);
        Subject os = addSub("CS303", "Operating Systems", btechCse, cseSems.get(2), 4, SubjectType.THEORY);
        Subject coa = addSub("CS304", "Computer Organization & Architecture", btechCse, cseSems.get(2), 4, SubjectType.THEORY);
        Subject dm = addSub("CS305", "Discrete Mathematics", btechCse, cseSems.get(2), 3, SubjectType.THEORY);

        addSub("CS401", "Design & Analysis of Algorithms", btechCse, cseSems.get(3), 4, SubjectType.BOTH);
        addSub("CS402", "Computer Networks", btechCse, cseSems.get(3), 4, SubjectType.BOTH);
        addSub("CS403", "Software Engineering", btechCse, cseSems.get(3), 3, SubjectType.THEORY);
        addSub("CS404", "Theory of Computation", btechCse, cseSems.get(3), 4, SubjectType.THEORY);
        addSub("CS405", "Microprocessors & Interfacing", btechCse, cseSems.get(3), 3, SubjectType.BOTH);

        addSub("CS501", "Compiler Design", btechCse, cseSems.get(4), 4, SubjectType.BOTH);
        addSub("CS502", "Artificial Intelligence", btechCse, cseSems.get(4), 4, SubjectType.THEORY);
        addSub("CS503", "Full-Stack Web Technologies", btechCse, cseSems.get(4), 4, SubjectType.BOTH);
        addSub("CS504", "Machine Learning Foundations", btechCse, cseSems.get(4), 4, SubjectType.BOTH);
        addSub("CS505", "Cryptography & Network Security", btechCse, cseSems.get(4), 3, SubjectType.THEORY);

        addSub("CS601", "Cloud Computing & Virtualization", btechCse, cseSems.get(5), 4, SubjectType.BOTH);
        addSub("CS602", "Distributed Systems", btechCse, cseSems.get(5), 4, SubjectType.THEORY);
        addSub("CS603", "Big Data Analytics", btechCse, cseSems.get(5), 4, SubjectType.BOTH);
        addSub("CS604", "Mobile Application Development", btechCse, cseSems.get(5), 3, SubjectType.BOTH);
        addSub("CS605", "Software Testing & Quality Assurance", btechCse, cseSems.get(5), 3, SubjectType.THEORY);

        addSub("CS701", "Deep Learning & Neural Networks", btechCse, cseSems.get(6), 4, SubjectType.BOTH);
        addSub("CS702", "Internet of Things (IoT)", btechCse, cseSems.get(6), 4, SubjectType.BOTH);
        addSub("CS703", "DevOps & Microservices Architecture", btechCse, cseSems.get(6), 3, SubjectType.BOTH);
        addSub("CS704", "Blockchain Technology", btechCse, cseSems.get(6), 3, SubjectType.THEORY);
        addSub("CS705", "Capstone Project Phase-I", btechCse, cseSems.get(6), 4, SubjectType.PRACTICAL);

        addSub("CS801", "Ethical Hacking & Cyber Defense", btechCse, cseSems.get(7), 4, SubjectType.BOTH);
        addSub("CS802", "Natural Language Processing", btechCse, cseSems.get(7), 4, SubjectType.THEORY);
        addSub("CS803", "Engineering Economics & Management", btechCse, cseSems.get(7), 3, SubjectType.THEORY);
        addSub("CS804", "Major Engineering Project Phase-II", btechCse, cseSems.get(7), 6, SubjectType.PRACTICAL);

        // B.Tech ECE Semesters 1-8
        addSub("EC101", "Basic Electronics Engineering", btechEce, eceSems.get(0), 4, SubjectType.BOTH);
        addSub("EC102", "Engineering Mathematics-I (ECE)", btechEce, eceSems.get(0), 4, SubjectType.THEORY);
        addSub("EC202", "Network Analysis & Synthesis", btechEce, eceSems.get(1), 4, SubjectType.BOTH);
        addSub("EC203", "Electronic Devices & Circuits", btechEce, eceSems.get(1), 4, SubjectType.BOTH);
        addSub("EC301", "Analog Electronics", btechEce, eceSems.get(2), 4, SubjectType.BOTH);
        addSub("EC302", "Signals & Systems", btechEce, eceSems.get(2), 4, SubjectType.THEORY);
        addSub("EC303", "Electromagnetic Field Theory", btechEce, eceSems.get(2), 3, SubjectType.THEORY);
        addSub("EC401", "Digital Communication Systems", btechEce, eceSems.get(3), 4, SubjectType.BOTH);
        addSub("EC402", "Control Systems Engineering", btechEce, eceSems.get(3), 4, SubjectType.THEORY);
        addSub("EC501", "Microcontrollers & Embedded Systems", btechEce, eceSems.get(4), 4, SubjectType.BOTH);
        addSub("EC502", "Digital Signal Processing", btechEce, eceSems.get(4), 4, SubjectType.BOTH);
        addSub("EC601", "VLSI Circuit Design", btechEce, eceSems.get(5), 4, SubjectType.BOTH);
        addSub("EC602", "Antenna & Wave Propagation", btechEce, eceSems.get(5), 3, SubjectType.THEORY);
        addSub("EC701", "Wireless & Satellite Communication", btechEce, eceSems.get(6), 4, SubjectType.THEORY);
        addSub("EC702", "Optical Fiber Communication", btechEce, eceSems.get(6), 4, SubjectType.BOTH);
        addSub("EC801", "RF & Microwave Engineering", btechEce, eceSems.get(7), 4, SubjectType.THEORY);
        addSub("EC802", "ECE Major Project", btechEce, eceSems.get(7), 6, SubjectType.PRACTICAL);

        // B.Tech ME Semesters 1-8
        addSub("ME102", "Engineering Mechanics", btechMe, meSems.get(0), 4, SubjectType.THEORY);
        addSub("ME201", "Engineering Thermodynamics", btechMe, meSems.get(1), 4, SubjectType.THEORY);
        addSub("ME301", "Strength of Materials", btechMe, meSems.get(2), 4, SubjectType.BOTH);
        addSub("ME302", "Fluid Mechanics & Machinery", btechMe, meSems.get(2), 4, SubjectType.BOTH);
        addSub("ME401", "Kinematics of Machines", btechMe, meSems.get(3), 4, SubjectType.THEORY);
        addSub("ME501", "Heat & Mass Transfer", btechMe, meSems.get(4), 4, SubjectType.BOTH);
        addSub("ME601", "Design of Machine Elements", btechMe, meSems.get(5), 4, SubjectType.THEORY);
        addSub("ME701", "CAD/CAM & Robotics", btechMe, meSems.get(6), 4, SubjectType.BOTH);
        addSub("ME801", "Industrial Engineering & Project", btechMe, meSems.get(7), 6, SubjectType.PRACTICAL);

        // 5. Teachers
        User t1User = createUser("teacher1", "priya.sharma@campusflow.edu", "Teacher@123", "Prof. Priya Sharma", Role.ROLE_TEACHER);
        Teacher t1 = saveTeacher(t1User, "FAC-101", cse, "Associate Professor", "Ph.D. Computer Science", "Algorithms & Databases");

        User t2User = createUser("teacher2", "arjun.mehta@campusflow.edu", "Teacher@123", "Prof. Arjun Mehta", Role.ROLE_TEACHER);
        Teacher t2 = saveTeacher(t2User, "FAC-102", cse, "Assistant Professor", "M.Tech CSE", "Operating Systems & Cloud");

        cse.setHeadTeacherId(t1.getId());
        academicService.saveDepartment(cse.getId(), cse.getCode(), cse.getName(), cse.getDescription(), t1.getId(), true);

        // 6. Teacher Subject Assignments
        assignTeacher(t1, dsa, sem3SecA);
        assignTeacher(t1, dbms, sem3SecA);
        assignTeacher(t2, os, sem3SecA);
        assignTeacher(t2, coa, sem3SecA);
        assignTeacher(t1, dm, sem3SecA);
        assignTeacher(t1, javaProg, sem1SecA);

        // 7. Students
        User s1User = createUser("student1", "aarav.patel@campusflow.edu", "Student@123", "Aarav Patel", Role.ROLE_STUDENT);
        Student s1 = saveStudent(s1User, "REG-2025-001", "25CSE001", cse, btechCse, btechSem3, sem3SecA);

        User s2User = createUser("student2", "ananya.verma@campusflow.edu", "Student@123", "Ananya Verma", Role.ROLE_STUDENT);
        Student s2 = saveStudent(s2User, "REG-2025-002", "25CSE002", cse, btechCse, btechSem3, sem3SecA);

        User s3User = createUser("student3", "rohit.nair@campusflow.edu", "Student@123", "Rohit Nair", Role.ROLE_STUDENT);
        Student s3 = saveStudent(s3User, "REG-2025-003", "25CSE003", cse, btechCse, btechSem3, sem3SecA);

        enrollStudent(s1, dsa, dbms, os, coa, dm);
        enrollStudent(s2, dsa, dbms, os, coa, dm);
        enrollStudent(s3, dsa, dbms, os, coa, dm);

        // 8. Non-Teaching Employees
        saveEmployee("EMP-201", "Suresh Kulkarni", "suresh.k@campusflow.edu", "9876501122", cse, "Lab Technician", LocalDate.of(2022, 6, 15));
        saveEmployee("EMP-202", "Meera Joshi", "meera.j@campusflow.edu", "9876503344", mgmt, "Administrative Officer", LocalDate.of(2021, 1, 10));

        // 9. Sample Timetable & Attendance
        timetableService.createEntry(sem3SecA.getId(), dsa.getId(), t1.getId(), DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "LH-101", "2026-2027");
        timetableService.createEntry(sem3SecA.getId(), dbms.getId(), t1.getId(), DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(11, 0), "LH-102", "2026-2027");
        timetableService.createEntry(sem3SecA.getId(), os.getId(), t2.getId(), DayOfWeek.WEDNESDAY, LocalTime.of(11, 0), LocalTime.of(12, 0), "LH-103", "2026-2027");

        attendanceService.submitAttendance(t1.getId(), sem3SecA.getId(), dsa.getId(), LocalDate.now().minusDays(2),
                Map.of(s1.getId(), AttendanceStatus.PRESENT, s2.getId(), AttendanceStatus.ABSENT), Map.of());
        attendanceService.submitAttendance(t1.getId(), sem3SecA.getId(), dsa.getId(), LocalDate.now().minusDays(1),
                Map.of(s1.getId(), AttendanceStatus.PRESENT, s2.getId(), AttendanceStatus.PRESENT), Map.of());

        // 10. Sample Examination, Date Sheet & Published Marks
        Examination midTerm = examinationService.createOrUpdateExam(null, "Mid-Term Examination Oct 2026",
                ExamType.MID_TERM, btechCse.getId(), btechSem3.getId(), "2026-2027",
                LocalDate.now().minusDays(20), LocalDate.now().minusDays(15), "Mid-semester assessment", admin.getId());
        examinationService.addSchedule(midTerm.getId(), dsa.getId(), LocalDate.now().minusDays(19),
                LocalTime.of(10, 0), LocalTime.of(12, 0), "EXAM-HALL-A", 100, 40, t1.getId());
        examinationService.publishSchedule(midTerm.getId());
        marksService.saveOrSubmitMarks(t1.getId(), midTerm.getId(), dsa.getId(), sem3SecA.getId(),
                Map.of(
                        s1.getId(), new MarksService.MarksEntryInput(18, 17, 9, 44, "Consistent performance"),
                        s2.getId(), new MarksService.MarksEntryInput(16, 15, 8, 39, "Good effort")
                ), true);
        marksService.approveAllSubmittedForExam(midTerm.getId());
        marksService.publishResults(midTerm.getId());

        Examination endTerm = examinationService.createOrUpdateExam(null, "End-Term Examination Dec 2026",
                ExamType.END_TERM, btechCse.getId(), btechSem3.getId(), "2026-2027",
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(20), "Final semester examination", admin.getId());
        examinationService.addSchedule(endTerm.getId(), dsa.getId(), LocalDate.now().plusDays(11),
                LocalTime.of(10, 0), LocalTime.of(13, 0), "MAIN-AUDITORIUM", 100, 40, t1.getId());
        examinationService.addSchedule(endTerm.getId(), dbms.getId(), LocalDate.now().plusDays(13),
                LocalTime.of(10, 0), LocalTime.of(13, 0), "MAIN-AUDITORIUM", 100, 40, t2.getId());
        examinationService.publishSchedule(endTerm.getId());

        // 11. Sample Assignments & Notices
        assignmentService.createAssignment(t1.getId(), dsa.getId(), sem3SecA.getId(),
                "Binary Trees & AVL Implementation", "Implement AVL tree insertion and balancing in Java.",
                20, LocalDateTime.now().plusDays(7), null);
        noticeService.saveNotice(null, "End-Term Examination Schedule Released",
                "All B.Tech CSE Semester 3 students are advised to check their exam date sheet and carry their ID cards.",
                NoticeCategory.EXAMINATION, NoticeAudience.STUDENTS, cse.getId(), btechSem3.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), true, admin, null);
        noticeService.saveNotice(null, "Annual Tech Fest 2026 Registration",
                "CampusFlow TechFest registrations are now open for all departments.",
                NoticeCategory.EVENT, NoticeAudience.ALL, null, null,
                LocalDate.now(), LocalDate.now().plusDays(15), true, admin, null);

        // 12. Welcome Notifications
        notificationService.notifyUser(admin, "CampusFlow ERP Ready",
                "Initial departments, courses, semester-wise engineering subjects, faculty, and student records are configured.",
                NotificationType.SUCCESS, "/admin/dashboard");
        notificationService.notifyUser(t1User, "Subjects Assigned",
                "You are assigned CS301 (Data Structures) and CS302 (DBMS) for Sem 3 Sec A.",
                NotificationType.INFO, "/teacher/subjects");
        notificationService.notifyUser(s1User, "Welcome to Semester 3",
                "Your enrolled subjects and academic profile are active.",
                NotificationType.INFO, "/student/subjects");
    }

    private Subject addSub(String code, String name, Course course, Semester sem, int credits, SubjectType type) {
        int practical = (type == SubjectType.THEORY) ? 0 : 20;
        int exam = (type == SubjectType.THEORY) ? 70 : 50;
        return academicService.saveSubject(null, code, name, course.getId(), sem.getId(),
                credits, type, 20, practical, 10, exam, true);
    }

    private User createUser(String username, String email, String rawPassword, String fullName, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setFullName(fullName);
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }

    private Teacher saveTeacher(User user, String empId, Department dept, String designation, String qual, String spec) {
        Teacher t = new Teacher();
        t.setUser(user);
        t.setEmployeeId(empId);
        t.setDepartment(dept);
        t.setDesignation(designation);
        t.setQualification(qual);
        t.setSpecialization(spec);
        t.setPhone("9810012345");
        t.setJoiningDate(LocalDate.of(2021, 8, 1));
        t.setStatus(RecordStatus.ACTIVE);
        return teacherRepository.save(t);
    }

    private Student saveStudent(User user, String regNo, String rollNo, Department dept, Course course, Semester sem, Section sec) {
        Student s = new Student();
        s.setUser(user);
        s.setRegistrationNumber(regNo);
        s.setRollNumber(rollNo);
        s.setDepartment(dept);
        s.setCourse(course);
        s.setSemester(sem);
        s.setSection(sec);
        s.setAcademicYear("2026-2027");
        s.setAdmissionDate(LocalDate.of(2025, 8, 1));
        s.setPhone("9820012345");
        s.setCity("Bengaluru");
        s.setState("Karnataka");
        s.setStatus(RecordStatus.ACTIVE);
        return studentRepository.save(s);
    }

    private void assignTeacher(Teacher t, Subject subj, Section sec) {
        TeacherSubjectAssignment tsa = new TeacherSubjectAssignment();
        tsa.setTeacher(t);
        tsa.setSubject(subj);
        tsa.setSection(sec);
        tsa.setAcademicYear("2026-2027");
        tsa.setActive(true);
        tsaRepository.save(tsa);
    }

    private void enrollStudent(Student s, Subject... subjects) {
        for (Subject subj : subjects) {
            StudentSubjectAssignment ssa = new StudentSubjectAssignment();
            ssa.setStudent(s);
            ssa.setSubject(subj);
            ssa.setSemester(s.getSemester());
            ssa.setAcademicYear(s.getAcademicYear());
            ssaRepository.save(ssa);
        }
    }

    private void saveEmployee(String empId, String name, String email, String phone, Department dept, String designation, LocalDate joiningDate) {
        Employee e = new Employee();
        e.setEmployeeId(empId);
        e.setName(name);
        e.setEmail(email);
        e.setPhone(phone);
        e.setDepartment(dept);
        e.setDesignation(designation);
        e.setJoiningDate(joiningDate);
        e.setStatus(RecordStatus.ACTIVE);
        employeeRepository.save(e);
    }
}
