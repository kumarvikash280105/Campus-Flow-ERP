package com.campusflow.erp.entity;

import com.campusflow.erp.entity.enums.SubjectType;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "subjects")
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, unique = true, length = 25)
    private String code;

    @NotBlank
    @Column(nullable = false, length = 140)
    private String name;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Min(1)
    @Column(nullable = false)
    private int credits = 4;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 20)
    private SubjectType subjectType = SubjectType.THEORY;

    @Min(0)
    @Column(name = "max_internal_marks", nullable = false)
    private int maxInternalMarks = 20;

    @Min(0)
    @Column(name = "max_practical_marks", nullable = false)
    private int maxPracticalMarks = 20;

    @Min(0)
    @Column(name = "max_assignment_marks", nullable = false)
    private int maxAssignmentMarks = 10;

    @Min(0)
    @Column(name = "max_exam_marks", nullable = false)
    private int maxExamMarks = 50;

    @Column(nullable = false)
    private boolean active = true;

    public int getTotalMaxMarks() {
        return maxInternalMarks + maxPracticalMarks + maxAssignmentMarks + maxExamMarks;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }

    public Semester getSemester() { return semester; }
    public void setSemester(Semester semester) { this.semester = semester; }

    public int getCredits() { return credits; }
    public void setCredits(int credits) { this.credits = credits; }

    public SubjectType getSubjectType() { return subjectType; }
    public void setSubjectType(SubjectType subjectType) { this.subjectType = subjectType; }

    public int getMaxInternalMarks() { return maxInternalMarks; }
    public void setMaxInternalMarks(int maxInternalMarks) { this.maxInternalMarks = maxInternalMarks; }

    public int getMaxPracticalMarks() { return maxPracticalMarks; }
    public void setMaxPracticalMarks(int maxPracticalMarks) { this.maxPracticalMarks = maxPracticalMarks; }

    public int getMaxAssignmentMarks() { return maxAssignmentMarks; }
    public void setMaxAssignmentMarks(int maxAssignmentMarks) { this.maxAssignmentMarks = maxAssignmentMarks; }

    public int getMaxExamMarks() { return maxExamMarks; }
    public void setMaxExamMarks(int maxExamMarks) { this.maxExamMarks = maxExamMarks; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
