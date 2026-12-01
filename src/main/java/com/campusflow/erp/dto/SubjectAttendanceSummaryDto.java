package com.campusflow.erp.dto;

public class SubjectAttendanceSummaryDto {
    private Long subjectId;
    private String subjectCode;
    private String subjectName;
    private long totalClasses;
    private long presentClasses;
    private long absentClasses;
    private double percentage;
    private boolean belowThreshold;

    public SubjectAttendanceSummaryDto(Long subjectId, String subjectCode, String subjectName,
                                       long totalClasses, long presentClasses, double threshold) {
        this.subjectId = subjectId;
        this.subjectCode = subjectCode;
        this.subjectName = subjectName;
        this.totalClasses = totalClasses;
        this.presentClasses = presentClasses;
        this.absentClasses = totalClasses - presentClasses;
        this.percentage = totalClasses == 0 ? 0.0 : Math.round((presentClasses * 1000.0 / totalClasses)) / 10.0;
        this.belowThreshold = totalClasses > 0 && this.percentage < threshold;
    }

    public Long getSubjectId() { return subjectId; }
    public String getSubjectCode() { return subjectCode; }
    public String getSubjectName() { return subjectName; }
    public long getTotalClasses() { return totalClasses; }
    public long getPresentClasses() { return presentClasses; }
    public long getAbsentClasses() { return absentClasses; }
    public double getPercentage() { return percentage; }
    public boolean isBelowThreshold() { return belowThreshold; }
}
