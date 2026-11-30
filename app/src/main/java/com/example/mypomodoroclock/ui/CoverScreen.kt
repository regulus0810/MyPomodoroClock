package com.example.mypomodoroclock.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.mypomodoroclock.data.AppPreferences
import com.example.mypomodoroclock.viewmodel.ClockUiState
import java.util.Locale

/**
 * Giao diện tối giản dành riêng cho màn hình ngoài của Z Flip 5 (gồm 2 trang vuốt ngang).
 */
@Composable
fun CoverScreen(
    state: ClockUiState,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onNextWallpaper: () -> Unit,
    onOpenDndPermission: () -> Unit,
    onOpenMediaPermission: () -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onToggleMediaPlayPause: () -> Unit,
    onSkipNextMedia: () -> Unit,
    onSkipPrevMedia: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 2 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101014))
            // Chạm đúp lên màn hình để chuyển nhanh sang ảnh nền tiếp theo
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onNextWallpaper() }
                )
            }
    ) {
        // Lớp nền: hỗ trợ cả Ảnh tĩnh lẫn Video .mp4, tự căn vừa màn hình bé không bị méo
        val videoPath = state.currentWallpaperFilePath
        val hasVideo = state.currentWallpaperIsVideo && videoPath != null
        if (state.currentWallpaperBitmap != null || hasVideo) {
            if (state.wallpaperFitMode == AppPreferences.FIT_BLUR) {
                // Lớp 1: Phóng to khung hình làm nền lấp đầy màn hình với độ mờ rất nhẹ
                if (state.currentWallpaperBitmap != null) {
                    Image(
                        bitmap = state.currentWallpaperBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(3.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                )
                // Lớp 2: Phát Video hoặc Ảnh chính căn giữa vừa khít trong vùng an toàn
                if (hasVideo && videoPath != null) {
                    key(videoPath) {
                        VideoWallpaperPlayer(
                            videoPath = videoPath,
                            isCropFill = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                        )
                    }
                } else if (state.currentWallpaperBitmap != null) {
                    Image(
                        bitmap = state.currentWallpaperBitmap,
                        contentDescription = "Ảnh nền",
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.18f))
                )
            } else {
                // Kiểu lấp đầy: Phóng cân xứng theo tỉ lệ gốc (không bị méo) và căn giữa màn hình
                if (hasVideo && videoPath != null) {
                    key(videoPath) {
                        VideoWallpaperPlayer(
                            videoPath = videoPath,
                            isCropFill = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else if (state.currentWallpaperBitmap != null) {
                    Image(
                        bitmap = state.currentWallpaperBitmap,
                        contentDescription = "Ảnh nền",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 2 chấm nhỏ chỉ báo đang ở Trang 1 (Đồng hồ) hay Trang 2 (Nhạc)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
            ) {
                repeat(2) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            // Vùng vuốt ngang 2 trang
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> CoverClockPomodoroPage(
                        state = state,
                        onToggleStartPause = onToggleStartPause,
                        onReset = onReset,
                        onOpenDndPermission = onOpenDndPermission
                    )
                    1 -> CoverMediaPlayerPage(
                        state = state,
                        onOpenMediaPermission = onOpenMediaPermission,
                        onOpenSpotifyApp = onOpenSpotifyApp,
                        onTogglePlayPause = onToggleMediaPlayPause,
                        onSkipNext = onSkipNextMedia,
                        onSkipPrev = onSkipPrevMedia
                    )
                }
            }
        }
    }
}

/**
 * Trang 1: Hiển thị Đồng hồ thời gian thực + Bộ đếm Tập trung 1 chế độ.
 */
@Composable
private fun CoverClockPomodoroPage(
    state: ClockUiState,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onOpenDndPermission: () -> Unit
) {
    // Bóng chữ nhẹ giúp chữ trắng nổi rõ trên nền ảnh sáng mà không cần khung nền đen
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.75f),
        offset = Offset(0f, 2f),
        blurRadius = 8f
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        // Đồng hồ thời gian thực
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.currentDate,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                style = TextStyle(shadow = textShadow)
            )
            Text(
                text = state.currentTime,
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = textShadow)
            )
        }

        // Khu vực đếm ngược Tập trung (trong suốt hoàn toàn, giữ ảnh nền sạch đẹp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Nhãn chế độ Tập trung + trạng thái DND
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (state.isFinished) "HOÀN THÀNH!" else "TẬP TRUNG",
                    color = if (state.isFinished) Color(0xFF81C784) else Color(0xFFFF8A65),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(shadow = textShadow)
                )

                if (state.autoDndEnabled && !state.hasDndPermission) {
                    Text(
                        text = "• Cấp quyền DND",
                        color = Color(0xFFFFD54F),
                        fontSize = 11.sp,
                        style = TextStyle(shadow = textShadow),
                        modifier = Modifier.clickable { onOpenDndPermission() }
                    )
                } else if (state.isRunning && state.autoDndEnabled) {
                    Text(
                        text = "• DND Bật",
                        color = Color(0xFF90CAF9),
                        fontSize = 11.sp,
                        style = TextStyle(shadow = textShadow)
                    )
                }
            }

            // Số phút:giây đếm ngược
            Text(
                text = formatSeconds(state.remainingSeconds),
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(shadow = textShadow)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Các nút điều khiển
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onToggleStartPause,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    val label = when {
                        state.isFinished -> "Xác nhận"
                        state.isRunning -> "Tạm dừng"
                        else -> "Bắt đầu"
                    }
                    Text(label, fontSize = 13.sp)
                }

                if (!state.isFinished) {
                    OutlinedButton(
                        onClick = onReset,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White,
                            containerColor = Color.Black.copy(alpha = 0.20f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Đặt lại", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Trang 2: Trình điều khiển nhạc qua MediaSession hệ thống (hỗ trợ Spotify Free & các app nhạc khác).
 */
@Composable
private fun CoverMediaPlayerPage(
    state: ClockUiState,
    onOpenMediaPermission: () -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit
) {
    val playback = state.mediaPlayback

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        // Khung hiển thị bài hát & nút Play/Pause/Next
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(14.dp)
        ) {
            if (!playback.hasPermission) {
                Text(
                    text = "Chưa cấp quyền đọc nhạc",
                    color = Color(0xFFFFD54F),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Mở máy hoặc bấm bên dưới để bật Truy cập thông báo",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = onOpenMediaPermission) {
                    Text("Cấp quyền đọc nhạc", fontSize = 12.sp)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Ảnh bìa bài hát
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1DB954).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (playback.albumArt != null) {
                            Image(
                                bitmap = playback.albumArt,
                                contentDescription = "Ảnh bìa",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("🎵", fontSize = 24.sp)
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.trackName.ifBlank {
                                if (playback.hasActiveSession) "Đang chờ phát nhạc" else "Chưa có nhạc đang chạy"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            if (playback.artistName.isNotBlank()) append(playback.artistName)
                            if (playback.sourceAppName.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(playback.sourceAppName)
                            }
                        }.ifBlank { "Bấm Mở Spotify để bắt đầu phát nhạc" }

                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Hàng nút điều khiển nhạc
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onSkipPrev,
                        enabled = playback.hasActiveSession,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("⏮", fontSize = 14.sp)
                    }

                    Button(
                        onClick = {
                            if (playback.hasActiveSession) onTogglePlayPause() else onOpenSpotifyApp()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        val label = when {
                            !playback.hasActiveSession -> "Mở Spotify"
                            playback.isPaused -> "▶ Phát"
                            else -> "⏸ Dừng"
                        }
                        Text(label, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = onSkipNext,
                        enabled = playback.hasActiveSession,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("⏭", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/**
 * Trình phát video .mp4 lặp vòng, tự tắt tiếng để chạy song song Spotify và tự căn tỉ lệ.
 */
@Composable
private fun VideoWallpaperPlayer(
    videoPath: String,
    isCropFill: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }

    // Tạm dừng video khi thoát app và chạy lại khi quay lại
    DisposableEffect(lifecycleOwner, videoPath) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    try {
                        if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
                    } catch (_: Exception) {
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    try {
                        if (isPrepared && mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                    } catch (_: Exception) {
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                mediaPlayer?.stop()
            } catch (_: Exception) {
            }
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
            activeSurface?.release()
            activeSurface = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                val textureView = this
                // Cho phép nền xung quanh trong suốt khi dùng chế độ Vừa khít (Nền mờ)
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        val surface = Surface(st)
                        activeSurface = surface
                        try {
                            val mp = MediaPlayer().apply {
                                setSurface(surface)
                                setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                        .build()
                                )
                                setDataSource(videoPath)
                                isLooping = true
                                setVolume(0f, 0f) // Tắt hoàn toàn âm thanh video để không lẫn với Spotify
                                setOnVideoSizeChangedListener { _, vw, vh ->
                                    videoWidth = vw
                                    videoHeight = vh
                                    updateTextureTransform(textureView, vw, vh, isCropFill)
                                }
                                setOnPreparedListener { preparedMp ->
                                    isPrepared = true
                                    preparedMp.setVolume(0f, 0f)
                                    preparedMp.start()
                                }
                                prepareAsync()
                            }
                            mediaPlayer = mp
                        } catch (_: Exception) {
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        updateTextureTransform(textureView, videoWidth, videoHeight, isCropFill)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        isPrepared = false
                        try {
                            mediaPlayer?.stop()
                        } catch (_: Exception) {
                        }
                        try {
                            mediaPlayer?.release()
                        } catch (_: Exception) {
                        }
                        mediaPlayer = null
                        activeSurface?.release()
                        activeSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        update = { textureView ->
            updateTextureTransform(textureView, videoWidth, videoHeight, isCropFill)
        }
    )
}

/**
 * Căn tỉ lệ video bằng Matrix (CenterCrop hoặc CenterFit) để không bị kéo méo hình.
 */
private fun updateTextureTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int,
    isCropFill: Boolean
) {
    val viewW = textureView.width.toFloat()
    val viewH = textureView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewW / viewH

    val scaleX: Float
    val scaleY: Float
    if (isCropFill) {
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
    } else {
        if (videoRatio > viewRatio) {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        } else {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        }
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    }
    textureView.setTransform(matrix)
}

private fun formatSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}
