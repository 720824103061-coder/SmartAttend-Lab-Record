# Experiment 02 — Layout Managers and Event Listeners

## Aim
To develop an interactive **SmartAttend Dashboard** in Android (Kotlin + XML) that demonstrates multiple `RecyclerView.LayoutManager` implementations (`GridLayoutManager` and `LinearLayoutManager`) and rich UI event listeners (button clicks, chip group filters, layout toggle, and card item interactions).

## Algorithm
1. Initialize `RoleHomePreviewActivity` and inflate `activity_role_home_preview.xml` containing three `RecyclerView` lists (`rvMetrics`, `rvCourses`, `rvActivity`) and a filter `ChipGroup`.
2. Attach `GridLayoutManager(this, 2)` to `rvMetrics` and `LinearLayoutManager(this, VERTICAL, false)` to `rvCourses` and `rvActivity`.
3. Bind `MetricsAdapter`, `CoursesAdapter`, and `ActivityAdapter` with click listener lambdas.
4. Register `btnToggleLayout.setOnClickListener` to dynamically switch `rvMetrics` and `rvCourses` between `GridLayoutManager(2)` and `LinearLayoutManager(VERTICAL)`.
5. Register `chipGroupCourseFilter.setOnCheckedStateChangeListener` to filter courses in real time (`All`, `Safe >=75%`, `Low <75%`).
6. Register item click listeners on course cards to open an interactive attendance check-in dialog (`Check-In (SQLite)`).
7. Stop.

## Included Code Files
- [`RoleHomePreviewActivity.kt`](./RoleHomePreviewActivity.kt) — Configures `GridLayoutManager`, `LinearLayoutManager`, filter chips, layout toggle, and item click listeners.
- [`DashboardAdapters.kt`](./DashboardAdapters.kt) — `MetricsAdapter`, `CoursesAdapter`, and `ActivityAdapter` `RecyclerView.Adapter` implementations.
- [`activity_role_home_preview.xml`](./activity_role_home_preview.xml) — Scrollable dashboard layout with KPI metrics, filter chips, and `RecyclerView` sections.
- [`item_metric_card.xml`](./item_metric_card.xml), [`item_course_card.xml`](./item_course_card.xml), [`item_activity_card.xml`](./item_activity_card.xml) — Material 3 item card layouts.

## Output Screenshots
| Dashboard Overview (Grid + List) | Courses & Filter View | Activity Logs View |
| :---: | :---: | :---: |
| <img src="../assets/screen_dashboard.png" width="210" /> | <img src="../assets/screen_courses.png" width="210" /> | <img src="../assets/screen_activity.png" width="210" /> |

## Result
Thus, the SmartAttend Dashboard utilizing `GridLayoutManager`, `LinearLayoutManager`, and interactive Android event listeners was successfully implemented and tested.
