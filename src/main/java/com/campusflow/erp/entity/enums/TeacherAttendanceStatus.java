package com.campusflow.erp.entity.enums;

public enum TeacherAttendanceStatus {
    PRESENT("Present"),
    HALF_DAY("Half Day"),
    ON_LEAVE("On Leave"),
    ABSENT("Absent");

    private final String label;

    TeacherAttendanceStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
