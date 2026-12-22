package com.smartcampus.smartattend.concurrent

import android.os.Handler
import android.os.Looper
import com.smartcampus.smartattend.data.local.SmartAttendDatabaseHelper
import com.smartcampus.smartattend.data.model.DashboardActivityItem
import com.smartcampus.smartattend.data.model.DashboardCourse
import com.smartcampus.smartattend.data.model.DashboardData
import com.smartcampus.smartattend.data.model.DashboardMetric
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.remote.AuthApiClient
import com.smartcampus.smartattend.data.repository.AuthRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Multi-threaded coordinator for SmartAttend dashboard operations.
 *
 * Uses:
 * - A fixed 3-thread worker pool (`ExecutorService`) to run remote sync, SQLite DB read/write,
 *   and analytics calculation concurrently.
 * - A `ScheduledExecutorService` background ticker thread to update live sync timestamps.
 * - `Handler(Looper.getMainLooper())` to marshal updates safely onto the Android UI thread.
 */
class DashboardSyncCoordinator(
    private val dbHelper: SmartAttendDatabaseHelper,
    private val authRepository: AuthRepository = AuthRepository(),
    private val apiClient: AuthApiClient = AuthApiClient()
) {

    private val threadCounter = AtomicInteger(1)
    private val workerPool = Executors.newFixedThreadPool(3, ThreadFactory { runnable ->
        Thread(runnable, "SmartAttend-Worker-${threadCounter.getAndIncrement()}").apply {
            isDaemon = true
        }
    })
    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "SmartAttend-LiveTicker").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tickerTask: ScheduledFuture<*>? = null

    data class SyncResult(
        val dashboard: DashboardData,
        val workerSummary: String
    )

    /**
     * Executes remote fetch, local SQLite caching/lookup, and metrics computation across worker threads.
     */
    fun syncDashboardAsync(
        role: UserRole,
        token: String,
        isDemoMode: Boolean,
        onComplete: (SyncResult) -> Unit
    ) {
        workerPool.execute {
            val startMs = System.currentTimeMillis()
            val roleKey = role.apiValue

            // Task 1 (Worker Thread): Fetch remote dashboard or fallback seed data
            val remoteFuture = workerPool.submit(Callable {
                val workerName = Thread.currentThread().name
                val remoteData = if (!isDemoMode && token.isNotBlank()) {
                    when (val res = apiClient.fetchDashboard(token)) {
                        is com.smartcampus.smartattend.data.model.DashboardResult.Success -> res.data
                        is com.smartcampus.smartattend.data.model.DashboardResult.Error -> null
                    }
                } else {
                    null
                }
                workerName to (remoteData ?: authRepository.offlineDashboardSnapshot(role))
            })

            // Task 2 (Worker Thread): Read existing SQLite cache concurrently
            val cacheFuture = workerPool.submit(Callable {
                val workerName = Thread.currentThread().name
                val cachedCourses = dbHelper.getCourses(roleKey)
                val cachedLogs = dbHelper.getLogs(roleKey)
                Triple(workerName, cachedCourses, cachedLogs)
            })

            val (remoteThread, freshData) = remoteFuture.get()
            val (cacheThread, existingCourses, existingLogs) = cacheFuture.get()

            // Persist into on-device SQLite if empty or refreshed from live REST API
            val finalCourses: List<DashboardCourse>
            val finalLogs: List<DashboardActivityItem>
            if (!isDemoMode || existingCourses.isEmpty()) {
                dbHelper.replaceCourses(roleKey, freshData.courses)
                dbHelper.replaceLogs(roleKey, freshData.recentActivity)
                finalCourses = dbHelper.getCourses(roleKey)
                finalLogs = dbHelper.getLogs(roleKey)
            } else {
                finalCourses = existingCourses
                finalLogs = if (existingLogs.isNotEmpty()) existingLogs else freshData.recentActivity
            }

            // Task 3 (Worker Thread): Recompute KPI summary from SQLite records
            val analyticsFuture = workerPool.submit(Callable {
                val workerName = Thread.currentThread().name
                val metrics = recomputeMetrics(role, finalCourses, freshData.metrics)
                workerName to DashboardData(
                    role = roleKey,
                    metrics = metrics,
                    courses = finalCourses,
                    recentActivity = finalLogs
                )
            })

            val (analyticsThread, finalDashboard) = analyticsFuture.get()
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1)
            val summary =
                "SQLite DB synced in ${elapsedMs}ms across [$remoteThread, $cacheThread, $analyticsThread]"

            mainHandler.post {
                onComplete(SyncResult(finalDashboard, summary))
            }
        }
    }

    /**
     * Writes an attendance check-in to SQLite on a worker thread and returns refreshed dashboard data.
     */
    fun markAttendanceAsync(
        role: UserRole,
        courseCode: String,
        onComplete: (DashboardData, String) -> Unit
    ) {
        workerPool.execute {
            val workerName = Thread.currentThread().name
            val roleKey = role.apiValue
            val updated = dbHelper.recordQuickCheckIn(roleKey, courseCode)
            val courses = dbHelper.getCourses(roleKey)
            val logs = dbHelper.getLogs(roleKey)
            val metrics = recomputeMetrics(role, courses, emptyList())
            val data = DashboardData(
                role = roleKey,
                metrics = metrics,
                courses = courses,
                recentActivity = logs
            )
            val msg = if (updated != null) {
                "Checked in to ${updated.code} (${updated.percentage}%) on $workerName"
            } else {
                "Course $courseCode not found in local SQLite DB"
            }
            mainHandler.post { onComplete(data, msg) }
        }
    }

    /**
     * Starts a periodic background ticker thread updating live sync time every 15 seconds.
     */
    fun startLiveTicker(onTick: (String) -> Unit) {
        tickerTask?.cancel(false)
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        tickerTask = scheduler.scheduleAtFixedRate(
            {
                val stamp = fmt.format(Date())
                val threadName = Thread.currentThread().name
                mainHandler.post {
                    onTick("Live DB Ticker: $stamp ($threadName)")
                }
            },
            0,
            15,
            TimeUnit.SECONDS
        )
    }

    fun shutdown() {
        tickerTask?.cancel(true)
        scheduler.shutdownNow()
        workerPool.shutdownNow()
    }

    private fun recomputeMetrics(
        role: UserRole,
        courses: List<DashboardCourse>,
        fallback: List<DashboardMetric>
    ): List<DashboardMetric> {
        if (courses.isEmpty()) return fallback
        if (role == UserRole.STUDENT) {
            val total = courses.sumOf { it.total }
            val attended = courses.sumOf { it.attended }
            val pct = if (total > 0) ((attended * 100f) / total).toInt() else 100
            val below = courses.count { it.percentage < 75 }
            return listOf(
                DashboardMetric("Overall Attendance", "$pct%", "Target >= 75%"),
                DashboardMetric("Classes Attended", "$attended/$total", "Stored in SQLite DB"),
                DashboardMetric("Enrolled Courses", "${courses.size}", "$below below 75%"),
                DashboardMetric("Live QR Sessions", "1", "Tap course to check in")
            )
        }
        return if (fallback.isNotEmpty()) fallback else listOf(
            DashboardMetric("Courses", "${courses.size}", "Active term"),
            DashboardMetric("Avg Rate", "${courses.map { it.percentage }.average().toInt()}%", "SQLite synced"),
            DashboardMetric("Tracked", "${courses.sumOf { it.total }}", "Total records"),
            DashboardMetric("Sync Mode", "3 Threads", "SQLite + REST")
        )
    }
}
