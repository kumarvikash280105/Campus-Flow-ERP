package com.campusflow.erp.dto;

import com.campusflow.erp.util.PhoneValidationUtils;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

public class StudentFormDto {

    private Long id;

    @NotBlank(message = "Full name is required")
    private String fullName;

    // Optional on create: auto-generated from Registration ID if left blank
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Valid email is required")
    private String email;

    // Optional on create: if blank, student sets password on first login
    private String password;

    // Optional on create: auto-generated (e.g. REG-2026-001)
    private String registrationNumber;

    // Optional on create: auto-generated (e.g. 26CSE001)
    private String rollNumber;

    @NotNull(message = "Department is required")
    private Long departmentId;

    @NotNull(message = "Course is required")
    private Long courseId;

    @NotNull(message = "Semester is required")
    private Long semesterId;

    @NotNull(message = "Section is required")
    private Long sectionId;

    @NotBlank(message = "Academic year is required")
    private String academicYear = "2026-2027";

    private LocalDate admissionDate;
    @Pattern(regexp = PhoneValidationUtils.INDIAN_MOBILE_OPTIONAL_REGEX,
            message = "Phone number " + PhoneValidationUtils.INDIAN_MOBILE_MESSAGE)
    private String phone;
    @Pattern(regexp = PhoneValidationUtils.INDIAN_MOBILE_OPTIONAL_REGEX,
            message = "Alternate phone " + PhoneValidationUtils.INDIAN_MOBILE_MESSAGE)
    private String alternatePhone;
    private String address;
    private String city;
    private String state;
    private String pincode;
    private String gender;
    private LocalDate dateOfBirth;
    private String guardianName;
    @Pattern(regexp = PhoneValidationUtils.INDIAN_MOBILE_OPTIONAL_REGEX,
            message = "Guardian phone " + PhoneValidationUtils.INDIAN_MOBILE_MESSAGE)
    private String guardianPhone;
    private String bloodGroup;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }
    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public Long getSemesterId() { return semesterId; }
    public void setSemesterId(Long semesterId) { this.semesterId = semesterId; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }
    public LocalDate getAdmissionDate() { return admissionDate; }
    public void setAdmissionDate(LocalDate admissionDate) { this.admissionDate = admissionDate; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAlternatePhone() { return alternatePhone; }
    public void setAlternatePhone(String alternatePhone) { this.alternatePhone = alternatePhone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getGuardianName() { return guardianName; }
    public void setGuardianName(String guardianName) { this.guardianName = guardianName; }
    public String getGuardianPhone() { return guardianPhone; }
    public void setGuardianPhone(String guardianPhone) { this.guardianPhone = guardianPhone; }
    public String getBloodGroup() { return bloodGroup; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
}
