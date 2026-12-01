package com.campusflow.erp.entity.enums;

public enum ExamType {
    MID_TERM("Mid-Term"),
    INTERNAL("Internal"),
    PRACTICAL("Practical"),
    END_TERM("End-Term");

    private final String label;

    ExamType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
