package com.disha.audioplayer

import android.content.*
import android.database.sqlite.*
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract as Docs
import android.provider.MediaStore
import androidx.core.content.edit
import androidx.core.database.sqlite.transaction
import androidx.core.net.toUri
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.disha.audioplayer.core.*
import java.util.Locale

val Context.settings by preferencesDataStore("settings")
val exclusions = stringPreferencesKey("excluded")
val jump = intPreferencesKey("skip")
val trees = stringSetPreferencesKey("trees")
val audioUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
val permission
    get() =
        if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_AUDIO"
        else "android.permission.READ_EXTERNAL_STORAGE"

private fun ContentResolver.media() = sequence {
    val modern = Build.VERSION.SDK_INT >= 29
    val projection =
        arrayOf(
            "_id",
            "_display_name",
            "_size",
            "title",
            "date_modified",
            if (modern) "relative_path" else "_data",
            if (modern) "volume_name" else "_id",
        )
    query(audioUri, projection, null, null, null)?.use { c ->
        while (c.moveToNext()) {
            val name = c.getString(1) ?: continue
            val path = c.getString(5).orEmpty()
            val volume =
                if (modern) c.getString(6).orEmpty().replace("external_primary", "primary")
                else if (path.startsWith("/storage/emulated/0/")) "primary"
                else path.split('/').getOrNull(2).orEmpty()
            val folder =
                if (modern) path.trim('/')
                else
                    path
                        .substringBeforeLast('/')
                        .removePrefix("/storage/emulated/0/")
                        .removePrefix("/storage/$volume/")
            val dir = "$volume:$folder"
            yield(
                Track(
                    ContentUris.withAppendedId(audioUri, c.getLong(0)).toString(),
                    name,
                    dir,
                    c.getLong(2),
                    c.getString(3)?.takeUnless { it.isBlank() || it == "<unknown>" } ?: name,
                    "$dir/$name",
                    c.getLong(4),
                )
            )
        }
    }
}

private fun ContentResolver.tree(root: Uri) = sequence {
    val pending = ArrayDeque<Pair<String, String>>()
    val seen = HashSet<String>()
    val first = Docs.getTreeDocumentId(root)
    pending.add(first to first)
    while (pending.isNotEmpty()) {
        val (parent, folder) = pending.removeFirst()
        if (!seen.add(parent)) continue
        val children = Docs.buildChildDocumentsUriUsingTree(root, parent)
        query(
                children,
                arrayOf("document_id", "_display_name", "mime_type", "_size", "last_modified"),
                null,
                null,
                null,
            )
            ?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: continue
                    if (c.getString(2) == Docs.Document.MIME_TYPE_DIR)
                        pending.add(id to folder.trimEnd('/') + "/" + name)
                    else {
                        val uri = Docs.buildDocumentUriUsingTree(root, id)
                        val dir =
                            if (root.authority == "com.android.externalstorage.documents")
                                id.substringBefore(':').lowercase(Locale.ROOT) +
                                    ":" +
                                    id.substringAfter(':').substringBeforeLast('/', "")
                            else folder
                        yield(
                            Track(
                                uri.toString(),
                                name,
                                dir,
                                c.getLong(3),
                                name,
                                "$dir/$name",
                                c.getLong(4),
                            )
                        )
                    }
                }
            }
    }
}

class Library(val context: Context) : SQLiteOpenHelper(context, "audio.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tracks(uri TEXT PRIMARY KEY,name TEXT,folder TEXT,bytes INTEGER,title TEXT,identity TEXT,modified INTEGER)"
        )
        db.execSQL("CREATE TABLE lists(label TEXT,uri TEXT,PRIMARY KEY(label,uri))")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    fun tracks(sorted: Boolean = true) =
        readableDatabase.rawQuery("SELECT * FROM tracks", null).use { c ->
            buildList {
                    while (c.moveToNext()) add(
                        Track(
                            c.getString(0),
                            c.getString(1),
                            c.getString(2),
                            c.getLong(3),
                            c.getString(4),
                            c.getString(5),
                            c.getLong(6),
                        )
                    )
                }
                .let { if (sorted) it.sortedWith(compareBy(natural, Track::name)) else it }
        }

    fun lists() =
        readableDatabase.rawQuery("SELECT label,uri FROM lists ORDER BY rowid", null).use { c ->
            val result = linkedMapOf<String, MutableList<String>>()
            while (c.moveToNext()) result
                .getOrPut(c.getString(0)) { mutableListOf() }
                .add(c.getString(1))
            result
        }

    fun toggle(label: String, uri: String) {
        val db = writableDatabase
        if (db.delete("lists", "label=? AND uri=?", arrayOf(label, uri)) == 0)
            db.execSQL("INSERT INTO lists VALUES(?,?)", arrayOf(label, uri))
    }

    private val checkpoint = context.getSharedPreferences("index", Context.MODE_PRIVATE)

    private fun sourceKey(prefs: Preferences) =
        listOf(
                context.checkSelfPermission(permission),
                prefs[trees].orEmpty().sorted(),
                prefs[exclusions].orEmpty(),
            )
            .toString()

    private fun generation(): String? {
        if (
            Build.VERSION.SDK_INT < 30 ||
                context.checkSelfPermission(permission) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        )
            return null
        return runCatching {
                MediaStore.getExternalVolumeNames(context).sorted().joinToString { volume ->
                    volume +
                        ":" +
                        MediaStore.getVersion(context, volume) +
                        ":" +
                        MediaStore.getGeneration(context, volume)
                }
            }
            .getOrNull()
    }

    fun changed(prefs: Preferences, notified: Boolean): Boolean {
        if (sourceKey(prefs) != checkpoint.getString("sources", null)) return false
        return notified || generation() != checkpoint.getString("version", null)
    }

    fun scan(prefs: Preferences, preview: Boolean): Summary {
        val resolver = context.contentResolver
        val sources = sequence {
            val granted =
                context.checkSelfPermission(permission) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            yieldAll(readable(granted) { resolver.media() })
            for (root in prefs[trees].orEmpty()) yieldAll(
                readable(true) { resolver.tree(root.toUri()) }
            )
        }
        val scanner = ChunkedLibraryScanner()
        val omit = prefs[exclusions].orEmpty().split(',', '،').map(String::trim)
        if (preview) return scanner.scan(sources, omit)
        val version = generation()
        val old = tracks(false).associateBy { it.uri }.toMutableMap()
        val db = writableDatabase
        val result =
            db.transaction {
                val summary =
                    scanner.scan(sources, omit, false) { batch ->
                        for (t in batch) if (old.remove(t.uri) != t)
                            db.execSQL(
                                "INSERT OR REPLACE INTO tracks VALUES(?,?,?,?,?,?,?)",
                                arrayOf<Any>(
                                    t.uri,
                                    t.name,
                                    t.folder,
                                    t.bytes,
                                    t.title,
                                    t.key,
                                    t.modified,
                                ),
                            )
                    }
                old.keys.forEach { db.delete("tracks", "uri=?", arrayOf(it)) }
                summary
            }
        checkpoint.edit {
            putString("sources", sourceKey(prefs))
            putString("version", version)
        }
        return result
    }
}
