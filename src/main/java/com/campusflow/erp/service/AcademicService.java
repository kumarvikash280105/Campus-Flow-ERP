package com.campusflow.erp.service;

import com.campusflow.erp.entity.*;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.SubjectType;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AcademicService {

    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ActivityLogService activityLogService;
    @PersistenceContext
    private EntityManager entityManager;

    public AcademicService(DepartmentRepository departmentRepository,
                           CourseRepository courseRepository,
                           SemesterRepository semesterRepository,
                           SectionRepository sectionRepository,
                           SubjectRepository subjectRepository,
                           StudentRepository studentRepository,
                           TeacherRepository teacherRepository,
                           ActivityLogService activityLogService) {
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.activityLogService = activityLogService;
    }

    // --- Departments ---
    @Transactional(readOnly = true)
    public List<Department> findAllDepartments() {
        return departmentRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Department getDepartment(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
    }

    @Transactional
    public Department saveDepartment(Long id, String code, String name, String description, Long headTeacherId, boolean active) {
        String cleanCode = code.trim().toUpperCase();
        String cleanName = name.trim();
        Department dept = (id != null) ? getDepartment(id) : new Department();

        if (id == null) {
            if (departmentRepository.existsByCodeIgnoreCase(cleanCode)) {
                throw new ConflictException("Department code already exists: " + cleanCode);
            }
            if (departmentRepository.existsByNameIgnoreCase(cleanName)) {
                throw new ConflictException("Department name already exists: " + cleanName);
            }
        }
        dept.setCode(cleanCode);
        dept.setName(cleanName);
        dept.setDescription(description);
        dept.setHeadTeacherId(headTeacherId);
        dept.setActive(active);
        Department saved = departmentRepository.save(dept);
        activityLogService.log((id == null ? "Created" : "Updated") + " department",
                "Department", id == null ? OperationType.CREATE : OperationType.UPDATE,
                saved.getCode() + " - " + saved.getName(), null);
        return saved;
    }

    @Transactional
    public void deleteDepartment(Long id) {
        Department dept = getDepartment(id);
        if (courseRepository.countByDepartmentId(id) > 0 ||
                studentRepository.countByDepartmentId(id) > 0 ||
                teacherRepository.countByDepartmentId(id) > 0) {
            throw new BusinessValidationException("Cannot delete department because it has linked courses, teachers, or students.");
        }
        departmentRepository.delete(dept);
        activityLogService.log("Deleted department", "Department", OperationType.DELETE, dept.getCode(), null);
    }

    // --- Courses, Semesters & Sections ---
    @Transactional(readOnly = true)
    public List<Course> findAllCourses() {
        return courseRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<Course> findCoursesByDepartment(Long departmentId) {
        if (departmentId == null) {
            return findAllCourses();
        }
        return courseRepository.findByDepartmentIdOrderByNameAsc(departmentId);
    }

    @Transactional(readOnly = true)
    public Course getCourse(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
    }

    @Transactional
    public Course saveCourse(Long id, String code, String name, Long departmentId,
                             int durationYears, int totalSemesters, String description, boolean active) {
        String cleanCode = code.trim().toUpperCase();
        if (id == null && courseRepository.existsByCodeIgnoreCase(cleanCode)) {
            throw new ConflictException("Course code already exists: " + cleanCode);
        }
        Department dept = getDepartment(departmentId);
        Course course = (id != null) ? getCourse(id) : new Course();
        course.setCode(cleanCode);
        course.setName(name.trim());
        course.setDepartment(dept);
        course.setDurationYears(durationYears);
        course.setTotalSemesters(totalSemesters);
        course.setDescription(description);
        course.setActive(active);
        Course saved = courseRepository.save(course);

        // Auto-ensure semesters 1..totalSemesters and default Section A
        for (int i = 1; i <= totalSemesters; i++) {
            final int semNum = i;
            Semester sem = semesterRepository.findByCourseIdAndSemesterNumber(saved.getId(), semNum)
                    .orElseGet(() -> {
                        Semester s = new Semester();
                        s.setCourse(saved);
                        s.setSemesterNumber(semNum);
                        s.setName("Semester " + semNum);
                        s.setActive(true);
                        return semesterRepository.save(s);
                    });
            if (sectionRepository.findBySemesterIdOrderByNameAsc(sem.getId()).isEmpty()) {
                Section sec = new Section();
                sec.setSemester(sem);
                sec.setName("A");
                sec.setCapacity(60);
                sec.setActive(true);
                sectionRepository.save(sec);
            }
        }

        activityLogService.log((id == null ? "Created" : "Updated") + " course",
                "Course", id == null ? OperationType.CREATE : OperationType.UPDATE,
                saved.getCode() + " - " + saved.getName(), "Total Semesters: " + totalSemesters);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Semester> findSemestersByCourse(Long courseId) {
        return semesterRepository.findByCourseIdOrderBySemesterNumberAsc(courseId);
    }

    @Transactional(readOnly = true)
    public List<Semester> findSemestersByDepartment(Long departmentId) {
        if (departmentId == null) {
            return findAllSemesters();
        }
        return semesterRepository.findByCourseDepartmentIdOrderByCourseNameAscSemesterNumberAsc(departmentId);
    }

    @Transactional(readOnly = true)
    public List<Semester> findSemestersFiltered(Long departmentId, Long courseId) {
        if (courseId != null) {
            return findSemestersByCourse(courseId);
        }
        if (departmentId != null) {
            return findSemestersByDepartment(departmentId);
        }
        return findAllSemesters();
    }

    @Transactional(readOnly = true)
    public List<Semester> findAllSemesters() {
        return semesterRepository.findAllByOrderByCourseNameAscSemesterNumberAsc();
    }

    @Transactional(readOnly = true)
    public Semester getSemester(Long id) {
        return semesterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found"));
    }

    @Transactional
    public Section addSection(Long semesterId, String name, int capacity) {
        Semester sem = getSemester(semesterId);
        List<Section> existing = sectionRepository.findBySemesterIdOrderByNameAsc(semesterId);
        if (!existing.isEmpty()) {
            throw new BusinessValidationException("Each semester can have only one section ("
                    + existing.get(0).getName() + "). Update the existing section instead.");
        }
        String cleanName = name.trim().toUpperCase();
        Section sec = new Section();
        sec.setSemester(sem);
        sec.setName(cleanName);
        sec.setCapacity(capacity);
        sec.setActive(true);
        Section saved = sectionRepository.save(sec);
        activityLogService.log("Added section", "Academic", OperationType.CREATE,
                sem.getCourse().getCode() + " " + sem.getName() + " Sec " + cleanName, null);
        return saved;
    }

    @Transactional
    public Section updateSingleSection(Long semesterId, String name, int capacity) {
        Semester sem = getSemester(semesterId);
        String cleanName = (name == null || name.isBlank()) ? "A" : name.trim().toUpperCase();
        List<Section> existing = sectionRepository.findBySemesterIdOrderByNameAsc(semesterId);
        Section sec = existing.isEmpty() ? new Section() : existing.get(0);
        sec.setSemester(sem);
        sec.setName(cleanName);
        sec.setCapacity(Math.max(1, capacity));
        sec.setActive(true);
        Section saved = sectionRepository.save(sec);
        activityLogService.log("Updated section", "Academic", OperationType.UPDATE,
                sem.getCourse().getCode() + " " + sem.getName() + " Sec " + cleanName, null);
        return saved;
    }

    @Transactional
    public void consolidateSingleSectionPerSemester() {
        List<Semester> allSemesters = semesterRepository.findAll();
        for (Semester sem : allSemesters) {
            List<Section> sections = sectionRepository.findBySemesterIdOrderByNameAsc(sem.getId());
            if (sections.isEmpty()) {
                Section sec = new Section();
                sec.setSemester(sem);
                sec.setName("A");
                sec.setCapacity(60);
                sec.setActive(true);
                sectionRepository.save(sec);
                continue;
            }
            if (sections.size() <= 1) {
                continue;
            }
            Section primary = sections.stream()
                    .filter(s -> "A".equalsIgnoreCase(s.getName()))
                    .findFirst()
                    .orElse(sections.get(0));
            for (Section extra : sections) {
                if (extra.getId().equals(primary.getId())) {
                    continue;
                }
                entityManager.createQuery("UPDATE Student s SET s.section = :primary WHERE s.section.id = :extraId")
                        .setParameter("primary", primary).setParameter("extraId", extra.getId()).executeUpdate();
                entityManager.createQuery("UPDATE TimetableEntry t SET t.section = :primary WHERE t.section.id = :extraId")
                        .setParameter("primary", primary).setParameter("extraId", extra.getId()).executeUpdate();
                entityManager.createQuery("UPDATE Attendance a SET a.section = :primary WHERE a.section.id = :extraId")
                        .setParameter("primary", primary).setParameter("extraId", extra.getId()).executeUpdate();
                entityManager.createQuery("UPDATE Assignment a SET a.section = :primary WHERE a.section.id = :extraId")
                        .setParameter("primary", primary).setParameter("extraId", extra.getId()).executeUpdate();
                entityManager.createQuery("UPDATE StudyMaterial m SET m.section = :primary WHERE m.section.id = :extraId")
                        .setParameter("primary", primary).setParameter("extraId", extra.getId()).executeUpdate();

                List<TeacherSubjectAssignment> extraMappings = entityManager.createQuery(
                                "SELECT tsa FROM TeacherSubjectAssignment tsa WHERE tsa.section.id = :extraId",
                                TeacherSubjectAssignment.class)
                        .setParameter("extraId", extra.getId())
                        .getResultList();
                for (TeacherSubjectAssignment tsa : extraMappings) {
                    Long dupCount = entityManager.createQuery(
                                    "SELECT COUNT(x) FROM TeacherSubjectAssignment x WHERE x.teacher.id = :tid " +
                                            "AND x.subject.id = :sid AND x.section.id = :pid AND x.academicYear = :yr",
                                    Long.class)
                            .setParameter("tid", tsa.getTeacher().getId())
                            .setParameter("sid", tsa.getSubject().getId())
                            .setParameter("pid", primary.getId())
                            .setParameter("yr", tsa.getAcademicYear())
                            .getSingleResult();
                    if (dupCount > 0) {
                        entityManager.remove(tsa);
                    } else {
                        tsa.setSection(primary);
                    }
                }
                entityManager.flush();
                sectionRepository.delete(extra);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Section> findSectionsBySemester(Long semesterId) {
        return sectionRepository.findBySemesterIdOrderByNameAsc(semesterId);
    }

    @Transactional(readOnly = true)
    public List<Section> findSectionsFiltered(Long departmentId, Long courseId, Long semesterId) {
        if (semesterId != null) {
            return findSectionsBySemester(semesterId);
        }
        if (courseId != null) {
            return sectionRepository.findBySemesterCourseIdOrderBySemesterSemesterNumberAscNameAsc(courseId);
        }
        if (departmentId != null) {
            return sectionRepository.findBySemesterCourseDepartmentIdOrderBySemesterCourseNameAscSemesterSemesterNumberAscNameAsc(departmentId);
        }
        return findAllSections();
    }

    @Transactional(readOnly = true)
    public List<Section> findAllSections() {
        return sectionRepository.findAllByOrderBySemesterCourseNameAscSemesterSemesterNumberAscNameAsc();
    }

    @Transactional(readOnly = true)
    public Section getSection(Long id) {
        return sectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
    }

    // --- Subjects ---
    @Transactional(readOnly = true)
    public List<Subject> searchSubjects(Long courseId, Long semesterId, String keyword) {
        return searchSubjectsFiltered(null, courseId, semesterId, keyword);
    }

    @Transactional(readOnly = true)
    public List<Subject> searchSubjectsFiltered(Long departmentId, Long courseId, Long semesterId, String keyword) {
        String cleanKw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return subjectRepository.searchSubjects(departmentId, courseId, semesterId, cleanKw);
    }

    @Transactional(readOnly = true)
    public List<Subject> findAllSubjects() {
        return subjectRepository.findAllByOrderByCourseCodeAscSemesterSemesterNumberAscCodeAsc();
    }

    @Transactional(readOnly = true)
    public List<Subject> findSubjectsByCourse(Long courseId) {
        return subjectRepository.findByCourseIdOrderBySemesterSemesterNumberAscCodeAsc(courseId);
    }

    @Transactional(readOnly = true)
    public Subject getSubject(Long id) {
        return subjectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));
    }

    @Transactional
    public Subject saveSubject(Long id, String code, String name, Long courseId, Long semesterId,
                               int credits, SubjectType subjectType,
                               int maxInternal, int maxPractical, int maxAssignment, int maxExam, boolean active) {
        String cleanCode = code.trim().toUpperCase();
        if (id == null && subjectRepository.existsByCodeIgnoreCase(cleanCode)) {
            throw new ConflictException("Subject code already exists: " + cleanCode);
        }
        Course course = getCourse(courseId);
        Semester semester = getSemester(semesterId);
        if (!semester.getCourse().getId().equals(course.getId())) {
            throw new BusinessValidationException("Selected semester does not belong to the chosen course.");
        }

        Subject subject = (id != null) ? getSubject(id) : new Subject();
        subject.setCode(cleanCode);
        subject.setName(name.trim());
        subject.setCourse(course);
        subject.setSemester(semester);
        subject.setCredits(credits);
        subject.setSubjectType(subjectType != null ? subjectType : SubjectType.THEORY);
        subject.setMaxInternalMarks(maxInternal);
        subject.setMaxPracticalMarks(maxPractical);
        subject.setMaxAssignmentMarks(maxAssignment);
        subject.setMaxExamMarks(maxExam);
        subject.setActive(active);
        Subject saved = subjectRepository.save(subject);

        activityLogService.log((id == null ? "Created" : "Updated") + " subject",
                "Subject", id == null ? OperationType.CREATE : OperationType.UPDATE,
                saved.getCode() + " - " + saved.getName(), null);
        return saved;
    }
}
