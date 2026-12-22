"""Database abstraction for SmartAttend Week 2 Auth & Dashboard API.

Supports MySQL 8.0 (via mysql-connector-python or pymysql when SMARTATTEND_DB=mysql)
and an identical local SQLite fallback (default) for instant zero-config local testing.
"""

from __future__ import annotations

import os
import sqlite3
from contextlib import contextmanager
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Iterator

from security import hash_password

LOCAL_DB_PATH = Path(__file__).resolve().parent / "smartattend_local.db"


class DatabaseBackend:
    """Provides uniform parameterized queries across MySQL and SQLite."""

    def __init__(self) -> None:
        self.mode = os.getenv("SMARTATTEND_DB", "sqlite").strip().lower()
        if self.mode == "sqlite":
            self._init_sqlite()

    def _init_sqlite(self) -> None:
        with sqlite3.connect(LOCAL_DB_PATH) as conn:
            conn.executescript(
                """
                PRAGMA foreign_keys = ON;

                CREATE TABLE IF NOT EXISTS departments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    code TEXT NOT NULL UNIQUE,
                    name TEXT NOT NULL,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    campus_id TEXT NOT NULL UNIQUE,
                    email TEXT NOT NULL UNIQUE,
                    full_name TEXT NOT NULL,
                    role TEXT NOT NULL CHECK (role IN ('student', 'faculty', 'admin')),
                    password_hash TEXT NOT NULL,
                    department_id INTEGER NULL REFERENCES departments(id) ON DELETE SET NULL,
                    is_active INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS user_sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    token TEXT NOT NULL UNIQUE,
                    device_info TEXT NULL,
                    expires_at TEXT NOT NULL,
                    revoked_at TEXT NULL,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS courses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    course_code TEXT NOT NULL UNIQUE,
                    course_name TEXT NOT NULL,
                    department_id INTEGER NOT NULL REFERENCES departments(id),
                    semester INTEGER NOT NULL,
                    faculty_id INTEGER NULL REFERENCES users(id) ON DELETE SET NULL,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS enrollments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
                    student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    enrolled_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE(course_id, student_id)
                );

                CREATE TABLE IF NOT EXISTS attendance_sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
                    faculty_id INTEGER NOT NULL REFERENCES users(id),
                    session_date TEXT NOT NULL,
                    start_time TEXT NOT NULL,
                    end_time TEXT NULL,
                    qr_token TEXT NULL,
                    qr_expires_at TEXT NULL,
                    is_active INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS attendance_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    session_id INTEGER NOT NULL REFERENCES attendance_sessions(id) ON DELETE CASCADE,
                    student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    status TEXT NOT NULL DEFAULT 'absent',
                    marked_via TEXT NOT NULL DEFAULT 'manual',
                    marked_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE(session_id, student_id)
                );
                """
            )
            self._seed_sqlite(conn)

    def _seed_sqlite(self, conn: sqlite3.Connection) -> None:
        conn.executemany(
            "INSERT OR IGNORE INTO departments (code, name) VALUES (?, ?)",
            [
                ("CSE", "Computer Science & Engg."),
                ("ECE", "Electronics & Communication"),
                ("ADMIN", "Campus Administration"),
            ],
        )

        dept_map = dict(conn.execute("SELECT code, id FROM departments").fetchall())
        seed_users = [
            ("STU2026001", "hemanth@smartcampus.edu", "Hemanth", "student", "student123", dept_map["CSE"]),
            ("STU2026002", "ananya.rao@smartcampus.edu", "Ananya Rao", "student", "student123", dept_map["CSE"]),
            ("STU2026003", "karthik.s@smartcampus.edu", "Karthik S", "student", "student123", dept_map["CSE"]),
            ("FAC1042", "priya.nair@smartcampus.edu", "Dr. Priya Nair", "faculty", "faculty123", dept_map["CSE"]),
            ("ADM001", "admin@smartcampus.edu", "Rajesh Verma", "admin", "admin123", dept_map["ADMIN"]),
        ]
        for campus_id, email, full_name, role, raw_pwd, dept_id in seed_users:
            conn.execute(
                """
                INSERT OR IGNORE INTO users (campus_id, email, full_name, role, password_hash, department_id)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (campus_id, email, full_name, role, hash_password(raw_pwd), dept_id),
            )

        user_map = dict(conn.execute("SELECT campus_id, id FROM users").fetchall())
        faculty_id = user_map["FAC1042"]

        seed_courses = [
            ("CS301", "Mobile Application Development", dept_map["CSE"], 6, faculty_id),
            ("CS305", "Database Management Systems", dept_map["CSE"], 6, faculty_id),
            ("CS308", "Computer Networks", dept_map["CSE"], 6, faculty_id),
            ("CS312", "Cloud & Edge Computing", dept_map["CSE"], 6, faculty_id),
        ]
        conn.executemany(
            """
            INSERT OR IGNORE INTO courses (course_code, course_name, department_id, semester, faculty_id)
            VALUES (?, ?, ?, ?, ?)
            """,
            seed_courses,
        )

        course_map = dict(conn.execute("SELECT course_code, id FROM courses").fetchall())
        for code, course_id in course_map.items():
            for stu_id_str in ("STU2026001", "STU2026002", "STU2026003"):
                conn.execute(
                    "INSERT OR IGNORE INTO enrollments (course_id, student_id) VALUES (?, ?)",
                    (course_id, user_map[stu_id_str]),
                )

        existing_sessions = conn.execute("SELECT COUNT(*) FROM attendance_sessions").fetchone()[0]
        if existing_sessions == 0:
            today = datetime.now(timezone.utc).date()
            sessions = [
                ("CS301", today - timedelta(days=4), "09:00", "10:00", "QR-CS301-01", 0),
                ("CS301", today - timedelta(days=2), "09:00", "10:00", "QR-CS301-02", 0),
                ("CS301", today, "09:00", "10:00", "QR-CS301-LIVE", 1),
                ("CS305", today - timedelta(days=3), "11:00", "12:00", "QR-CS305-01", 0),
                ("CS305", today - timedelta(days=1), "11:00", "12:00", "QR-CS305-02", 0),
                ("CS308", today - timedelta(days=3), "14:00", "15:00", "QR-CS308-01", 0),
                ("CS308", today - timedelta(days=1), "14:00", "15:00", "QR-CS308-02", 0),
                ("CS312", today - timedelta(days=2), "15:15", "16:15", "QR-CS312-01", 0),
            ]
            for code, sdate, stime, etime, qr, active in sessions:
                cur = conn.execute(
                    """
                    INSERT INTO attendance_sessions
                    (course_id, faculty_id, session_date, start_time, end_time, qr_token, is_active)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    (course_map[code], faculty_id, sdate.isoformat(), stime, etime, qr, active),
                )
                sess_id = cur.lastrowid
                for stu_code in ("STU2026001", "STU2026002", "STU2026003"):
                    status = "present"
                    via = "qr"
                    if stu_code == "STU2026001" and qr in ("QR-CS308-02", "QR-CS312-01"):
                        status = "absent"
                    elif stu_code == "STU2026001" and qr == "QR-CS305-02":
                        status = "late"
                        via = "manual"
                    elif stu_code == "STU2026003" and qr in ("QR-CS301-01", "QR-CS305-01", "QR-CS308-01"):
                        status = "absent"
                    conn.execute(
                        """
                        INSERT OR IGNORE INTO attendance_records (session_id, student_id, status, marked_via)
                        VALUES (?, ?, ?, ?)
                        """,
                        (sess_id, user_map[stu_code], status, via),
                    )
        conn.commit()

    @contextmanager
    def _connection(self) -> Iterator[tuple[Any, str]]:
        if self.mode == "mysql":
            try:
                import mysql.connector  # type: ignore

                conn = mysql.connector.connect(
                    host=os.getenv("MYSQL_HOST", "127.0.0.1"),
                    port=int(os.getenv("MYSQL_PORT", "3306")),
                    user=os.getenv("MYSQL_USER", "root"),
                    password=os.getenv("MYSQL_PASSWORD", ""),
                    database=os.getenv("MYSQL_DATABASE", "smartattend"),
                )
                try:
                    yield conn, "%s"
                finally:
                    conn.close()
                return
            except ImportError:
                import pymysql  # type: ignore

                conn = pymysql.connect(
                    host=os.getenv("MYSQL_HOST", "127.0.0.1"),
                    port=int(os.getenv("MYSQL_PORT", "3306")),
                    user=os.getenv("MYSQL_USER", "root"),
                    password=os.getenv("MYSQL_PASSWORD", ""),
                    database=os.getenv("MYSQL_DATABASE", "smartattend"),
                    cursorclass=pymysql.cursors.DictCursor,
                )
                try:
                    yield conn, "%s"
                finally:
                    conn.close()
                return

        conn = sqlite3.connect(LOCAL_DB_PATH)
        conn.row_factory = sqlite3.Row
        try:
            yield conn, "?"
        finally:
            conn.close()

    def _dict_cursor(self, conn: Any) -> Any:
        if self.mode == "mysql" and hasattr(conn, "cursor"):
            try:
                return conn.cursor(dictionary=True)
            except TypeError:
                return conn.cursor()
        return conn.cursor()

    def find_user_for_login(self, identifier: str, role: str) -> dict[str, Any] | None:
        with self._connection() as (conn, ph):
            sql = f"""
                SELECT u.id, u.campus_id, u.email, u.full_name, u.role, u.password_hash, u.is_active,
                       COALESCE(d.name, 'Smart Campus') AS department
                FROM users u
                LEFT JOIN departments d ON d.id = u.department_id
                WHERE (LOWER(u.campus_id) = LOWER({ph}) OR LOWER(u.email) = LOWER({ph}))
                  AND u.role = {ph}
                LIMIT 1
            """
            cur = self._dict_cursor(conn)
            cur.execute(sql, (identifier, identifier, role))
            row = cur.fetchone()
            return dict(row) if row else None

    def create_session(self, user_id: int, token: str, device_info: str, expires_at: str) -> None:
        with self._connection() as (conn, ph):
            sql = f"""
                INSERT INTO user_sessions (user_id, token, device_info, expires_at)
                VALUES ({ph}, {ph}, {ph}, {ph})
            """
            cur = conn.cursor()
            cur.execute(sql, (user_id, token, device_info[:160], expires_at))
            conn.commit()

    def get_session_user(self, token: str) -> dict[str, Any] | None:
        now_utc = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S")
        with self._connection() as (conn, ph):
            sql = f"""
                SELECT s.token, s.expires_at, u.id, u.campus_id, u.email, u.full_name, u.role,
                       u.is_active, COALESCE(d.name, 'Smart Campus') AS department
                FROM user_sessions s
                JOIN users u ON u.id = s.user_id
                LEFT JOIN departments d ON d.id = u.department_id
                WHERE s.token = {ph}
                  AND s.revoked_at IS NULL
                  AND s.expires_at > {ph}
                LIMIT 1
            """
            cur = self._dict_cursor(conn)
            cur.execute(sql, (token, now_utc))
            row = cur.fetchone()
            return dict(row) if row else None

    def revoke_session(self, token: str) -> bool:
        now_utc = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S")
        with self._connection() as (conn, ph):
            sql = f"""
                UPDATE user_sessions
                SET revoked_at = {ph}
                WHERE token = {ph} AND revoked_at IS NULL
            """
            cur = conn.cursor()
            cur.execute(sql, (now_utc, token))
            conn.commit()
            return cur.rowcount > 0

    def user_exists_by_identifier(self, identifier: str) -> dict[str, Any] | None:
        with self._connection() as (conn, ph):
            sql = f"""
                SELECT campus_id, email, full_name
                FROM users
                WHERE LOWER(campus_id) = LOWER({ph}) OR LOWER(email) = LOWER({ph})
                LIMIT 1
            """
            cur = self._dict_cursor(conn)
            cur.execute(sql, (identifier, identifier))
            row = cur.fetchone()
            return dict(row) if row else None

    def get_dashboard_data(self, session: dict[str, Any]) -> dict[str, Any]:
        role = session["role"]
        user_id = session["id"]
        if role == "student":
            return self._student_dashboard(user_id)
        if role == "faculty":
            return self._faculty_dashboard(user_id)
        return self._admin_dashboard()

    def _student_dashboard(self, student_id: int) -> dict[str, Any]:
        with self._connection() as (conn, ph):
            cur = self._dict_cursor(conn)
            cur.execute(
                f"""
                SELECT c.course_code, c.course_name, c.semester,
                       COALESCE(f.full_name, 'TBA') AS faculty_name,
                       COUNT(s.id) AS total_sessions,
                       SUM(CASE WHEN ar.status IN ('present', 'late', 'od') THEN 1 ELSE 0 END) AS attended_sessions
                FROM enrollments e
                JOIN courses c ON c.id = e.course_id
                LEFT JOIN users f ON f.id = c.faculty_id
                LEFT JOIN attendance_sessions s ON s.course_id = c.id
                LEFT JOIN attendance_records ar ON ar.session_id = s.id AND ar.student_id = e.student_id
                WHERE e.student_id = {ph}
                GROUP BY c.id, c.course_code, c.course_name, c.semester, f.full_name
                ORDER BY c.course_code
                """,
                (student_id,),
            )
            course_rows = [dict(r) for r in cur.fetchall()]

            cur.execute(
                f"""
                SELECT c.course_code, c.course_name, s.session_date, s.start_time,
                       s.is_active, COALESCE(ar.status, 'pending') AS status,
                       COALESCE(ar.marked_via, 'qr') AS marked_via
                FROM attendance_sessions s
                JOIN courses c ON c.id = s.course_id
                JOIN enrollments e ON e.course_id = c.id AND e.student_id = {ph}
                LEFT JOIN attendance_records ar ON ar.session_id = s.id AND ar.student_id = {ph}
                ORDER BY s.session_date DESC, s.start_time DESC
                LIMIT 8
                """,
                (student_id, student_id),
            )
            recent_rows = [dict(r) for r in cur.fetchall()]

        total_classes = sum(int(r["total_sessions"] or 0) for r in course_rows)
        attended_classes = sum(int(r["attended_sessions"] or 0) for r in course_rows)
        overall_pct = round((attended_classes / total_classes) * 100) if total_classes else 100
        below_threshold = 0

        courses_out = []
        for r in course_rows:
            tot = int(r["total_sessions"] or 0)
            att = int(r["attended_sessions"] or 0)
            pct = round((att / tot) * 100) if tot else 100
            if pct < 75:
                below_threshold += 1
            courses_out.append(
                {
                    "code": r["course_code"],
                    "title": r["course_name"],
                    "subtitle": f"Sem {r['semester']} • {r['faculty_name']}",
                    "attended": att,
                    "total": tot,
                    "percentage": pct,
                    "status": "Safe" if pct >= 75 else "Low (<75%)",
                }
            )

        live_sessions = sum(1 for r in recent_rows if int(r["is_active"] or 0) == 1)
        return {
            "role": "student",
            "metrics": [
                {"label": "Overall Attendance", "value": f"{overall_pct}%", "hint": "Target >= 75%"},
                {"label": "Classes Attended", "value": f"{attended_classes}/{total_classes}", "hint": "This semester"},
                {"label": "Enrolled Courses", "value": str(len(courses_out)), "hint": f"{below_threshold} below 75%"},
                {"label": "Live QR Sessions", "value": str(live_sessions), "hint": "Ready to check in"},
            ],
            "courses": courses_out,
            "recent_activity": [
                {
                    "title": f"{r['course_code']} • {r['course_name']}",
                    "meta": f"{r['session_date']} at {str(r['start_time'])[:5]} • via {str(r['marked_via']).upper()}",
                    "badge": str(r["status"]).upper(),
                    "is_live": int(r["is_active"] or 0) == 1,
                }
                for r in recent_rows
            ],
        }

    def _faculty_dashboard(self, faculty_id: int) -> dict[str, Any]:
        with self._connection() as (conn, ph):
            cur = self._dict_cursor(conn)
            cur.execute(
                f"""
                SELECT c.course_code, c.course_name, c.semester,
                       COUNT(DISTINCT e.student_id) AS enrolled_count,
                       COUNT(DISTINCT s.id) AS session_count
                FROM courses c
                LEFT JOIN enrollments e ON e.course_id = c.id
                LEFT JOIN attendance_sessions s ON s.course_id = c.id
                WHERE c.faculty_id = {ph}
                GROUP BY c.id, c.course_code, c.course_name, c.semester
                ORDER BY c.course_code
                """,
                (faculty_id,),
            )
            course_rows = [dict(r) for r in cur.fetchall()]

            cur.execute(
                f"""
                SELECT c.course_code, c.course_name, s.session_date, s.start_time, s.is_active,
                       SUM(CASE WHEN ar.status IN ('present', 'late', 'od') THEN 1 ELSE 0 END) AS present_count,
                       COUNT(ar.id) AS total_marked
                FROM attendance_sessions s
                JOIN courses c ON c.id = s.course_id
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                WHERE s.faculty_id = {ph}
                GROUP BY s.id, c.course_code, c.course_name, s.session_date, s.start_time, s.is_active
                ORDER BY s.session_date DESC, s.start_time DESC
                LIMIT 8
                """,
                (faculty_id,),
            )
            session_rows = [dict(r) for r in cur.fetchall()]

        total_marked = sum(int(r["total_marked"] or 0) for r in session_rows)
        total_present = sum(int(r["present_count"] or 0) for r in session_rows)
        avg_pct = round((total_present / total_marked) * 100) if total_marked else 100
        active_now = sum(1 for r in session_rows if int(r["is_active"] or 0) == 1)
        unique_students = max((int(r["enrolled_count"] or 0) for r in course_rows), default=0)

        courses_out = [
            {
                "code": r["course_code"],
                "title": r["course_name"],
                "subtitle": f"Sem {r['semester']} • {r['enrolled_count']} students",
                "attended": int(r["session_count"] or 0),
                "total": int(r["enrolled_count"] or 0),
                "percentage": avg_pct,
                "status": f"{r['session_count']} Sessions",
            }
            for r in course_rows
        ]

        return {
            "role": "faculty",
            "metrics": [
                {"label": "Assigned Courses", "value": str(len(courses_out)), "hint": "Active semester"},
                {"label": "Enrolled Students", "value": str(unique_students), "hint": "Across CSE Sem 6"},
                {"label": "Class Avg Attendance", "value": f"{avg_pct}%", "hint": f"{total_present}/{total_marked} records"},
                {"label": "Live QR Sessions", "value": str(active_now), "hint": "Currently open"},
            ],
            "courses": courses_out,
            "recent_activity": [
                {
                    "title": f"{r['course_code']} • {r['course_name']}",
                    "meta": f"{r['session_date']} at {str(r['start_time'])[:5]} • {int(r['present_count'] or 0)}/{int(r['total_marked'] or 0)} present",
                    "badge": "LIVE" if int(r["is_active"] or 0) == 1 else "CLOSED",
                    "is_live": int(r["is_active"] or 0) == 1,
                }
                for r in session_rows
            ],
        }

    def _admin_dashboard(self) -> dict[str, Any]:
        with self._connection() as (conn, _ph):
            cur = self._dict_cursor(conn)
            cur.execute("SELECT role, COUNT(*) AS cnt FROM users WHERE is_active = 1 GROUP BY role")
            role_counts = {r["role"]: int(r["cnt"]) for r in cur.fetchall()}

            cur.execute(
                """
                SELECT c.course_code, c.course_name, d.code AS dept_code,
                       COUNT(DISTINCT e.student_id) AS enrolled_count,
                       SUM(CASE WHEN ar.status IN ('present', 'late', 'od') THEN 1 ELSE 0 END) AS present_count,
                       COUNT(ar.id) AS total_marked
                FROM courses c
                JOIN departments d ON d.id = c.department_id
                LEFT JOIN enrollments e ON e.course_id = c.id
                LEFT JOIN attendance_sessions s ON s.course_id = c.id
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                GROUP BY c.id, c.course_code, c.course_name, d.code
                ORDER BY c.course_code
                """
            )
            course_rows = [dict(r) for r in cur.fetchall()]

            cur.execute(
                """
                SELECT u.campus_id, u.full_name, u.role, COALESCE(d.code, 'CAMPUS') AS dept_code
                FROM users u
                LEFT JOIN departments d ON d.id = u.department_id
                ORDER BY u.role, u.campus_id
                """
            )
            users_rows = [dict(r) for r in cur.fetchall()]

        total_marked = sum(int(r["total_marked"] or 0) for r in course_rows)
        total_present = sum(int(r["present_count"] or 0) for r in course_rows)
        campus_pct = round((total_present / total_marked) * 100) if total_marked else 100

        courses_out = []
        for r in course_rows:
            tot = int(r["total_marked"] or 0)
            att = int(r["present_count"] or 0)
            pct = round((att / tot) * 100) if tot else 100
            courses_out.append(
                {
                    "code": r["course_code"],
                    "title": r["course_name"],
                    "subtitle": f"{r['dept_code']} • {r['enrolled_count']} enrolled",
                    "attended": att,
                    "total": tot,
                    "percentage": pct,
                    "status": "Healthy" if pct >= 75 else "Attention",
                }
            )

        return {
            "role": "admin",
            "metrics": [
                {"label": "Campus Attendance", "value": f"{campus_pct}%", "hint": "All courses"},
                {"label": "Active Students", "value": str(role_counts.get("student", 0)), "hint": "Registered"},
                {"label": "Faculty Members", "value": str(role_counts.get("faculty", 0)), "hint": "Teaching staff"},
                {"label": "Active Courses", "value": str(len(courses_out)), "hint": "Current term"},
            ],
            "courses": courses_out,
            "recent_activity": [
                {
                    "title": f"{r['full_name']} ({r['campus_id']})",
                    "meta": f"Department: {r['dept_code']}",
                    "badge": str(r["role"]).upper(),
                    "is_live": False,
                }
                for r in users_rows
            ],
        }
