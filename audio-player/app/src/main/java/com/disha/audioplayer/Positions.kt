package com.disha.audioplayer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.Executors

// نفصل مواضع التشغيل عن معاملات الفهرسة كي لا تتعطل عند قراءة مجلد كبير.
class Positions(context: Context) : SQLiteOpenHelper(context, "positions.db", null, 1) {
    private val writer = Executors.newSingleThreadExecutor()
    private val recent = android.util.LruCache<String, Long>(128)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE positions(uri TEXT PRIMARY KEY,ms INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun read(uri: String): Long =
        recent.get(uri)
            ?: runCatching {
                    readableDatabase
                        .rawQuery("SELECT ms FROM positions WHERE uri=?", arrayOf(uri))
                        .use { if (it.moveToFirst()) it.getLong(0) else 0L }
                }
                .getOrDefault(0L)

    fun write(uri: String, ms: Long) {
        if (recent.get(uri) == ms) return
        recent.put(uri, ms)
        writer.execute {
            runCatching {
                    writableDatabase.execSQL(
                        "INSERT OR REPLACE INTO positions VALUES(?,?)",
                        arrayOf<Any>(uri, ms),
                    )
                }
                .onFailure { android.util.Log.w("Disha", "تعذر حفظ موضع التشغيل") }
        }
    }

    fun finish() {
        writer.execute { close() }
        writer.shutdown()
    }
}
