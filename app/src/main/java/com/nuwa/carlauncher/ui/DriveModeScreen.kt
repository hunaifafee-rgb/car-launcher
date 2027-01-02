package com.nuwa.carlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Only what is needed while moving: speed, map, music and volume, all with very large targets. */
@Composable
fun DriveModeScreen(
    state: LauncherUiState,
    speedProvider: () -> Int? = { state.speedKmh },
    clockProvider: () -> ClockUiState = { ClockUiState(state.clockText, state.dateText) },
    mediaProvider: () -> com.nuwa.carlauncher.media.MediaUiState = { state.media },
    volumeProvider: () -> VolumeUiState = { VolumeUiState(state.volumePercent, state.isMuted, state.volumeViaMcu, state.volumeForcedToMcu) },
    onOpenMap: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeToggleMute: () -> Unit,
    onVolumeUp: () -> Unit,
    onExit: () -> Unit
) {
    val gap = 16.dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9080B16))
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.weight(0.46f).fillMaxHeight()) {
            val clock = clockProvider(); Text(clock.clockText, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                SpeedGauge(
                    speedKmh = speedProvider(),
                    speedAlertLimitKmh = state.speedAlertLimitKmh,
                    diameter = minOf(maxWidth, maxHeight)
                )
            }
        }
        Column(
            modifier = Modifier.weight(0.54f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            DriveButton(
                onClick = onExit,
                icon = CarIcons.Close,
                label = "กลับหน้าปกติ",
                iconSize = 22.dp,
                modifier = Modifier.fillMaxWidth().height(60.dp)
            )
            DriveButton(
                onClick = onOpenMap,
                icon = CarIcons.Navigation,
                label = "เปิดแผนที่",
                primary = true,
                labelSp = 30,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            val media = mediaProvider()
            if (media.title.isNotBlank()) {
                Text(
                    media.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val cell = Modifier.weight(1f).fillMaxHeight()
                DriveButton(onMediaPrev, CarIcons.SkipPrevious, description = "เพลงก่อนหน้า", modifier = cell)
                DriveButton(
                    onMediaPlayPause,
                    if (media.isPlaying) CarIcons.Pause else CarIcons.Play,
                    description = if (media.isPlaying) "พักเพลง" else "เล่นเพลง",
                    modifier = cell
                )
                DriveButton(onMediaNext, CarIcons.SkipNext, description = "เพลงถัดไป", modifier = cell)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val cell = Modifier.weight(1f).fillMaxHeight()
                DriveButton(onVolumeDown, icon = null, label = "−", description = "ลดเสียง", labelSp = 46, modifier = cell)
                val vol = volumeProvider()
                DriveButton(
                    onVolumeToggleMute,
                    if (vol.isMuted) CarIcons.VolumeOff else CarIcons.VolumeUp,
                    label = if (vol.isMuted) "ปิดเสียง" else vol.volumePercent?.let { "$it%" },
                    description = "ปิด/เปิดเสียง",
                    iconSize = 30.dp,
                    modifier = cell
                )
                DriveButton(onVolumeUp, icon = null, label = "+", description = "เพิ่มเสียง", labelSp = 46, modifier = cell)
            }
        }
    }
}

@Composable
private fun DriveButton(
    onClick: () -> Unit,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    label: String? = null,
    description: String? = label,
    primary: Boolean = false,
    iconSize: Dp = 60.dp,
    labelSp: Int = 20
) {
    val shape = RoundedCornerShape(26.dp)
    PressableScale(onClick = onClick, shape = shape, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (primary) Brush.horizontalGradient(listOf(DashboardColors.Accent, DashboardColors.AccentEnd))
                    else SolidColor(Color(0x24FFFFFF))
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            if (icon != null) Icon(icon, description, tint = Color.White, modifier = Modifier.size(iconSize))
            if (label != null) {
                Text(label, color = Color.White, fontSize = labelSp.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** Small pill used on the speed card. */
@Composable
internal fun CardPill(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PressableScale(onClick = onClick, shape = CircleShape, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).background(Color(0x33FFFFFF)).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}
