package com.wavepocket.radio

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MaintenanceDanger = Color(0xFFFF8A80)

private data class MaintenanceInspection(
    val duplicates: List<DuplicateTrackGroup>,
    val checks: List<TrackUriCheck>
)

/** Inspect library URIs and allow explicitly selected records to be removed from the library only. */
@Composable
fun LibraryMaintenanceDialog(
    data: AppData,
    onRemove: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    var inspection by remember(data.tracks) { mutableStateOf<MaintenanceInspection?>(null) }
    var selectedIds by remember(data.tracks) { mutableStateOf(emptySet<String>()) }
    var showConfirmation by remember { mutableStateOf(false) }
    var inspectionFailed by remember(data.tracks) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(data.tracks) {
        inspection = null
        inspectionFailed = false
        selectedIds = emptySet()
        val result = withContext(Dispatchers.IO) {
            runCatching {
                MaintenanceInspection(
                    duplicates = LibraryMaintenance.findDuplicateTracks(data.tracks),
                    checks = LibraryMaintenance.checkUris(context, data.tracks)
                )
            }
        }
        result.onSuccess { inspection = it }.onFailure { inspectionFailed = true }
    }

    GlassSheet(onDismiss = onDismiss) {
        Text("라이브러리 점검", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            "URI 중복과 파일 접근 상태를 확인합니다. 원본 오디오 파일은 삭제되지 않습니다.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 3.dp, bottom = 10.dp)
        )
        when {
            inspection == null && !inspectionFailed -> Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(color = SecondaryAccent, modifier = Modifier.size(22.dp).padding(end = 0.dp))
                Spacer(Modifier.width(12.dp))
                Text("라이브러리 확인 중…", color = Muted, fontSize = 12.sp)
            }
            inspectionFailed -> Text(
                "점검 중 오류가 발생했습니다. 다시 열어 재시도해 주세요.",
                color = MaintenanceDanger,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            else -> {
                val result = inspection!!
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item { MaintenanceSectionTitle("URI 중복", "동일한 원본 URI 기준 · 자동 선택/삭제 안 함") }
                    if (result.duplicates.isEmpty()) {
                        item { MaintenanceEmpty("중복 URI가 없습니다.") }
                    } else result.duplicates.forEachIndexed { index, group ->
                        item {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .glass(shape = RoundedCornerShape(14.dp), tintAlpha = 0.04f, strokeAlpha = 0.14f)
                                    .padding(10.dp)
                            ) {
                                Text("중복 묶음 ${index + 1} · ${group.tracks.size}개", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(group.key, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                group.tracks.forEach { track ->
                                    MaintenanceTrackRow(track.title, track.uri, checked = track.id in selectedIds, selectable = true) {
                                        selectedIds = if (track.id in selectedIds) selectedIds - track.id else selectedIds + track.id
                                    }
                                }
                            }
                        }
                    }

                    val groups = listOf(
                        Triple("접근 권한 필요", result.checks.filter { it.health == TrackUriHealth.PERMISSION_REQUIRED }, true),
                        Triple("파일 없음", result.checks.filter { it.health == TrackUriHealth.MISSING_FILE || it.health == TrackUriHealth.MISSING_CONTENT }, true),
                        Triple("원격 미확인", result.checks.filter { it.health == TrackUriHealth.NETWORK_UNCHECKED }, false),
                        Triple("기타", result.checks.filter { it.health == TrackUriHealth.UNVERIFIABLE || it.health == TrackUriHealth.CHECK_FAILED }, true)
                    )
                    groups.forEach { (label, entries, selectable) ->
                        item { MaintenanceSectionTitle(label, "${entries.size}개${if (!selectable) " · 삭제 후보 아님" else ""}") }
                        if (entries.isEmpty()) item { MaintenanceEmpty("해당 항목이 없습니다.") }
                        else items(entries, key = { "${label}:${it.track.id}" }) { check ->
                            MaintenanceTrackRow(
                                title = check.track.title,
                                uri = check.track.uri,
                                checked = selectable && check.track.id in selectedIds,
                                selectable = selectable,
                                detail = check.detail ?: check.health.name,
                                onToggle = {
                                    selectedIds = if (check.track.id in selectedIds) selectedIds - check.track.id else selectedIds + check.track.id
                                }
                            )
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDismiss) { Text("닫기", color = Muted) }
            Spacer(Modifier.weight(1f))
            val actionable = inspection != null && selectedIds.isNotEmpty()
            Row(
                Modifier
                    .glass(
                        shape = RoundedCornerShape(14.dp),
                        tint = if (actionable) MaintenanceDanger else Color.White,
                        tintAlpha = if (actionable) 0.12f else 0.04f,
                        strokeAlpha = if (actionable) 0.28f else 0.10f
                    )
                    .clickable(enabled = actionable) { showConfirmation = true }
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = null,
                    tint = if (actionable) MaintenanceDanger else Muted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "선택 항목 제거 (${selectedIds.size})",
                    color = if (actionable) MaintenanceDanger else Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }

    if (showConfirmation) {
        GlassSheet(onDismiss = { showConfirmation = false }) {
            Text("라이브러리에서 제거할까요?", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "직접 선택한 ${selectedIds.size}개 항목만 라이브러리와 해당 재생목록에서 제외합니다. 원본 오디오 파일은 기기나 원격 저장소에서 삭제되지 않습니다.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { showConfirmation = false }, modifier = Modifier.weight(1f)) {
                    Text("취소", color = Muted)
                }
                Row(
                    Modifier
                        .weight(1f)
                        .glass(shape = RoundedCornerShape(14.dp), tint = MaintenanceDanger, tintAlpha = 0.14f, strokeAlpha = 0.30f)
                        .clickable {
                            val explicitSelection = selectedIds.toSet()
                            showConfirmation = false
                            onRemove(explicitSelection)
                            onDismiss()
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaintenanceDanger, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("선택 항목 제거", color = MaintenanceDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MaintenanceSectionTitle(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(subtitle, color = Muted, fontSize = 10.5.sp)
    }
}

@Composable
private fun MaintenanceEmpty(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
}

@Composable
private fun MaintenanceTrackRow(
    title: String,
    uri: String,
    checked: Boolean,
    selectable: Boolean,
    detail: String? = null,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectable) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = Accent, uncheckedColor = Muted)
            )
        }
        Column(Modifier.weight(1f).padding(vertical = 3.dp)) {
            Text(title, color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(uri, color = Muted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrBlank()) Text(detail, color = Muted, fontSize = 9.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!selectable) Text("원격 주소는 오프라인 상태일 수 있어 삭제 후보로 취급하지 않습니다.", color = SecondaryAccent, fontSize = 9.5.sp)
        }
    }
}
