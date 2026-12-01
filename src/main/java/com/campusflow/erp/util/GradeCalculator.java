package com.campusflow.erp.util;

import com.campusflow.erp.entity.enums.ResultStatus;

public final class GradeCalculator {

    private GradeCalculator() {}

    public static double calculatePercentage(double totalMarks, double maxTotalMarks) {
        if (maxTotalMarks <= 0) return 0.0;
        return Math.round((totalMarks * 1000.0) / maxTotalMarks) / 10.0;
    }

    public static String calculateGrade(double percentage) {
        if (percentage >= 90.0) return "A+";
        if (percentage >= 80.0) return "A";
        if (percentage >= 70.0) return "B+";
        if (percentage >= 60.0) return "B";
        if (percentage >= 50.0) return "C";
        if (percentage >= 40.0) return "D";
        return "F";
    }

    public static ResultStatus calculateResultStatus(double percentage) {
        return percentage >= 40.0 ? ResultStatus.PASS : ResultStatus.FAIL;
    }
}
