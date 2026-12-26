package com.nuwa.carlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.update.ApkInstaller
import com.nuwa.carlauncher.update.DownloadProgress
import com.nuwa.carlauncher.update.ExternalApp
import com.nuwa.carlauncher.update.ExternalAppInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private sealed class ExternalDownloadState {
    object Idle : ExternalDownloadState()
    data class Downloading(val app: ExternalApp, val progress: DownloadProgress) : ExternalDownloadState()
    data class Ready(val app: ExternalApp, val file: File, val needsPermission: Boolean, val error: String? = null) : ExternalDownloadState()
    data class Failed(val app: ExternalApp, val message: String) : ExternalDownloadState()
}

@Composable
internal fun SheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFFFB56B),
    enabled: Boolean = true,
    selected: Boolean = false
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.30f) else accent.copy(alpha = if (enabled) 0.14f else 0.05f))
            .border(0.75.dp, accent.copy(alpha = if (selected) 0.85f else 0.30f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun YoutubeShortcutDialog(
    installedVideoApps: List<InstalledApp>,
    bestApp: InstalledApp?,
    appRepository: AppRepository,
    onLaunchApp: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    preferredYoutubePackage: String? = null,
    onSetPreferredYoutube: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installer = remember { ExternalAppInstaller(context) }
    var download by remember { mutableStateOf<ExternalDownloadState>(ExternalDownloadState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    var awaitingPermission by remember { mutableStateOf(false) }
    val busy = download is ExternalDownloadState.Downloading

    fun installReady(ready: ExternalDownloadState.Ready) {
        val allowed = runCatching { ApkInstaller.canInstallPackages(context) }.getOrDefault(false)
        if (!allowed) {
            download = ready.copy(needsPermission = true)
            return
        }
        if (!ready.file.isFile) {
            download = ExternalDownloadState.Failed(ready.app, "ไม่พบไฟล์ที่ดาวน์โหลดไว้ กรุณาดาวน์โหลดใหม่")
            return
        }
        if (ApkInstaller.launchInstallIntent(context, ready.file)) {
            download = ready.copy(needsPermission = false, error = null)
        } else {
            download = ready.copy(needsPermission = false, error = "เปิดหน้าติดตั้งของ Android ไม่สำเร็จ กรุณาลองใหม่หรือกด เปิดหน้าเว็บ")
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = download
                if (current is ExternalDownloadState.Ready) {
                    val allowed = runCatching { ApkInstaller.canInstallPackages(context) }.getOrDefault(false)
                    download = current.copy(needsPermission = !allowed)
                    if (awaitingPermission && allowed) {
                        awaitingPermission = false
                        installReady(current.copy(needsPermission = false))
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    fun startDownload(app: ExternalApp) {
        if (job?.isActive == true) return
        awaitingPermission = false
        download = ExternalDownloadState.Downloading(app, DownloadProgress(0, 0))
        job = scope.launch {
            try {
                val file = installer.download(app) { progress ->
                    download = ExternalDownloadState.Downloading(app, progress)
                }
                val ready = ExternalDownloadState.Ready(
                    app, file,
                    needsPermission = !runCatching { ApkInstaller.canInstallPackages(context) }.getOrDefault(false)
                )
                download = ready
                installReady(ready)
            } catch (e: CancellationException) {
                download = ExternalDownloadState.Idle
                throw e
            } catch (e: Exception) {
                download = ExternalDownloadState.Failed(app, installer.errorMessage(e))
            }
        }
    }

    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9080A12))
            .clickable(enabled = !busy) { onDismiss() }
            .safeDrawingPadding()
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF191B2C))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("YouTube ไม่มีโฆษณา", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "เลือกแอปในเครื่อง หรือดาวน์โหลดแอปโอเพนซอร์สจาก GitHub",
                        color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp
                    )
                }
                SheetButton(if (busy) "ยกเลิกและปิด" else "ปิด", onClick = {
                    job?.cancel()
                    onDismiss()
                }, accent = Color.White)
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.weight(0.43f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("แอปในเครื่อง", color = Color(0xFFFFB4A8), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (installedVideoApps.isEmpty()) {
                        Text(
                            "ยังไม่พบแอปดู YouTube ในเครื่อง แนะนำให้ติดตั้ง NewPipe ซึ่งใช้ทรัพยากรน้อย",
                            color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, lineHeight = 19.sp
                        )
                    }
                    installedVideoApps.forEach { app ->
                        val primary = app.componentKey == bestApp?.componentKey
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (primary) Color(0xFF3A2938) else Color(0xFF25283C))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onLaunchApp(app.componentKey) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIconView(
                                    packageName = app.componentKey,
                                    appRepository = appRepository,
                                    size = 40.dp,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        when {
                                            primary -> "แอปหลักของปุ่มหน้าแรก"
                                            SmartShortcuts.isOpenSourceAdFreeYoutube(app) -> "แอปทางเลือกไม่มีโฆษณา"
                                            else -> "แอปที่มีอยู่แล้ว • เลือกใช้ได้เอง"
                                        },
                                        color = Color.White.copy(alpha = 0.68f), fontSize = 11.5.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                SheetButton(
                                    "เปิดแอป",
                                    onClick = { onLaunchApp(app.componentKey) },
                                    modifier = Modifier.weight(0.8f),
                                    accent = Color(0xFFFF8A78)
                                )
                                val explicitlyPreferred = preferredYoutubePackage != null &&
                                    (preferredYoutubePackage == app.componentKey || preferredYoutubePackage == app.packageName)
                                SheetButton(
                                    if (explicitlyPreferred) "เป็นปุ่มหลักแล้ว" else "ตั้งเป็นปุ่มหลัก",
                                    onClick = { onSetPreferredYoutube(app.componentKey) },
                                    modifier = Modifier.weight(1.2f),
                                    selected = explicitlyPreferred
                                )
                            }
                        }
                    }
                    if (preferredYoutubePackage != null) {
                        SheetButton(
                            "กลับไปเลือกแอปอัตโนมัติ",
                            onClick = { onSetPreferredYoutube(null) },
                            modifier = Modifier.fillMaxWidth(),
                            accent = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(0.57f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ติดตั้งจาก GitHub", color = Color(0xFFFFCA8A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    val current = download
                    if (current !is ExternalDownloadState.Idle) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF302A40))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (current) {
                                is ExternalDownloadState.Downloading -> {
                                    val p = current.progress
                                    val mb = String.format(Locale.US, "%.1f", p.downloadedBytes / 1048576.0)
                                    val totalMb = String.format(Locale.US, "%.1f", p.totalBytes / 1048576.0)
                                    Text(
                                        if (p.totalBytes > 0)
                                            "กำลังดาวน์โหลด ${current.app.displayName} • ${p.percent}% • $mb / $totalMb MB"
                                        else if (p.downloadedBytes > 0)
                                            "กำลังดาวน์โหลด ${current.app.displayName} • $mb MB"
                                        else "กำลังค้นหา ${current.app.displayName} รุ่นล่าสุดบน GitHub…",
                                        color = Color.White, fontSize = 13.sp
                                    )
                                    if (p.totalBytes > 0) {
                                        LinearProgressIndicator(
                                            progress = { p.percent / 100f },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                            color = Color(0xFFFF8A78),
                                            trackColor = Color.White.copy(alpha = 0.12f)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                            color = Color(0xFFFF8A78),
                                            trackColor = Color.White.copy(alpha = 0.12f)
                                        )
                                    }
                                    SheetButton("ยกเลิกการดาวน์โหลด", onClick = { job?.cancel() }, accent = Color.White)
                                }
                                is ExternalDownloadState.Ready -> {
                                    val installed = installedVideoApps.any { it.packageName == current.app.packageName }
                                    Text(
                                        if (current.needsPermission)
                                            "ดาวน์โหลด ${current.app.displayName} แล้ว กรุณาอนุญาตติดตั้งแอปที่ไม่รู้จักให้ Car Launcher แล้วกลับมาติดตั้งต่อ"
                                        else "ดาวน์โหลด ${current.app.displayName} แล้ว ยืนยันการติดตั้งในหน้าต่างของ Android",
                                        color = Color.White, fontSize = 13.sp, lineHeight = 19.sp
                                    )
                                    current.error?.let { Text(it, color = Color(0xFFFF9E90), fontSize = 12.sp) }
                                    if (current.needsPermission) {
                                        SheetButton(
                                            "อนุญาตติดตั้งแอปที่ไม่รู้จัก",
                                            onClick = {
                                                awaitingPermission = true
                                                if (!ApkInstaller.openUnknownSourcesSettings(context)) {
                                                    awaitingPermission = false
                                                    download = current.copy(error = "เปิดหน้าตั้งค่าสิทธิ์ไม่ได้ กรุณาเปิดการตั้งค่า Android แล้วอนุญาตให้ Car Launcher ติดตั้งแอปที่ไม่รู้จัก")
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            selected = true
                                        )
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SheetButton("ติดตั้ง ${current.app.displayName}", onClick = { installReady(current) }, selected = true)
                                            if (installed) {
                                                val app = installedVideoApps.first { it.packageName == current.app.packageName }
                                                SheetButton("เปิด ${current.app.displayName}", onClick = { onLaunchApp(app.componentKey) })
                                            }
                                        }
                                    }
                                }
                                is ExternalDownloadState.Failed -> {
                                    Text(current.message, color = Color(0xFFFFB4A8), fontSize = 13.sp, lineHeight = 19.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SheetButton("ลองใหม่", onClick = { startDownload(current.app) })
                                        SheetButton("เปิดหน้าเว็บ", onClick = {
                                            onOpenUrl("https://github.com/${current.app.repo}/releases/latest")
                                        }, accent = Color.White)
                                    }
                                }
                                is ExternalDownloadState.Idle -> Unit
                            }
                        }
                    }

                    SmartShortcuts.YOUTUBE_RECOMMENDATIONS.forEach { rec ->
                        val external = ExternalApp.fromName(rec.name)
                        if (external != null) {
                            val installed = installedVideoApps.firstOrNull { it.packageName == external.packageName }
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF25283C))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    rec.name + if (external == ExternalApp.NEWPIPE) " • แนะนำ" else "",
                                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                                )
                                Text(rec.descriptionThai, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, lineHeight = 17.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SheetButton(
                                        if (installed != null) "ติดตั้ง / อัปเดตจาก GitHub" else "ติดตั้งจาก GitHub",
                                        onClick = { startDownload(external) },
                                        modifier = Modifier.weight(1.5f),
                                        accent = Color(0xFFFF8A78),
                                        enabled = !busy,
                                        selected = installed == null
                                    )
                                    SheetButton(
                                        "เปิดหน้าเว็บ",
                                        onClick = { onOpenUrl(rec.releaseUrl) },
                                        modifier = Modifier.weight(0.8f),
                                        accent = Color.White,
                                        enabled = !busy
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "ดาวน์โหลดเมื่อคุณกดติดตั้งเท่านั้น และ Android จะให้คุณยืนยันก่อนติดตั้งทุกครั้ง",
                        color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}
