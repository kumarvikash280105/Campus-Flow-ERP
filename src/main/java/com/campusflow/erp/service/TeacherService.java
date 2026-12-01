package com.campusflow.erp.service;

import com.campusflow.erp.dto.TeacherFormDto;
import com.campusflow.erp.entity.Assignment;
import com.campusflow.erp.entity.Department;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.User;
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

import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
public class TeacherService {

    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final TeacherSubjectAssignmentRepository tsaRepository;
    private final TimetableEntryRepository timetableRepository;
    private final ExamScheduleRepository examScheduleRepository;
    private final MarksRepository marksRepository;
    private final AttendanceRepository attendanceRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final StudyMaterialRepository materialRepository;
    private final NotificationRepository notificationRepository;
    private final TeacherAttendanceRepository teacherAttendanceRepository;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogService activityLogService;

    public TeacherService(TeacherRepository teacherRepository,
                          UserRepository userRepository,
                          DepartmentRepository departmentRepository,
                          TeacherSubjectAssignmentRepository tsaRepository,
                          TimetableEntryRepository timetableRepository,
                          ExamScheduleRepository examScheduleRepository,
                          MarksRepository marksRepository,
                          AttendanceRepository attendanceRepository,
                          AssignmentRepository assignmentRepository,
                          AssignmentSubmissionRepository submissionRepository,
                          StudyMaterialRepository materialRepository,
                          NotificationRepository notificationRepository,
                          TeacherAttendanceRepository teacherAttendanceRepository,
                          FileStorageService fileStorageService,
                          PasswordEncoder passwordEncoder,
                          ActivityLogService activityLogService) {
        this.teacherRepository = teacherRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.tsaRepository = tsaRepository;
        this.timetableRepository = timetableRepository;
        this.examScheduleRepository = examScheduleRepository;
        this.marksRepository = marksRepository;
        this.attendanceRepository = attendanceRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.materialRepository = materialRepository;
        this.notificationRepository = notificationRepository;
        this.teacherAttendanceRepository = teacherAttendanceRepository;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public Page<Teacher> searchTeachers(Long deptId, RecordStatus status, String keyword, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return teacherRepository.searchTeachers(deptId, status, kw, pageable);
    }

    @Transactional(readOnly = true)
    public List<Teacher> findAllActive() {
        return teacherRepository.findByStatusOrderByUserFullNameAsc(RecordStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public Teacher getTeacher(Long id) {
        Teacher teacher = teacherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        return initializeAssociations(teacher);
    }

    @Transactional(readOnly = true)
    public Teacher getTeacherByUserId(Long userId) {
        Teacher teacher = teacherRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found for current user"));
        return initializeAssociations(teacher);
    }

    private Teacher initializeAssociations(Teacher teacher) {
        Hibernate.initialize(teacher.getUser());
        Hibernate.initialize(teacher.getDepartment());
        return teacher;
    }

    @Transactional
    public Teacher createTeacher(TeacherFormDto dto) {
        PhoneValidationUtils.validateOptionalIndianPhone(dto.getPhone(), "Phone number");
        String email = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists: " + email);
        }

        Department dept = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        String empId = (dto.getEmployeeId() != null && !dto.getEmployeeId().isBlank())
                ? dto.getEmployeeId().trim().toUpperCase()
                : generateNextTeacherId();
        if (teacherRepository.existsByEmployeeIdIgnoreCase(empId)) {
            throw new ConflictException("Teacher / Employee ID already exists: " + empId);
        }

        String username = (dto.getUsername() != null && !dto.getUsername().isBlank())
                ? dto.getUsername().trim()
                : empId;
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
        user.setRole(Role.ROLE_TEACHER);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Teacher teacher = new Teacher();
        teacher.setUser(savedUser);
        teacher.setEmployeeId(empId);
        teacher.setDepartment(dept);
        applyTeacherFields(teacher, dto);
        teacher.setStatus(RecordStatus.ACTIVE);
        Teacher saved = teacherRepository.save(teacher);

        activityLogService.log("Created teacher", "Teacher", OperationType.CREATE,
                empId + " - " + savedUser.getFullName(), "Department: " + dept.getCode());
        return saved;
    }

    private String generateNextTeacherId() {
        int year = Year.now().getValue();
        long seq = teacherRepository.count() + 1;
        String candidate;
        do {
            candidate = String.format("FAC-%d-%03d", year, seq++);
        } while (teacherRepository.existsByEmployeeIdIgnoreCase(candidate) || userRepository.existsByUsername(candidate));
        return candidate;
    }

    @Transactional
    public Teacher updateTeacher(Long id, TeacherFormDto dto) {
        Teacher teacher = getTeacher(id);
        User user = teacher.getUser();

        String email = dto.getEmail().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already in use: " + email);
        }
        String empId = dto.getEmployeeId().trim().toUpperCase();
        if (!teacher.getEmployeeId().equalsIgnoreCase(empId) && teacherRepository.existsByEmployeeIdIgnoreCase(empId)) {
            throw new ConflictException("Employee ID already in use: " + empId);
        }

        Department dept = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        user.setFullName(dto.getFullName().trim());
        user.setEmail(email);
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        userRepository.save(user);

        teacher.setEmployeeId(empId);
        teacher.setDepartment(dept);
        applyTeacherFields(teacher, dto);
        Teacher saved = teacherRepository.save(teacher);

        activityLogService.log("Updated teacher", "Teacher", OperationType.UPDATE,
                saved.getEmployeeId() + " - " + user.getFullName(), null);
        return saved;
    }

    @Transactional
    public Teacher updateOwnProfile(Long userId, String phone, String address, String qualification, String specialization) {
        Teacher teacher = getTeacherByUserId(userId);
        teacher.setPhone(PhoneValidationUtils.validateOptionalIndianPhone(phone, "Phone number"));
        teacher.setAddress(address);
        teacher.setQualification(qualification);
        teacher.setSpecialization(specialization);
        Teacher saved = teacherRepository.save(teacher);
        activityLogService.log("Updated own teacher profile", "Teacher", OperationType.UPDATE,
                teacher.getEmployeeId(), null);
        return saved;
    }

    @Transactional
    public void toggleTeacherStatus(Long id) {
        Teacher teacher = getTeacher(id);
        boolean activate = teacher.getStatus() != RecordStatus.ACTIVE;
        teacher.setStatus(activate ? RecordStatus.ACTIVE : RecordStatus.INACTIVE);
        teacher.getUser().setActive(activate);
        userRepository.save(teacher.getUser());
        teacherRepository.save(teacher);

        activityLogService.log(activate ? "Activated teacher" : "Deactivated teacher",
                "Teacher", OperationType.UPDATE, teacher.getEmployeeId(), null);
    }

    @Transactional
    public void deleteTeacher(Long id, User currentAdmin) {
        Teacher teacher = getTeacher(id);
        User user = teacher.getUser();
        String recordLabel = teacher.getEmployeeId() + " - " + user.getFullName();

        departmentRepository.clearHeadTeacher(id);
        examScheduleRepository.clearInvigilatorReference(id);
        marksRepository.clearTeacherReference(id);
        attendanceRepository.clearTeacherReference(id);
        submissionRepository.clearEvaluatorReference(id);

        List<Assignment> teacherAssignments = assignmentRepository.findByTeacherIdOrderByDueDateDesc(id);
        for (Assignment a : teacherAssignments) {
            submissionRepository.deleteByAssignmentId(a.getId());
            fileStorageService.deleteQuietly(a.getAttachmentPath());
            assignmentRepository.delete(a);
        }

        tsaRepository.deleteByTeacherId(id);
        timetableRepository.deleteByTeacherId(id);
        teacherAttendanceRepository.deleteByTeacherId(id);
        teacherAttendanceRepository.clearMarkedByUser(user.getId());
        materialRepository.reassignUploader(user.getId(), currentAdmin);
        notificationRepository.deleteByRecipientId(user.getId());
        fileStorageService.deleteQuietly(user.getProfileImage());

        teacherRepository.delete(teacher);
        teacherRepository.flush();
        userRepository.delete(user);

        activityLogService.log("Deleted registered teacher", "Teacher", OperationType.DELETE, recordLabel,
                "Removed teacher profile and login ID: " + user.getUsername());
    }

    @Transactional(readOnly = true)
    public int calculateAssignedSubjectCount(Long teacherId) {
        return tsaRepository.findByTeacherIdAndActiveTrue(teacherId).size();
    }

    private void applyTeacherFields(Teacher teacher, TeacherFormDto dto) {
        teacher.setDesignation(dto.getDesignation().trim());
        teacher.setQualification(dto.getQualification());
        teacher.setSpecialization(dto.getSpecialization());
        teacher.setPhone(PhoneValidationUtils.validateOptionalIndianPhone(dto.getPhone(), "Phone number"));
        teacher.setAddress(dto.getAddress());
        teacher.setGender(dto.getGender());
        teacher.setDateOfBirth(dto.getDateOfBirth());
        teacher.setJoiningDate(dto.getJoiningDate());
        teacher.setMaxWeeklyHours(dto.getMaxWeeklyHours() > 0 ? dto.getMaxWeeklyHours() : 18);
    }
}
