package com.campusflow.erp.dto;

public class TeacherAttendanceOverviewDto {
    private final Long teacherId;
    private final String employeeId;
    private final String fullName;
    private final String designation;
    private final String departmentCode;
    private final long totalDays;
    private final long presentDays;
    private final long halfDays;
    private final long leaveDays;
    private final long absentDays;
    private final double percentage;
    private final String todayStatusLabel;
    private final String todaySource;

    public TeacherAttendanceOverviewDto(Long teacherId, String employeeId, String fullName,
                                        String designation, String departmentCode,
                                        long totalDays, long presentDays, long halfDays,
                                        long leaveDays, long absentDays,
                                        String todayStatusLabel, String todaySource) {
        this.teacherId = teacherId;
        this.employeeId = employeeId;
        this.fullName = fullName;
        this.designation = designation;
        this.departmentCode = departmentCode;
        this.totalDays = totalDays;
        this.presentDays = presentDays;
        this.halfDays = halfDays;
        this.leaveDays = leaveDays;
        this.absentDays = absentDays;
        this.percentage = totalDays == 0 ? 0.0 : Math.round(((presentDays + (halfDays * 0.5)) * 1000.0) / totalDays) / 10.0;
        this.todayStatusLabel = todayStatusLabel;
        this.todaySource = todaySource;
    }

    public Long getTeacherId() { return teacherId; }
    public String getEmployeeId() { return employeeId; }
    public String getFullName() { return fullName; }
    public String getDesignation() { return designation; }
    public String getDepartmentCode() { return departmentCode; }
    public long getTotalDays() { return totalDays; }
    public long getPresentDays() { return presentDays; }
    public long getHalfDays() { return halfDays; }
    public long getLeaveDays() { return leaveDays; }
    public long getAbsentDays() { return absentDays; }
    public double getPercentage() { return percentage; }
    public String getTodayStatusLabel() { return todayStatusLabel; }
    public String getTodaySource() { return todaySource; }
}
