package com.nuwa.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.media.ToneEqualizerController
import com.nuwa.carlauncher.media.TonePreset

/** The main action of the home screen: one tap plays, a visible button changes the app. */
@Composable
fun YoutubeHero(
    app: InstalledApp?,
    appRepository: AppRepository,
    height: Dp,
    onOpen: () -> Unit,
    onChoose: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val tint = remember { Brush.linearGradient(listOf(Color(0xE6FF453A), Color(0xB3D6204E))) }
    PressableScale(onClick = onOpen, onLongClick = onChoose, shape = shape, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(height).background(tint).border(1.dp, GlassRim, shape).padding(start = 18.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (app != null) {
                AppIconView(app.componentKey, appRepository, height * 0.62f, RoundedCornerShape(16.dp))
            } else {
                Box(
                    Modifier.size(height * 0.62f).clip(RoundedCornerShape(16.dp)).background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CarIcons.Play, null, tint = Color(0xFFE5303F), modifier = Modifier.size(height * 0.4f))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "YouTube ไม่มีโฆษณา", color = Color.White, fontSize = 21.sp, lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (app != null) "แตะเพื่อเปิด ${app.label}" else "แตะเพื่อติดตั้ง Pure Tuber หรือเลือกแอป",
                    color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 20.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (app != null) {
                PressableScale(onClick = onChoose, shape = CircleShape) {
                    Box(
                        Modifier.height(48.dp).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("เปลี่ยนแอป", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Volume and tone in one place, so changing the sound never needs a second screen. */
@Composable
fun SoundCard(
    volumePercent: Int?,
    isMuted: Boolean,
    volumeViaMcu: Boolean,
    tone: ToneEqualizerController,
    isCompact: Boolean,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onOpenEq: () -> Unit
) {
    val button = if (isCompact) 48.dp else 54.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(30.dp))
            .padding(if (isCompact) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundGlassButton(
                if (isMuted) CarIcons.VolumeOff else CarIcons.VolumeUp,
                if (isMuted) "เปิดเสียง" else "ปิดเสียง", button, onToggleMute, active = isMuted
            )
            RoundGlassButton(null, "ลดเสียง", button, onVolumeDown, symbol = "−")
            if (volumeViaMcu) {
                Text(
                    volumePercent?.let { "ระดับเสียงของจอ $it%" } ?: "ปรับเสียงผ่านชิปของจอ",
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            } else {
                IosSlider(
                    fraction = (volumePercent ?: 0) / 100f,
                    description = "ระดับเสียง",
                    label = if (isMuted) "ปิดเสียงอยู่" else "$volumePercent%",
                    height = button,
                    onChange = onSetVolume,
                    modifier = Modifier.weight(1f)
                )
            }
            RoundGlassButton(null, "เพิ่มเสียง", button, onVolumeUp, symbol = "+")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TonePreset.entries.forEach { preset ->
                IosChip(preset.shortLabel, tone.selectedPreset == preset, { tone.apply(preset) }, Modifier.weight(1f))
            }
            IosChip(
                if (tone.selectedPreset == null) tone.activeLabel ?: "EQ 13 แบนด์" else "EQ 13 แบนด์",
                selected = tone.selectedPreset == null && tone.activeLabel != null,
                onClick = onOpenEq,
                modifier = Modifier.weight(1.25f)
            )
        }
        if (tone.failed) {
            Text(
                "จอนี้ไม่ให้แอปปรับโทนเสียง แตะ EQ 13 แบนด์ เพื่อเปิด EQ ของเครื่องแทน",
                color = DashboardColors.WarningCoral, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1
            )
        }
    }
}

@Composable
internal fun IosChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PressableScale(onClick = onClick, shape = CircleShape, modifier = modifier) {
        Box(
            Modifier.fillMaxWidth().height(44.dp)
                .background(if (selected) Color.White else Color.White.copy(alpha = 0.11f))
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label, color = if (selected) Color(0xFF111318) else Color.White, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoundGlassButton(
    icon: ImageVector?,
    description: String,
    size: Dp,
    onClick: () -> Unit,
    symbol: String? = null,
    active: Boolean = false
) {
    PressableScale(onClick = onClick, shape = CircleShape) {
        Box(
            Modifier.size(size)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.12f))
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(icon, null, tint = if (active) Color(0xFFE5303F) else Color.White, modifier = Modifier.size(24.dp))
            } else if (symbol != null) {
                Text(symbol, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/**
 * Thick iOS-style slider. It moves relative to the finger instead of jumping to it, so a stray
 * tap in a moving car can never send the volume to maximum.
 */
@Composable
internal fun IosSlider(
    fraction: Float,
    description: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    height: Dp = 44.dp,
    onFinished: () -> Unit = {}
) {
    val current by rememberUpdatedState(fraction.coerceIn(0f, 1f))
    val change by rememberUpdatedState(onChange)
    val finished by rememberUpdatedState(onFinished)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); finished(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var value = current
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        ?: return@awaitEachGesture
                    horizontalDrag(slop.id) {
                        value = (value + it.positionChange().x / size.width).coerceIn(0f, 1f)
                        it.consume()
                        change(value)
                    }
                    finished()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color.White.copy(alpha = 0.12f))
            drawRect(Color.White.copy(alpha = 0.42f), size = Size(size.width * current, size.height))
        }
        if (label != null) {
            Text(
                label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, modifier = Modifier.padding(start = 20.dp)
            )
        }
    }
}

@Immutable
data class DockItem(val label: String, val icon: ImageVector, val enabled: Boolean = true, val active: Boolean = false, val onLongClick: (() -> Unit)? = null, val onClick: () -> Unit)

/** One floating glass bar for everything that is not used on every trip. */
@Composable
fun HomeDock(items: List<DockItem>, height: Dp) {
    Row(
        modifier = Modifier.fillMaxWidth().height(height)
            .liquidGlass(shape = RoundedCornerShape(28.dp))
            .padding(horizontal = 8.dp)
    ) {
        items.forEach { item ->
            PressableScale(
                onClick = item.onClick,
                onLongClick = item.onLongClick,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                val color = when {
                    item.active -> DashboardColors.AccentGold
                    item.enabled -> Color.White
                    else -> Color.White.copy(alpha = 0.45f)
                }
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                ) {
                    Icon(item.icon, null, tint = color, modifier = Modifier.size(24.dp))
                    Text(item.label, color = color, fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
