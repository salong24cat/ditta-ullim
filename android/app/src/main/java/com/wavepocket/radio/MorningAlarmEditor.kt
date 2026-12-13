package com.wavepocket.radio

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MorningAlarmCreationSheet(
    stations: List<Station>,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSave: (MorningAlarm) -> Unit
) {
    val context = LocalContext.current
    val initialTime = remember { Calendar.getInstance() }
    val timeState = rememberTimePickerState(
        initialHour = initialTime.get(Calendar.HOUR_OF_DAY),
        initialMinute = initialTime.get(Calendar.MINUTE),
        is24Hour = DateFormat.is24HourFormat(context)
    )
    var source by remember(stations, playlists) {
        mutableStateOf(if (stations.isNotEmpty()) MorningAlarmSource.RADIO else MorningAlarmSource.PLAYLIST)
    }
    var selectedStationId by remember(stations) { mutableStateOf(stations.firstOrNull()?.id) }
    var selectedPlaylistId by remember(playlists) { mutableStateOf(playlists.firstOrNull()?.id) }
    var fadeSeconds by remember { mutableStateOf(30) }
    val selectedSource = when (source) {
        MorningAlarmSource.RADIO -> stations.firstOrNull { it.id == selectedStationId }
            ?.let { it.id to it.name }
        MorningAlarmSource.PLAYLIST -> playlists.firstOrNull { it.id == selectedPlaylistId }
            ?.let { it.id to it.name }
    }

    GlassSheet(onDismiss = onDismiss) {
        Text("기상 알람", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("재생 항목과 시각, 페이드인을 한 번에 설정합니다.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))

        SheetSectionLabel("재생 항목")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill(
                onClick = { if (stations.isNotEmpty()) source = MorningAlarmSource.RADIO },
                emphasized = source == MorningAlarmSource.RADIO,
                modifier = Modifier.weight(1f)
            ) { Text("라디오", color = if (source == MorningAlarmSource.RADIO) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            GlassPill(
                onClick = { if (playlists.isNotEmpty()) source = MorningAlarmSource.PLAYLIST },
                emphasized = source == MorningAlarmSource.PLAYLIST,
                modifier = Modifier.weight(1f)
            ) { Text("플레이리스트", color = if (source == MorningAlarmSource.PLAYLIST) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
        Column(
            Modifier.fillMaxWidth().heightIn(max = 168.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (source) {
                MorningAlarmSource.RADIO -> stations.forEach { station ->
                    AlarmSourceRow(
                        title = station.name,
                        subtitle = "권리 확인된 HTTP(S) 라디오",
                        selected = selectedStationId == station.id,
                        onClick = { selectedStationId = station.id }
                    )
                }
                MorningAlarmSource.PLAYLIST -> playlists.forEach { playlist ->
                    AlarmSourceRow(
                        title = playlist.name,
                        subtitle = "현재 출력에서 재생 가능한 곡 포함",
                        selected = selectedPlaylistId == playlist.id,
                        onClick = { selectedPlaylistId = playlist.id }
                    )
                }
            }
        }

        SheetSectionLabel("기상 시각")
        Row(
            Modifier.fillMaxWidth()
                .glass(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), tint = Accent, tintAlpha = 0.07f, strokeAlpha = 0.18f)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimeInput(state = timeState, modifier = Modifier.fillMaxWidth())
        }

        SheetSectionLabel("페이드인")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf(0, 15, 30, 60, 120).forEach { seconds ->
                GlassPill(onClick = { fadeSeconds = seconds }, emphasized = fadeSeconds == seconds) {
                    Text(
                        if (seconds == 0) "없음" else "${seconds}초",
                        color = if (fadeSeconds == seconds) Color.White else TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Text("Cast 출력에서는 페이드인이 적용되지 않을 수 있습니다. FTP 곡은 기상 알람에서 지원하지 않습니다.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassPill(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("취소", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            GlassPill(
                onClick = {
                    val selected = selectedSource ?: return@GlassPill
                    val at = nextMorningAlarmOccurrence(timeState.hour, timeState.minute, System.currentTimeMillis())
                    onSave(
                        MorningAlarm(
                            atMillis = at,
                            source = source,
                            sourceId = selected.first,
                            sourceName = selected.second,
                            fadeInSeconds = fadeSeconds
                        )
                    )
                },
                modifier = Modifier.weight(1f),
                emphasized = true
            ) {
                Text("알람 저장", color = Color(0xFF06070C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AlarmSourceRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .glass(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp),
                tint = if (selected) Accent else Color.White,
                tintAlpha = if (selected) 0.10f else 0.035f,
                strokeAlpha = if (selected) 0.24f else 0.12f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = Modifier.size(42.dp),
            colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Muted)
        )
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
