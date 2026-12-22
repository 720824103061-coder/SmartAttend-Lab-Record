"""SmartAttend Week 2 REST Auth API Server.

Endpoints:
  GET  /api/v1/health
  POST /api/v1/auth/login
  GET  /api/v1/auth/profile
  POST /api/v1/auth/logout
  POST /api/v1/auth/forgot-password
  GET  /api/v1/dashboard
"""

from __future__ import annotations

import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any

from db import DatabaseBackend
from security import generate_session_token, verify_password

DB = DatabaseBackend()
VALID_ROLES = {"student", "faculty", "admin"}


class SmartAttendHandler(BaseHTTPRequestHandler):
    server_version = "SmartAttendAuth/2.0"

    def _send_json(self, status: int, payload: dict[str, Any]) -> None:
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type, Authorization")
        self.end_headers()
        self.wfile.write(body)

    def _read_json_body(self) -> dict[str, Any] | None:
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            return None
        if length <= 0:
            return {}
        raw = self.rfile.read(length)
        try:
            data = json.loads(raw.decode("utf-8"))
            return data if isinstance(data, dict) else None
        except (UnicodeDecodeError, json.JSONDecodeError):
            return None

    def _bearer_token(self) -> str | None:
        auth = self.headers.get("Authorization", "")
        if auth.lower().startswith("bearer "):
            token = auth[7:].strip()
            return token or None
        return None

    def do_OPTIONS(self) -> None:  # noqa: N802
        self._send_json(204, {})

    def do_GET(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path == "/api/v1/health":
            self._send_json(
                200,
                {
                    "success": True,
                    "service": "smartattend-auth",
                    "week": 2,
                    "db_mode": DB.mode,
                },
            )
            return

        if path == "/api/v1/auth/profile":
            self._handle_profile()
            return

        if path == "/api/v1/dashboard":
            self._handle_dashboard()
            return

        self._send_json(404, {"success": False, "message": "Endpoint not found."})

    def do_POST(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path == "/api/v1/auth/login":
            self._handle_login()
            return
        if path == "/api/v1/auth/logout":
            self._handle_logout()
            return
        if path == "/api/v1/auth/forgot-password":
            self._handle_forgot_password()
            return

        self._send_json(404, {"success": False, "message": "Endpoint not found."})

    def _handle_login(self) -> None:
        data = self._read_json_body()
        if data is None:
            self._send_json(400, {"success": False, "message": "Invalid JSON request body."})
            return

        campus_id = str(data.get("campus_id", "")).strip()
        password = str(data.get("password", ""))
        role = str(data.get("role", "student")).strip().lower()
        device_info = str(data.get("device_info", self.headers.get("User-Agent", "SmartAttend Client")))

        if not campus_id or not password:
            self._send_json(400, {"success": False, "message": "Campus ID and password are required."})
            return
        if role not in VALID_ROLES:
            self._send_json(400, {"success": False, "message": "Role must be student, faculty, or admin."})
            return

        user = DB.find_user_for_login(campus_id, role)
        if not user or not verify_password(password, user["password_hash"]):
            self._send_json(401, {"success": False, "message": "Invalid Campus ID, password, or role."})
            return
        if not user.get("is_active", 1):
            self._send_json(403, {"success": False, "message": "Account is deactivated. Contact Campus Admin."})
            return

        token, expires_at = generate_session_token(ttl_hours=24)
        DB.create_session(user["id"], token, device_info, expires_at)

        self._send_json(
            200,
            {
                "success": True,
                "token": token,
                "expires_at": expires_at,
                "user": {
                    "campus_id": user["campus_id"],
                    "email": user["email"],
                    "full_name": user["full_name"],
                    "role": user["role"],
                    "department": user["department"],
                },
            },
        )

    def _handle_profile(self) -> None:
        token = self._bearer_token()
        if not token:
            self._send_json(401, {"success": False, "message": "Missing Authorization Bearer token."})
            return

        session = DB.get_session_user(token)
        if not session:
            self._send_json(401, {"success": False, "message": "Session expired or invalid."})
            return

        self._send_json(
            200,
            {
                "success": True,
                "expires_at": str(session["expires_at"]),
                "user": {
                    "campus_id": session["campus_id"],
                    "email": session["email"],
                    "full_name": session["full_name"],
                    "role": session["role"],
                    "department": session["department"],
                },
            },
        )

    def _handle_dashboard(self) -> None:
        token = self._bearer_token()
        if not token:
            self._send_json(401, {"success": False, "message": "Missing Authorization Bearer token."})
            return

        session = DB.get_session_user(token)
        if not session:
            self._send_json(401, {"success": False, "message": "Session expired or invalid."})
            return

        dashboard = DB.get_dashboard_data(session)
        self._send_json(200, {"success": True, **dashboard})

    def _handle_logout(self) -> None:
        token = self._bearer_token()
        if not token:
            self._send_json(401, {"success": False, "message": "Missing Authorization Bearer token."})
            return

        revoked = DB.revoke_session(token)
        self._send_json(
            200,
            {
                "success": True,
                "revoked": revoked,
                "message": "Signed out and session token revoked.",
            },
        )

    def _handle_forgot_password(self) -> None:
        data = self._read_json_body()
        if data is None:
            self._send_json(400, {"success": False, "message": "Invalid JSON request body."})
            return

        campus_id = str(data.get("campus_id", "")).strip()
        if not campus_id:
            self._send_json(400, {"success": False, "message": "Please enter a Campus ID or email."})
            return

        user = DB.user_exists_by_identifier(campus_id)
        if user:
            msg = f"Password reset instructions queued for {user['email']}."
        else:
            msg = "If that Campus ID exists, reset instructions have been queued."

        self._send_json(200, {"success": True, "message": msg})


def main() -> None:
    host = os.getenv("SMARTATTEND_HOST", "127.0.0.1")
    port = int(os.getenv("SMARTATTEND_PORT", "8000"))
    server = ThreadingHTTPServer((host, port), SmartAttendHandler)
    print(f"SmartAttend Week 2 Auth API listening on http://{host}:{port} (db={DB.mode})")
    server.serve_forever()


if __name__ == "__main__":
    main()
