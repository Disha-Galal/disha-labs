package com.disha.audioplayer

import android.content.*
import android.content.pm.PackageManager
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
val videoUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

val audioPermission
    get() =
        if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_AUDIO"
        else "android.permission.READ_EXTERNAL_STORAGE"

val videoPermission
    get() =
        if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_VIDEO"
        else "android.permission.READ_EXTERNAL_STORAGE"

private const val selectedVideo = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

val videoPermissions: Array<String>
    get() =
        if (Build.VERSION.SDK_INT >= 34) arrayOf(videoPermission, selectedVideo)
        else arrayOf(videoPermission)

fun Context.hasPartialVideoAccess() =
    Build.VERSION.SDK_INT >= 34 &&
        checkSelfPermission(videoPermission) != PackageManager.PERMISSION_GRANTED &&
        checkSelfPermission(selectedVideo) == PackageManager.PERMISSION_GRANTED

val mediaPermissions: Array<String>
    get() = listOf(audioPermission, *videoPermissions).distinct().toTypedArray()

fun Context.hasAudioPermission() =
    checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED

fun Context.hasVideoPermission() =
    checkSelfPermission(videoPermission) == PackageManager.PERMISSION_GRANTED ||
        hasPartialVideoAccess()

fun Context.hasAnyMediaPermission() = hasAudioPermission() || hasVideoPermission()

private fun ContentResolver.media(collection: Uri, kind: MediaKind) = sequence {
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
    query(collection, projection, null, null, null)?.use { c ->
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
                    ContentUris.withAppendedId(collection, c.getLong(0)).toString(),
                    name,
                    dir,
                    c.getLong(2),
                    c.getString(3)?.takeUnless { it.isBlank() || it == "<unknown>" } ?: name,
                    "$dir/$name",
                    c.getLong(4),
                    kind,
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
                        val detectedKind = mediaKindOf(name) ?: continue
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
                                detectedKind,
                            )
                        )
                    }
                }
            }
    }
}

class Library(val context: Context) : SQLiteOpenHelper(context, "audio.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tracks(uri TEXT PRIMARY KEY,name TEXT,folder TEXT,bytes INTEGER,title TEXT,identity TEXT,modified INTEGER,kind TEXT NOT NULL DEFAULT 'AUDIO')"
        )
        db.execSQL("CREATE TABLE lists(label TEXT,uri TEXT,PRIMARY KEY(label,uri))")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN kind TEXT NOT NULL DEFAULT 'AUDIO'")
        }
    }

    fun tracks(sorted: Boolean = true) =
        readableDatabase.rawQuery("SELECT * FROM tracks", null).use { c ->
            buildList {
                    while (c.moveToNext()) {
                        val kind =
                            if (c.columnCount > 7)
                                runCatching { MediaKind.valueOf(c.getString(7)) }
                                    .getOrDefault(MediaKind.AUDIO)
                            else MediaKind.AUDIO
                        add(
                            Track(
                                c.getString(0),
                                c.getString(1),
                                c.getString(2),
                                c.getLong(3),
                                c.getString(4),
                                c.getString(5),
                                c.getLong(6),
                                kind,
                            )
                        )
                    }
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
                context.checkSelfPermission(audioPermission),
                context.checkSelfPermission(videoPermission),
                context.hasPartialVideoAccess(),
                prefs[trees].orEmpty().sorted(),
                prefs[exclusions].orEmpty(),
            )
            .toString()

    private fun generation(): String? {
        if (Build.VERSION.SDK_INT < 30 || !context.hasAnyMediaPermission()) return null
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
        return notified ||
            context.hasPartialVideoAccess() ||
            generation() != checkpoint.getString("version", null)
    }

    fun scanDetailed(prefs: Preferences, preview: Boolean): MediaSummary {
        val resolver = context.contentResolver
        val sources = sequence {
            yieldAll(
                readable(context.hasAudioPermission()) { resolver.media(audioUri, MediaKind.AUDIO) }
            )
            yieldAll(
                readable(context.hasVideoPermission()) { resolver.media(videoUri, MediaKind.VIDEO) }
            )
            for (root in prefs[trees].orEmpty()) yieldAll(
                readable(true) { resolver.tree(root.toUri()) }
            )
        }
        val scanner = ChunkedLibraryScanner()
        val omit = prefs[exclusions].orEmpty().split(',', '،').map(String::trim)
        if (preview) return scanner.scanDetailed(sources, omit)
        val version = generation()
        val old = tracks(false).associateBy { it.uri }.toMutableMap()
        val db = writableDatabase
        val result =
            db.transaction {
                val summary =
                    scanner.scanDetailed(sources, omit, false) { batch ->
                        for (t in batch) if (old.remove(t.uri) != t)
                            db.execSQL(
                                "INSERT OR REPLACE INTO tracks VALUES(?,?,?,?,?,?,?,?)",
                                arrayOf<Any>(
                                    t.uri,
                                    t.name,
                                    t.folder,
                                    t.bytes,
                                    t.title,
                                    t.key,
                                    t.modified,
                                    t.kind.name,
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

    fun scan(prefs: Preferences, preview: Boolean): Summary = scanDetailed(prefs, preview).total
}
