package com.wavepocket.radio

import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LibraryMode(val label: String) {
    ALL("전체"), ALBUMS("앨범"), FAVORITES("즐겨찾기"), PLAYLISTS("플레이리스트")
}

/**
 * 보관함 탭. 머리말(모드·검색·가져오기·도구)과 목록만 바깥에 두고,
 * 플레이리스트·M3U·무드 태그·점검 같은 도구는 글래스 시트 안으로 모은다.
 * 기능 동작과 콜백은 그대로 유지한다.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryExperienceScreen(
    modifier: Modifier,
    data: AppData,
    listeningHistory: List<ListeningEntry>,
    ftpServers: List<FtpServer>,
    selectedPlaylistId: String,
    onSelectPlaylist: (String) -> Unit,
    onSharePlaylist: (Playlist, List<LocalTrack>) -> Unit,
    onOpenFtp: () -> Unit,
    onOpenSmb: () -> Unit,
    onOpenTelegram: () -> Unit,
    notice: String?,
    onNoticeShown: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onPlayTrack: (LocalTrack, List<LocalTrack>) -> Unit,
    onPlayPlaylist: (List<LocalTrack>) -> Unit,
    onShufflePlaylist: (List<LocalTrack>) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onReorderPlaylist: (String, List<String>, Int, Int) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onPersistTracks: (List<LocalTrack>) -> Unit,
    onAddTracksNext: (List<LocalTrack>) -> Unit,
    onAddToPlaylists: (Collection<String>, Set<String>) -> Unit,
    onImportM3u: (M3uImportResult) -> Unit,
    onM3uError: (Throwable) -> Unit,
    onRemoveLibraryEntries: (Set<String>) -> Unit,
    nowPlayingTrackId: String?,
    isPlaying: Boolean,
    onOpenPlayer: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var queueNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var moodTagRevision by remember { mutableStateOf(0) }
    DisposableEffect(context, lifecycleOwner) {
        val refresh = { queueNowMs = System.currentTimeMillis() }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: android.content.Context?, intent: Intent?) { refresh() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycleOwner.lifecycle.addObserver(observer)
        refresh()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    LaunchedEffect(queueNowMs) {
        val waitMs = (nextDaypartBoundaryMs(queueNowMs) - queueNowMs).coerceAtLeast(1L)
        delay(waitMs)
        queueNowMs = System.currentTimeMillis()
    }
    val moodTagStore = remember(context) { TrackMoodTagStore(context) }
    val moodTagRows = remember(moodTagRevision) { moodTagStore.all() }
    val automaticQueue = remember(data.tracks, listeningHistory, moodTagRows, queueNowMs) {
        automaticMoodQueue(data.tracks, moodTagRows, listeningHistory, queueNowMs)
    }
    val accent = Accent
    val secondary = SecondaryAccent
    val muted = Muted
    val text = TextPrimary
    var mode by rememberSaveable { mutableStateOf(LibraryMode.ALL) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var losslessOnly by rememberSaveable { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var editingPlaylistId by remember { mutableStateOf<String?>(null) }
    var showM3uTransfer by remember { mutableStateOf(false) }
    var showMoodTags by remember { mutableStateOf(false) }
    var showMaintenance by remember { mutableStateOf(false) }
    var showSmartMix by remember { mutableStateOf(false) }
    var showAutomaticMoodQueue by remember { mutableStateOf(false) }
    var showListeningStats by remember { mutableStateOf(false) }
    var showFolderBrowser by remember { mutableStateOf(false) }
    var importPreviewEntries by remember { mutableStateOf<List<ImportPreviewEntry>?>(null) }
    var importPreviewLoading by remember { mutableStateOf(false) }
    var importPreviewRequestId by remember { mutableIntStateOf(0) }
    var showWifiMusicUpload by remember { mutableStateOf(false) }
    var folderBrowserError by remember { mutableStateOf<String?>(null) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf(setOf<String>()) }
    var chosenPlaylistIds by remember { mutableStateOf(setOf<String>()) }
    var activeAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }
    var currentPlaylistId by rememberSaveable { mutableStateOf(selectedPlaylistId) }
    val playlist = data.playlists.firstOrNull { it.id == currentPlaylistId } ?: data.playlists.firstOrNull()
    val albumGroups = remember(data.tracks) { groupTracksByAlbum(data.tracks) }
    val activeAlbum = albumGroups.firstOrNull { it.key == activeAlbumKey }
    val playlistTracks = playlist?.trackIds.orEmpty().mapNotNull { id -> data.tracks.firstOrNull { it.id == id } }
    val categoryTracks = when (mode) {
        LibraryMode.ALL -> data.tracks
        LibraryMode.FAVORITES -> data.tracks.filter(LocalTrack::isFavorite)
        LibraryMode.PLAYLISTS -> playlistTracks
        LibraryMode.ALBUMS -> activeAlbum?.tracks.orEmpty()
    }
    val searchedTracks = filterTracksForSearch(categoryTracks, query)
    val displayedTracks = if (losslessOnly) filterLosslessTracks(searchedTracks) else searchedTracks
    val displayedAlbumGroups = if (losslessOnly) albumGroups.mapNotNull { group ->
        val tracks = filterLosslessTracks(group.tracks)
        if (tracks.isEmpty()) null else group.copy(tracks = tracks)
    } else albumGroups
    val isShowingAlbumList = mode == LibraryMode.ALBUMS && activeAlbum == null

    LaunchedEffect(selectedPlaylistId) { currentPlaylistId = selectedPlaylistId }

    fun beginImportPreview(findUris: () -> List<Uri>) {
        val requestId = importPreviewRequestId + 1
        importPreviewRequestId = requestId
        importPreviewEntries = null
        importPreviewLoading = true
        scope.launch {
            val entries = withContext(Dispatchers.IO) {
                runCatching { loadImportPreviewEntries(context, findUris(), data.tracks) }.getOrDefault(emptyList())
            }
            if (requestId == importPreviewRequestId) {
                importPreviewEntries = entries
                importPreviewLoading = false
            }
        }
    }

    fun cancelImportPreview() {
        importPreviewRequestId++
        importPreviewEntries = null
        importPreviewLoading = false
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        if (uris.isNotEmpty()) beginImportPreview { uris }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            beginImportPreview { scanAudioFolder(context, treeUri) }
        }
    }

    fun toggleTrackSelection(id: String) {
        selectedTrackIds = if (id in selectedTrackIds) selectedTrackIds - id else selectedTrackIds + id
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "내 음악",
                    color = text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ThemeDisplayFont,
                    maxLines = 1
                )
                Text(
                    when (mode) {
                        LibraryMode.ALL -> "전체 보관함 · ${data.tracks.size}곡"
                        LibraryMode.FAVORITES -> "즐겨찾기 · ${data.tracks.count(LocalTrack::isFavorite)}곡"
                        LibraryMode.PLAYLISTS -> playlist?.name ?: "플레이리스트"
                        LibraryMode.ALBUMS -> activeAlbum?.title ?: "앨범별로 모아 보기"
                    },
                    color = muted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (activeAlbum != null) {
                IconButton(onClick = { activeAlbumKey = null }) {
                    Icon(Icons.Filled.ArrowBack, "앨범 목록으로", tint = muted, modifier = Modifier.size(20.dp))
                }
            }
            if (selectedTrackIds.isNotEmpty()) {
                Text("${selectedTrackIds.size}곡 선택", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = {
                    val visibleIds = displayedTracks.map(LocalTrack::id).toSet()
                    selectedTrackIds = if (visibleIds.all { it in selectedTrackIds }) selectedTrackIds - visibleIds else selectedTrackIds + visibleIds
                }) { Text("전체 선택", fontSize = 11.sp, color = secondary) }
                IconButton(onClick = { chosenPlaylistIds = emptySet(); showAddToPlaylist = true }) {
                    Icon(Icons.Filled.PlaylistAdd, "선택 곡을 플레이리스트에 담기", tint = accent, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = { selectedTrackIds = emptySet() }) {
                    Icon(Icons.Filled.Close, "선택 해제", tint = muted, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = {
                    onAddTracksNext(data.tracks.filter { it.id in selectedTrackIds })
                    selectedTrackIds = emptySet()
                }) {
                    Icon(Icons.Filled.QueueMusic, "선택 곡을 다음에 재생", tint = secondary, modifier = Modifier.size(21.dp))
                }
            } else {
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    Icon(Icons.Filled.Search, "곡 검색", tint = if (searchOpen) accent else muted, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = { showImportMenu = true }) {
                    Icon(Icons.Filled.Add, "음악 파일 또는 앨범 폴더 추가", tint = accent, modifier = Modifier.size(23.dp))
                }
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(Icons.Filled.MoreHoriz, "보관함 도구", tint = muted, modifier = Modifier.size(22.dp))
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                placeholder = { Text("제목·가수·초성 (예: ㅅㄹ)", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, "검색어 지우기", tint = muted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.copy(alpha = 0.55f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                    focusedContainerColor = Color.White.copy(alpha = 0.05f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                    cursorColor = accent,
                    focusedTextColor = text,
                    unfocusedTextColor = text,
                    focusedPlaceholderColor = muted,
                    unfocusedPlaceholderColor = muted
                )
            )
            if (isShowingAlbumList) {
                Text("앨범을 선택한 뒤 곡을 검색할 수 있어요.", color = muted, fontSize = 10.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryMode.values().forEach { option ->
                val active = mode == option
                Box(
                    Modifier
                        .glass(
                            shape = RoundedCornerShape(50),
                            tint = if (active) accent else Color.White,
                            tintAlpha = if (active) 0.16f else 0.045f,
                            strokeAlpha = if (active) 0.34f else 0.12f
                        )
                        .combinedClickable(
                            onClick = {
                                mode = option
                                if (option != LibraryMode.ALBUMS) activeAlbumKey = null
                                if (option == LibraryMode.PLAYLISTS) showPlaylistMenu = true
                            },
                            onLongClick = { if (option == LibraryMode.PLAYLISTS) onCreatePlaylist() }
                        )
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        option.label,
                        color = if (active) accent else muted,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
            val losslessActive = losslessOnly
            Box(
                Modifier
                    .glass(
                        shape = RoundedCornerShape(50),
                        tint = if (losslessActive) accent else Color.White,
                        tintAlpha = if (losslessActive) 0.16f else 0.045f,
                        strokeAlpha = if (losslessActive) 0.34f else 0.12f
                    )
                    .clickable {
                        losslessOnly = !losslessOnly
                        selectedTrackIds = emptySet()
                    }
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    "무손실 후보",
                    color = if (losslessActive) accent else muted,
                    fontSize = 11.sp,
                    fontWeight = if (losslessActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                    .clickable(onClick = onCreatePlaylist)
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                Text("＋ 새 목록", color = secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        notice?.let { message ->
            TextButton(onClick = onNoticeShown, modifier = Modifier.fillMaxWidth()) {
                Text(message, color = accent, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .glass(
                    shape = RoundedCornerShape(15.dp),
                    tint = accent,
                    tintAlpha = 0.08f,
                    strokeAlpha = 0.16f
                )
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                val dayLabel = when (daypartAt(queueNowMs)) {
                    QueueDaypart.MORNING -> "아침"
                    QueueDaypart.AFTERNOON -> "오후"
                    QueueDaypart.NIGHT -> "밤"
                }
                Text("$dayLabel 자동 무드 큐", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("시간대와 최근 청취 기준 · ${automaticQueue.size}곡", color = muted, fontSize = 9.5.sp)
            }
            TextButton(onClick = { showAutomaticMoodQueue = true }) { Text("미리 보기", color = secondary, fontSize = 10.sp) }
            IconButton(onClick = { if (automaticQueue.isNotEmpty()) onPlayPlaylist(automaticQueue.map { it.track }) }, enabled = automaticQueue.isNotEmpty()) {
                Icon(Icons.Filled.PlayArrow, "자동 무드 큐 재생", tint = if (automaticQueue.isNotEmpty()) accent else muted, modifier = Modifier.size(22.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val count = if (isShowingAlbumList) displayedAlbumGroups.size else displayedTracks.size
            val searchingTracks = !isShowingAlbumList && query.isNotBlank()
            val categoryCount = if (losslessOnly) filterLosslessTracks(categoryTracks).size else categoryTracks.size
            Text(
                if (isShowingAlbumList) "${count}개 앨범" else if (searchingTracks) "$count / ${categoryCount}곡" else "${count}곡",
                color = if (searchingTracks) accent else muted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.weight(1f))
            if (mode == LibraryMode.PLAYLISTS && playlist != null && playlist.trackIds.size > 1) {
                LibraryMiniAction(label = "순서 편집", icon = Icons.Filled.QueueMusic, tint = secondary, enabled = true) { editingPlaylistId = playlist.id }
                Spacer(Modifier.width(6.dp))
            }
            if (mode == LibraryMode.ALBUMS && activeAlbum != null && displayedTracks.isNotEmpty()) {
                LibraryMiniAction(label = "셔플", icon = Icons.Filled.Shuffle, tint = secondary, enabled = true) { onShufflePlaylist(displayedTracks) }
                Spacer(Modifier.width(6.dp))
            }
            LibraryMiniAction(
                label = if (searchingTracks) "검색 결과 재생" else if (mode == LibraryMode.FAVORITES) "즐겨찾기 재생" else "전체 재생",
                icon = Icons.Filled.PlayArrow,
                tint = accent,
                enabled = displayedTracks.isNotEmpty()
            ) { onPlayPlaylist(displayedTracks) }
        }

        if (losslessOnly) {
            Text(
                "파일명·형식 정보 기준 후보 · 실제 코덱(인코딩)은 확인하지 않습니다",
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                color = muted,
                fontSize = 9.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        when {
            isShowingAlbumList -> {
                if (displayedAlbumGroups.isEmpty()) EmptyLibraryCard(if (losslessOnly) "무손실 후보 곡이 있는 앨범이 없습니다." else "앨범 정보가 있는 음악을 추가하면 여기에 표시됩니다.")
                else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(displayedAlbumGroups, key = AlbumGroup::key) { group ->
                        AlbumGroupRow(
                            group = group,
                            onOpen = { activeAlbumKey = group.key },
                            onPlay = { onPlayPlaylist(group.tracks) },
                            onShuffle = { onShufflePlaylist(group.tracks) }
                        )
                    }
                }
            }
            displayedTracks.isEmpty() -> EmptyLibraryCard(
                when {
                    data.tracks.isEmpty() -> "상단 +에서 음악 파일이나 앨범 폴더를 추가하세요."
                    losslessOnly -> "이 목록과 검색 조건에 맞는 무손실 후보가 없습니다. 파일명과 형식 정보를 확인해 주세요."
                    query.isNotBlank() -> "제목, 가수, 앨범, 파일명 또는 초성(예: ㅅㄹ)을 확인해 보세요."
                    mode == LibraryMode.FAVORITES -> "곡을 길게 눌러 선택한 뒤 즐겨찾기 버튼을 사용하거나 플레이어에서 하트를 눌러 보세요."
                    else -> "이 목록에는 아직 곡이 없습니다. 곡을 길게 눌러 플레이리스트에 담을 수 있어요."
                }
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(displayedTracks, key = { _, track -> track.id }) { index, track ->
                    LibraryExperienceTrackRow(
                        index = index,
                        track = track,
                        selected = track.id in selectedTrackIds,
                        isCurrent = track.id == nowPlayingTrackId,
                        isPlaying = isPlaying,
                        canRemove = mode == LibraryMode.PLAYLISTS && playlist?.trackIds?.contains(track.id) == true,
                        onClick = {
                            if (selectedTrackIds.isNotEmpty()) toggleTrackSelection(track.id)
                            else onPlayTrack(track, displayedTracks)
                        },
                        onLongClick = { toggleTrackSelection(track.id) },
                        onOpenPlayer = onOpenPlayer,
                        onRemove = { onRemoveTrack(track.id) }
                    )
                }
            }
        }
    }

    editingPlaylistId?.let { id ->
        data.playlists.firstOrNull { it.id == id }?.let { editingPlaylist ->
            PlaylistReorderDialog(
                playlist = editingPlaylist,
                tracks = data.tracks,
                onMove = onReorderPlaylist,
                onDismiss = { editingPlaylistId = null }
            )
        }
    }

    if (importPreviewLoading) ImportPreviewLoadingDialog(onDismiss = ::cancelImportPreview)
    importPreviewEntries?.let { entries ->
        ImportPreviewDialog(
            entries = entries,
            onDismiss = ::cancelImportPreview,
            onConfirm = { tracks ->
                cancelImportPreview()
                onPersistTracks(tracks)
            }
        )
    }

    if (showImportMenu) {
        GlassSheet(onDismiss = { showImportMenu = false }) {
            LibrarySheetHeader("음악 가져오기", "기기의 오디오 파일이나 앨범 폴더를 보관함에 더합니다")
            LibrarySheetRow(
                icon = Icons.Filled.LibraryMusic,
                title = "음악 파일 추가",
                subtitle = "MP3 · FLAC · M4A 등 오디오 파일 여러 개",
                tint = accent
            ) { showImportMenu = false; audioPicker.launch(arrayOf("audio/*", "*/*")) }
            LibrarySheetRow(
                icon = Icons.Filled.Album,
                title = "앨범 폴더 한 번에 추가",
                subtitle = "폴더 안의 오디오 파일을 모두 불러옵니다",
                tint = secondary
            ) { showImportMenu = false; folderPicker.launch(null) }
            LibrarySheetRow(
                icon = Icons.Filled.Cloud,
                title = "컴퓨터에서 Wi-Fi로 가져오기",
                subtitle = "같은 Wi-Fi의 브라우저에서 음악 파일을 전송",
                tint = accent
            ) { showImportMenu = false; showWifiMusicUpload = true }
            LibrarySheetClose { showImportMenu = false }
        }
    }

    if (showWifiMusicUpload) {
        WifiMusicUploadSheet(
            onDismiss = { showWifiMusicUpload = false },
            onUploaded = { file ->
                onPersistTracks(listOf(LocalTrack(
                    uri = Uri.fromFile(file).toString(),
                    title = file.nameWithoutExtension,
                    mimeType = WifiMusicUploadServer.contentTypeFor(file.name),
                    fileName = file.name
                )))
            }
        )
    }

    if (showMoreMenu) {
        GlassSheet(onDismiss = { showMoreMenu = false }) {
            LibrarySheetHeader("보관함 도구", "플레이리스트 · 외부 가져오기 · 정리")
            LibrarySheetRow(
                icon = Icons.Filled.Shuffle,
                title = "스마트 믹스",
                subtitle = "자주 듣는 곡과 오래 쉬었던 곡을 함께 재생",
                tint = secondary
            ) { showMoreMenu = false; showSmartMix = true }
            LibrarySheetRow(
                icon = Icons.Filled.Alarm,
                title = "시간대 무드 큐",
                subtitle = "시간대별 태그를 우선하고 최근 들은 곡은 뒤로",
                tint = accent
            ) { showMoreMenu = false; showAutomaticMoodQueue = true }
            LibrarySheetRow(
                icon = Icons.Filled.QueueMusic,
                title = "청취 통계",
                subtitle = "일간·주간 기록과 자주 들은 곡·방송",
                tint = accent
            ) { showMoreMenu = false; showListeningStats = true }
            LibrarySheetRow(
                icon = Icons.Filled.LibraryMusic,
                title = "폴더별 탐색",
                subtitle = "폴더 구조를 따라가며 폴더 전체를 재생",
                tint = secondary
            ) { showMoreMenu = false; folderBrowserError = null; showFolderBrowser = true }
            LibrarySheetRow(
                icon = Icons.Filled.QueueMusic,
                title = "플레이리스트 선택",
                subtitle = "${data.playlists.size}개 목록 · 재생 · 공유 · 삭제",
                tint = accent
            ) { showMoreMenu = false; showPlaylistMenu = true }
            LibrarySheetRow(
                icon = Icons.Filled.Cloud,
                title = if (ftpServers.isEmpty()) "FTP 음악 서버" else "FTP 음악 서버 ${ftpServers.size}개",
                subtitle = "FTP/FTPS 서버의 음악을 찾아 재생",
                tint = secondary
            ) { showMoreMenu = false; onOpenFtp() }
            LibrarySheetRow(
                icon = Icons.Filled.Cloud,
                title = "SMB/NAS 음악",
                subtitle = "공유 폴더를 탐색하고 원본 음악을 스트리밍",
                tint = secondary
            ) { showMoreMenu = false; onOpenSmb() }
            LibrarySheetRow(
                icon = Icons.Filled.Send,
                title = "Telegram 음악 가져오기",
                subtitle = "Saved Messages에 보관한 음악을 추가",
                tint = accent
            ) { showMoreMenu = false; onOpenTelegram() }
            LibrarySheetRow(
                icon = Icons.Filled.QueueMusic,
                title = "M3U 재생목록",
                subtitle = "다른 앱의 재생목록 가져오기·내보내기",
                tint = secondary
            ) { showMoreMenu = false; showM3uTransfer = true }
            LibrarySheetRow(
                icon = Icons.Filled.Favorite,
                title = "무드 태그",
                subtitle = "곡마다 분위기를 붙여 모음으로 재생",
                tint = accent
            ) { showMoreMenu = false; showMoodTags = true }
            LibrarySheetRow(
                icon = Icons.Filled.CheckCircle,
                title = "중복·파일 접근 점검",
                subtitle = "같은 파일이 두 번 들어갔는지, 열 수 없는 곡이 있는지 확인",
                tint = secondary
            ) { showMoreMenu = false; showMaintenance = true }
            Text(
                "곡을 길게 누르면 선택 모드가 열려 플레이리스트에 담을 수 있어요.",
                color = muted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
            LibrarySheetClose { showMoreMenu = false }
        }
    }

    if (showMaintenance) {
        LibraryMaintenanceDialog(data = data, onRemove = onRemoveLibraryEntries, onDismiss = { showMaintenance = false })
    }

    if (showSmartMix) {
        SmartMixDialog(
            tracks = data.tracks,
            history = listeningHistory,
            nowMs = System.currentTimeMillis(),
            onPlayTracks = onPlayPlaylist,
            onDismiss = { showSmartMix = false }
        )
    }

    if (showAutomaticMoodQueue) {
        val now = queueNowMs
        val items = automaticQueue
        GlassSheet(onDismiss = { showAutomaticMoodQueue = false }) {
            val label = when (daypartAt(now)) {
                QueueDaypart.MORNING -> "아침"
                QueueDaypart.AFTERNOON -> "오후"
                QueueDaypart.NIGHT -> "밤"
            }
            LibrarySheetHeader("$label 무드 큐", "시간대와 태그를 비교하고 최근 24시간 들은 곡은 뒤로 배치합니다.")
            if (items.isEmpty()) {
                Text("내 음악을 추가하면 무드 큐를 만들 수 있어요.", color = muted, fontSize = 12.sp)
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items.take(8).forEachIndexed { index, item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.04f, strokeAlpha = 0.12f)
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                color = accent,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(22.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.track.title, color = text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.matchedTags.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "태그 없음",
                                    color = muted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (items.size > 8) {
                    Text("상위 8곡만 보여 줍니다 · 재생은 ${items.size}곡 전체", color = muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                }
                LibraryPrimaryAction(label = "${items.size}곡 재생", icon = Icons.Filled.PlayArrow) {
                    showAutomaticMoodQueue = false
                    onPlayPlaylist(items.map { it.track })
                }
            }
            LibrarySheetClose { showAutomaticMoodQueue = false }
        }
    }

    if (showListeningStats) {
        ListeningStatsDashboard(
            entries = listeningHistory,
            nowMillis = System.currentTimeMillis(),
            onDismiss = { showListeningStats = false }
        )
    }

    if (showFolderBrowser) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {
                showFolderBrowser = false
                folderBrowserError = null
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 22.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF0A0D16), Color(0xFF06070C), Color(0xFF0A1220))),
                        RoundedCornerShape(26.dp)
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
            ) {
                Column(Modifier.fillMaxSize()) {
                    folderBrowserError?.let { message ->
                        Text(message, color = Color(0xFFFF8E8E), fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    SafFolderPlaybackScreen(
                        modifier = Modifier.weight(1f),
                        onPlayTracks = { tracks ->
                            showFolderBrowser = false
                            folderBrowserError = null
                            onPlayPlaylist(tracks)
                        },
                        onError = { folderBrowserError = it }
                    )
                }
            }
        }
    }

    if (showMoodTags) {
        GlassSheet(onDismiss = { showMoodTags = false; moodTagRevision++ }) {
            LibrarySheetHeader("무드별 음악", "곡에 분위기 태그를 붙이고 태그별로 모아 들어요")
            TrackMoodTagsPanel(
                tracks = data.tracks,
                onPlayTracks = { tracks ->
                    showMoodTags = false
                    moodTagRevision++
                    onPlayPlaylist(tracks)
                },
                modifier = Modifier.heightIn(max = 320.dp)
            )
            LibrarySheetClose { showMoodTags = false; moodTagRevision++ }
        }
    }

    if (showM3uTransfer) {
        GlassSheet(onDismiss = { showM3uTransfer = false }) {
            LibrarySheetHeader("M3U 재생목록", "가져오기는 새 목록으로, 내보내기는 현재 목록으로 저장합니다")
            Text(
                "다른 기기의 파일 경로는 가져온 뒤 다시 선택해야 할 수 있습니다.",
                color = muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            M3uPlaylistTransferActions(tracksToExport = playlistTracks, onImported = { result ->
                onImportM3u(result)
                mode = LibraryMode.PLAYLISTS
                showM3uTransfer = false
            }, onError = onM3uError)
            LibrarySheetClose { showM3uTransfer = false }
        }
    }

    if (showPlaylistMenu) {
        GlassSheet(onDismiss = { showPlaylistMenu = false }) {
            LibrarySheetHeader("플레이리스트", "재생 · 셔플 · 공유 · 삭제")
            Column(Modifier.fillMaxWidth()) {
                data.playlists.forEach { item ->
                    val tracks = item.trackIds.mapNotNull { id -> data.tracks.firstOrNull { it.id == id } }
                    val isCurrent = item.id == playlist?.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .glass(
                                shape = RoundedCornerShape(16.dp),
                                tint = if (isCurrent) accent else Color.White,
                                tintAlpha = if (isCurrent) 0.12f else 0.04f,
                                strokeAlpha = if (isCurrent) 0.28f else 0.12f
                            )
                            .combinedClickable(
                                onClick = {
                                    currentPlaylistId = item.id
                                    onSelectPlaylist(item.id)
                                    mode = LibraryMode.PLAYLISTS
                                    activeAlbumKey = null
                                    showPlaylistMenu = false
                                },
                                onLongClick = { onSharePlaylist(item, tracks) }
                            )
                            .padding(start = 13.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name,
                                color = if (isCurrent) accent else text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${tracks.size}곡", color = muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { if (tracks.isNotEmpty()) onPlayPlaylist(tracks) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.PlayArrow, "${item.name} 재생", tint = if (tracks.isNotEmpty()) accent else muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { if (tracks.isNotEmpty()) onShufflePlaylist(tracks) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Shuffle, "${item.name} 셔플", tint = if (tracks.isNotEmpty()) secondary else muted, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { if (tracks.isNotEmpty()) onSharePlaylist(item, tracks) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Share, "${item.name} 공유", tint = muted, modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = { onDeletePlaylist(item); if (item.id == currentPlaylistId) showPlaylistMenu = false },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.Delete, "플레이리스트 삭제", tint = muted, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            LibraryPrimaryAction("새 플레이리스트 만들기", Icons.Filled.Add) { onCreatePlaylist() }
            LibrarySheetClose { showPlaylistMenu = false }
        }
    }

    if (showAddToPlaylist) {
        GlassSheet(onDismiss = { showAddToPlaylist = false }) {
            LibrarySheetHeader("선택한 곡을 담을 목록", "${selectedTrackIds.size}곡 · 여러 목록에 함께 담을 수 있어요")
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                data.playlists.forEach { target ->
                    val checked = target.id in chosenPlaylistIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { chosenPlaylistIds = if (checked) chosenPlaylistIds - target.id else chosenPlaylistIds + target.id }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { value -> chosenPlaylistIds = if (value) chosenPlaylistIds + target.id else chosenPlaylistIds - target.id },
                            colors = CheckboxDefaults.colors(checkedColor = accent, uncheckedColor = muted)
                        )
                        Column {
                            Text(target.name, color = text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${target.trackIds.size}곡", color = muted, fontSize = 10.sp)
                        }
                    }
                }
            }
            LibraryPrimaryAction(
                label = "선택한 목록에 담기",
                icon = Icons.Filled.PlaylistAdd,
                enabled = chosenPlaylistIds.isNotEmpty()
            ) {
                onAddToPlaylists(selectedTrackIds, chosenPlaylistIds)
                selectedTrackIds = emptySet()
                showAddToPlaylist = false
            }
            TextButton(onClick = onCreatePlaylist, modifier = Modifier.fillMaxWidth()) {
                Text("＋ 새 플레이리스트 만들기", color = SecondaryAccent, fontSize = 11.5.sp)
            }
            LibrarySheetClose { showAddToPlaylist = false }
        }
    }
}

/* ─────────────────────────── 공용 글래스 조각 ─────────────────────────── */

@Composable
private fun LibrarySheetHeader(title: String, subtitle: String) {
    Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
}

@Composable
private fun LibrarySheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .glass(shape = RoundedCornerShape(16.dp), tint = tint, tintAlpha = 0.06f, strokeAlpha = 0.16f)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LibrarySheetClose(onClose: () -> Unit) {
    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("닫기", color = Muted)
    }
}

@Composable
private fun LibraryPrimaryAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    val accent = Accent
    val secondary = SecondaryAccent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) Brush.linearGradient(listOf(accent.copy(alpha = 0.92f), secondary.copy(alpha = 0.92f)))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.03f)))
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.22f else 0.10f), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) Color(0xFF06070C) else Muted, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            color = if (enabled) Color(0xFF06070C) else Muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun LibraryMiniAction(label: String, icon: ImageVector, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .glass(shape = RoundedCornerShape(50), tint = tint, tintAlpha = if (enabled) 0.10f else 0.03f, strokeAlpha = if (enabled) 0.24f else 0.10f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) tint else Muted.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = if (enabled) TextPrimary else Muted.copy(alpha = 0.6f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun EmptyLibraryCard(message: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 5.dp)
            .glass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.05f, strokeAlpha = 0.16f)
            .padding(18.dp)
    ) {
        Text("아직 표시할 곡이 없습니다", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(message, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp), lineHeight = 18.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGroupRow(group: AlbumGroup, onOpen: () -> Unit, onPlay: () -> Unit, onShuffle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.05f, strokeAlpha = 0.14f)
            .combinedClickable(onClick = onOpen, onLongClick = onShuffle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LibraryArtwork(group.tracks.first(), Modifier.size(52.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(group.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${group.artist} · ${group.tracks.size}곡", color = Muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.PlayArrow, "앨범 재생", tint = Accent, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onShuffle, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Shuffle, "앨범 셔플", tint = SecondaryAccent, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryExperienceTrackRow(
    index: Int,
    track: LocalTrack,
    selected: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenPlayer: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = Accent
    val ext = track.fileName.substringAfterLast('.', "").uppercase().ifBlank { track.mimeType?.substringAfter('/')?.uppercase().orEmpty() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected -> accent.copy(alpha = 0.16f)
                    isCurrent -> Color.White.copy(alpha = 0.06f)
                    else -> Color.Transparent
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(Icons.Filled.CheckCircle, null, tint = accent, modifier = Modifier.size(20.dp).padding(end = 2.dp))
        } else {
            Text(
                (index + 1).toString().padStart(2, '0'),
                color = if (isCurrent) accent else Muted.copy(alpha = 0.62f),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(24.dp)
            )
        }
        Box(Modifier.combinedClickable(onClick = onOpenPlayer, onLongClick = onLongClick)) {
            LibraryArtwork(track, Modifier.size(42.dp), isCurrent)
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isCurrent) accent else TextPrimary,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(track.artist, track.album.takeIf(String::isNotBlank), ext.takeIf(String::isNotBlank)).filterNotNull().joinToString(" · "),
                color = Muted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canRemove) IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Filled.Delete, "플레이리스트에서 제거", tint = Muted, modifier = Modifier.size(16.dp))
        } else if (isCurrent && isPlaying) {
            Icon(Icons.Filled.CheckCircle, "재생 중", tint = accent, modifier = Modifier.size(17.dp).padding(end = 2.dp))
        }
    }
}

@Composable
private fun LibraryArtwork(track: LocalTrack, modifier: Modifier = Modifier, isCurrent: Boolean = false) {
    val context = LocalContext.current
    var bytes by remember(track.id, track.uri) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(track.id, track.uri) {
        bytes = withContext(Dispatchers.IO) { runCatching { ArtworkLoader.load(context, Uri.parse(track.uri)) }.getOrNull() }
    }
    val bitmap = remember(bytes) {
        bytes?.let { value -> runCatching { android.graphics.BitmapFactory.decodeByteArray(value, 0, value.size)?.asImageBitmap() }.getOrNull() }
    }
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF28213B), Color(0xFF0A1E28))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Filled.LibraryMusic, null, tint = Color.White.copy(alpha = 0.50f), modifier = Modifier.size(21.dp))
        if (isCurrent) Box(Modifier.align(Alignment.BottomEnd).padding(3.dp).size(7.dp).clip(CircleShape).background(Accent))
    }
}
