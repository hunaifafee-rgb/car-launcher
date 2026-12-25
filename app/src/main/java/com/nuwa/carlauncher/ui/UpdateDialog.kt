package com.nuwa.carlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nuwa.carlauncher.BuildConfig
import com.nuwa.carlauncher.update.ApkInstaller
import com.nuwa.carlauncher.update.DownloadProgress
import com.nuwa.carlauncher.update.RemoteRelease
import com.nuwa.carlauncher.update.UpdateCheckResult
import com.nuwa.carlauncher.update.UpdateChecker
import com.nuwa.carlauncher.update.UpdateClient
import com.nuwa.carlauncher.update.UpdateError
import com.nuwa.carlauncher.update.UpdateException
import com.nuwa.carlauncher.update.UpdateMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.withContext
import java.io.File

private sealed class UpdateUiState {
    object Idle : UpdateUiState()
    object Checking : UpdateUiState()
    data class UpToDate(val release: RemoteRelease) : UpdateUiState()
    data class Available(val release: RemoteRelease) : UpdateUiState()
    data class Downloading(val release: RemoteRelease, val progress: DownloadProgress) : UpdateUiState()
    data class ReadyToInstall(
        val release: RemoteRelease,
        val file: File,
        val needsPermission: Boolean,
        val note: String? = null
    ) : UpdateUiState()
    data class Error(val message: String, val release: RemoteRelease? = null) : UpdateUiState()
}

/**
 * Manual in-app updater dialog (Sunset Glass style). Network work happens only
 * while this dialog is open and only after the user taps "ตรวจอัปเดต".
 */
@Composable
fun UpdateDialog(
    onDismiss: () -> Unit,
    preloadedRelease: RemoteRelease? = null,
    preloadedFile: File? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { UpdateClient(context.applicationContext) }
    val flavor = BuildConfig.FLAVOR_CHANNEL
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    // Name of an APK already downloaded & verified in this session (kept across re-checks)
    var verifiedName by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    // When returning from the "install unknown apps" settings screen, refresh the permission state.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val s = state
                if (s is UpdateUiState.ReadyToInstall) {
                    state = s.copy(needsPermission = !ApkInstaller.canInstallPackages(context))
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startCheck() {
        job?.cancel()
        state = UpdateUiState.Checking
        job = scope.launch {
            try {
                withContext(Dispatchers.IO) { client.clearStaleFiles(verifiedName) }
                val remote = client.checkForUpdate(flavor)
                // Drop the kept APK if it is not the latest one anymore
                if (verifiedName != null && verifiedName != remote.apk.fileName) {
                    withContext(Dispatchers.IO) { client.clearStaleFiles(null) }
                    verifiedName = null
                }
                state = when (val result = UpdateChecker.evaluate(remote, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.UpToDate -> {
                        withContext(Dispatchers.IO) { client.clearStaleFiles(null) }
                        verifiedName = null
                        UpdateUiState.UpToDate(result.release)
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        val cached = client.cachedApk(remote.apk.fileName)
                        val reusable = verifiedName == remote.apk.fileName && withContext(Dispatchers.IO) {
                            cached.isFile && UpdateChecker.verifyFile(cached, remote.apk.sha256)
                        }
                        if (reusable) {
                            UpdateUiState.ReadyToInstall(remote, cached, !ApkInstaller.canInstallPackages(context))
                        } else {
                            UpdateUiState.Available(remote)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                state = UpdateUiState.Error(UpdateMessages.thai(e.error))
            } catch (_: Exception) {
                state = UpdateUiState.Error(UpdateMessages.thai(UpdateError.SERVER))
            }
        }
    }

    fun startDownload(release: RemoteRelease) {
        job?.cancel()
        state = UpdateUiState.Downloading(release, DownloadProgress(0, release.apk.sizeBytes))
        job = scope.launch {
            val active = AtomicBoolean(true)
            try {
                val file = client.downloadApk(release.apk) { p ->
                    scope.launch {
                        if (active.get() && state is UpdateUiState.Downloading) state = UpdateUiState.Downloading(release, p)
                    }
                }
                active.set(false)
                verifiedName = file.name
                state = UpdateUiState.ReadyToInstall(release, file, !ApkInstaller.canInstallPackages(context))
            } catch (e: CancellationException) {
                active.set(false)
                throw e
            } catch (e: UpdateException) {
                active.set(false)
                verifiedName = null
                state = UpdateUiState.Error(UpdateMessages.thai(e.error), release)
            } catch (_: Exception) {
                active.set(false)
                verifiedName = null
                state = UpdateUiState.Error(UpdateMessages.thai(UpdateError.SERVER), release)
            }
        }
    }

    fun tryInstall(s: UpdateUiState.ReadyToInstall) {
        if (!ApkInstaller.canInstallPackages(context)) {
            state = s.copy(needsPermission = true)
            ApkInstaller.openUnknownSourcesSettings(context)
            return
        }
        if (!ApkInstaller.install(context, s.file)) {
            state = UpdateUiState.Error("เปิดหน้าติดตั้งของระบบไม่สำเร็จ กรุณาลองใหม่", s.release)
        } else {
            state = s.copy(needsPermission = false)
        }
    }

    LaunchedEffect(preloadedRelease, preloadedFile) {
        if (preloadedRelease != null) {
            if (preloadedFile != null && preloadedFile.isFile) {
                verifiedName = preloadedFile.name
                state = UpdateUiState.ReadyToInstall(
                    release = preloadedRelease,
                    file = preloadedFile,
                    needsPermission = !ApkInstaller.canInstallPackages(context)
                )
            } else {
                state = UpdateUiState.Available(preloadedRelease)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(500.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF171C2A))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ตรวจอัปเดต",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "เวอร์ชันปัจจุบัน: v${BuildConfig.VERSION_NAME} (${UpdateChecker.flavorLabel(flavor)})",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp
            )

            when (val s = state) {
                is UpdateUiState.Idle -> {
                    InfoText("แตะ \"ตรวจอัปเดต\" เพื่อเช็กเวอร์ชันใหม่จาก GitHub (${BuildConfig.GITHUB_REPO}) แอปจะไม่เช็กเองในเบื้องหลัง")
                    UpdateButton("ตรวจอัปเดต") { startCheck() }
                }
                is UpdateUiState.Checking -> InfoText("กำลังตรวจสอบ...")
                is UpdateUiState.UpToDate -> {
                    InfoText("เป็นเวอร์ชันล่าสุดแล้ว", highlight = true)
                    UpdateButton("ตรวจอีกครั้ง", subtle = true) { startCheck() }
                }
                is UpdateUiState.Available -> {
                    ReleaseSummary(s.release)
                    UpdateButton("ดาวน์โหลดและติดตั้ง") { startDownload(s.release) }
                }
                is UpdateUiState.Downloading -> {
                    val p = s.progress
                    InfoText("กำลังดาวน์โหลด v${s.release.versionName}...")
                    if (p.percent >= 0) {
                        LinearProgressIndicator(
                            progress = { p.percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFF5A352),
                            trackColor = Color.White.copy(alpha = 0.15f)
                        )
                        InfoText("${p.percent}%  ·  ${UpdateChecker.formatMb(p.downloadedBytes)} / ${UpdateChecker.formatMb(p.totalBytes)}")
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFF5A352),
                            trackColor = Color.White.copy(alpha = 0.15f)
                        )
                        InfoText("ดาวน์โหลดแล้ว ${UpdateChecker.formatMb(p.downloadedBytes)}")
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    InfoText(
                        if (s.release.hasChecksum) "ดาวน์โหลดเสร็จแล้ว และตรวจสอบ SHA-256 ผ่าน ✓"
                        else "ดาวน์โหลดเสร็จแล้ว",
                        highlight = true
                    )
                    if (!s.release.hasChecksum) {
                        InfoText(
                            "หมายเหตุ: Release นี้ไม่มีค่า SHA-256 ให้ตรวจสอบ (ได้ข้อมูลจาก GitHub API โดยตรง) ติดตั้งเฉพาะเมื่อเชื่อถือแหล่งที่มา",
                            warn = true
                        )
                    }
                    if (s.needsPermission) {
                        InfoText(
                            "ต้องอนุญาตให้ Car Launcher \"ติดตั้งแอปที่ไม่รู้จัก\" ก่อน ไฟล์ที่ดาวน์โหลดไว้ยังอยู่ หลังอนุญาตแล้วให้กลับมากด \"ติดตั้ง\"",
                            warn = true
                        )
                        UpdateButton("เปิดหน้าอนุญาตการติดตั้ง") { ApkInstaller.openUnknownSourcesSettings(context) }
                    }
                    s.note?.let { InfoText(it, warn = true) }
                    UpdateButton("ติดตั้ง") { tryInstall(s) }
                }
                is UpdateUiState.Error -> {
                    InfoText(s.message, warn = true)
                    val rel = s.release
                    if (rel != null) {
                        UpdateButton("ดาวน์โหลดใหม่") { startDownload(rel) }
                    } else {
                        UpdateButton("ลองใหม่", subtle = true) { startCheck() }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            UpdateButton("ปิด", subtle = true) {
                job?.cancel()
                onDismiss()
            }
        }
    }
}

@Composable
private fun ReleaseSummary(release: RemoteRelease) {
    Text(
        text = "พบเวอร์ชันใหม่ v${release.versionName}",
        color = Color(0xFFFFC58A),
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    )
    val meta = buildString {
        append("ขนาดไฟล์: ")
        append(UpdateChecker.formatMb(release.apk.sizeBytes))
        if (release.publishedAt.isNotBlank()) append("  ·  เผยแพร่: ${release.publishedAt}")
    }
    InfoText(meta)
    if (!release.hasChecksum) {
        InfoText("หมายเหตุ: ไม่มีค่า SHA-256 ในข้อมูลจาก GitHub API จึงตรวจสอบไฟล์ด้วย SHA-256 ไม่ได้", warn = true)
    }
    if (release.releaseNotes.isNotBlank()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = release.releaseNotes,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun InfoText(text: String, highlight: Boolean = false, warn: Boolean = false) {
    Text(
        text = text,
        color = when {
            warn -> Color(0xFFFFB4A2)
            highlight -> Color(0xFF9BE7B0)
            else -> Color.White.copy(alpha = 0.82f)
        },
        fontSize = 13.sp
    )
}

@Composable
private fun UpdateButton(label: String, subtle: Boolean = false, onClick: () -> Unit) {
    val bg = if (subtle) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.16f)
    SquishClickable(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(text = label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
