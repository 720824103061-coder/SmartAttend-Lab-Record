package com.smartcampus.smartattend.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.smartcampus.smartattend.data.model.DashboardActivityItem
import com.smartcampus.smartattend.data.model.DashboardCourse

/**
 * On-device SQLite database for SmartAttend.
 * Caches courses, attendance percentages, and session logs per campus user/role
 * and supports offline attendance check-ins.
 */
class SmartAttendDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_COURSES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                owner_role TEXT NOT NULL,
                course_code TEXT NOT NULL,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                attended INTEGER NOT NULL,
                total INTEGER NOT NULL,
                percentage INTEGER NOT NULL,
                status TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                UNIQUE(owner_role, course_code)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_LOGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                owner_role TEXT NOT NULL,
                title TEXT NOT NULL,
                meta TEXT NOT NULL,
                badge TEXT NOT NULL,
                is_live INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_LOGS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_COURSES")
        onCreate(db)
    }

    @Synchronized
    fun replaceCourses(roleKey: String, courses: List<DashboardCourse>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_COURSES, "owner_role = ?", arrayOf(roleKey))
            val now = System.currentTimeMillis()
            for (course in courses) {
                val values = ContentValues().apply {
                    put("owner_role", roleKey)
                    put("course_code", course.code)
                    put("title", course.title)
                    put("subtitle", course.subtitle)
                    put("attended", course.attended)
                    put("total", course.total)
                    put("percentage", course.percentage)
                    put("status", course.status)
                    put("updated_at", now)
                }
                db.insertWithOnConflict(TABLE_COURSES, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun getCourses(roleKey: String): List<DashboardCourse> {
        val result = mutableListOf<DashboardCourse>()
        val db = readableDatabase
        db.query(
            TABLE_COURSES,
            arrayOf("course_code", "title", "subtitle", "attended", "total", "percentage", "status"),
            "owner_role = ?",
            arrayOf(roleKey),
            null,
            null,
            "course_code ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    DashboardCourse(
                        code = cursor.getString(0),
                        title = cursor.getString(1),
                        subtitle = cursor.getString(2),
                        attended = cursor.getInt(3),
                        total = cursor.getInt(4),
                        percentage = cursor.getInt(5),
                        status = cursor.getString(6)
                    )
                )
            }
        }
        return result
    }

    @Synchronized
    fun replaceLogs(roleKey: String, logs: List<DashboardActivityItem>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_LOGS, "owner_role = ?", arrayOf(roleKey))
            val now = System.currentTimeMillis()
            logs.forEachIndexed { index, item ->
                val values = ContentValues().apply {
                    put("owner_role", roleKey)
                    put("title", item.title)
                    put("meta", item.meta)
                    put("badge", item.badge)
                    put("is_live", if (item.isLive) 1 else 0)
                    put("created_at", now - index)
                }
                db.insert(TABLE_LOGS, null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun getLogs(roleKey: String): List<DashboardActivityItem> {
        val result = mutableListOf<DashboardActivityItem>()
        val db = readableDatabase
        db.query(
            TABLE_LOGS,
            arrayOf("title", "meta", "badge", "is_live"),
            "owner_role = ?",
            arrayOf(roleKey),
            null,
            null,
            "created_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    DashboardActivityItem(
                        title = cursor.getString(0),
                        meta = cursor.getString(1),
                        badge = cursor.getString(2),
                        isLive = cursor.getInt(3) == 1
                    )
                )
            }
        }
        return result
    }

    /**
     * Records a local attendance check-in for a course in SQLite and recalculates percentage.
     */
    @Synchronized
    fun recordQuickCheckIn(roleKey: String, courseCode: String): DashboardCourse? {
        val db = writableDatabase
        var updatedCourse: DashboardCourse? = null
        db.beginTransaction()
        try {
            db.query(
                TABLE_COURSES,
                arrayOf("title", "subtitle", "attended", "total"),
                "owner_role = ? AND course_code = ?",
                arrayOf(roleKey, courseCode),
                null,
                null,
                null
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    val title = cursor.getString(0)
                    val subtitle = cursor.getString(1)
                    val newAttended = cursor.getInt(2) + 1
                    val newTotal = cursor.getInt(3) + 1
                    val pct = if (newTotal > 0) ((newAttended * 100f) / newTotal).toInt() else 100
                    val status = if (pct >= 75) "Safe" else "Low (<75%)"

                    val values = ContentValues().apply {
                        put("attended", newAttended)
                        put("total", newTotal)
                        put("percentage", pct)
                        put("status", status)
                        put("updated_at", System.currentTimeMillis())
                    }
                    db.update(
                        TABLE_COURSES,
                        values,
                        "owner_role = ? AND course_code = ?",
                        arrayOf(roleKey, courseCode)
                    )

                    val logValues = ContentValues().apply {
                        put("owner_role", roleKey)
                        put("title", "$courseCode • $title")
                        put("meta", "Just now • Recorded in SQLite DB")
                        put("badge", "PRESENT")
                        put("is_live", 1)
                        put("created_at", System.currentTimeMillis())
                    }
                    db.insert(TABLE_LOGS, null, logValues)

                    updatedCourse = DashboardCourse(
                        code = courseCode,
                        title = title,
                        subtitle = subtitle,
                        attended = newAttended,
                        total = newTotal,
                        percentage = pct,
                        status = status
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return updatedCourse
    }

    private companion object {
        const val DATABASE_NAME = "smartattend_device.db"
        const val DATABASE_VERSION = 1
        const val TABLE_COURSES = "local_courses"
        const val TABLE_LOGS = "local_attendance_logs"
    }
}
