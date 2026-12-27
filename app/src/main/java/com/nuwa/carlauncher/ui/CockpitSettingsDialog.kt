package com.nuwa.carlauncher.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.data.LauncherPrefs
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.SpeedAlert
import com.nuwa.carlauncher.data.SpeedVolumeLevel
import kotlin.math.roundToInt

@Composable
fun CockpitSettingsDialog(
    state: LauncherUiState,
    onSetThemeMode: (LauncherThemeMode) -> Unit,
    onSetNightDimmer: (Int) -> Unit,
    onSetSpeedAlertLimit: (Int) -> Unit,
    onSetDriveModeAuto: (Boolean) -> Unit,
    onSetSpeedVolume: (SpeedVolumeLevel) -> Unit,
    onSetVolumeViaMcu: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onToggleAutoDownloadWifi: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onToggleAutoPlayMusic: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val dimmerPresets = remember { listOf(0, 20, 40, 60) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99080A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .heightIn(max = 540.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF15192B))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = CarIcons.Settings,
                        contentDescription = null,
                        tint = DashboardColors.SunsetStart,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "ตั้งค่าหน้าจอ Cockpit",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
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

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsSectionCard(title = "ธีมหน้าจอ") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsChoicePill(
                            label = "อัตโนมัติ (18:00–06:00)",
                            selected = state.themeMode == LauncherThemeMode.AUTO,
                            onClick = { onSetThemeMode(LauncherThemeMode.AUTO) },
                            modifier = Modifier.weight(1.3f)
                        )
                        SettingsChoicePill(
                            label = "Sunset Glass",
                            selected = state.themeMode == LauncherThemeMode.DAY,
                            onClick = { onSetThemeMode(LauncherThemeMode.DAY) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsChoicePill(
                            label = "กลางคืน",
                            selected = state.themeMode == LauncherThemeMode.NIGHT,
                            onClick = { onSetThemeMode(LauncherThemeMode.NIGHT) },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }

                SettingsSectionCard(
                    title = "หรี่แสงกลางคืนในแอป (Night Dimmer)",
                    trailing = if (state.nightDimmerPercent == 0) "ปิด" else "${state.nightDimmerPercent}%"
                ) {
                    Slider(
                        value = state.nightDimmerPercent.toFloat(),
                        onValueChange = { onSetNightDimmer(it.roundToInt().coerceIn(0, LauncherPrefs.MAX_DIMMER_PERCENT)) },
                        valueRange = 0f..LauncherPrefs.MAX_DIMMER_PERCENT.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = DashboardColors.SunsetStart,
                            inactiveTrackColor = Color(0x33FFFFFF)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dimmerPresets.forEach { pct ->
                            SettingsChoicePill(
                                label = if (pct == 0) "ปิด" else "$pct%",
                                selected = state.nightDimmerPercent == pct,
                                onClick = { onSetNightDimmer(pct) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SettingsSectionCard(
                    title = "เตือนความเร็วเกิน (GPS)",
                    trailing = if (state.speedAlertLimitKmh == 0) "ปิด" else "${state.speedAlertLimitKmh} กม./ชม."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpeedAlert.PRESET_LIMITS_KMH.forEach { limit ->
                            SettingsChoicePill(
                                label = if (limit == 0) "ปิด" else "$limit",
                                selected = state.speedAlertLimitKmh == limit,
                                onClick = { onSetSpeedAlertLimit(limit) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SettingsSectionCard(title = "โหมดขับ") {
                    SettingsSwitchRow(
                        label = "เปลี่ยนเป็นปุ่มใหญ่เองเมื่อรถวิ่ง และกลับหน้าเดิมเมื่อจอด",
                        checked = state.driveModeAuto,
                        onCheckedChange = onSetDriveModeAuto
                    )
                }

                SettingsSectionCard(
                    title = "เพิ่มเสียงตามความเร็ว",
                    trailing = state.speedVolumeLevel.labelThai
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpeedVolumeLevel.entries.forEach { level ->
                            SettingsChoicePill(
                                label = level.labelThai,
                                selected = state.speedVolumeLevel == level,
                                onClick = { onSetSpeedVolume(level) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Text(
                        text = if (state.volumeViaMcu) {
                            "ใช้ไม่ได้ขณะปรับเสียงผ่านชิปของจอ เพราะแอปกำหนดระดับเสียงเองไม่ได้"
                        } else {
                            "เริ่มที่ 40 กม./ชม. และไม่ดันเกิน 80% ของเสียงสูงสุด ทำงานเฉพาะตอนเปิดหน้า Launcher เมื่อเปิดแอปอื่นเสียงจะกลับระดับเดิม"
                        },
                        color = DashboardColors.TextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }

                if (state.headUnitLabel != null) {
                    SettingsSectionCard(title = "ปุ่มเสียงของจอรถ", trailing = "พบจอ ${state.headUnitLabel}") {
                        SettingsSwitchRow(
                            label = "ปรับเสียงผ่านชิปของจอ (เปิดเมื่อกด + − แล้วเสียงไม่เปลี่ยน)",
                            checked = state.volumeForcedToMcu,
                            onCheckedChange = onSetVolumeViaMcu
                        )
                    }
                }

                SettingsSectionCard(title = "อัปเดตอัตโนมัติ") {
                    SettingsSwitchRow(
                        label = "เช็คเวอร์ชันใหม่อัตโนมัติ (ทุก 6 ชม.)",
                        checked = state.autoCheckUpdates,
                        onCheckedChange = onToggleAutoCheckUpdates
                    )
                    SettingsSwitchRow(
                        label = "โหลดไฟล์ APK ล่วงหน้าผ่าน Wi-Fi",
                        checked = state.autoDownloadWifi,
                        onCheckedChange = onToggleAutoDownloadWifi
                    )
                    Text(
                        text = "ระบบเช็คและโหลดไฟล์ APK อัตโนมัติได้ แต่ Android บังคับให้แตะยืนยันติดตั้ง 1 ครั้ง (ไม่ต้องรูทเครื่อง)",
                        color = DashboardColors.TextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    SettingsActionButton(
                        label = "ตรวจอัปเดตตอนนี้",
                        primary = true,
                        onClick = onCheckUpdatesNow
                    )
                }

                SettingsSectionCard(title = "ทั่วไป") {
                    SettingsSwitchRow(
                        label = "เปิดเพลงอัตโนมัติเมื่อเปิดหน้าจอ",
                        checked = state.autoPlayMusic,
                        onCheckedChange = { onToggleAutoPlayMusic() }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.isDefaultHome) "ตั้งเป็นหน้าหลักเริ่มต้นแล้ว" else "ยังไม่ได้ตั้งเป็นหน้าหลักเริ่มต้น",
                            color = if (state.isDefaultHome) DashboardColors.OnlineGreen else DashboardColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        SettingsActionButton(
                            label = "ตั้งค่าหน้าหลักเริ่มต้น",
                            primary = false,
                            onClick = onOpenHomeSettings
                        )
                    }
                }

                SettingsSectionCard(title = "สำรอง / กู้คืนการตั้งค่า (JSON)") {
                    Text(
                        text = "บันทึกแอปโปรด แอปที่ซ่อน ธีม หรี่แสง และเตือนความเร็วไว้ย้ายเครื่องได้ ไม่ต้องขอสิทธิ์พื้นที่เก็บข้อมูล",
                        color = DashboardColors.TextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsActionButton(
                            label = "ส่งออกไฟล์สำรอง",
                            primary = true,
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f)
                        )
                        SettingsActionButton(
                            label = "นำเข้าไฟล์สำรอง",
                            primary = false,
                            onClick = onImportBackup,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    trailing: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1D2238))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (trailing != null) {
                Text(
                    text = trailing,
                    color = DashboardColors.AccentGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        content()
    }
}

@Composable
private fun SettingsChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) {
        Brush.horizontalGradient(listOf(DashboardColors.SunsetStart, DashboardColors.SunsetEnd))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF262C46), Color(0xFF262C46)))
    }
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else DashboardColors.TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = DashboardColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DashboardColors.SunsetStart,
                uncheckedThumbColor = Color(0xCCFFFFFF),
                uncheckedTrackColor = Color(0x33FFFFFF)
            )
        )
    }
}

@Composable
private fun SettingsActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (primary) {
        Brush.horizontalGradient(listOf(DashboardColors.SunsetStart, DashboardColors.SunsetEnd))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF29304C), Color(0xFF29304C)))
    }
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
