package com.hangn05.fixximitool.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.hangn05.fixximitool.domain.model.AuditLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuditLogDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val _logs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<AuditLogEntry>> = _logs.asStateFlow()

    init {
        refreshLogs()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_LOGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                trigger_source TEXT NOT NULL,
                target_package TEXT NOT NULL,
                rule_id TEXT NOT NULL,
                status TEXT NOT NULL,
                message TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized
    fun insert(
        triggerSource: String,
        targetPackage: String,
        ruleId: String,
        status: String,
        message: String
    ) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("timestamp_ms", System.currentTimeMillis())
            put("trigger_source", triggerSource)
            put("target_package", targetPackage)
            put("rule_id", ruleId)
            put("status", status)
            put("message", message)
        }
        db.insert(TABLE_LOGS, null, values)
        // Keep newest 500 records
        db.execSQL(
            """
            DELETE FROM $TABLE_LOGS WHERE id NOT IN (
                SELECT id FROM $TABLE_LOGS ORDER BY id DESC LIMIT 500
            )
            """.trimIndent()
        )
        refreshLogs()
    }

    @Synchronized
    fun clearAll() {
        writableDatabase.delete(TABLE_LOGS, null, null)
        refreshLogs()
    }

    @Synchronized
    private fun refreshLogs() {
        val list = mutableListOf<AuditLogEntry>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp_ms, trigger_source, target_package, rule_id, status, message FROM $TABLE_LOGS ORDER BY id DESC LIMIT 200",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    AuditLogEntry(
                        id = cursor.getLong(0),
                        timestampMillis = cursor.getLong(1),
                        triggerSource = cursor.getString(2),
                        targetPackage = cursor.getString(3),
                        ruleId = cursor.getString(4),
                        status = cursor.getString(5),
                        message = cursor.getString(6)
                    )
                )
            }
        }
        _logs.value = list
    }

    companion object {
        private const val DB_NAME = "fixximi_audit.db"
        private const val DB_VERSION = 1
        private const val TABLE_LOGS = "audit_logs"
    }
}
