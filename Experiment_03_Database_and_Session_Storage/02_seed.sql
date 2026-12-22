-- SmartAttend Week 2 Seed Data + Dashboard Sample Records
-- Demo passwords (PBKDF2-SHA256 hashes):
--   STU2026001 (Hemanth)        -> student123
--   STU2026002 (Ananya Rao)     -> student123
--   STU2026003 (Karthik S)      -> student123
--   FAC1042    (Dr. Priya Nair) -> faculty123
--   ADM001     (Rajesh Verma)   -> admin123

USE smartattend;

INSERT INTO departments (code, name)
VALUES
  ('CSE', 'Computer Science & Engg.'),
  ('ECE', 'Electronics & Communication'),
  ('ADMIN', 'Campus Administration')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO users (campus_id, email, full_name, role, password_hash, department_id, is_active)
VALUES
  (
    'STU2026001',
    'hemanth@smartcampus.edu',
    'Hemanth',
    'student',
    'pbkdf2_sha256$120000$smartattend_stu$d80e614151445c55f89ac3b6225ae72401e661cd172f32a9b66c66065a555630',
    (SELECT id FROM departments WHERE code = 'CSE'),
    1
  ),
  (
    'STU2026002',
    'ananya.rao@smartcampus.edu',
    'Ananya Rao',
    'student',
    'pbkdf2_sha256$120000$smartattend_stu$d80e614151445c55f89ac3b6225ae72401e661cd172f32a9b66c66065a555630',
    (SELECT id FROM departments WHERE code = 'CSE'),
    1
  ),
  (
    'STU2026003',
    'karthik.s@smartcampus.edu',
    'Karthik S',
    'student',
    'pbkdf2_sha256$120000$smartattend_stu$d80e614151445c55f89ac3b6225ae72401e661cd172f32a9b66c66065a555630',
    (SELECT id FROM departments WHERE code = 'CSE'),
    1
  ),
  (
    'FAC1042',
    'priya.nair@smartcampus.edu',
    'Dr. Priya Nair',
    'faculty',
    'pbkdf2_sha256$120000$smartattend_fac$f2c4d31bf7c7c1f5172d26b68775e328ff97f609fef5877a850b8618b05f730d',
    (SELECT id FROM departments WHERE code = 'CSE'),
    1
  ),
  (
    'ADM001',
    'admin@smartcampus.edu',
    'Rajesh Verma',
    'admin',
    'pbkdf2_sha256$120000$smartattend_adm$bac50f8369e7be58c58f4bb1a9ed067612c1095fba1eaf27c8acf6c604f6948b',
    (SELECT id FROM departments WHERE code = 'ADMIN'),
    1
  )
ON DUPLICATE KEY UPDATE
  full_name = VALUES(full_name),
  department_id = VALUES(department_id);

-- Courses
INSERT INTO courses (course_code, course_name, department_id, semester, faculty_id)
VALUES
  ('CS301', 'Mobile Application Development', (SELECT id FROM departments WHERE code = 'CSE'), 6, (SELECT id FROM users WHERE campus_id = 'FAC1042')),
  ('CS305', 'Database Management Systems', (SELECT id FROM departments WHERE code = 'CSE'), 6, (SELECT id FROM users WHERE campus_id = 'FAC1042')),
  ('CS308', 'Computer Networks', (SELECT id FROM departments WHERE code = 'CSE'), 6, (SELECT id FROM users WHERE campus_id = 'FAC1042')),
  ('CS312', 'Cloud & Edge Computing', (SELECT id FROM departments WHERE code = 'CSE'), 6, (SELECT id FROM users WHERE campus_id = 'FAC1042'))
ON DUPLICATE KEY UPDATE course_name = VALUES(course_name);

-- Enroll students in courses
INSERT IGNORE INTO enrollments (course_id, student_id)
SELECT c.id, u.id
FROM courses c
JOIN users u ON u.campus_id IN ('STU2026001', 'STU2026002', 'STU2026003')
WHERE c.course_code IN ('CS301', 'CS305', 'CS308', 'CS312');

-- Sample Attendance Sessions
INSERT INTO attendance_sessions (course_id, faculty_id, session_date, start_time, end_time, qr_token, is_active)
SELECT c.id, (SELECT id FROM users WHERE campus_id = 'FAC1042'), s.session_date, s.start_time, s.end_time, s.qr_token, s.is_active
FROM (
  SELECT 'CS301' AS code, DATE_SUB(CURDATE(), INTERVAL 4 DAY) AS session_date, '09:00:00' AS start_time, '10:00:00' AS end_time, 'QR-CS301-01' AS qr_token, 0 AS is_active
  UNION ALL SELECT 'CS301', DATE_SUB(CURDATE(), INTERVAL 2 DAY), '09:00:00', '10:00:00', 'QR-CS301-02', 0
  UNION ALL SELECT 'CS301', CURDATE(), '09:00:00', '10:00:00', 'QR-CS301-LIVE', 1
  UNION ALL SELECT 'CS305', DATE_SUB(CURDATE(), INTERVAL 3 DAY), '11:00:00', '12:00:00', 'QR-CS305-01', 0
  UNION ALL SELECT 'CS305', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '11:00:00', '12:00:00', 'QR-CS305-02', 0
  UNION ALL SELECT 'CS308', DATE_SUB(CURDATE(), INTERVAL 3 DAY), '14:00:00', '15:00:00', 'QR-CS308-01', 0
  UNION ALL SELECT 'CS308', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '14:00:00', '15:00:00', 'QR-CS308-02', 0
  UNION ALL SELECT 'CS312', DATE_SUB(CURDATE(), INTERVAL 2 DAY), '15:15:00', '16:15:00', 'QR-CS312-01', 0
) s
JOIN courses c ON c.course_code = s.code
WHERE NOT EXISTS (
  SELECT 1 FROM attendance_sessions existing WHERE existing.qr_token = s.qr_token
);

-- Sample Attendance Records for Hemanth & classmates
INSERT IGNORE INTO attendance_records (session_id, student_id, status, marked_via)
SELECT sess.id, u.id,
  CASE
    WHEN u.campus_id = 'STU2026001' AND sess.qr_token IN ('QR-CS308-02', 'QR-CS312-01') THEN 'absent'
    WHEN u.campus_id = 'STU2026001' AND sess.qr_token = 'QR-CS305-02' THEN 'late'
    WHEN u.campus_id = 'STU2026003' AND sess.qr_token IN ('QR-CS301-01', 'QR-CS305-01', 'QR-CS308-01') THEN 'absent'
    ELSE 'present'
  END,
  CASE WHEN sess.qr_token = 'QR-CS305-02' THEN 'manual' ELSE 'qr' END
FROM attendance_sessions sess
JOIN users u ON u.campus_id IN ('STU2026001', 'STU2026002', 'STU2026003');
