package com.smartcampus.smartattend.data.repository

import android.os.Handler
import android.os.Looper
import com.smartcampus.smartattend.data.model.AuthResult
import com.smartcampus.smartattend.data.model.DashboardActivityItem
import com.smartcampus.smartattend.data.model.DashboardCourse
import com.smartcampus.smartattend.data.model.DashboardData
import com.smartcampus.smartattend.data.model.DashboardMetric
import com.smartcampus.smartattend.data.model.DashboardResult
import com.smartcampus.smartattend.data.model.LoginRequest
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.model.UserSession
import com.smartcampus.smartattend.data.remote.AuthApiClient
import java.util.concurrent.Executors

/**
 * Coordinates Week 2 MySQL/REST authentication, token verification, and offline demo fallback.
 */
class AuthRepository(
    private val apiClient: AuthApiClient = AuthApiClient()
) {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun authenticate(
        request: LoginRequest,
        useDemoMode: Boolean,
        onResult: (AuthResult) -> Unit
    ) {
        executor.execute {
            val result = if (useDemoMode) {
                authenticateDemo(request)
            } else {
                apiClient.login(request)
            }
            mainHandler.post { onResult(result) }
        }
    }

    fun verifySession(token: String, onResult: (AuthResult) -> Unit) {
        executor.execute {
            val result = apiClient.fetchProfile(token)
            mainHandler.post { onResult(result) }
        }
    }

    fun loadDashboard(
        role: UserRole,
        token: String,
        isDemoMode: Boolean,
        onResult: (DashboardResult) -> Unit
    ) {
        executor.execute {
            val result = if (isDemoMode || token.isBlank()) {
                DashboardResult.Success(offlineDashboardFor(role))
            } else {
                when (val remote = apiClient.fetchDashboard(token)) {
                    is DashboardResult.Success -> remote
                    is DashboardResult.Error -> DashboardResult.Success(offlineDashboardFor(role))
                }
            }
            mainHandler.post { onResult(result) }
        }
    }

    fun offlineDashboardSnapshot(role: UserRole): DashboardData = offlineDashboardFor(role)

    private fun offlineDashboardFor(role: UserRole): DashboardData = when (role) {
        UserRole.STUDENT -> DashboardData(
            role = "student",
            metrics = listOf(
                DashboardMetric("Overall Attendance", "75%", "Target >= 75%"),
                DashboardMetric("Classes Attended", "6/8", "This semester"),
                DashboardMetric("Enrolled Courses", "4", "2 below 75%"),
                DashboardMetric("Live QR Sessions", "1", "Ready to check in")
            ),
            courses = listOf(
                DashboardCourse("CS301", "Mobile Application Development", "Sem 6 • Dr. Priya Nair", 3, 3, 100, "Safe"),
                DashboardCourse("CS305", "Database Management Systems", "Sem 6 • Dr. Priya Nair", 2, 2, 100, "Safe"),
                DashboardCourse("CS308", "Computer Networks", "Sem 6 • Dr. Priya Nair", 1, 2, 50, "Low (<75%)"),
                DashboardCourse("CS312", "Cloud & Edge Computing", "Sem 6 • Dr. Priya Nair", 0, 1, 0, "Low (<75%)")
            ),
            recentActivity = listOf(
                DashboardActivityItem("CS301 • Mobile Application Development", "Today at 09:00 • via QR", "PRESENT", true),
                DashboardActivityItem("CS305 • Database Management Systems", "Yesterday at 11:00 • via MANUAL", "LATE", false),
                DashboardActivityItem("CS308 • Computer Networks", "Yesterday at 14:00 • via QR", "ABSENT", false)
            )
        )
        UserRole.FACULTY -> DashboardData(
            role = "faculty",
            metrics = listOf(
                DashboardMetric("Assigned Courses", "4", "Active semester"),
                DashboardMetric("Enrolled Students", "3", "Across CSE Sem 6"),
                DashboardMetric("Class Avg Attendance", "79%", "19/24 records"),
                DashboardMetric("Live QR Sessions", "1", "Currently open")
            ),
            courses = listOf(
                DashboardCourse("CS301", "Mobile Application Development", "Sem 6 • 3 students", 3, 3, 79, "3 Sessions"),
                DashboardCourse("CS305", "Database Management Systems", "Sem 6 • 3 students", 2, 3, 79, "2 Sessions")
            ),
            recentActivity = listOf(
                DashboardActivityItem("CS301 • Mobile Application Development", "Today at 09:00 • 3/3 present", "LIVE", true),
                DashboardActivityItem("CS305 • Database Management Systems", "Yesterday at 11:00 • 3/3 present", "CLOSED", false)
            )
        )
        UserRole.ADMIN -> DashboardData(
            role = "admin",
            metrics = listOf(
                DashboardMetric("Campus Attendance", "79%", "All courses"),
                DashboardMetric("Active Students", "3", "Registered"),
                DashboardMetric("Faculty Members", "1", "Teaching staff"),
                DashboardMetric("Active Courses", "4", "Current term")
            ),
            courses = listOf(
                DashboardCourse("CS301", "Mobile Application Development", "CSE • 3 enrolled", 8, 9, 89, "Healthy"),
                DashboardCourse("CS312", "Cloud & Edge Computing", "CSE • 3 enrolled", 2, 3, 67, "Attention")
            ),
            recentActivity = listOf(
                DashboardActivityItem("Hemanth (STU2026001)", "Department: CSE", "STUDENT", false),
                DashboardActivityItem("Dr. Priya Nair (FAC1042)", "Department: CSE", "FACULTY", false)
            )
        )
    }

    fun logout(token: String, isDemoMode: Boolean, onDone: () -> Unit) {
        executor.execute {
            if (!isDemoMode && token.isNotBlank()) {
                apiClient.logout(token)
            }
            mainHandler.post { onDone() }
        }
    }

    fun requestPasswordReset(
        campusId: String,
        useDemoMode: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        executor.execute {
            val (ok, msg) = if (useDemoMode) {
                true to "Password reset request queued for $campusId (Offline Demo Mode)."
            } else {
                apiClient.requestPasswordReset(campusId)
            }
            mainHandler.post { onResult(ok, msg) }
        }
    }

    private fun authenticateDemo(request: LoginRequest): AuthResult {
        Thread.sleep(350)
        val role = request.role
        val idMatches = request.campusId.equals(role.demoId, ignoreCase = true) ||
            request.campusId.equals("${role.apiValue}@smartcampus.edu", ignoreCase = true)
        val passwordMatches = request.password == role.demoPassword

        return if (idMatches && passwordMatches) {
            AuthResult.Success(
                UserSession(
                    campusId = role.demoId,
                    email = "${role.apiValue}@smartcampus.edu",
                    fullName = role.demoFullName,
                    department = role.demoDepartment,
                    role = role,
                    authToken = "offline-demo-token-${role.apiValue}",
                    expiresAt = "Local session",
                    isDemoMode = true
                )
            )
        } else {
            AuthResult.Error(
                "Invalid ${role.apiValue} demo credentials. Tap '${role.name.lowercase().replaceFirstChar { it.uppercase() }}' chip below to auto-fill."
            )
        }
    }
}
