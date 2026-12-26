package com.nuwa.carlauncher.ui

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.HideSuggestion
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.WhatsNew
import kotlin.math.roundToInt

/**
 * Sunset Glass "What's New" popup shown automatically once per version update,
 * and reopenable anytime from the App Drawer version pill.
 */
@Composable
fun WhatsNewDialog(
    onDismiss: () -> Unit
) {
    val release = WhatsNew.CURRENT_RELEASE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF5191B2C))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = release.titleThai,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .background(Color(0x44F57E26), CircleShape)
                        .border(1.dp, Color(0xFFF5A352), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "v${release.versionName}",
                        color = Color(0xFFFFD3A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                release.highlights.forEach { bullet ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .background(Color(0xFFF59A4B), CircleShape)
                        )
                        Text(
                            text = bullet,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                SquishClickable(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .background(Color(0xFFF58A38), CircleShape)
                        .padding(horizontal = 26.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "รับทราบ",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Compact Audio / EQ sheet: live Media Volume slider + Mute toggle (no background service)
 * + direct launch buttons for every detected head-unit EQ / DSP app.
 * Safely guards against SecurityException (DND policy) and zero/invalid maxVolume.
 */
@Composable
fun AudioEqDialog(
    eqApps: List<InstalledApp>,
    appRepository: AppRepository,
    onLaunchApp: (String) -> Unit,
    onOpenSystemEq: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    toneController: com.nuwa.carlauncher.media.ToneEqualizerController,
    onVolumeChanged: () -> Unit = {}
) {
    androidx.activity.compose.BackHandler { onDismiss() }
    val context = LocalContext.current
    val audioManager = remember {
        runCatching {
            context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
    }
    val rawMax = remember(audioManager) {
        runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0 }.getOrDefault(0)
    }
    val volumeSupported = audioManager != null && rawMax > 0
    val maxVolume = rawMax.coerceAtLeast(1)

    var currentVolume by remember(audioManager, maxVolume) {
        val initial = runCatching {
            audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        }.getOrDefault(0).coerceIn(0, maxVolume)
        mutableIntStateOf(initial)
    }
    var lastNonZeroVolume by remember(maxVolume) {
        mutableIntStateOf(if (currentVolume > 0) currentVolume else (maxVolume / 3).coerceAtLeast(1))
    }
    var warnedBlocked by remember { mutableStateOf(false) }

    fun applyVolume(target: Int) {
        if (!volumeSupported) return
        val clamped = target.coerceIn(0, maxVolume)
        val ok = runCatching {
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
            true
        }.getOrDefault(false)
        if (ok) {
            currentVolume = clamped
            if (clamped > 0) lastNonZeroVolume = clamped
            onVolumeChanged()
        } else if (!warnedBlocked) {
            warnedBlocked = true
            Toast.makeText(
                context,
                "อุปกรณ์ไม่อนุญาตปรับเสียงจากแอปนี้",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    androidx.compose.runtime.LaunchedEffect(audioManager) {
        while (true) {
            kotlinx.coroutines.delay(700L)
            if (volumeSupported) {
                runCatching {
                    val actual = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: currentVolume
                    currentVolume = actual.coerceIn(0, maxVolume)
                    if (currentVolume > 0) lastNonZeroVolume = currentVolume
                }
            }
        }
    }

    val volumePct = if (volumeSupported) {
        ((currentVolume.toFloat() / maxVolume.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val isMuted = currentVolume == 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .heightIn(max = 540.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF5191B2C))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ปรับโทนเสียง / EQ",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when {
                        !volumeSupported -> "ไม่รองรับแถบเสียง"
                        isMuted -> "ปิดเสียงอยู่"
                        else -> "$volumePct%"
                    },
                    color = if (isMuted) Color(0xFFFF9E80) else Color(0xFFFFD3A5),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (volumeSupported) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SquishClickable(
                            onClick = { applyVolume(currentVolume - 1) },
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "−", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Slider(
                            value = currentVolume.toFloat(),
                            onValueChange = { applyVolume(it.roundToInt()) },
                            valueRange = 0f..maxVolume.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFFFB067),
                                activeTrackColor = Color(0xFFF58A38),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        SquishClickable(
                            onClick = { applyVolume(currentVolume + 1) },
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SquishClickable(
                            onClick = {
                                if (isMuted) {
                                    applyVolume(lastNonZeroVolume.coerceIn(1, maxVolume))
                                } else {
                                    applyVolume(0)
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .background(
                                    if (isMuted) Color(0x55E55353) else Color.White.copy(alpha = 0.14f),
                                    CircleShape
                                )
                                .border(
                                    1.dp,
                                    if (isMuted) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.26f),
                                    CircleShape
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted) CarIcons.VolumeOff else CarIcons.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isMuted) "เปิดเสียง" else "ปิดเสียง (Mute)",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "โทนเสียงสำเร็จรูป",
                    color = Color(0xFFFFCA8A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.nuwa.carlauncher.media.TonePreset.entries.forEach { preset ->
                        SheetButton(
                            text = preset.labelThai,
                            onClick = { toneController.apply(preset) },
                            modifier = Modifier.weight(1f),
                            selected = toneController.selectedPreset == preset
                        )
                    }
                }
                Text(
                    text = toneController.statusThai,
                    color = if (toneController.failed) Color(0xFFFFB4A8) else Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Text(
                    text = if (eqApps.isNotEmpty()) {
                        "แอปปรับเสียง / EQ ในเครื่อง (คุม DSP ลำโพงรถโดยตรง)"
                    } else {
                        "ปรับแต่งเสียง / อีควอไลเซอร์"
                    },
                    color = Color(0xFFFFCA8A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                if (eqApps.isNotEmpty()) {
                    eqApps.forEach { eqApp ->
                        SquishClickable(
                            onClick = {
                                toneController.release()
                                onLaunchApp(eqApp.componentKey)
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFF4A3928), Color(0xFF302B35))),
                                    RoundedCornerShape(18.dp)
                                )
                                .border(1.dp, Color(0x66F4C15D), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconView(
                                    packageName = eqApp.componentKey,
                                    appRepository = appRepository,
                                    size = 38.dp,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = eqApp.label,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "แตะเพื่อเปิดระบบปรับเสียงของจอรถ",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "ไม่พบแอป DSP ในเครื่อง ใช้แผงเสียงของระบบหรือติดตั้ง Equalizer314 ได้",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetButton(
                        text = "แผง EQ ของระบบ",
                        onClick = {
                            toneController.release()
                            onOpenSystemEq()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SheetButton(
                        text = "Equalizer314 บน GitHub",
                        onClick = { onOpenUrl(SmartShortcuts.EQUALIZER314_URL) },
                        modifier = Modifier.weight(1f),
                        accent = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                SquishClickable(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(text = "ปิด", color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

/**
 * Long-press action dialog for apps inside the App Drawer:
 * Pin/Unpin Favorite + Hide/Unhide from App Drawer (never uninstalls or disables real apps).
 */
@Composable
fun DrawerAppActionDialog(
    app: InstalledApp,
    isPinned: Boolean,
    isHidden: Boolean,
    onTogglePin: () -> Unit,
    onToggleHide: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF51B1E2E))
                .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = app.label,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "การซ่อนจะซ่อนเฉพาะในหน้าแอปทั้งหมดของ Launcher ไม่ได้ลบแอปออกจากเครื่อง",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            DialogActionButton(
                text = if (isPinned) "นำออกจากแอปโปรด" else "ปักหมุดเป็นแอปโปรด",
                onClick = {
                    onTogglePin()
                    onDismiss()
                }
            )
            DialogActionButton(
                text = if (isHidden) "เลิกซ่อน (แสดงกลับในหน้าแอปทั้งหมด)" else "ซ่อนจากหน้าแอปทั้งหมด",
                onClick = {
                    onToggleHide()
                    onDismiss()
                }
            )
            DialogActionButton(
                text = "ปิด",
                secondary = true,
                onClick = onDismiss
            )
        }
    }
}


/**
 * Suggested duplicate Settings & factory head-unit clutter cleanup dialog.
 * Only hides selected apps from the launcher (reversible anytime via ที่ซ่อน (N));
 * never uninstalls or disables real Android apps.
 */
@Composable
fun DuplicateCleanupDialog(
    suggestions: List<HideSuggestion>,
    onHideSelected: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(suggestions) {
        mutableStateOf(suggestions.map { it.app.componentKey }.toSet())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .heightIn(max = 500.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF15192B))
                .border(0.75.dp, rememberLiquidGlassBorder(0.20f, 0.04f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "จัดระเบียบแอปซ้ำและแอปโรงงาน",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "ซ่อนจากหน้าแอปทั้งหมดเพื่อความสะอาดตา (ไม่ได้ลบแอปจริง กู้คืนได้ทุกเมื่อ)",
                        color = DashboardColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CarIcons.Close,
                        contentDescription = "ปิด",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (suggestions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1D2238))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ไม่พบแอปซ้ำหรือแอปโรงงานที่แนะนำให้ซ่อนแล้ว ✨",
                        color = DashboardColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { item ->
                        val pkg = item.app.componentKey
                        val checked = pkg in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (checked) Color(0xFF232A45) else Color(0xFF1B2036))
                                .clickable {
                                    selected = if (checked) selected - pkg else selected + pkg
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selected = if (isChecked) selected + pkg else selected - pkg
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = DashboardColors.SunsetStart,
                                    uncheckedColor = Color(0x88FFFFFF),
                                    checkmarkColor = Color.White
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.app.label,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.reasonThai} • ${item.app.packageName}",
                                    color = DashboardColors.TextMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (suggestions.isEmpty()) "ปิด" else "ยกเลิก",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    val enabled = selected.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (enabled) {
                                    Brush.horizontalGradient(
                                        listOf(DashboardColors.SunsetStart, DashboardColors.SunsetEnd)
                                    )
                                } else {
                                    Brush.horizontalGradient(listOf(Color(0x33FFFFFF), Color(0x33FFFFFF)))
                                }
                            )
                            .clickable(enabled = enabled) {
                                onHideSelected(selected)
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ซ่อนที่เลือก (${selected.size})",
                            color = if (enabled) Color.White else Color(0x66FFFFFF),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
