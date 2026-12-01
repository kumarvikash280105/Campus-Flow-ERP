package com.campusflow.erp.dto;

public class StudentAttendanceOverviewDto {
    private final Long studentId;
    private final String rollNumber;
    private final String registrationNumber;
    private final String fullName;
    private final String email;
    private final String departmentCode;
    private final String courseCode;
    private final String semesterName;
    private final long totalClasses;
    private final long presentClasses;
    private final long absentClasses;
    private final double percentage;
    private final boolean belowThreshold;

    public StudentAttendanceOverviewDto(Long studentId, String rollNumber, String registrationNumber,
                                        String fullName, String email, String departmentCode,
                                        String courseCode, String semesterName,
                                        long totalClasses, long presentClasses, double threshold) {
        this.studentId = studentId;
        this.rollNumber = rollNumber;
        this.registrationNumber = registrationNumber;
        this.fullName = fullName;
        this.email = email;
        this.departmentCode = departmentCode;
        this.courseCode = courseCode;
        this.semesterName = semesterName;
        this.totalClasses = totalClasses;
        this.presentClasses = presentClasses;
        this.absentClasses = Math.max(0, totalClasses - presentClasses);
        this.percentage = totalClasses == 0 ? 0.0 : Math.round((presentClasses * 1000.0 / totalClasses)) / 10.0;
        this.belowThreshold = totalClasses > 0 && this.percentage < threshold;
    }

    public Long getStudentId() { return studentId; }
    public String getRollNumber() { return rollNumber; }
    public String getRegistrationNumber() { return registrationNumber; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getDepartmentCode() { return departmentCode; }
    public String getCourseCode() { return courseCode; }
    public String getSemesterName() { return semesterName; }
    public long getTotalClasses() { return totalClasses; }
    public long getPresentClasses() { return presentClasses; }
    public long getAbsentClasses() { return absentClasses; }
    public double getPercentage() { return percentage; }
    public boolean isBelowThreshold() { return belowThreshold; }
}
