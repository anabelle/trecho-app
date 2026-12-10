package org.trecho.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.trecho.app.domain.DailyRecord
import org.trecho.app.domain.EmergencyUnlock
import java.time.LocalDate
import java.time.YearMonth

class TrechoDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE daily_records (
                logical_date TEXT PRIMARY KEY,
                steps INTEGER NOT NULL,
                goal INTEGER NOT NULL,
                goal_met_at_ms INTEGER,
                is_rest_day INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE emergency_unlocks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                logical_date TEXT NOT NULL,
                package_name TEXT NOT NULL,
                app_label TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                duration_minutes INTEGER NOT NULL,
                note TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_emergencies_date ON emergency_unlocks(logical_date)")
        createWentBackTable(db)
        db.execSQL(
            """
            CREATE TABLE blocked_apps (
                package_name TEXT PRIMARY KEY,
                added_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE daily_records ADD COLUMN is_rest_day INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            createWentBackTable(db)
        }
    }

    /**
     * How many times per day the person chose «Volver» on the pause instead of opening the app.
     * Separate table on purpose: daily_records is written with CONFLICT_REPLACE, which would reset it.
     * Local only, never leaves the phone.
     */
    private fun createWentBackTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS went_back (
                logical_date TEXT PRIMARY KEY,
                count INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    fun incrementWentBack(date: LocalDate) {
        val db = writableDatabase
        db.execSQL("INSERT OR IGNORE INTO went_back (logical_date, count) VALUES (?, 0)", arrayOf(date.toString()))
        db.execSQL("UPDATE went_back SET count = count + 1 WHERE logical_date = ?", arrayOf(date.toString()))
    }

    fun getWentBackCount(date: LocalDate): Int {
        readableDatabase.rawQuery(
            "SELECT count FROM went_back WHERE logical_date = ?",
            arrayOf(date.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun upsertDailyRecord(
        date: LocalDate,
        steps: Int,
        goal: Int,
        goalMetAtMs: Long?,
        isRestDay: Boolean = false
    ) {
        val values = ContentValues().apply {
            put("logical_date", date.toString())
            put("steps", steps)
            put("goal", goal)
            if (goalMetAtMs != null) put("goal_met_at_ms", goalMetAtMs) else putNull("goal_met_at_ms")
            put("is_rest_day", if (isRestDay) 1 else 0)
        }
        writableDatabase.insertWithOnConflict(
            "daily_records",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getDailyRecord(date: LocalDate): DailyRecord? {
        readableDatabase.query(
            "daily_records",
            arrayOf("logical_date", "steps", "goal", "goal_met_at_ms", "is_rest_day"),
            "logical_date = ?",
            arrayOf(date.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val steps = cursor.getInt(1)
            val goal = cursor.getInt(2)
            val metAt = if (cursor.isNull(3)) null else cursor.getLong(3)
            val isRestDay = cursor.getInt(4) == 1
            return DailyRecord(
                logicalDate = date,
                steps = steps,
                goal = goal,
                goalMetAtMs = metAt,
                isRestDay = isRestDay,
                emergencies = getEmergenciesForDate(date),
                wentBackCount = getWentBackCount(date)
            )
        }
    }

    fun getRecentDailyRecords(limit: Int = 30): List<DailyRecord> {
        val records = mutableListOf<DailyRecord>()
        readableDatabase.query(
            "daily_records",
            arrayOf("logical_date", "steps", "goal", "goal_met_at_ms", "is_rest_day"),
            null,
            null,
            null,
            null,
            "logical_date DESC",
            limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val date = LocalDate.parse(cursor.getString(0))
                val steps = cursor.getInt(1)
                val goal = cursor.getInt(2)
                val metAt = if (cursor.isNull(3)) null else cursor.getLong(3)
                val isRestDay = cursor.getInt(4) == 1
                records.add(
                    DailyRecord(
                        logicalDate = date,
                        steps = steps,
                        goal = goal,
                        goalMetAtMs = metAt,
                        isRestDay = isRestDay,
                        emergencies = getEmergenciesForDate(date),
                        wentBackCount = getWentBackCount(date)
                    )
                )
            }
        }
        return records
    }

    fun countRestDaysInMonth(yearMonth: YearMonth): Int {
        val prefix = "${yearMonth}-%"
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM daily_records WHERE is_rest_day = 1 AND logical_date LIKE ?",
            arrayOf(prefix)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun insertEmergency(unlock: EmergencyUnlock): Long {
        val values = ContentValues().apply {
            put("logical_date", unlock.logicalDate.toString())
            put("package_name", unlock.packageName)
            put("app_label", unlock.appLabel)
            put("started_at_ms", unlock.startedAtMs)
            put("duration_minutes", unlock.durationMinutes)
            if (unlock.note.isNullOrBlank()) putNull("note") else put("note", unlock.note.trim())
        }
        return writableDatabase.insert("emergency_unlocks", null, values)
    }

    fun getEmergenciesForDate(date: LocalDate): List<EmergencyUnlock> {
        val list = mutableListOf<EmergencyUnlock>()
        readableDatabase.query(
            "emergency_unlocks",
            arrayOf("id", "logical_date", "package_name", "app_label", "started_at_ms", "duration_minutes", "note"),
            "logical_date = ?",
            arrayOf(date.toString()),
            null,
            null,
            "started_at_ms DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    EmergencyUnlock(
                        id = cursor.getLong(0),
                        logicalDate = LocalDate.parse(cursor.getString(1)),
                        packageName = cursor.getString(2),
                        appLabel = cursor.getString(3),
                        startedAtMs = cursor.getLong(4),
                        durationMinutes = cursor.getInt(5),
                        note = if (cursor.isNull(6)) null else cursor.getString(6)
                    )
                )
            }
        }
        return list
    }

    fun getBlockedPackages(): Set<String> {
        val result = linkedSetOf<String>()
        readableDatabase.query(
            "blocked_apps",
            arrayOf("package_name"),
            null,
            null,
            null,
            null,
            "added_at_ms ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        return result
    }

    fun setAppBlocked(packageName: String, blocked: Boolean, nowMs: Long = System.currentTimeMillis()) {
        if (blocked) {
            val values = ContentValues().apply {
                put("package_name", packageName)
                put("added_at_ms", nowMs)
            }
            writableDatabase.insertWithOnConflict(
                "blocked_apps",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        } else {
            writableDatabase.delete("blocked_apps", "package_name = ?", arrayOf(packageName))
        }
    }

    companion object {
        private const val DB_NAME = "trecho.db"
        private const val DB_VERSION = 3
    }
}
