package com.campusflow.erp.entity;

import com.campusflow.erp.entity.enums.MarksApprovalStatus;
import com.campusflow.erp.entity.enums.ResultStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

@Entity
@Table(name = "marks", uniqueConstraints = {
        @UniqueConstraint(name = "uk_marks", columnNames = {"examination_id", "student_id", "subject_id"})
})
public class Marks {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "examination_id", nullable = false)
    private Examination examination;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entered_by_teacher_id")
    private Teacher enteredByTeacher;

    @Column(name = "internal_marks", nullable = false)
    private double internalMarks = 0.0;

    @Column(name = "practical_marks", nullable = false)
    private double practicalMarks = 0.0;

    @Column(name = "assignment_marks", nullable = false)
    private double assignmentMarks = 0.0;

    @Column(name = "exam_marks", nullable = false)
    private double examMarks = 0.0;

    @Column(name = "total_marks", nullable = false)
    private double totalMarks = 0.0;

    @Column(name = "max_total_marks", nullable = false)
    private double maxTotalMarks = 100.0;

    @Column(nullable = false)
    private double percentage = 0.0;

    @Column(length = 10)
    private String grade;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", length = 20)
    private ResultStatus resultStatus;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 25)
    private MarksApprovalStatus approvalStatus = MarksApprovalStatus.DRAFT;

    @Column(length = 255)
    private String remarks;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Examination getExamination() { return examination; }
    public void setExamination(Examination examination) { this.examination = examination; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public Subject getSubject() { return subject; }
    public void setSubject(Subject subject) { this.subject = subject; }
    public Teacher getEnteredByTeacher() { return enteredByTeacher; }
    public void setEnteredByTeacher(Teacher enteredByTeacher) { this.enteredByTeacher = enteredByTeacher; }
    public double getInternalMarks() { return internalMarks; }
    public void setInternalMarks(double internalMarks) { this.internalMarks = internalMarks; }
    public double getPracticalMarks() { return practicalMarks; }
    public void setPracticalMarks(double practicalMarks) { this.practicalMarks = practicalMarks; }
    public double getAssignmentMarks() { return assignmentMarks; }
    public void setAssignmentMarks(double assignmentMarks) { this.assignmentMarks = assignmentMarks; }
    public double getExamMarks() { return examMarks; }
    public void setExamMarks(double examMarks) { this.examMarks = examMarks; }
    public double getTotalMarks() { return totalMarks; }
    public void setTotalMarks(double totalMarks) { this.totalMarks = totalMarks; }
    public double getMaxTotalMarks() { return maxTotalMarks; }
    public void setMaxTotalMarks(double maxTotalMarks) { this.maxTotalMarks = maxTotalMarks; }
    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public ResultStatus getResultStatus() { return resultStatus; }
    public void setResultStatus(ResultStatus resultStatus) { this.resultStatus = resultStatus; }
    public MarksApprovalStatus getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(MarksApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
}
