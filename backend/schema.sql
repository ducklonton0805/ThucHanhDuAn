IF OBJECT_ID('dbo.users') IS NULL
CREATE TABLE users (
 id INT IDENTITY PRIMARY KEY, username NVARCHAR(100) NOT NULL UNIQUE,
 name NVARCHAR(150) NOT NULL, password_hash VARCHAR(256) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK(role IN ('admin','student')),
 active INT NOT NULL DEFAULT 1, must_change INT NOT NULL DEFAULT 1,
 email NVARCHAR(200) NOT NULL DEFAULT '', phone NVARCHAR(30) NOT NULL DEFAULT '',
 major NVARCHAR(150) NOT NULL DEFAULT N'Công nghệ thông tin', cohort NVARCHAR(50) NOT NULL DEFAULT N'K73');
IF OBJECT_ID('dbo.sessions') IS NULL
CREATE TABLE sessions (token_hash VARCHAR(64) PRIMARY KEY,
 user_id INT NOT NULL REFERENCES users(id), expires BIGINT NOT NULL);
IF OBJECT_ID('dbo.courses') IS NULL
CREATE TABLE courses (code NVARCHAR(30) PRIMARY KEY, name NVARCHAR(200) NOT NULL,
 credits INT NOT NULL CHECK(credits BETWEEN 1 AND 15), category NVARCHAR(50) NOT NULL DEFAULT N'Bắt buộc',
 prerequisite NVARCHAR(30) REFERENCES courses(code), description NVARCHAR(MAX) NOT NULL DEFAULT '',
 active INT NOT NULL DEFAULT 1);
IF OBJECT_ID('dbo.grades') IS NULL
CREATE TABLE grades (id INT IDENTITY PRIMARY KEY, student_id INT NOT NULL REFERENCES users(id),
 course_code NVARCHAR(30) NOT NULL REFERENCES courses(code), term NVARCHAR(80) NOT NULL,
 score FLOAT NOT NULL CHECK(score BETWEEN 0 AND 10), UNIQUE(student_id,course_code,term));
IF OBJECT_ID('dbo.plans') IS NULL
CREATE TABLE plans (id INT IDENTITY PRIMARY KEY, student_id INT NOT NULL REFERENCES users(id),
 name NVARCHAR(150) NOT NULL, goal NVARCHAR(300) NOT NULL, version INT NOT NULL DEFAULT 1,
 status NVARCHAR(50) NOT NULL DEFAULT N'Nháp', updated BIGINT NOT NULL, UNIQUE(student_id,name));
IF OBJECT_ID('dbo.plan_items') IS NULL
CREATE TABLE plan_items (plan_id INT NOT NULL REFERENCES plans(id) ON DELETE CASCADE,
 course_code NVARCHAR(30) NOT NULL REFERENCES courses(code),
 term INT NOT NULL CHECK(term BETWEEN 1 AND 12), PRIMARY KEY(plan_id,course_code));
IF OBJECT_ID('dbo.plan_versions') IS NULL
CREATE TABLE plan_versions (id INT IDENTITY PRIMARY KEY, plan_id INT NOT NULL REFERENCES plans(id),
 version INT NOT NULL, snapshot NVARCHAR(MAX) NOT NULL, created BIGINT NOT NULL);
IF OBJECT_ID('dbo.requests') IS NULL
CREATE TABLE requests (id INT IDENTITY PRIMARY KEY, student_id INT NOT NULL REFERENCES users(id),
 title NVARCHAR(200) NOT NULL, message NVARCHAR(MAX) NOT NULL, response NVARCHAR(MAX) NOT NULL DEFAULT '',
 status NVARCHAR(50) NOT NULL DEFAULT N'Chờ phản hồi', rating INT CHECK(rating BETWEEN 1 AND 5),
 created BIGINT NOT NULL);
IF OBJECT_ID('dbo.notifications') IS NULL
CREATE TABLE notifications (id INT IDENTITY PRIMARY KEY, title NVARCHAR(200) NOT NULL,
 body NVARCHAR(MAX) NOT NULL, created BIGINT NOT NULL);
IF OBJECT_ID('dbo.notification_reads') IS NULL
CREATE TABLE notification_reads (user_id INT NOT NULL REFERENCES users(id),
 notification_id INT NOT NULL REFERENCES notifications(id), PRIMARY KEY(user_id,notification_id));
IF OBJECT_ID('dbo.conversations') IS NULL
CREATE TABLE conversations (id INT IDENTITY PRIMARY KEY, student_id INT NOT NULL REFERENCES users(id),
 question NVARCHAR(1000) NOT NULL, answer NVARCHAR(MAX) NOT NULL, created BIGINT NOT NULL);
IF OBJECT_ID('dbo.settings') IS NULL
CREATE TABLE settings ([key] VARCHAR(50) PRIMARY KEY, value INT NOT NULL);
IF NOT EXISTS(SELECT 1 FROM settings WHERE [key]='required_credits')
INSERT INTO settings VALUES ('required_credits',125);
IF NOT EXISTS(SELECT 1 FROM settings WHERE [key]='credit_limit')
INSERT INTO settings VALUES ('credit_limit',20);
IF OBJECT_ID('dbo.audit') IS NULL
CREATE TABLE audit (id INT IDENTITY PRIMARY KEY, actor_id INT REFERENCES users(id),
 action VARCHAR(80) NOT NULL, object_id NVARCHAR(150) NOT NULL, created BIGINT NOT NULL);


IF OBJECT_ID('dbo.curricula') IS NULL
CREATE TABLE curricula (
 code NVARCHAR(80) PRIMARY KEY, title NVARCHAR(200) NOT NULL, major_code VARCHAR(20) NOT NULL,
 published_date VARCHAR(10) NOT NULL, source_url NVARCHAR(1000) NOT NULL, source_sha256 VARCHAR(64) NOT NULL,
 required_credits INT NOT NULL, duration_years INT NOT NULL, structure_json NVARCHAR(MAX) NOT NULL,
 source_text NVARCHAR(MAX) NOT NULL, imported_at BIGINT NOT NULL);
IF COL_LENGTH('dbo.courses','source_program') IS NULL
ALTER TABLE courses ADD source_program NVARCHAR(80) NULL, source_note NVARCHAR(1000) NULL,
 review_required INT NOT NULL DEFAULT 0, counts_toward_degree INT NOT NULL DEFAULT 1;
IF OBJECT_ID('dbo.curriculum_entries') IS NULL
CREATE TABLE curriculum_entries (
 program_code NVARCHAR(80) NOT NULL REFERENCES curricula(code), row_number INT NOT NULL,
 variant INT NOT NULL, course_code NVARCHAR(30) NOT NULL REFERENCES courses(code),
 source_name NVARCHAR(200) NOT NULL, credits INT NOT NULL, group_name NVARCHAR(150) NOT NULL,
 selection_rule NVARCHAR(100) NOT NULL, raw_row NVARCHAR(MAX) NOT NULL,
 PRIMARY KEY(program_code,row_number,variant));
IF OBJECT_ID('dbo.course_prerequisites') IS NULL
CREATE TABLE course_prerequisites (
 program_code NVARCHAR(80) NOT NULL REFERENCES curricula(code),
 course_code NVARCHAR(30) NOT NULL REFERENCES courses(code),
 prerequisite_code NVARCHAR(30) NOT NULL REFERENCES courses(code),
 review_required INT NOT NULL DEFAULT 0,
 PRIMARY KEY(program_code,course_code,prerequisite_code));
IF OBJECT_ID('dbo.curriculum_issues') IS NULL
CREATE TABLE curriculum_issues (
 program_code NVARCHAR(80) NOT NULL REFERENCES curricula(code),
 issue_number INT NOT NULL, detail NVARCHAR(MAX) NOT NULL,
 PRIMARY KEY(program_code,issue_number));


-- Migration: preserve existing totals; absent components remain NULL.
IF COL_LENGTH('dbo.grades','attendance_score') IS NULL
ALTER TABLE grades ADD attendance_score FLOAT NULL CHECK(attendance_score BETWEEN 0 AND 10),
 midterm_score FLOAT NULL CHECK(midterm_score BETWEEN 0 AND 10),
 final_score FLOAT NULL CHECK(final_score BETWEEN 0 AND 10);
