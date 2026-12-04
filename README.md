# CampusFlow ERP — College Management System

<p align="center">
  <strong>Full-Stack Enterprise College ERP Platform built with Java 21, Spring Boot 3.3.5, Spring Security 6, Spring Data JPA, MySQL / H2, Thymeleaf, Bootstrap 5, Chart.js, Apache POI &amp; OpenPDF</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange?style=flat-square&logo=openjdk" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen?style=flat-square&logo=springboot" alt="Spring Boot 3.3.5">
  <img src="https://img.shields.io/badge/Spring%20Security-6-success?style=flat-square&logo=springsecurity" alt="Spring Security 6">
  <img src="https://img.shields.io/badge/Thymeleaf-Bootstrap%205-7952B3?style=flat-square&logo=bootstrap" alt="Bootstrap 5">
  <img src="https://img.shields.io/badge/Database-MySQL%208%20%7C%20H2-4479A1?style=flat-square&logo=mysql" alt="MySQL & H2">
  <img src="https://img.shields.io/badge/Tests-20%20Passing-success?style=flat-square" alt="20 Tests Passing">
</p>

---

## Overview

**CampusFlow ERP** is a multi-role College Resource Planning & Academic Management web application with dedicated portals for **College Administrators**, **Faculty (Teachers)**, and **Students**. It unifies academic hierarchy management, attendance tracking, faculty self-attendance, examination scheduling, marks approval, coursework & study materials, announcements, digital PDF ID cards, and analytics exports behind role-based security.

---

## Key Features

### 1. Security, Accounts & Data Integrity
- **Role-Based Access Control (Spring Security 6)**: Unified authentication with `ROLE_ADMIN`, `ROLE_TEACHER`, and `ROLE_STUDENT` route isolation and BCrypt password encoding.
- **First-Login Password Setup & Reset**: Auto-generated login IDs with mandatory first-login password creation, account activation/deactivation toggles, in-portal password change, and token-based forgot/reset password flow.
- **Permanent Delete Option**: Safe cleanup and permanent removal of Student, Teacher, and Employee profiles along with their registered login accounts (`user_id` & related references).
- **Strict Indian Mobile Number Verification**: Client-side (`inputmode="numeric"`, pattern `[6-9][0-9]{9}`) and backend bean/service validation enforcing 10-digit Indian mobile numbers starting with `6–9` across students, teachers, guardians, and employees.
- **Automatic 48-Hour Student Notification Purge**: Scheduled and read-time cleanup automatically removes student notifications older than 48 hours.

### 2. College Admin Portal (`/admin/**`)
- **Analytics Dashboard**: Live KPI cards and interactive Chart.js visualizations (department-wise distribution, attendance breakdown, exam performance).
- **Modern Modal-Driven Academic UI**: Gradient `.cf-page-banner` headers, persistent sidebar scroll position, and `.cf-modal-modern` popup dialogs for Create/Edit flows across Departments, Courses, Subjects, Employees, Students, Teachers, Timetable, Faculty Mappings, Examinations, Study Materials, and Notices.
- **Strict Academic Hierarchy & Single Section Rule**:
  - Department -> Course -> Semester -> Section -> Subject cascading dropdown APIs (`/api/academic/**`).
  - Automatic single dedicated section per semester rule with consolidation support.
- **Student, Teacher & Employee Management**: Multi-criteria filtering, full profile views, popup editing, status toggles, and permanent account deletion.
- **Official Institutional ID Cards (PDF)**: Download printable PDF ID cards directly from the Student/Teacher lists and profiles (embedding uploaded profile photos or styled monogram avatars, roll/employee IDs, department, and full course duration academic years — without cluttering with semester or login ID).
- **Teacher Attendance Slot + Drill-Down Overview**:
  - Daily Admin marking (`PRESENT`, `ABSENT`, `HALF_DAY`, `ON_LEAVE`) alongside **3-level attendance drill-down** (`Overall Student/Teacher % -> Subject-wise % -> Date-by-date Present/Absent history`).
- **Timetable, Exams & Marks Approval**:
  - Conflict-checked weekly Timetable scheduler and Exam Date Sheet builder.
  - Review and approve faculty-submitted marks before publishing official results.
- **Study Materials, Notices & Reports**:
  - Targeted notice circulars with attachments, study material repository (`PDF`, `DOC/DOCX`, `PPT/PPTX`, `XLS/XLSX`, `CSV`, `ZIP`, images), Excel/PDF report exports, and Audit Activity Logs.

### 3. Faculty / Teacher Portal (`/teacher/**`)
- **Daily Self-Attendance Slot**: Teachers can mark their own daily attendance (`PRESENT` / `HALF_DAY` / etc.) directly from the Faculty Dashboard or `/teacher/self-attendance`, tracking whether an entry was Self-Marked or Marked by Admin.
- **Digital Faculty ID Card**: One-click PDF ID card download from Dashboard, Profile, or Sidebar (`/teacher/id-card`).
- **Class Attendance & Analytics**: Mark/update section-wise student attendance and drill down into attendance percentages.
- **Marks Entry Workflow**: Save draft marks or submit internal, practical, assignment, and exam marks for Admin approval with automatic grade & percentage calculation.
- **Assignments & Study Materials**: Publish coursework with optional attachments, review & grade student submissions, and share subject/section study notes.

### 4. Student Portal (`/student/**`)
- **Academic Hub Dashboard**: Attendance percentage, active assignments, upcoming exams, published results, study materials, and active notices.
- **Digital Student ID Card**: Download official PDF Student ID Card showing photo/initial, Roll & Registration numbers, Department, Course, and full course-duration Academic Year (`/student/id-card`).
- **Attendance Drill-Down & Timetable**: Subject-wise attendance percentage and date-wise present/absent history alongside class timetable.
- **Exam Date Sheets & PDF Marksheets**: View published exam schedules and download official statement-of-marks PDFs (`/student/results/{examId}/marksheet`).
- **Assignments & Study Notes**: Filter/download course & section study materials and submit assignment work online.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 3.3.5 (Web, Validation, Security 6, Data JPA / Hibernate) |
| **Frontend** | Thymeleaf, Bootstrap 5, Bootstrap Icons, Chart.js, Vanilla JS |
| **Database** | MySQL 8.0 (Default), H2 File/Memory (`dev` & `test` profiles), PostgreSQL driver ready |
| **Document Exports** | OpenPDF `1.3.39` (ID Cards, Marksheets, Reports), Apache POI `5.3.0` (Excel `.xlsx`) |
| **Testing** | JUnit 5, Spring Boot Test, Spring Security Test, MockMvc, H2 in-memory DB |

---

## Project Structure

```text
src/
├── main/
│   ├── java/com/campusflow/erp/
│   │   ├── config/        # SecurityConfig, WebMvcConfig, DataSeeder
│   │   ├── controller/    # 18 MVC & REST controllers (/admin/**, /teacher/**, /student/**, /api/**)
│   │   ├── dto/           # Form DTOs, Indian phone validation, attendance summary DTOs
│   │   ├── entity/        # 23 normalized JPA entities + domain enums
│   │   ├── exception/     # GlobalExceptionHandler & custom business/validation exceptions
│   │   ├── repository/    # Spring Data JPA repositories with @EntityGraph eager fetch paths
│   │   ├── security/      # CustomUserDetails, RoleBasedAuthSuccessHandler, SecurityHelper
│   │   ├── service/       # Core business rules, conflict detection, ID generation, notifications
│   │   └── util/          # PdfGeneratorUtil (ID Cards & Marksheets), ExcelExportUtil, GradeCalculator, PhoneValidationUtils
│   └── resources/
│       ├── static/        # campusflow.css, campusflow.js
│       ├── templates/     # 59 Thymeleaf views (admin/, teacher/, student/, auth/, shared/, fragments/)
│       ├── application.yml
│       └── application-dev.yml
├── test/
│   └── java/com/campusflow/erp/   # 7 test classes covering security, workflows, IDs, attendance, PDFs & exports
docs/
└── schema.sql             # Reference SQL schema
```

---

## Getting Started

### Prerequisites
- **JDK 21** (`java -version` -> `21.x`)
- **Apache Maven 3.9+**
- **MySQL 8.0+** (optional if running quick start with the H2 `dev` profile)

### Option A: Quick Start with Embedded H2 (`dev` Profile)
No external database installation required — H2 persists locally in `./data/campusflow_dev`:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
Open: `http://localhost:8095`  
H2 Console (dev only): `http://localhost:8095/h2-console`

### Option B: Run with MySQL 8.0 (Default Profile)
1. Ensure MySQL is running on `localhost:3306` (tables auto-update via `createDatabaseIfNotExist=true` & `ddl-auto: update`, or use `docs/schema.sql`).
2. Set environment variables (optional — defaults shown below):

| Variable | Default | Description |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8095` | HTTP port |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306` | MySQL port |
| `DB_NAME` | `campusflow_erp` | Database name |
| `DB_USER` | `root` | Database username |
| `DB_PASSWORD` | `root` | Database password |
| `UPLOAD_DIR` | `uploads` | Directory for uploaded profile photos, study materials, attachments |

3. Start the application:
```bash
mvn spring-boot:run
```

### Build Executable JAR & Run
```bash
mvn package
java -jar target/campusflow-erp-1.0.0.jar --spring.profiles.active=dev --server.port=8095
```

### Deploy on Render (Docker + PostgreSQL)
This repository includes a multi-stage `Dockerfile` configured for Java 21, container-aware JVM memory limits, and dynamic `$PORT` binding.

1. Create a **PostgreSQL** instance on Render and note its internal `Hostname`, `Port` (`5432`), `Database`, `Username`, and `Password`.
2. Create a **Web Service** on Render connected to this repository with **Language / Runtime: `Docker`**.
3. Configure these Environment Variables in Render:
   - `SPRING_PROFILES_ACTIVE` = `postgres`
   - `PG_HOST` = *(Render Postgres Internal Hostname)*
   - `PG_PORT` = `5432`
   - `PG_DB` = *(Render Postgres Database)*
   - `PG_USER` = *(Render Postgres Username)*
   - `PG_PASSWORD` = *(Render Postgres Password)*
   *(For a quick zero-DB demo instead, set `SPRING_PROFILES_ACTIVE=dev` — note that free-tier containers use an ephemeral filesystem.)*

---

## Default Demo Credentials (`app.seed.enabled=true`)

On startup with an empty database, `DataSeeder` provisions sample departments (`CSE`, `ECE`, `ME`, `MGMT`), courses, single-section semesters, subjects, timetable slots, attendance, exams, and demo accounts:

| Role | Username | Password |
| :--- | :--- | :--- |
| **College Admin** | `admin` | `Admin@123` |
| **Faculty / Teacher** | `teacher1` | `Teacher@123` |
| **Student** | `student1` | `Student@123` |

---

## Running Tests

Run the full automated test suite (20 tests across 7 test classes using an isolated H2 `test` profile):

```bash
mvn test
```

Or build the packaged JAR with tests:

```bash
mvn package
```
