package com.smartcampus.smartattend.data.remote

import com.smartcampus.smartattend.BuildConfig
import com.smartcampus.smartattend.data.model.AuthResult
import com.smartcampus.smartattend.data.model.DashboardActivityItem
import com.smartcampus.smartattend.data.model.DashboardCourse
import com.smartcampus.smartattend.data.model.DashboardData
import com.smartcampus.smartattend.data.model.DashboardMetric
import com.smartcampus.smartattend.data.model.DashboardResult
import com.smartcampus.smartattend.data.model.LoginRequest
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.model.UserSession
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * REST API client for Week 2 Auth endpoints:
 * - POST auth/login
 * - GET  auth/profile
 * - POST auth/logout
 * - POST auth/forgot-password
 */
class AuthApiClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {

    fun login(request: LoginRequest): AuthResult {
        val payload = JSONObject().apply {
            put("campus_id", request.campusId)
            put("password", request.password)
            put("role", request.role.apiValue)
            put("device_info", request.deviceInfo)
        }
        return executeJsonRequest("POST", "auth/login", payload, token = null) { statusCode, json ->
            parseSessionResponse(statusCode, json, fallbackId = request.campusId, fallbackRole = request.role, tokenOverride = null)
        }
    }

    fun fetchProfile(token: String): AuthResult {
        return executeJsonRequest("GET", "auth/profile", payload = null, token = token) { statusCode, json ->
            parseSessionResponse(statusCode, json, fallbackId = "", fallbackRole = UserRole.STUDENT, tokenOverride = token)
        }
    }

    fun fetchDashboard(token: String): DashboardResult {
        var connection: HttpURLConnection? = null
        return try {
            val endpoint = URL("${baseUrl.trimEnd('/')}/dashboard")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (body.isBlank()) {
                return DashboardResult.Error("Empty dashboard response (HTTP $statusCode).")
            }
            val json = JSONObject(body)
            if (statusCode in 200..299 && json.optBoolean("success", true)) {
                val metricsArr = json.optJSONArray("metrics")
                val metrics = buildList {
                    if (metricsArr != null) {
                        for (i in 0 until metricsArr.length()) {
                            val obj = metricsArr.getJSONObject(i)
                            add(
                                DashboardMetric(
                                    label = obj.optString("label"),
                                    value = obj.optString("value"),
                                    hint = obj.optString("hint")
                                )
                            )
                        }
                    }
                }
                val coursesArr = json.optJSONArray("courses")
                val courses = buildList {
                    if (coursesArr != null) {
                        for (i in 0 until coursesArr.length()) {
                            val obj = coursesArr.getJSONObject(i)
                            add(
                                DashboardCourse(
                                    code = obj.optString("code"),
                                    title = obj.optString("title"),
                                    subtitle = obj.optString("subtitle"),
                                    attended = obj.optInt("attended"),
                                    total = obj.optInt("total"),
                                    percentage = obj.optInt("percentage"),
                                    status = obj.optString("status")
                                )
                            )
                        }
                    }
                }
                val activityArr = json.optJSONArray("recent_activity")
                val activity = buildList {
                    if (activityArr != null) {
                        for (i in 0 until activityArr.length()) {
                            val obj = activityArr.getJSONObject(i)
                            add(
                                DashboardActivityItem(
                                    title = obj.optString("title"),
                                    meta = obj.optString("meta"),
                                    badge = obj.optString("badge"),
                                    isLive = obj.optBoolean("is_live", false)
                                )
                            )
                        }
                    }
                }
                DashboardResult.Success(
                    DashboardData(
                        role = json.optString("role", "student"),
                        metrics = metrics,
                        courses = courses,
                        recentActivity = activity
                    )
                )
            } else {
                DashboardResult.Error(json.optString("message", "Failed to load dashboard (HTTP $statusCode)."))
            }
        } catch (e: Exception) {
            DashboardResult.Error("Unable to reach dashboard API (${e.localizedMessage ?: "error"}). Showing offline preview.")
        } finally {
            connection?.disconnect()
        }
    }

    fun logout(token: String): Boolean {
        val result = executeJsonRequest("POST", "auth/logout", JSONObject(), token = token) { statusCode, json ->
            if (statusCode in 200..299 && json.optBoolean("success", true)) {
                AuthResult.Success(
                    UserSession("", "", "", "", UserRole.STUDENT, "", "", isDemoMode = false)
                )
            } else {
                AuthResult.Error("Logout failed")
            }
        }
        return result is AuthResult.Success
    }

    fun requestPasswordReset(campusId: String): Pair<Boolean, String> {
        val payload = JSONObject().put("campus_id", campusId)
        val result = executeJsonRequest("POST", "auth/forgot-password", payload, token = null) { statusCode, json ->
            val msg = json.optString("message", "Request completed.")
            if (statusCode in 200..299 && json.optBoolean("success", true)) {
                AuthResult.Error("OK:$msg")
            } else {
                AuthResult.Error(msg)
            }
        }
        val text = (result as? AuthResult.Error)?.message.orEmpty()
        return if (text.startsWith("OK:")) {
            true to text.removePrefix("OK:")
        } else {
            false to text
        }
    }

    private fun executeJsonRequest(
        method: String,
        path: String,
        payload: JSONObject?,
        token: String?,
        parser: (Int, JSONObject) -> AuthResult
    ): AuthResult {
        var connection: HttpURLConnection? = null
        return try {
            val endpoint = URL("${baseUrl.trimEnd('/')}/$path")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                if (!token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (payload != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }

            if (payload != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                }
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()

            if (body.isBlank()) {
                return AuthResult.Error("Empty response from server (HTTP $statusCode).")
            }
            val json = JSONObject(body)
            parser(statusCode, json)
        } catch (e: Exception) {
            AuthResult.Error(
                "Unable to reach SmartAttend Week 2 server (${e.localizedMessage ?: "connection error"}). " +
                    "Start backend/api/server.py or enable Offline Demo Mode."
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseSessionResponse(
        statusCode: Int,
        json: JSONObject,
        fallbackId: String,
        fallbackRole: UserRole,
        tokenOverride: String?
    ): AuthResult {
        return if (statusCode in 200..299 && json.optBoolean("success", true)) {
            val userObj = json.optJSONObject("user") ?: json
            AuthResult.Success(
                UserSession(
                    campusId = userObj.optString("campus_id", fallbackId),
                    email = userObj.optString("email", ""),
                    fullName = userObj.optString("full_name", "Campus User"),
                    department = userObj.optString("department", "Smart Campus"),
                    role = UserRole.fromApiValue(userObj.optString("role", fallbackRole.apiValue)),
                    authToken = tokenOverride ?: json.optString("token", ""),
                    expiresAt = json.optString("expires_at", ""),
                    isDemoMode = false
                )
            )
        } else {
            AuthResult.Error(json.optString("message", "Authentication failed (HTTP $statusCode)."))
        }
    }
}
