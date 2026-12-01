-- CampusFlow ERP - Normalized MySQL 8.0 Schema Reference
-- Matches JPA Entities in com.campusflow.erp.entity

CREATE DATABASE IF NOT EXISTS campusflow_erp CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campusflow_erp;

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(60) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role VARCHAR(30) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    password_setup_required BOOLEAN NOT NULL DEFAULT FALSE,
    profile_image VARCHAR(255),
    reset_token VARCHAR(120),
    reset_token_expiry DATETIME,
    last_login DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    INDEX idx_users_role (role),
    INDEX idx_users_active (active)
);

CREATE TABLE departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL UNIQUE,
    description TEXT,
    head_teacher_id BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL
);

CREATE TABLE courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    department_id BIGINT NOT NULL,
    duration_years INT NOT NULL,
    total_semesters INT NOT NULL,
    description TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_course_dept FOREIGN KEY (department_id) REFERENCES departments(id)
);

CREATE TABLE semesters (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    semester_number INT NOT NULL,
    name VARCHAR(60) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_course_sem (course_id, semester_number),
    CONSTRAINT fk_sem_course FOREIGN KEY (course_id) REFERENCES courses(id)
);

CREATE TABLE sections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    semester_id BIGINT NOT NULL,
    name VARCHAR(20) NOT NULL,
    capacity INT NOT NULL DEFAULT 60,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_sem_section (semester_id, name),
    CONSTRAINT fk_sec_sem FOREIGN KEY (semester_id) REFERENCES semesters(id)
);

CREATE TABLE subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(25) NOT NULL UNIQUE,
    name VARCHAR(140) NOT NULL,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    credits INT NOT NULL DEFAULT 4,
    subject_type VARCHAR(20) NOT NULL DEFAULT 'THEORY',
    max_internal_marks INT NOT NULL DEFAULT 20,
    max_practical_marks INT NOT NULL DEFAULT 20,
    max_assignment_marks INT NOT NULL DEFAULT 10,
    max_exam_marks INT NOT NULL DEFAULT 50,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_subj_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT fk_subj_sem FOREIGN KEY (semester_id) REFERENCES semesters(id)
);

CREATE TABLE teachers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    employee_id VARCHAR(40) NOT NULL UNIQUE,
    department_id BIGINT NOT NULL,
    designation VARCHAR(80) NOT NULL,
    qualification VARCHAR(120),
    specialization VARCHAR(120),
    phone VARCHAR(25),
    address VARCHAR(255),
    gender VARCHAR(20),
    date_of_birth DATE,
    joining_date DATE,
    max_weekly_hours INT NOT NULL DEFAULT 18,
    status VARCHAR(25) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_teacher_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_teacher_dept FOREIGN KEY (department_id) REFERENCES departments(id)
);

CREATE TABLE students (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    registration_number VARCHAR(50) NOT NULL UNIQUE,
    roll_number VARCHAR(50) NOT NULL UNIQUE,
    department_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    admission_date DATE,
    phone VARCHAR(25),
    alternate_phone VARCHAR(25),
    address VARCHAR(255),
    city VARCHAR(80),
    state VARCHAR(80),
    pincode VARCHAR(15),
    gender VARCHAR(20),
    date_of_birth DATE,
    guardian_name VARCHAR(120),
    guardian_phone VARCHAR(25),
    blood_group VARCHAR(10),
    status VARCHAR(25) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_student_dept FOREIGN KEY (department_id) REFERENCES departments(id),
    CONSTRAINT fk_student_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT fk_student_sem FOREIGN KEY (semester_id) REFERENCES semesters(id),
    CONSTRAINT fk_student_sec FOREIGN KEY (section_id) REFERENCES sections(id)
);

CREATE TABLE employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    phone VARCHAR(25),
    department_id BIGINT,
    designation VARCHAR(80) NOT NULL,
    joining_date DATE,
    status VARCHAR(25) NOT NULL DEFAULT 'ACTIVE',
    address VARCHAR(255),
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_emp_dept FOREIGN KEY (department_id) REFERENCES departments(id)
);

CREATE TABLE teacher_subject_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_tsa (teacher_id, subject_id, section_id, academic_year),
    CONSTRAINT fk_tsa_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(id),
    CONSTRAINT fk_tsa_subject FOREIGN KEY (subject_id) REFERENCES subjects(id),
    CONSTRAINT fk_tsa_section FOREIGN KEY (section_id) REFERENCES sections(id)
);

CREATE TABLE student_subject_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    enrolled_at DATETIME NOT NULL,
    UNIQUE KEY uk_ssa (student_id, subject_id, academic_year),
    CONSTRAINT fk_ssa_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_ssa_subject FOREIGN KEY (subject_id) REFERENCES subjects(id),
    CONSTRAINT fk_ssa_sem FOREIGN KEY (semester_id) REFERENCES semesters(id)
);

CREATE TABLE examinations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    exam_type VARCHAR(30) NOT NULL,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    description TEXT,
    created_by_user_id BIGINT,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_exam_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT fk_exam_sem FOREIGN KEY (semester_id) REFERENCES semesters(id)
);

CREATE TABLE exam_schedules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    examination_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    exam_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    room_number VARCHAR(40) NOT NULL,
    max_marks INT NOT NULL,
    passing_marks INT NOT NULL,
    invigilator_id BIGINT,
    UNIQUE KEY uk_exam_subj (examination_id, subject_id),
    CONSTRAINT fk_es_exam FOREIGN KEY (examination_id) REFERENCES examinations(id),
    CONSTRAINT fk_es_subj FOREIGN KEY (subject_id) REFERENCES subjects(id),
    CONSTRAINT fk_es_invigilator FOREIGN KEY (invigilator_id) REFERENCES teachers(id)
);

CREATE TABLE marks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    examination_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    entered_by_teacher_id BIGINT,
    internal_marks DOUBLE NOT NULL DEFAULT 0,
    practical_marks DOUBLE NOT NULL DEFAULT 0,
    assignment_marks DOUBLE NOT NULL DEFAULT 0,
    exam_marks DOUBLE NOT NULL DEFAULT 0,
    total_marks DOUBLE NOT NULL DEFAULT 0,
    max_total_marks DOUBLE NOT NULL DEFAULT 100,
    percentage DOUBLE NOT NULL DEFAULT 0,
    grade VARCHAR(10),
    result_status VARCHAR(20),
    approval_status VARCHAR(25) NOT NULL DEFAULT 'DRAFT',
    remarks VARCHAR(255),
    submitted_at DATETIME,
    approved_at DATETIME,
    published_at DATETIME,
    UNIQUE KEY uk_marks (examination_id, student_id, subject_id),
    CONSTRAINT fk_marks_exam FOREIGN KEY (examination_id) REFERENCES examinations(id),
    CONSTRAINT fk_marks_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_marks_subj FOREIGN KEY (subject_id) REFERENCES subjects(id)
);

CREATE TABLE attendance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    attendance_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    remarks VARCHAR(255),
    marked_at DATETIME NOT NULL,
    UNIQUE KEY uk_attendance (student_id, subject_id, attendance_date),
    CONSTRAINT fk_att_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_att_subj FOREIGN KEY (subject_id) REFERENCES subjects(id),
    CONSTRAINT fk_att_sec FOREIGN KEY (section_id) REFERENCES sections(id),
    CONSTRAINT fk_att_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(id)
);

CREATE TABLE study_materials (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    category VARCHAR(40) NOT NULL,
    subject_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    section_id BIGINT,
    department_id BIGINT NOT NULL,
    uploaded_by_user_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_type VARCHAR(80),
    file_size BIGINT,
    visibility VARCHAR(30) NOT NULL DEFAULT 'PUBLIC_COURSE',
    upload_date DATETIME NOT NULL
);

CREATE TABLE assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    subject_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    attachment_name VARCHAR(255),
    attachment_path VARCHAR(500),
    max_marks INT NOT NULL DEFAULT 100,
    due_date DATETIME NOT NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL
);

CREATE TABLE assignment_submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assignment_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    submission_text TEXT,
    file_name VARCHAR(255),
    file_path VARCHAR(500),
    submitted_at DATETIME NOT NULL,
    marks_obtained DOUBLE,
    feedback TEXT,
    status VARCHAR(25) NOT NULL DEFAULT 'SUBMITTED',
    evaluated_at DATETIME,
    evaluated_by_teacher_id BIGINT,
    UNIQUE KEY uk_assign_sub (assignment_id, student_id)
);

CREATE TABLE timetable_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    day_of_week VARCHAR(20) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    room_number VARCHAR(40) NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE notices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    category VARCHAR(30) NOT NULL,
    audience VARCHAR(25) NOT NULL DEFAULT 'ALL',
    department_id BIGINT,
    semester_id BIGINT,
    attachment_name VARCHAR(255),
    attachment_path VARCHAR(500),
    publish_date DATE NOT NULL,
    expiry_date DATE,
    created_by_user_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL
);

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_user_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(500) NOT NULL,
    type VARCHAR(30) NOT NULL,
    link_url VARCHAR(255),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL,
    INDEX idx_notif_user_read (recipient_user_id, is_read)
);

CREATE TABLE activity_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    username VARCHAR(60),
    user_role VARCHAR(30),
    action VARCHAR(200) NOT NULL,
    module VARCHAR(60) NOT NULL,
    operation_type VARCHAR(30) NOT NULL,
    relevant_record VARCHAR(140),
    details VARCHAR(500),
    created_at DATETIME NOT NULL,
    INDEX idx_actlog_module (module),
    INDEX idx_actlog_created (created_at)
);
