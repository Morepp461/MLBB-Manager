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
        // Versioned migrations will be added as the domain schema grows.
    }

    fun createCareer(manager: String, organization: String, difficulty: String): Career {
        val values = ContentValues().apply {
            put("manager_name", manager)
            put("organization_name", organization)
            put("difficulty", difficulty)
            put("created_at", System.currentTimeMillis())
        }
        val id = writableDatabase.insertOrThrow("careers", null, values)
        return Career(id, manager, organization, difficulty)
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
