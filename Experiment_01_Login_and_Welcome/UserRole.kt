package com.smartcampus.smartattend.data.model

import androidx.annotation.StringRes
import com.smartcampus.smartattend.R

/**
 * Campus user roles supported across SmartAttend modules.
 */
enum class UserRole(
    val apiValue: String,
    @StringRes val labelRes: Int,
    @StringRes val idHintRes: Int,
    val demoId: String,
    val demoPassword: String,
    val demoFullName: String,
    val demoDepartment: String
) {
    STUDENT(
        apiValue = "student",
        labelRes = R.string.role_student,
        idHintRes = R.string.hint_student_id,
        demoId = "STU2026001",
        demoPassword = "student123",
        demoFullName = "Hemanth",
        demoDepartment = "Computer Science & Engg."
    ),
    FACULTY(
        apiValue = "faculty",
        labelRes = R.string.role_faculty,
        idHintRes = R.string.hint_faculty_id,
        demoId = "FAC1042",
        demoPassword = "faculty123",
        demoFullName = "Dr. Priya Nair",
        demoDepartment = "Computer Science & Engg."
    ),
    ADMIN(
        apiValue = "admin",
        labelRes = R.string.role_admin,
        idHintRes = R.string.hint_admin_id,
        demoId = "ADM001",
        demoPassword = "admin123",
        demoFullName = "Rajesh Verma",
        demoDepartment = "Campus Administration"
    );

    companion object {
        fun fromApiValue(value: String?): UserRole =
            values().firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: STUDENT
    }
}
