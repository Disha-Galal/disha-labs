package com.disha.audioplayer

import android.content.*
import android.database.ContentObserver
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.datastore.preferences.core.*
import androidx.media3.common.*
import androidx.media3.session.*
import com.disha.audioplayer.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

val mint = Color(0xFF63E9CC)
val panel = Color(0xFF121719)

@Composable
fun tr(en: String, ar: String) =
    if (LocalConfiguration.current.locales[0].language == "ar") ar else en

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        accept(intent)
    }

    private fun accept(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW && local(intent.data.toString()))
            request = intent.data
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) accept(intent)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(primary = mint, background = Color.Black, surface = panel)
            ) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    Box(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                        Connect(request) { request = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun Connect(request: Uri?, consumed: () -> Unit) {
    val ctx = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var closed by remember { mutableStateOf(false) }
    DisposableEffect(attempt) {
        closed = false
        val token = SessionToken(ctx, ComponentName(ctx, AudioService::class.java))
        var active = true
        val future =
            MediaController.Builder(ctx, token)
                .setListener(
                    object : MediaController.Listener {
                        override fun onDisconnected(controllerRef: MediaController) {
                            if (active) {
                                controller = null
                                closed = true
                            }
                        }
                    }
                )
                .buildAsync()
        future.addListener(
            {
                if (active) {
                    controller = runCatching { future.get() }.getOrNull()
                    closed = controller == null
                }
            },
            ContextCompat.getMainExecutor(ctx),
        )
        onDispose {
            active = false
            MediaController.releaseFuture(future)
        }
    }
    val p = controller
    if (p != null) LibraryScreen(p, request, consumed)
    else if (closed) Button({ attempt++ }) { Text(tr("Open player", "فتح المشغل")) }
    else CircularProgressIndicator()
}

fun MediaController.start(items: List<Track>, index: Int) {
    if (items.isEmpty()) return
    setMediaItems(items.map(Track::item), index, 0)
    prepare()
    play()
}

fun MediaController.togglePlay() {
    if (isPlaying) pause()
    else {
        if (playbackState == Player.STATE_ENDED) seekTo(0)
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }
}

@Composable
fun Strip(body: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = body,
    )
}

@Composable
private fun LibraryScreen(p: MediaController, request: Uri?, consumed: () -> Unit) {
    val ctx = LocalContext.current
    val db = remember { Library(ctx.applicationContext) }
    val scope = rememberCoroutineScope()
    val prefs by ctx.settings.data.collectAsState(emptyPreferences())
    var catalog by remember { mutableStateOf(Catalog(emptyList())) }
    val songs = catalog.tracks
    var lists by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Summary?>(null) }
    var clearHistory by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Track?>(null) }
    var queue by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val denied = tr("Allow audio access or choose a folder", "اسمح بقراءة الصوتيات أو اختر مجلدًا")
    fun message(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()
    suspend fun load() {
        catalog = withContext(Dispatchers.IO) { Catalog(db.tracks()) }
        lists = withContext(Dispatchers.IO) { db.lists() }
    }
    fun scan(dry: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val current = ctx.settings.data.first()
                if (
                    ctx.checkSelfPermission(permission) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED &&
                        current[trees].isNullOrEmpty()
                )
                    message(denied)
                else {
                    val result = withContext(Dispatchers.IO) { db.scan(current, dry) }
                    if (dry) preview = result else load()
                }
            } catch (e: Exception) {
                message(ctx.getString(R.string.unavailable))
            } finally {
                busy = false
            }
        }
    }
    fun toggle(name: String, t: Track) {
        scope.launch {
            lists =
                withContext(Dispatchers.IO) {
                    db.toggle(name, t.uri)
                    db.lists()
                }
        }
    }
    val grant =
        rememberLauncherForActivityResult(RequestPermission()) {
            if (!it) message(denied) else scan(true)
        }
    val folder =
        rememberLauncherForActivityResult(StartActivityForResult()) { result ->
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                    ctx.settings.edit { it[trees] = it[trees].orEmpty() + uri.toString() }
                    scan(true)
                } catch (e: SecurityException) {
                    message(denied)
                }
            }
        }
    suspend fun refreshChanged(notified: Boolean) {
        val current = ctx.settings.data.first()
        if (
            preview == null &&
                !busy &&
                withContext(Dispatchers.IO) { db.changed(current, notified) }
        )
            scan(false)
    }
    LaunchedEffect(Unit) {
        load()
        refreshChanged(false)
    }
    LaunchedEffect(request) {
        val uri = request ?: return@LaunchedEffect
        val track =
            withContext(Dispatchers.IO) {
                runCatching {
                        val resolver = ctx.contentResolver
                        val name =
                            resolver
                                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                                ?: uri.lastPathSegment.orEmpty()
                        require(supported(name))
                        resolver.openFileDescriptor(uri, "r")?.use {
                            Track(uri.toString(), name, "", it.statSize)
                        }
                    }
                    .getOrNull()
            }
        consumed()
        if (track != null) {
            p.start(listOf(track), 0)
            full = true
        } else message(ctx.getString(R.string.unavailable))
    }
    DisposableEffect(p) {
        val listener =
            object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    revision++
                }
            }
        p.addListener(listener)
        var pending: Job? = null
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    pending?.cancel()
                    pending =
                        scope.launch {
                            delay(1500)
                            refreshChanged(true)
                        }
                }
            }
        runCatching { ctx.contentResolver.registerContentObserver(audioUri, true, observer) }
        onDispose {
            p.removeListener(listener)
            ctx.contentResolver.unregisterContentObserver(observer)
            db.close()
        }
    }
    val current = remember(revision) { p.currentMediaItem }
    val playing = remember(revision) { p.isPlaying }
    val skip = prefs[jump] ?: 10
    if (full && current != null) {
        NowPlaying(
            p,
            revision,
            skip,
            favorite = current.mediaId in lists["♥"].orEmpty(),
            toggleFavorite = {
                toggle(
                    "♥",
                    catalog.byUri[current.mediaId]
                        ?: Track(current.mediaId, current.mediaMetadata.title.toString(), "", 0),
                )
            },
            back = { full = false },
            queue = {
                full = false
                queue = true
                group = null
                label = null
                search = ""
            },
        )
        return
    }
    val fav = tr("Favorites", "المفضلة")
    val recentTitle = tr("Recently played", "شُغّل مؤخرًا")
    val folders = catalog.folders
    val byUri = catalog.byUri
    val visible =
        remember(
            queue,
            if (queue || label == RECENT) revision else 0,
            label,
            lists,
            group,
            songs,
            search,
        ) {
            when {
                queue ->
                    List(p.mediaItemCount) { i ->
                        val item = p.getMediaItemAt(i)
                        byUri[item.mediaId]
                            ?: Track(
                                item.mediaId,
                                item.mediaMetadata.title.toString(),
                                item.mediaMetadata.artist.toString(),
                                0,
                            )
                    }
                search.isNotBlank() ->
                    songs.filter {
                        it.name.contains(search, true) ||
                            it.title.contains(search, true) ||
                            it.folder.contains(search, true)
                    }
                label == RECENT -> playlist(ctx.recent(), byUri)
                label != null -> playlist(lists[label].orEmpty(), byUri)
                else -> catalog.contents(group)
            }
        }
    fun home() {
        queue = false
        group = null
        label = null
        search = ""
    }
    val root = group == null && label == null && !queue && search.isBlank()
    if (clearHistory)
        AlertDialog(
            { clearHistory = false },
            title = { Text(tr("Clear recent history?", "مسح سجل التشغيل؟")) },
            text = {
                Text(
                    tr("Your audio files will stay on the device.", "ستبقى ملفات الصوت على الجهاز.")
                )
            },
            confirmButton = {
                TextButton({
                    ctx.history().edit { remove("recent") }
                    revision++
                    clearHistory = false
                }) {
                    Text(tr("Clear", "مسح"))
                }
            },
            dismissButton = { TextButton({ clearHistory = false }) { Text(tr("Cancel", "إلغاء")) } },
        )
    BackHandler(!root) { home() }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!root) IconButton({ home() }) { Ico(Ic.Back, tr("Back", "رجوع")) }
            Text(
                if (queue) tr("Queue", "قائمة الانتظار")
                else
                    group
                        ?: label?.let {
                            if (it == "♥") fav else if (it == RECENT) recentTitle else it
                        }
                        ?: "Disha Audio",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (label == RECENT) TextButton({ clearHistory = true }) { Text(tr("Clear", "مسح")) }
            TextButton({ options = true }) { Text(tr("Library +", "المكتبة +")) }
        }
        OutlinedTextField(
            search,
            {
                home()
                search = it
            },
            Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(tr("Search tracks and folders", "بحث في المقاطع والمجلدات")) },
            shape = RoundedCornerShape(22.dp),
        )
        Strip {
            FilterChip(root, { home() }, { Text(tr("Folders", "المجلدات")) })
            FilterChip(
                queue,
                {
                    home()
                    queue = true
                },
                { Text(tr("Queue", "الانتظار")) },
            )
            FilterChip(
                label == RECENT,
                {
                    home()
                    label = RECENT
                },
                { Text(recentTitle) },
            )
            (listOf("♥") + lists.keys.filter { it != "♥" }).forEach { key ->
                FilterChip(
                    label == key,
                    {
                        home()
                        label = key
                    },
                    { Text(if (key == "♥") "♥ $fav" else key) },
                )
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            if (root) {
                if (songs.isNotEmpty())
                    item {
                        FilledTonalButton(
                            {
                                p.start(songs.shuffled(), 0)
                                full = true
                            },
                            Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        ) {
                            Ico(Ic.Shuffle, null, size = 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Shuffle all", "تشغيل الكل عشوائيًا"))
                        }
                    }
                if (songs.isEmpty())
                    item {
                        Text(denied, Modifier.padding(vertical = 24.dp))
                        Button({ options = true }) { Text(tr("Add audio", "إضافة صوتيات")) }
                    }
                items(catalog.names, key = { it }) { key ->
                    val files = folders.getValue(key)
                    ListItem(
                        headlineContent = {
                            Text(key.substringAfterLast('/').substringAfter(':').ifBlank { key })
                        },
                        supportingContent = { Text(key) },
                        trailingContent = { Text(files.size.toString(), color = mint) },
                        leadingContent = {
                            Ico(
                                if (files.any { it.uri == current?.mediaId }) Ic.Play
                                else Ic.Folder,
                                null,
                                tint = mint,
                            )
                        },
                        modifier = Modifier.padding(vertical = 3.dp).clickable { group = key },
                    )
                }
            } else
                itemsIndexed(visible) { i, t ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f)
                                .clickable {
                                    if (queue) {
                                        p.seekToDefaultPosition(i)
                                        p.prepare()
                                        p.play()
                                    } else p.start(visible, i)
                                    full = true
                                }
                                .padding(vertical = 14.dp)
                        ) {
                            Text(
                                t.title,
                                color = if (t.uri == current?.mediaId) mint else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (t.name == t.title) t.folder else t.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.LightGray,
                                maxLines = 1,
                            )
                        }
                        IconButton({ toggle("♥", t) }) {
                            Ico(
                                if (t.uri in lists["♥"].orEmpty()) Ic.Heart else Ic.HeartOutline,
                                tr("Favorites", "المفضلة"),
                                tint = mint,
                            )
                        }
                        IconButton({ selected = t }) { Ico(Ic.Add, tr("Add", "إضافة")) }
                        if (queue)
                            IconButton({ p.removeMediaItem(i) }) {
                                Ico(Ic.Close, tr("Remove", "إزالة"))
                            }
                    }
                }
        }
        if (current != null) MiniPlayer(p, revision, current, playing) { full = true }
    }
    if (options) {
        var filter by remember { mutableStateOf(prefs[exclusions].orEmpty()) }
        AlertDialog(
            { options = false },
            title = { Text(tr("Library", "المكتبة")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton({
                        options = false
                        grant.launch(permission)
                    }) {
                        Text(tr("Allow audio access", "السماح بقراءة الصوتيات"))
                    }
                    TextButton({
                        options = false
                        folder.launch(
                            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                                .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                        )
                    }) {
                        Text(tr("Choose folder", "اختيار مجلد"))
                    }
                    prefs[trees].orEmpty().forEach { root ->
                        TextButton({
                            scope.launch {
                                ctx.settings.edit { it[trees] = it[trees].orEmpty() - root }
                                runCatching {
                                    ctx.contentResolver.releasePersistableUriPermission(
                                        root.toUri(),
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                    )
                                }
                            }
                        }) {
                            Text("× " + Uri.decode(root.substringAfterLast('/')))
                        }
                    }
                    OutlinedTextField(
                        filter,
                        { filter = it },
                        label = { Text(tr("Exclude folders", "استبعاد مجلدات")) },
                        placeholder = { Text("WhatsApp Audio, Recordings") },
                    )
                    Text(tr("Double tap · seconds", "النقر المزدوج · ثوانٍ"))
                    Strip {
                        listOf(5, 10, 15, 30).forEach { n ->
                            FilterChip(
                                skip == n,
                                { scope.launch { ctx.settings.edit { it[jump] = n } } },
                                { Text("$n") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                fun runScan(dry: Boolean) {
                    options = false
                    scope.launch {
                        ctx.settings.edit { it[exclusions] = filter }
                        scan(dry)
                    }
                }
                TextButton({ runScan(true) }) { Text(tr("Preview", "معاينة")) }
                Button({ runScan(false) }) { Text(tr("Refresh", "تحديث")) }
            },
        )
    }
    preview?.let { result ->
        AlertDialog(
            { preview = null },
            title = { Text(tr("Preview", "معاينة")) },
            text = {
                Text(
                    "${result.folders} " +
                        tr("folders", "مجلدات") +
                        " · ${result.files} " +
                        tr("files", "ملفات") +
                        "\n" +
                        android.text.format.Formatter.formatFileSize(ctx, result.bytes)
                )
            },
            confirmButton = {
                Button({
                    preview = null
                    scan(false)
                }) {
                    Text(tr("Index", "فهرسة"))
                }
            },
            dismissButton = { TextButton({ preview = null }) { Text(tr("Cancel", "إلغاء")) } },
        )
    }
    selected?.let { t ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            { selected = null },
            title = { Text(t.title, maxLines = 1) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton({
                        p.addMediaItem(t.item())
                        selected = null
                    }) {
                        Text(tr("Add to queue", "إضافة للانتظار"))
                    }
                    lists.keys
                        .filter { it != "♥" }
                        .forEach { key ->
                            TextButton({
                                toggle(key, t)
                                selected = null
                            }) {
                                Text((if (t.uri in lists[key].orEmpty()) "− " else "+ ") + key)
                            }
                        }
                    OutlinedTextField(
                        name,
                        { name = it },
                        label = { Text(tr("New playlist", "قائمة جديدة")) },
                    )
                }
            },
            confirmButton = {
                Button(
                    {
                        toggle(name.trim(), t)
                        selected = null
                    },
                    enabled = name.isNotBlank() && name.trim() !in listOf("♥", RECENT),
                ) {
                    Text(tr("Save", "حفظ"))
                }
            },
        )
    }
}
