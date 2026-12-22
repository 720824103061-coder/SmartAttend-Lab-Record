# Experiment 04 — Implementation of Multi-Threading

## Aim
To implement concurrent background processing and periodic UI synchronization in **SmartAttend** using Java/Android multi-threading primitives (`ExecutorService` fixed thread pool, `Callable`/`Future`, `ScheduledExecutorService`, and `Handler(Looper.getMainLooper())`).

## Algorithm
1. Create `DashboardSyncCoordinator` with a 3-thread worker pool (`Executors.newFixedThreadPool(3)`) using a custom `ThreadFactory` (`SmartAttend-Worker-1..3`).
2. When `syncDashboardAsync(...)` is invoked, submit concurrent tasks to the thread pool:
   - **Worker Thread 1 (`remoteFuture`):** Fetch live dashboard JSON from `/api/v1/dashboard` (or fallback snapshot).
   - **Worker Thread 2 (`cacheFuture`):** Read cached courses and logs from `SmartAttendDatabaseHelper` concurrently.
   - **Worker Thread 3 (`analyticsFuture`):** Persist updates into SQLite and recompute KPI attendance metrics.
3. Measure execution latency and format a worker thread diagnostic summary.
4. Start a daemon `ScheduledExecutorService` (`SmartAttend-LiveTicker`) to emit live timestamp ticks every 15 seconds.
5. Marshal all dashboard data, check-in confirmations, and ticker updates safely onto the Android UI thread via `Handler(Looper.getMainLooper()).post(...)`.
6. Shut down both executor pools cleanly in `Activity.onDestroy()`.
7. Stop.

## Included Code Files
- [`DashboardSyncCoordinator.kt`](./DashboardSyncCoordinator.kt) — Fixed 3-thread `ExecutorService`, `Callable`/`Future`, `ScheduledExecutorService` ticker, and `Handler` UI marshaling.
- [`AuthRepository.kt`](./AuthRepository.kt) — Background authentication, session verification, and dashboard repository bridge.
- [`DashboardModels.kt`](./DashboardModels.kt) — Immutable data models shared safely across worker and UI threads.

## Result
Thus, responsive non-blocking multi-threading for concurrent API/SQLite synchronization and live ticker updates was successfully implemented in SmartAttend.
