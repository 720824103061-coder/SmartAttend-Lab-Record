# Experiment 03 — Databases & Session Storage (MySQL 8.0 + Android SQLite)

## Aim
To design and integrate a relational **MySQL 8.0** backend database, a REST authentication & dashboard API, persistent session token storage (`SessionManager`), and an on-device Android **SQLite** database (`SQLiteOpenHelper`) for SmartAttend.

## Algorithm
1. Define the normalized MySQL 8.0 schema (`01_schema.sql`) with `departments`, `users`, `user_sessions`, `courses`, `enrollments`, `attendance_sessions`, and `attendance_records`.
2. Seed campus records (`02_seed.sql`) with PBKDF2-SHA256 hashed passwords for Student (`Hemanth`), Faculty (`Dr. Priya Nair`), and Admin (`Rajesh Verma`).
3. Implement the Python REST API (`server.py`, `db.py`) exposing `/api/v1/auth/login`, `/api/v1/auth/profile`, `/api/v1/auth/logout`, `/api/v1/auth/forgot-password`, and `/api/v1/dashboard`.
4. Implement `SmartAttendDatabaseHelper` extending `SQLiteOpenHelper` (`smartattend_device.db`) on Android to cache `local_courses` and `local_attendance_logs` inside atomic SQLite transactions.
5. Support transactional on-device attendance check-ins (`recordQuickCheckIn`) that update `attended`, `total`, and `percentage` directly in SQLite.
6. Persist Bearer tokens and user metadata via `SessionManager` (`SharedPreferences`) and verify/revoke tokens against the backend API.
7. Stop.

## Included Code Files
- [`SmartAttendDatabaseHelper.kt`](./SmartAttendDatabaseHelper.kt) — On-device Android `SQLiteOpenHelper` (`local_courses`, `local_attendance_logs`).
- [`SessionManager.kt`](./SessionManager.kt) — Persistent session token, expiry, and Remember Me storage.
- [`AuthApiClient.kt`](./AuthApiClient.kt) — REST HTTP client for login, profile verification, logout, and dashboard fetch.
- [`01_schema.sql`](./01_schema.sql) & [`02_seed.sql`](./02_seed.sql) — MySQL 8.0 database schema and seed script.
- [`db.py`](./db.py) & [`server.py`](./server.py) — Backend REST API server supporting MySQL 8.0 and local SQLite mirror.

## Output Screenshot
| Persistent Auth Session & DB Status |
| :---: |
| <img src="../assets/screen_session.png" width="230" /> |

## Result
Thus, both the MySQL 8.0 REST backend database and on-device Android SQLite storage with persistent session token handling were successfully implemented and verified.
