package com.campusflow.erp.entity.enums;

public enum Role {
    ROLE_ADMIN("College Admin"),
    ROLE_TEACHER("Teacher"),
    ROLE_STUDENT("Student");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
