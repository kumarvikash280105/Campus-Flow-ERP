package com.campusflow.erp.entity.enums;

public enum MaterialCategory {
    NOTES("Notes"),
    SYLLABUS("Syllabus"),
    ASSIGNMENTS("Assignments"),
    PREVIOUS_PAPERS("Previous Year Papers"),
    PRACTICAL_FILES("Practical Files"),
    IMPORTANT_QUESTIONS("Important Questions"),
    PRESENTATIONS("Presentations");

    private final String label;

    MaterialCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
