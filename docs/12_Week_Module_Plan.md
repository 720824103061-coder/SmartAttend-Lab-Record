# SmartAttend — 12-Week Module Development Plan

**Domain:** Smart Campus Management System  
**Application Solution:** Student Attendance Management System  
**App Name:** SmartAttend  
**Tech Stack:** Android Native (Kotlin + XML, Material 3) • REST API + MySQL Backend  
**User Roles:** Student, Faculty, Admin

---

## Architecture Overview

```mermaid
flowchart LR
    A["Android App (Kotlin + XML)"] -->|"HTTPS / JSON"| B["REST API Backend"]
    B -->|"SQL Queries"| C[("MySQL Database")]
    A -->|"QR Scan + GPS Check"| D["Smart Campus Validation"]
```

---

## 12-Week Module Breakdown

| Week | Module | Target Roles | Key Deliverables |
| :--- | :--- | :--- | :--- |
| **1** | **Project Setup & Login Page** | Student, Faculty, Admin | Android project scaffold, Material 3 campus theme, role-based Login screen, input validation, Session & API client foundation |
| **2** | **MySQL Schema & Auth API** | All | MySQL database schema (`users`, `courses`, `sessions`, `attendance`), REST `/auth/login` endpoint, token/session persistence |
| **3** | **Admin — Campus & User Management** | Admin | Admin dashboard, department/course setup, Student & Faculty CRUD, course enrollment mapping |
| **4** | **Faculty — Dashboard & Timetable** | Faculty | Today's scheduled lectures view, assigned courses list, enrolled student roster per subject |
| **5** | **Faculty — Live QR & Manual Attendance** | Faculty | Start lecture session, time-bound rotating QR code generator, manual Present/Absent/Late marking |
| **6** | **Student — Dashboard & QR Check-In** | Student | Student home dashboard, daily timetable, in-app camera QR scanner to mark attendance |
| **7** | **Geofencing & Anti-Proxy Security** | Student, Faculty | Campus/classroom GPS radius check, session expiry verification, duplicate/proxy check-in prevention |
| **8** | **Attendance Logs & 75% Threshold Alerts** | Student, Faculty | Subject-wise percentage cards, calendar/session history, automated `< 75%` warning indicators |
| **9** | **Leave / On-Duty (OD) Workflow** | Student, Faculty, Admin | Student leave/OD request submission, Faculty/Admin approval queue, automatic attendance recalculation |
| **10** | **Notifications & Campus Announcements** | All | Session-started reminders, low-attendance alerts, leave status updates, department notice board |
| **11** | **Analytics & Report Export** | Faculty, Admin | Attendance trend charts, defaulter list (`< 75%`), CSV/PDF attendance sheet export |
| **12** | **Testing, Hardening & Release** | All | Unit & UI tests, offline retry/error handling, signed release APK, backend security & deployment |

---

## Detailed Weekly Scope

### Week 1: Project Setup, Theme & Role-Based Login Page *(Completed)*
- Configure Android Studio project (`com.smartcampus.smartattend`) with Kotlin and XML.
- Design Material 3 Smart Campus visual identity (Deep Indigo & Teal accents).
- Build **Login Page** (`LoginActivity` + `activity_login.xml`) with:
  - Role selector (`Student`, `Faculty`, `Admin`) using Material chips/toggle.
  - Campus ID / Email and Password fields with show/hide toggle and inline validation.
  - Remember Me option, Forgot Password dialog, and Campus Help dialog.
  - Modular `AuthRepository` prepared for MySQL REST API (`/api/v1/auth/login`) with built-in demo credentials for immediate UI testing before the backend is live in Week 2.

### Week 2: MySQL Database Design & REST Authentication
- Create MySQL tables: `roles`, `users`, `departments`, `courses`, `enrollments`, `timetable_slots`, `attendance_sessions`, `attendance_records`, `leave_requests`.
- Implement REST API endpoints: `POST /auth/login`, `POST /auth/forgot-password`, `GET /auth/profile`.
- Replace Week 1 mock fallback in `AuthRepository` with Retrofit/OkHttp calls and secure token storage.

### Week 3: Admin Module — Campus Structure & User Directory
- Build `AdminDashboardActivity` with summary metrics (total students, faculty, active courses).
- CRUD screens for Departments, Courses, Semesters, and User accounts (Student / Faculty).
- Assign Faculty to Courses and enroll Students into course sections.

### Week 4: Faculty Module — Course Dashboard & Timetable
- Build `FacultyDashboardActivity` showing today's lecture schedule and quick attendance actions.
- Implement `CourseRosterActivity` to search/filter enrolled students and view prior session summaries.

### Week 5: Faculty Module — Smart QR Session & Manual Roll Call
- Start an attendance session (`POST /sessions/start`) with configurable validity window (e.g., 2–5 mins).
- Render a rotating encrypted QR token (refreshing every 15–30s) to block screenshot sharing.
- Provide manual toggle list (`Present`, `Absent`, `Late`) for offline/exception cases.

### Week 6: Student Module — Dashboard & QR Attendance Check-In
- Build `StudentDashboardActivity` with overall attendance %, today's classes, and "Scan QR" CTA.
- Integrate CameraX + ML Kit / ZXing QR scanner to capture session tokens and submit check-in (`POST /attendance/mark`).

### Week 7: Campus Geofencing & Anti-Proxy Controls
- Integrate Google Play Services `FusedLocationProviderClient` to verify student coordinates against classroom/campus geofence coordinates stored in MySQL.
- Enforce one-check-in-per-device-per-session rules and server-side timestamp validation.

### Week 8: Live Attendance Logs & Threshold Tracking
- Subject-wise progress bars with color-coded status (`>= 75%` Safe, `65–74%` Warning, `< 65%` Critical).
- Date-wise and lecture-wise attendance history with filter by subject/month.

### Week 9: Leave & On-Duty (OD) Management
- Student screen to submit Medical Leave or On-Duty requests for specific dates/lectures.
- Faculty/Admin review screen with Approve/Reject actions and audit remarks.

### Week 10: Notifications & Smart Campus Notice Board
- Notify students when a faculty member opens an attendance window or when attendance drops below 75%.
- Department-wide announcement feed managed by Admin/Faculty.

### Week 11: Analytics Dashboard & Report Generation
- Visual bar/line charts for weekly and monthly class attendance trends.
- Filterable **Defaulter List** (`< 75%`) and one-tap **Export to CSV / PDF** for academic audits.

### Week 12: QA Testing, Performance & Deployment
- Write JUnit tests for validation/percentage calculations and Espresso UI tests for login & attendance flows.
- Handle network timeouts, API error states, and build signed release APK + backend deployment guide.
