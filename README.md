<p align="center">
  <img src="assets/banner.png" alt="SmartAttend Lab Record Banner" width="100%" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Kotlin_%2B_XML-1E3A8A?style=for-the-badge&logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Material_3-Design_System-0D9488?style=for-the-badge" />
  <img src="https://img.shields.io/badge/Database-MySQL_8.0_%2B_SQLite-2563EB?style=for-the-badge&logo=mysql&logoColor=white" />
  <img src="https://img.shields.io/badge/Concurrency-Multi--Threaded-16A34A?style=for-the-badge" />
  <img src="https://img.shields.io/badge/Experiments-4_Completed-0D9488?style=for-the-badge" />
</p>

> **SmartAttend** — *Smart Campus Student Attendance Management System.*  
> Mobile Application Development Lab Record repository for **720824103061-coder**, showcasing 4 complete Android + Backend experiments with real Kotlin/XML source code, MySQL 8.0 / SQLite schemas, multi-threaded sync, UI screenshots, and a print-ready PDF lab record.

---

## Experiment Process Roadmap

<p align="center">
  <img src="assets/process_roadmap.png" alt="4-Experiment Development Process Roadmap" width="100%" />
</p>

---

## Experiments Index

| Ex. No | Title | Key Concepts | Folder |
| :---: | :--- | :--- | :---: |
| **01** | **Login Page and Welcome Dashboard** | Material 3 Role Toggle (`Student`/`Faculty`/`Admin`), Input Validation, Welcome Page (`Hemanth`) | [`Experiment_01_Login_and_Welcome`](./Experiment_01_Login_and_Welcome) |
| **02** | **Layout Managers and Event Listeners** | `GridLayoutManager`, `LinearLayoutManager`, Chip Filters, Layout Toggle, Card Click Listeners | [`Experiment_02_Layout_and_Event_Listeners`](./Experiment_02_Layout_and_Event_Listeners) |
| **03** | **Databases & Session Storage** | MySQL 8.0 Schema (`01_schema.sql`), Android `SQLiteOpenHelper`, REST Auth & `SessionManager` | [`Experiment_03_Database_and_Session_Storage`](./Experiment_03_Database_and_Session_Storage) |
| **04** | **Implementation of Multi-Threading** | `ExecutorService` (3-Worker Pool), `Callable`/`Future`, `ScheduledExecutorService`, `Handler` | [`Experiment_04_Multi_Threading_and_Sync`](./Experiment_04_Multi_Threading_and_Sync) |

---

## App Screenshots Gallery

<table>
  <tr>
    <td align="center"><b>Role-Based Login</b><br/><img src="assets/screen_login.png" width="175" /></td>
    <td align="center"><b>Student Dashboard (Hemanth)</b><br/><img src="assets/screen_dashboard.png" width="175" /></td>
    <td align="center"><b>Courses &amp; Attendance</b><br/><img src="assets/screen_courses.png" width="175" /></td>
    <td align="center"><b>Session Activity Logs</b><br/><img src="assets/screen_activity.png" width="175" /></td>
  </tr>
  <tr>
    <td align="center"><b>Persistent Auth Session</b><br/><img src="assets/screen_session.png" width="175" /></td>
    <td align="center"><b>Faculty Dashboard</b><br/><img src="assets/screen_faculty.png" width="175" /></td>
    <td align="center"><b>Admin Dashboard</b><br/><img src="assets/screen_admin.png" width="175" /></td>
    <td align="center"><b>Process Roadmap</b><br/><img src="assets/process_roadmap.png" width="175" /></td>
  </tr>
</table>

---

## Complete Lab Record Documents

Formatted lab record & 12-week module roadmap documents are included in [`docs/`](./docs):

- **[`SmartAttend_Lab_Record.pdf`](./docs/SmartAttend_Lab_Record.pdf)** — Print-ready PDF lab record (`Aim`, `Algorithm`, `Code`, `Screenshots`, `Result`)
- **[`12_Week_Module_Plan.md`](./docs/12_Week_Module_Plan.md)** — Full 12-week Smart Campus SmartAttend development roadmap

---

## Tech Stack

- **Mobile App:** Android Native (Kotlin + XML), Material Design 3, `RecyclerView` (`GridLayoutManager` / `LinearLayoutManager`), ViewBinding
- **On-Device Storage:** Android `SQLiteOpenHelper` (`smartattend_device.db`), `SharedPreferences` (`SessionManager`)
- **Multi-Threading:** Java `ExecutorService` (`Executors.newFixedThreadPool(3)`), `ScheduledExecutorService`, `Handler(Looper.getMainLooper())`
- **Backend & Database:** Python REST API (`server.py`), MySQL 8.0 Schema (`01_schema.sql`, `02_seed.sql`), PBKDF2-SHA256 Auth & Bearer Token Sessions
- **Web Preview:** HTML5, CSS3, Vanilla JS mobile simulator

---

## Repository Structure

```text
SmartAttend-Lab-Record/
├── README.md
├── assets/                                     # Banner, roadmap graphic & app screenshots
├── docs/                                       # Print-ready PDF lab record & 12-week plan
├── Experiment_01_Login_and_Welcome/            # EX 01 code & documentation
├── Experiment_02_Layout_and_Event_Listeners/   # EX 02 code & documentation
├── Experiment_03_Database_and_Session_Storage/ # EX 03 code & documentation
└── Experiment_04_Multi_Threading_and_Sync/     # EX 04 code & documentation
```

---

<p align="center">
  Built for <b>SmartAttend</b> &bull; <b>720824103061-coder</b>
</p>
