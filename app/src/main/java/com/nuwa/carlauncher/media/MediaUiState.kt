package com.nuwa.carlauncher.media

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class MediaUiState(
    val hasPermission: Boolean = false,
    val hasActiveSession: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val sourceAppName: String = "",
    val isPlaying: Boolean = false,
    val albumArt: ImageBitmap? = null,
    val packageName: String? = null
)
