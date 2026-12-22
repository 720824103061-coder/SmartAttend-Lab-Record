package com.smartcampus.smartattend.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.smartcampus.smartattend.BuildConfig
import com.smartcampus.smartattend.R
import com.smartcampus.smartattend.concurrent.DashboardSyncCoordinator
import com.smartcampus.smartattend.data.local.SessionManager
import com.smartcampus.smartattend.data.local.SmartAttendDatabaseHelper
import com.smartcampus.smartattend.data.model.AuthResult
import com.smartcampus.smartattend.data.model.DashboardCourse
import com.smartcampus.smartattend.data.model.DashboardData
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.model.UserSession
import com.smartcampus.smartattend.data.repository.AuthRepository
import com.smartcampus.smartattend.databinding.ActivityRoleHomePreviewBinding
import com.smartcampus.smartattend.ui.login.LoginActivity

/**
 * Role-based SmartAttend Dashboard demonstrating:
 * - RecyclerView LayoutManagers (GridLayoutManager & LinearLayoutManager)
 * - Event Listeners (item clicks, filter chips, layout mode toggle, sync & sign out)
 * - On-device SQLite Database (SmartAttendDatabaseHelper)
 * - Multi-threading (DashboardSyncCoordinator with FixedThreadPool + ScheduledExecutor + Handler)
 */
class RoleHomePreviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRoleHomePreviewBinding
    private lateinit var sessionManager: SessionManager
    private lateinit var dbHelper: SmartAttendDatabaseHelper
    private lateinit var syncCoordinator: DashboardSyncCoordinator
    private val authRepository = AuthRepository()

    private lateinit var metricsAdapter: MetricsAdapter
    private lateinit var coursesAdapter: CoursesAdapter
    private lateinit var activityAdapter: ActivityAdapter

    private var isGridMode: Boolean = true
    private var currentFilterId: Int = R.id.chipFilterAll
    private var cachedCourses: List<DashboardCourse> = emptyList()
    private var activeSession: UserSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(this)

        val session = sessionManager.getActiveSession()
        if (session == null) {
            redirectToLogin()
            return
        }
        activeSession = session

        dbHelper = SmartAttendDatabaseHelper(this)
        syncCoordinator = DashboardSyncCoordinator(dbHelper, authRepository)

        binding = ActivityRoleHomePreviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerViewsAndLayoutManagers()
        setupEventListeners(session)
        renderSession(session)
        syncDashboard(session)

        syncCoordinator.startLiveTicker { tickerText ->
            binding.tvThreadTicker.text = tickerText
        }

        if (!session.isDemoMode) {
            verifyPersistedToken(session.authToken)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::syncCoordinator.isInitialized) {
            syncCoordinator.shutdown()
        }
    }

    private fun setupRecyclerViewsAndLayoutManagers() {
        metricsAdapter = MetricsAdapter { metric ->
            Snackbar.make(binding.root, "${metric.label}: ${metric.value} (${metric.hint})", Snackbar.LENGTH_SHORT).show()
        }
        coursesAdapter = CoursesAdapter { course ->
            showCourseActionDialog(course)
        }
        activityAdapter = ActivityAdapter { item ->
            Snackbar.make(binding.root, "${item.title} — ${item.badge}", Snackbar.LENGTH_SHORT).show()
        }

        binding.rvMetrics.layoutManager = GridLayoutManager(this, 2)
        binding.rvMetrics.adapter = metricsAdapter

        binding.rvCourses.layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
        binding.rvCourses.adapter = coursesAdapter

        binding.rvActivity.layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
        binding.rvActivity.adapter = activityAdapter
    }

    private fun setupEventListeners(session: UserSession) {
        // LayoutManager switcher listener: GridLayoutManager <-> LinearLayoutManager
        binding.btnToggleLayout.setOnClickListener {
            isGridMode = !isGridMode
            if (isGridMode) {
                binding.rvMetrics.layoutManager = GridLayoutManager(this, 2)
                binding.rvCourses.layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
                binding.btnToggleLayout.text = "Grid"
            } else {
                binding.rvMetrics.layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
                binding.rvCourses.layoutManager = GridLayoutManager(this, 2)
                binding.btnToggleLayout.text = "List"
            }
        }

        // Course filter ChipGroup listener
        binding.chipGroupCourseFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilterId = checkedIds.firstOrNull() ?: R.id.chipFilterAll
            applyCourseFilter()
        }

        // Multi-threaded sync button listener
        binding.btnRefreshDashboard.setOnClickListener {
            activeSession?.let { current -> syncDashboard(current) }
        }

        // Sign out listener
        binding.btnSignOut.setOnClickListener {
            binding.btnSignOut.isEnabled = false
            authRepository.logout(session.authToken, session.isDemoMode) {
                sessionManager.clearSession()
                redirectToLogin()
            }
        }
    }

    private fun syncDashboard(session: UserSession) {
        binding.tvSyncStatus.text = "Syncing across multi-thread worker pool & SQLite DB..."
        syncCoordinator.syncDashboardAsync(session.role, session.authToken, session.isDemoMode) { result ->
            renderDashboard(result.dashboard)
            binding.tvSyncStatus.text = result.workerSummary
        }
    }

    private fun renderDashboard(data: DashboardData) {
        metricsAdapter.submitList(data.metrics)
        cachedCourses = data.courses
        applyCourseFilter()
        activityAdapter.submitList(data.recentActivity)
    }

    private fun applyCourseFilter() {
        val filtered = when (currentFilterId) {
            R.id.chipFilterSafe -> cachedCourses.filter { it.percentage >= 75 }
            R.id.chipFilterLow -> cachedCourses.filter { it.percentage < 75 }
            else -> cachedCourses
        }
        coursesAdapter.submitList(filtered)
    }

    private fun showCourseActionDialog(course: DashboardCourse) {
        val session = activeSession ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("${course.code} • ${course.title}")
            .setMessage(
                "Instructor / Info: ${course.subtitle}\n" +
                    "Attendance: ${course.attended}/${course.total} (${course.percentage}%)\n" +
                    "Status: ${course.status}"
            )
            .setNegativeButton("Close", null)
            .setPositiveButton("Check-In (SQLite)") { _, _ ->
                syncCoordinator.markAttendanceAsync(session.role, course.code) { updatedData, msg ->
                    renderDashboard(updatedData)
                    Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                }
            }
            .show()
    }

    private fun renderSession(session: UserSession) {
        binding.tvRoleBadge.text = "${session.role.name} • DASHBOARD"
        binding.tvWelcomeUser.text = if (session.fullName.equals("Hemanth", ignoreCase = true)) {
            "Welcome, Hemanth!"
        } else {
            "Welcome, Hemanth! (${session.fullName})"
        }
        binding.tvUserMeta.text = "Campus ID: ${session.campusId} • ${session.department}"

        val authMode = if (session.isDemoMode) {
            "Offline Demo Mode (SQLite Cache)"
        } else {
            "Week 2 REST API (${BuildConfig.API_BASE_URL})"
        }
        binding.tvSessionDetails.text = buildString {
            appendLine("Hello Hemanth, you are signed in to SmartAttend.")
            appendLine("• Role: ${getString(session.role.labelRes)}")
            if (session.email.isNotBlank()) {
                appendLine("• Email: ${session.email}")
            }
            appendLine("• Mode: $authMode")
            if (session.expiresAt.isNotBlank()) {
                appendLine("• Expires: ${session.expiresAt}")
            }
            append("• Session Token: ${session.authToken}")
        }

        binding.tvCoursesSectionTitle.text = if (session.role == UserRole.ADMIN) {
            "Course Health (Tap for SQLite Check-In)"
        } else {
            "Courses & Attendance (Tap to Check-In)"
        }
        binding.tvActivitySectionTitle.text = if (session.role == UserRole.ADMIN) {
            "Campus Directory"
        } else {
            "Recent Session Activity"
        }
        binding.tvUpcomingModules.text = upcomingModulesFor(session.role)
    }

    private fun verifyPersistedToken(token: String) {
        authRepository.verifySession(token) { result ->
            when (result) {
                is AuthResult.Success -> {
                    sessionManager.saveSession(result.session)
                    activeSession = result.session
                    renderSession(result.session)
                }
                is AuthResult.Error -> {
                    if (result.message.contains("expired", ignoreCase = true) ||
                        result.message.contains("invalid", ignoreCase = true)
                    ) {
                        sessionManager.clearSession()
                        redirectToLogin()
                    } else {
                        Snackbar.make(binding.root, "Cached session active (server unreachable).", Snackbar.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun upcomingModulesFor(role: UserRole): String = when (role) {
        UserRole.STUDENT -> """
            • Week 2: MySQL Auth & Token Persistence (Active)
            • Week 6: Student Dashboard & QR Check-In
            • Week 7: Campus Geofencing Verification
            • Week 8: Subject Attendance % & 75% Alerts
            • Week 9: Leave / On-Duty (OD) Requests
        """.trimIndent()

        UserRole.FACULTY -> """
            • Week 2: MySQL Auth & Token Persistence (Active)
            • Week 4: Lecture Timetable & Course Roster
            • Week 5: Live Rotating QR & Manual Roll Call
            • Week 8: Live Class Attendance Editing
            • Week 9 & 11: Leave Approvals & CSV/PDF Reports
        """.trimIndent()

        UserRole.ADMIN -> """
            • Week 2: MySQL Schema & Auth Endpoints (Active)
            • Week 3: Department, Course & User CRUD
            • Week 9: Campus Leave / OD Escalations
            • Week 10: Campus-Wide Announcements
            • Week 11–12: Defaulter Analytics & Release Build
        """.trimIndent()
    }

    private fun redirectToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
