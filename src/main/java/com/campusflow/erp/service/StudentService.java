package com.campusflow.erp.service;

import com.campusflow.erp.dto.StudentFormDto;
import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import com.campusflow.erp.util.PhoneValidationUtils;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final StudentSubjectAssignmentRepository ssaRepository;
    private final AttendanceRepository attendanceRepository;
    private final MarksRepository marksRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final ActivityLogService activityLogService;

    public StudentService(StudentRepository studentRepository,
                          UserRepository userRepository,
                          DepartmentRepository departmentRepository,
                          CourseRepository courseRepository,
                          SemesterRepository semesterRepository,
                          SectionRepository sectionRepository,
                          SubjectRepository subjectRepository,
                          StudentSubjectAssignmentRepository ssaRepository,
                          AttendanceRepository attendanceRepository,
                          MarksRepository marksRepository,
                          AssignmentSubmissionRepository submissionRepository,
                          NotificationRepository notificationRepository,
                          PasswordEncoder passwordEncoder,
                          FileStorageService fileStorageService,
                          ActivityLogService activityLogService) {
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.ssaRepository = ssaRepository;
        this.attendanceRepository = attendanceRepository;
        this.marksRepository = marksRepository;
        this.submissionRepository = submissionRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public Page<Student> searchStudents(Long deptId, Long courseId, Long semesterId, Long sectionId,
                                        RecordStatus status, String keyword, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return studentRepository.searchStudents(deptId, courseId, semesterId, sectionId, status, kw, pageable);
    }

    @Transactional(readOnly = true)
    public Student getStudent(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        return initializeAssociations(student);
    }

    @Transactional(readOnly = true)
    public Student getStudentByUserId(Long userId) {
        Student student = studentRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for current user"));
        return initializeAssociations(student);
    }

    private Student initializeAssociations(Student student) {
        Hibernate.initialize(student.getUser());
        Hibernate.initialize(student.getDepartment());
        Hibernate.initialize(student.getCourse());
        Hibernate.initialize(student.getSemester());
        Hibernate.initialize(student.getSection());
        return student;
    }

    @Transactional
    public Student createStudent(StudentFormDto dto, MultipartFile profilePicture) {
        PhoneValidationUtils.validateOptionalIndianPhone(dto.getPhone(), "Phone number");
        PhoneValidationUtils.validateOptionalIndianPhone(dto.getAlternatePhone(), "Alternate phone");
        PhoneValidationUtils.validateOptionalIndianPhone(dto.getGuardianPhone(), "Guardian phone");
        String email = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists: " + email);
        }

        Department dept = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        Course course = courseRepository.findById(dto.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
        Semester semester = semesterRepository.findById(dto.getSemesterId())
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found"));
        Section section = sectionRepository.findById(dto.getSectionId())
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        validateHierarchy(dept, course, semester, section);

        String regNo = (dto.getRegistrationNumber() != null && !dto.getRegistrationNumber().isBlank())
                ? dto.getRegistrationNumber().trim().toUpperCase()
                : generateNextRegistrationNumber();
        if (studentRepository.existsByRegistrationNumberIgnoreCase(regNo)) {
            throw new ConflictException("Registration number already exists: " + regNo);
        }

        String rollNo = (dto.getRollNumber() != null && !dto.getRollNumber().isBlank())
                ? dto.getRollNumber().trim().toUpperCase()
                : generateNextRollNumber(dept.getCode());
        if (studentRepository.existsByRollNumberIgnoreCase(rollNo)) {
            throw new ConflictException("Roll number already exists: " + rollNo);
        }

        String username = (dto.getUsername() != null && !dto.getUsername().isBlank())
                ? dto.getUsername().trim()
                : regNo;
        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("Login ID / Username already exists: " + username);
        }

        boolean setupRequired = (dto.getPassword() == null || dto.getPassword().isBlank());
        String rawPassword = setupRequired ? UUID.randomUUID().toString() : dto.getPassword();

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setPasswordSetupRequired(setupRequired);
        user.setFullName(dto.getFullName().trim());
        user.setRole(Role.ROLE_STUDENT);
        user.setActive(true);
        if (profilePicture != null && !profilePicture.isEmpty()) {
            user.setProfileImage(fileStorageService.storeImage(profilePicture, "profiles"));
        }
        User savedUser = userRepository.save(user);

        Student student = new Student();
        student.setUser(savedUser);
        student.setRegistrationNumber(regNo);
        student.setRollNumber(rollNo);
        student.setDepartment(dept);
        student.setCourse(course);
        student.setSemester(semester);
        student.setSection(section);
        applyStudentFields(student, dto);
        student.setStatus(RecordStatus.ACTIVE);
        Student saved = studentRepository.save(student);

        enrollInSemesterSubjects(saved);
        activityLogService.log("Student created", "Student", OperationType.CREATE,
                regNo + " (" + rollNo + ") - " + savedUser.getFullName(), course.getCode() + " " + semester.getName());
        return saved;
    }

    private String generateNextRegistrationNumber() {
        int year = Year.now().getValue();
        long seq = studentRepository.count() + 1;
        String candidate;
        do {
            candidate = String.format("REG-%d-%03d", year, seq++);
        } while (studentRepository.existsByRegistrationNumberIgnoreCase(candidate) || userRepository.existsByUsername(candidate));
        return candidate;
    }

    private String generateNextRollNumber(String deptCode) {
        String yy = String.valueOf(Year.now().getValue() % 100);
        String cleanDept = deptCode.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        long seq = studentRepository.count() + 1;
        String candidate;
        do {
            candidate = String.format("%s%s%03d", yy, cleanDept, seq++);
        } while (studentRepository.existsByRollNumberIgnoreCase(candidate));
        return candidate;
    }

    @Transactional
    public Student updateStudent(Long id, StudentFormDto dto, MultipartFile profilePicture) {
        Student student = getStudent(id);
        User user = student.getUser();

        String email = dto.getEmail().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already in use: " + email);
        }
        String regNo = dto.getRegistrationNumber().trim().toUpperCase();
        if (!student.getRegistrationNumber().equalsIgnoreCase(regNo)
                && studentRepository.existsByRegistrationNumberIgnoreCase(regNo)) {
            throw new ConflictException("Registration number already in use: " + regNo);
        }
        String rollNo = dto.getRollNumber().trim().toUpperCase();
        if (!student.getRollNumber().equalsIgnoreCase(rollNo)
                && studentRepository.existsByRollNumberIgnoreCase(rollNo)) {
            throw new ConflictException("Roll number already in use: " + rollNo);
        }

        Department dept = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        Course course = courseRepository.findById(dto.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
        Semester semester = semesterRepository.findById(dto.getSemesterId())
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found"));
        Section section = sectionRepository.findById(dto.getSectionId())
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        validateHierarchy(dept, course, semester, section);

        user.setFullName(dto.getFullName().trim());
        user.setEmail(email);
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        if (profilePicture != null && !profilePicture.isEmpty()) {
            fileStorageService.deleteQuietly(user.getProfileImage());
            user.setProfileImage(fileStorageService.storeImage(profilePicture, "profiles"));
        }
        userRepository.save(user);

        student.setRegistrationNumber(regNo);
        student.setRollNumber(rollNo);
        student.setDepartment(dept);
        student.setCourse(course);
        student.setSemester(semester);
        student.setSection(section);
        applyStudentFields(student, dto);
        Student saved = studentRepository.save(student);

        enrollInSemesterSubjects(saved);
        activityLogService.log("Student updated", "Student", OperationType.UPDATE,
                saved.getRollNumber() + " - " + user.getFullName(), null);
        return saved;
    }

    @Transactional
    public Student updateOwnPersonalInfo(Long userId, String phone, String alternatePhone,
                                         String address, String city, String state, String pincode,
                                         String guardianName, String guardianPhone, MultipartFile profilePicture) {
        Student student = getStudentByUserId(userId);
        // Note: Roll number, Registration number, Department, Course, Semester cannot be altered by student
        student.setPhone(PhoneValidationUtils.validateOptionalIndianPhone(phone, "Phone number"));
        student.setAlternatePhone(PhoneValidationUtils.validateOptionalIndianPhone(alternatePhone, "Alternate phone"));
        student.setAddress(address);
        student.setCity(city);
        student.setState(state);
        student.setPincode(pincode);
        student.setGuardianName(guardianName);
        student.setGuardianPhone(PhoneValidationUtils.validateOptionalIndianPhone(guardianPhone, "Guardian phone"));

        if (profilePicture != null && !profilePicture.isEmpty()) {
            User user = student.getUser();
            fileStorageService.deleteQuietly(user.getProfileImage());
            user.setProfileImage(fileStorageService.storeImage(profilePicture, "profiles"));
            userRepository.save(user);
        }
        Student saved = studentRepository.save(student);
        activityLogService.log("Updated own student profile", "Student", OperationType.UPDATE,
                student.getRollNumber(), "Updated permitted contact/address fields");
        return saved;
    }

    @Transactional
    public void toggleStudentStatus(Long id) {
        Student student = getStudent(id);
        boolean activate = student.getStatus() != RecordStatus.ACTIVE;
        student.setStatus(activate ? RecordStatus.ACTIVE : RecordStatus.INACTIVE);
        student.getUser().setActive(activate);
        userRepository.save(student.getUser());
        studentRepository.save(student);

        activityLogService.log(activate ? "Activated student" : "Deactivated student",
                "Student", OperationType.UPDATE, student.getRollNumber(), null);
    }

    @Transactional
    public void deleteStudent(Long id) {
        Student student = getStudent(id);
        User user = student.getUser();
        String recordLabel = student.getRegistrationNumber() + " (" + student.getRollNumber() + ") - " + user.getFullName();

        submissionRepository.findByStudentIdOrderBySubmittedAtDesc(id)
                .forEach(sub -> fileStorageService.deleteQuietly(sub.getFilePath()));
        submissionRepository.deleteByStudentId(id);
        attendanceRepository.deleteByStudentId(id);
        marksRepository.deleteByStudentId(id);
        ssaRepository.deleteByStudentId(id);
        notificationRepository.deleteByRecipientId(user.getId());
        fileStorageService.deleteQuietly(user.getProfileImage());

        studentRepository.delete(student);
        studentRepository.flush();
        userRepository.delete(user);

        activityLogService.log("Deleted registered student", "Student", OperationType.DELETE, recordLabel,
                "Removed student profile and login ID: " + user.getUsername());
    }

    @Transactional
    public void enrollInSemesterSubjects(Student student) {
        List<Subject> subjects = subjectRepository.findByCourseIdAndSemesterIdOrderByCodeAsc(
                student.getCourse().getId(), student.getSemester().getId());
        for (Subject subject : subjects) {
            if (!ssaRepository.existsByStudentIdAndSubjectIdAndAcademicYear(
                    student.getId(), subject.getId(), student.getAcademicYear())) {
                StudentSubjectAssignment ssa = new StudentSubjectAssignment();
                ssa.setStudent(student);
                ssa.setSubject(subject);
                ssa.setSemester(student.getSemester());
                ssa.setAcademicYear(student.getAcademicYear());
                ssaRepository.save(ssa);
            }
        }
    }

    private void validateHierarchy(Department dept, Course course, Semester semester, Section section) {
        if (!course.getDepartment().getId().equals(dept.getId())) {
            throw new BusinessValidationException("Selected course does not belong to the chosen department.");
        }
        if (!semester.getCourse().getId().equals(course.getId())) {
            throw new BusinessValidationException("Selected semester does not belong to the chosen course.");
        }
        if (!section.getSemester().getId().equals(semester.getId())) {
            throw new BusinessValidationException("Selected section does not belong to the chosen semester.");
        }
    }

    private void applyStudentFields(Student student, StudentFormDto dto) {
        student.setAcademicYear(dto.getAcademicYear().trim());
        student.setAdmissionDate(dto.getAdmissionDate());
        student.setPhone(PhoneValidationUtils.validateOptionalIndianPhone(dto.getPhone(), "Phone number"));
        student.setAlternatePhone(PhoneValidationUtils.validateOptionalIndianPhone(dto.getAlternatePhone(), "Alternate phone"));
        student.setAddress(dto.getAddress());
        student.setCity(dto.getCity());
        student.setState(dto.getState());
        student.setPincode(dto.getPincode());
        student.setGender(dto.getGender());
        student.setDateOfBirth(dto.getDateOfBirth());
        student.setGuardianName(dto.getGuardianName());
        student.setGuardianPhone(PhoneValidationUtils.validateOptionalIndianPhone(dto.getGuardianPhone(), "Guardian phone"));
        student.setBloodGroup(dto.getBloodGroup());
    }
}
