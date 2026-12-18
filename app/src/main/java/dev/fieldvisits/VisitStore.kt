package dev.fieldvisits

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class VisitStore(context: Context) : SQLiteOpenHelper(context, "visits.db", null, 1), Outbox {
    val changes = MutableStateFlow(0)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE visits(
            id TEXT PRIMARY KEY, shop TEXT NOT NULL, outcome TEXT NOT NULL,
            note TEXT NOT NULL, time INTEGER NOT NULL, simulate INTEGER NOT NULL,
            synced INTEGER NOT NULL DEFAULT 0, attempts INTEGER NOT NULL DEFAULT 0
        )""")
        db.execSQL("CREATE INDEX visits_time ON visits(time)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Missing migration from $oldVersion to $newVersion")

    fun add(visit: Visit) {
        writableDatabase.insertOrThrow("visits", null, ContentValues().apply {
            put("id", visit.id)
            put("shop", visit.shop)
            put("outcome", visit.outcome)
            put("note", visit.note)
            put("time", visit.time)
            put("simulate", visit.simulateFailure)
        })
        changes.update { it + 1 }
    }

    fun pendingIds() = readableDatabase.rawQuery("SELECT id FROM visits WHERE synced=0", null)
        .use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    override fun find(id: String) = query("id=?", id).singleOrNull()

    fun between(start: Long, end: Long) =
        query("time>=? AND time<?", start.toString(), end.toString())

    private fun query(where: String, vararg args: String) = readableDatabase.rawQuery(
        "SELECT id,shop,outcome,note,time,synced,attempts,simulate FROM visits WHERE $where ORDER BY time DESC",
        args
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Visit(
                c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                c.getLong(4), c.getInt(5) != 0, c.getInt(6), c.getInt(7) != 0
            ))
        }
    }

    override fun recordResult(id: String, accepted: Boolean) {
        writableDatabase.execSQL(
            "UPDATE visits SET attempts=attempts+1, synced=? WHERE id=? AND synced=0",
            arrayOf(if (accepted) 1 else 0, id)
        )
        changes.update { it + 1 }
    }
}
