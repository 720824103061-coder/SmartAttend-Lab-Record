# Experiment 01 — Login Page and Welcome Dashboard

## Aim
To design and implement the **SmartAttend** mobile application's role-based Login Page (`Student`, `Faculty`, `Admin`) and post-login Welcome Dashboard (greeting **Hemanth**) using Android Native (Kotlin + XML, Material Design 3) and REST authentication.

## Algorithm
1. Start the **SmartAttend** Android application and initialize `SessionManager` (`SharedPreferences`).
2. Check whether a valid authenticated session token already exists; if so, route directly to `RoleHomePreviewActivity`.
3. Render `activity_login.xml` with a branded Smart Campus gradient header, Material 3 role toggle (`Student`, `Faculty`, `Admin`), Campus ID/Email field, Password field, Remember Me checkbox, and Quick-Fill demo chips.
4. Listen to role toggle changes and dynamically update the Campus ID input hint from `UserRole`.
5. Validate non-empty Campus ID/email format and minimum password length (`>= 6` characters).
6. Submit credentials via `AuthRepository.authenticate(...)` (targeting Week 2 `POST /api/v1/auth/login` or Offline Demo Mode).
7. Persist the returned session token and user profile in `SessionManager` and navigate to the Welcome Dashboard (`Welcome, Hemanth!`).
8. Stop.

## Included Code Files
- [`LoginActivity.kt`](./LoginActivity.kt) — Role-based login validation, demo quick-fill chips, Forgot Password & Campus IT dialogs.
- [`activity_login.xml`](./activity_login.xml) — Material 3 Smart Campus login screen layout.
- [`UserRole.kt`](./UserRole.kt) — `Student`, `Faculty`, and `Admin` role definitions and demo credentials.

## Output Screenshots
| Role-Based Login Page | Welcome Dashboard (Hemanth) |
| :---: | :---: |
| <img src="../assets/screen_login.png" width="230" /> | <img src="../assets/screen_dashboard.png" width="230" /> |

## Result
Thus, the SmartAttend mobile application featuring a Material 3 role-based Login Page and personalized post-login Welcome Page for **Hemanth** was successfully developed and verified.
