package com.example.mypomodoroclock.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Đọc tên bài hát, ảnh bìa và điều khiển Play/Pause/Next từ trình phát nhạc hệ thống (ưu tiên Spotify).
 */
class SystemMediaHelper(private val context: Context) {

    companion object {
        private const val SPOTIFY_PACKAGE = "com.spotify.music"
    }

    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val listenerComponent = ComponentName(context, MediaNotificationListener::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeController: MediaController? = null
    private var isSessionsListenerRegistered = false

    private val _playbackState = MutableStateFlow(MediaPlaybackState())
    val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

    // Lắng nghe thay đổi trạng thái phát và thông tin bài hát của trình phát đang chọn
    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateFromController(activeController)
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    // Lắng nghe mỗi khi có app nhạc mới bật lên hoặc tắt đi
    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            selectPreferredController(controllers ?: emptyList())
        }

    /**
     * Kiểm tra quyền "Truy cập thông báo" để đọc MediaSession.
     */
    fun hasPermission(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.split(":").any {
            it.contains(context.packageName) &&
                it.contains(MediaNotificationListener::class.java.simpleName)
        }
    }

    /**
     * Mở màn hình Cài đặt cấp quyền Truy cập thông báo.
     */
    fun openPermissionSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Bắt đầu hoặc làm mới kết nối tới trình phát nhạc hệ thống.
     */
    fun refreshSessions() {
        val granted = hasPermission()
        if (!granted) {
            detachController()
            _playbackState.value = MediaPlaybackState(hasPermission = false)
            return
        }

        try {
            if (!isSessionsListenerRegistered) {
                mediaSessionManager.addOnActiveSessionsChangedListener(
                    sessionsChangedListener,
                    listenerComponent,
                    mainHandler
                )
                isSessionsListenerRegistered = true
            }
            val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
            selectPreferredController(controllers)
        } catch (_: SecurityException) {
            detachController()
            _playbackState.value = MediaPlaybackState(hasPermission = false)
        }
    }

    // Ưu tiên chọn Spotify nếu đang mở; ngược lại chọn app nhạc đang phát gần nhất
    private fun selectPreferredController(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull { it.packageName == SPOTIFY_PACKAGE }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull()

        if (chosen?.sessionToken != activeController?.sessionToken) {
            detachController()
            activeController = chosen
            activeController?.registerCallback(controllerCallback, mainHandler)
        }
        updateFromController(activeController)
    }

    private fun detachController() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }
        activeController = null
    }

    private fun updateFromController(controller: MediaController?) {
        if (controller == null) {
            _playbackState.update {
                MediaPlaybackState(hasPermission = hasPermission(), hasActiveSession = false)
            }
            return
        }

        val metadata = controller.metadata
        val pbState = controller.playbackState
        val isPaused = pbState?.state != PlaybackState.STATE_PLAYING

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""

        val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        _playbackState.value = MediaPlaybackState(
            hasPermission = true,
            hasActiveSession = true,
            isPaused = isPaused,
            sourceAppName = resolveAppName(controller.packageName),
            trackName = title,
            artistName = artist,
            albumArt = scaleAlbumArt(rawArt)
        )
    }

    private fun scaleAlbumArt(bitmap: Bitmap?): ImageBitmap? {
        if (bitmap == null) return null
        return try {
            val maxDim = 400
            if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
                val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
                val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, w, h, true).asImageBitmap()
            } else {
                bitmap.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveAppName(packageName: String): String {
        if (packageName == SPOTIFY_PACKAGE) return "Spotify"
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    // --- Điều khiển phát nhạc ---

    fun togglePlayPause() {
        if (_playbackState.value.isPaused) play() else pause()
    }

    fun play() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.play()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
    }

    fun pause() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.pause()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }
    }

    fun skipNext() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun skipPrevious() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    // Dự phòng bằng phím Media hệ thống nếu chưa bắt được controller
    private fun dispatchMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    /**
     * Mở nhanh ứng dụng Spotify trên máy.
     */
    fun openSpotifyApp() {
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(SPOTIFY_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent != null) {
                context.startActivity(intent)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        detachController()
        if (isSessionsListenerRegistered) {
            try {
                mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            } catch (_: Exception) {
            }
            isSessionsListenerRegistered = false
        }
    }
}
