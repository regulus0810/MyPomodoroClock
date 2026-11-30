package com.example.mypomodoroclock.media

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Trạng thái trình phát nhạc đang chạy trên hệ thống (Spotify hoặc app nhạc khác).
 */
data class MediaPlaybackState(
    val hasPermission: Boolean = false,
    val hasActiveSession: Boolean = false,
    val isPaused: Boolean = true,
    val sourceAppName: String = "",
    val trackName: String = "",
    val artistName: String = "",
    val albumArt: ImageBitmap? = null
)
