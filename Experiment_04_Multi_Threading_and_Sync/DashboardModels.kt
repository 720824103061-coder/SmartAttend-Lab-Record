package com.smartcampus.smartattend.data.model

data class DashboardMetric(
    val label: String,
    val value: String,
    val hint: String
)

data class DashboardCourse(
    val code: String,
    val title: String,
    val subtitle: String,
    val attended: Int,
    val total: Int,
    val percentage: Int,
    val status: String
)

data class DashboardActivityItem(
    val title: String,
    val meta: String,
    val badge: String,
    val isLive: Boolean
)

data class DashboardData(
    val role: String,
    val metrics: List<DashboardMetric>,
    val courses: List<DashboardCourse>,
    val recentActivity: List<DashboardActivityItem>
)

sealed class DashboardResult {
    data class Success(val data: DashboardData) : DashboardResult()
    data class Error(val message: String) : DashboardResult()
}
