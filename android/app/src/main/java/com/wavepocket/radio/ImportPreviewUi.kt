package com.wavepocket.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ImportWarning = Color(0xFFFF8A8A)
private val ImportCaution = Color(0xFFFFD080)
private val ImportInfo = Color(0xFF9CC8FF)

/** Small glass badge that turns a status word into something scannable at a glance. */
@Composable
private fun ImportTag(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
internal fun ImportPreviewDialog(
    entries: List<ImportPreviewEntry>,
    onDismiss: () -> Unit,
    onConfirm: (List<LocalTrack>) -> Unit
) {
    var selectedKeys by remember(entries) {
        mutableStateOf(entries.filter(ImportPreviewEntry::initiallySelected).map(ImportPreviewEntry::key).toSet())
    }
    val importableEntries = entries.filter { it.track != null && !it.isZeroByte }
    val selectedTracks = entries.filter { it.key in selectedKeys }.mapNotNull(ImportPreviewEntry::track)
    val duplicateCount = entries.count { it.isDuplicateSuspect }
    val zeroByteCount = entries.count { it.isZeroByte }
    val unreadableCount = entries.count { it.track == null && !it.isZeroByte }
    val unknownSizeCount = entries.count { it.sizeBytes == null }
    val issueSummary = buildList {
        if (duplicateCount > 0) add("중복 의심 ${duplicateCount}곡")
        if (zeroByteCount > 0) add("빈 파일 ${zeroByteCount}개")
        if (unreadableCount > 0) add("읽지 못함 ${unreadableCount}곡")
        if (unknownSizeCount > 0) add("크기 확인 불가 ${unknownSizeCount}곡")
    }.joinToString(" · ")
    // 작은 화면에서도 다이얼로그가 화면을 넘지 않도록 목록 높이를 화면 높이에 맞춥니다.
    val maxListHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.40f).coerceIn(150.dp, 380.dp)
    val accent = Accent
    val muted = Muted
    val textColor = TextPrimary
    val allSelected = importableEntries.isNotEmpty() && importableEntries.all { it.key in selectedKeys }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = {
            Column {
                Text("가져오기 미리보기", color = textColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    "추가하기 전에 파일 이름과 크기를 확인합니다",
                    color = muted,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${selectedTracks.size}곡 선택 · 추가 가능 ${importableEntries.size}곡",
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (importableEntries.isNotEmpty()) {
                        Box(
                            Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accent.copy(alpha = 0.10f))
                                .clickable(role = Role.Button) {
                                    selectedKeys = if (allSelected) emptySet() else importableEntries.map(ImportPreviewEntry::key).toSet()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (allSelected) "전체 해제" else "전체 선택",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (issueSummary.isNotEmpty()) {
                    Text(
                        "확인 필요: $issueSummary",
                        color = ImportCaution,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp
                    )
                }
                if (entries.isEmpty()) {
                    Text("오디오 파일이 없거나 폴더를 읽지 못했습니다.", color = muted, fontSize = 12.sp)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = maxListHeight),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(entries, key = ImportPreviewEntry::key) { entry ->
                        val enabled = entry.track != null && !entry.isZeroByte
                        val checked = entry.key in selectedKeys
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (checked) accent.copy(alpha = 0.08f)
                                    else Color.White.copy(alpha = 0.03f)
                                )
                                .semantics(mergeDescendants = true) {}
                                .toggleable(
                                    value = checked,
                                    enabled = enabled,
                                    role = Role.Checkbox,
                                    onValueChange = { next ->
                                        selectedKeys = if (next) selectedKeys + entry.key else selectedKeys - entry.key
                                    }
                                )
                                .padding(start = 2.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                enabled = enabled,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accent,
                                    uncheckedColor = muted,
                                    checkmarkColor = Color(0xFF06110D),
                                    disabledCheckedColor = accent.copy(alpha = 0.35f),
                                    disabledUncheckedColor = muted.copy(alpha = 0.38f)
                                )
                            )
                            Column(Modifier.weight(1f).padding(start = 2.dp)) {
                                Text(
                                    entry.displayName,
                                    color = if (enabled) textColor else muted,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        entry.sizeBytes?.let(::formatImportSize) ?: "크기 확인 불가",
                                        color = if (entry.sizeBytes == null) ImportInfo else muted,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                    if (entry.isDuplicateSuspect) ImportTag("중복 의심", ImportCaution)
                                    if (entry.isZeroByte) ImportTag("빈 파일 · 추가 불가", ImportWarning)
                                    if (entry.track == null && !entry.isZeroByte) ImportTag("정보를 읽지 못함", ImportWarning)
                                }
                            }
                        }
                    }
                }
                Text(
                    "중복 의심은 파일 이름과 크기가 모두 같을 때만 표시하며 기본 선택이 해제됩니다. 해시는 확인하지 않으며, 같은 이름·제목·아티스트의 파일은 기존 곡에 다시 연결될 수 있습니다.",
                    color = muted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            TextButton(enabled = selectedTracks.isNotEmpty(), onClick = { onConfirm(selectedTracks) }) {
                Text(
                    "선택 항목 추가 (${selectedTracks.size})",
                    color = if (selectedTracks.isNotEmpty()) accent else muted.copy(alpha = 0.45f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = muted, fontSize = 13.sp)
            }
        }
    )
}

@Composable
internal fun ImportPreviewLoadingDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassDialogBase,
        shape = GlassDialogShape,
        modifier = glassDialogModifier(),
        title = { Text("가져오기 준비", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                Text(
                    "파일 이름과 크기를 확인하고 있습니다.",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = Muted, fontSize = 13.sp)
            }
        }
    )
}
