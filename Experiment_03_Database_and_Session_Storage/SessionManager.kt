package com.smartcampus.smartattend.data.local

import android.content.Context
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.model.UserSession

/**
 * Persists remembered login preferences and the active campus session token.
 */
class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveRememberedLogin(rememberMe: Boolean, campusId: String, role: UserRole) {
        prefs.edit().apply {
            putBoolean(KEY_REMEMBER_ME, rememberMe)
            if (rememberMe) {
                putString(KEY_SAVED_CAMPUS_ID, campusId)
                putString(KEY_SAVED_ROLE, role.apiValue)
            } else {
                remove(KEY_SAVED_CAMPUS_ID)
            }
            apply()
        }
    }

    fun isRememberMeEnabled(): Boolean = prefs.getBoolean(KEY_REMEMBER_ME, false)

    fun getSavedCampusId(): String = prefs.getString(KEY_SAVED_CAMPUS_ID, "").orEmpty()

    fun getSavedRole(): UserRole = UserRole.fromApiValue(prefs.getString(KEY_SAVED_ROLE, null))

    fun saveSession(session: UserSession) {
        prefs.edit()
            .putString(KEY_TOKEN, session.authToken)
            .putString(KEY_EXPIRES_AT, session.expiresAt)
            .putString(KEY_ACTIVE_ID, session.campusId)
            .putString(KEY_ACTIVE_EMAIL, session.email)
            .putString(KEY_ACTIVE_NAME, session.fullName)
            .putString(KEY_ACTIVE_DEPT, session.department)
            .putString(KEY_ACTIVE_ROLE, session.role.apiValue)
            .putBoolean(KEY_DEMO_MODE, session.isDemoMode)
            .apply()
    }

    fun getActiveSession(): UserSession? {
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val campusId = prefs.getString(KEY_ACTIVE_ID, null) ?: return null
        return UserSession(
            campusId = campusId,
            email = prefs.getString(KEY_ACTIVE_EMAIL, "").orEmpty(),
            fullName = prefs.getString(KEY_ACTIVE_NAME, "Campus User").orEmpty(),
            department = prefs.getString(KEY_ACTIVE_DEPT, "Smart Campus").orEmpty(),
            role = UserRole.fromApiValue(prefs.getString(KEY_ACTIVE_ROLE, null)),
            authToken = token,
            expiresAt = prefs.getString(KEY_EXPIRES_AT, "").orEmpty(),
            isDemoMode = prefs.getBoolean(KEY_DEMO_MODE, true)
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_ACTIVE_ID)
            .remove(KEY_ACTIVE_EMAIL)
            .remove(KEY_ACTIVE_NAME)
            .remove(KEY_ACTIVE_DEPT)
            .remove(KEY_ACTIVE_ROLE)
            .remove(KEY_DEMO_MODE)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "smartattend_prefs"
        const val KEY_REMEMBER_ME = "remember_me"
        const val KEY_SAVED_CAMPUS_ID = "saved_campus_id"
        const val KEY_SAVED_ROLE = "saved_role"
        const val KEY_TOKEN = "auth_token"
        const val KEY_EXPIRES_AT = "token_expires_at"
        const val KEY_ACTIVE_ID = "active_id"
        const val KEY_ACTIVE_EMAIL = "active_email"
        const val KEY_ACTIVE_NAME = "active_name"
        const val KEY_ACTIVE_DEPT = "active_dept"
        const val KEY_ACTIVE_ROLE = "active_role"
        const val KEY_DEMO_MODE = "demo_mode"
    }
}
