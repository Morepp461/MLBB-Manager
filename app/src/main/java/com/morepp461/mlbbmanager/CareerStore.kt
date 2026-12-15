package com.morepp461.mlbbmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Career(
    val id: Long,
    val managerName: String,
    val organizationName: String,
    val difficulty: String
)

/**
 * Minimal local career metadata store for the application foundation.
 * The full versioned game schema and migrations are part of Stage 2.
 */
class CareerStore(context: Context) : SQLiteOpenHelper(context, "mlbb_manager.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE careers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                manager_name TEXT NOT NULL,
                organization_name TEXT NOT NULL,
                difficulty TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )""".trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // The complete schema migration framework is delivered in Stage 2.
    }

    fun createCareer(manager: String, organization: String, difficulty: String): Career {
        require(manager.isNotBlank()) { "GM name must not be blank" }
        require(organization.isNotBlank()) { "Organization name must not be blank" }
        require(difficulty in setOf("Noob", "Medium", "Proplayer", "God")) {
            "Unsupported difficulty"
        }

        val cleanManager = manager.trim()
        val cleanOrganization = organization.trim()
        val values = ContentValues().apply {
            put("manager_name", cleanManager)
            put("organization_name", cleanOrganization)
            put("difficulty", difficulty)
            put("created_at", System.currentTimeMillis())
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insertOrThrow("careers", null, values)
            db.setTransactionSuccessful()
            AppLogger.info("Career metadata created: id=$id")
            return Career(id, cleanManager, cleanOrganization, difficulty)
        } finally {
            db.endTransaction()
        }
    }

    fun loadCareer(): Career? {
        readableDatabase.rawQuery(
            "SELECT id, manager_name, organization_name, difficulty FROM careers ORDER BY id DESC LIMIT 1",
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return Career(
                cursor.getLong(0),
                cursor.getString(1),
                cursor.getString(2),
                cursor.getString(3)
            )
        }
    }
}
