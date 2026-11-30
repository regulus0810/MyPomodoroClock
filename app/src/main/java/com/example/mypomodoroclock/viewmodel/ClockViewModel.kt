package com.example.mypomodoroclock.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.mypomodoroclock.data.AppPreferences
import com.example.mypomodoroclock.data.WallpaperHelper
import com.example.mypomodoroclock.media.MediaPlaybackState
import com.example.mypomodoroclock.media.SystemMediaHelper
import com.example.mypomodoroclock.system.AlertHelper
import com.example.mypomodoroclock.system.DndHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dữ liệu trạng thái dùng chung cho cả Màn hình ngoài (Cover) và Màn hình cài đặt (Settings).
 */
data class ClockUiState(
    val currentTime: String = "00:00:00",
    val currentDate: String = "",
    val focusMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val autoDndEnabled: Boolean = true,
    val hasDndPermission: Boolean = false,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val slideshowIntervalSec: Int = AppPreferences.SLIDESHOW_OFF,
    val wallpaperFitMode: String = AppPreferences.FIT_BLUR,
    val wallpaperNames: List<String> = emptyList(),
    val currentWallpaperIndex: Int = 0,
    val currentWallpaperBitmap: ImageBitmap? = null,
    val currentWallpaperFilePath: String? = null,
    val currentWallpaperIsVideo: Boolean = false,
    val isImportingWallpapers: Boolean = false,
    val linkedFolderName: String? = null,
    val mediaPlayback: MediaPlaybackState = MediaPlaybackState(),
    val autoPauseMusicAt30s: Boolean = true
)

/**
 * ViewModel giữ trạng thái sống sót khi gập/mở Z Flip 5, tránh làm reset bộ đếm Pomodoro.
 */
class ClockViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application)
    private val wallpaperHelper = WallpaperHelper(application)
    private val dndHelper = DndHelper(application)
    private val alertHelper = AlertHelper(application)
    private val systemMedia = SystemMediaHelper(application)

    private val _uiState = MutableStateFlow(ClockUiState())
    val uiState: StateFlow<ClockUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var slideshowJob: Job? = null
    private var delayedResumeJob: Job? = null
    private var isSyncingFolder = false
    private var hasAutoPausedAt30s = false
    private var wasAutoPausedBy30sRule = false

    init {
        loadInitialState()
        startRealTimeClock()
        restartSlideshowIfNeeded()
        syncLinkedFolder()
        observeSystemMedia()
    }

    // Nạp toàn bộ cài đặt và ảnh nền đã lưu khi mới mở app
    private fun loadInitialState() {
        val savedMinutes = prefs.focusMinutes
        val savedWallpapers = prefs.wallpaperNames

        _uiState.update {
            it.copy(
                focusMinutes = savedMinutes,
                remainingSeconds = savedMinutes * 60,
                autoDndEnabled = prefs.autoDndEnabled,
                hasDndPermission = dndHelper.hasPermission(),
                soundEnabled = prefs.soundEnabled,
                vibrateEnabled = prefs.vibrateEnabled,
                slideshowIntervalSec = prefs.slideshowIntervalSec,
                wallpaperFitMode = prefs.wallpaperFitMode,
                wallpaperNames = savedWallpapers,
                linkedFolderName = prefs.linkedFolderUri?.let { extractFolderDisplayName(Uri.parse(it)) },
                autoPauseMusicAt30s = prefs.autoPauseMusicAt30s
            )
        }

        if (savedWallpapers.isNotEmpty()) {
            loadWallpaperAt(0)
        }
        systemMedia.refreshSessions()
    }

    // Đồng bộ trạng thái bài hát đang phát trên hệ thống (Spotify / app nhạc khác) vào UI
    private fun observeSystemMedia() {
        viewModelScope.launch {
            systemMedia.playbackState.collect { playback ->
                _uiState.update { it.copy(mediaPlayback = playback) }
            }
        }
    }

    // Vòng lặp cập nhật đồng hồ thời gian thực mỗi giây
    private fun startRealTimeClock() {
        viewModelScope.launch {
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val dateFmt = SimpleDateFormat("EEE, dd/MM/yyyy", Locale("vi", "VN"))
            while (true) {
                val now = Date()
                _uiState.update {
                    it.copy(
                        currentTime = timeFmt.format(now),
                        currentDate = dateFmt.format(now)
                    )
                }
                delay(1000L)
            }
        }
    }

    // --- Điều khiển Pomodoro (1 chế độ Tập trung) ---

    fun toggleStartPause() {
        val state = _uiState.value
        if (state.isFinished) {
            // Nếu đang ở trạng thái vừa hết giờ -> xác nhận và đặt lại
            acknowledgeFinish()
            return
        }

        if (state.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    private fun startTimer() {
        val state = _uiState.value
        if (state.isRunning) return

        alertHelper.stopAlert()

        // Nếu đặt chế độ đổi ảnh mỗi lần bắt đầu phiên mới
        val isNewSession = state.remainingSeconds == state.focusMinutes * 60
        if (isNewSession &&
            state.slideshowIntervalSec == AppPreferences.SLIDESHOW_ON_SESSION_START &&
            state.wallpaperNames.size > 1
        ) {
            nextWallpaper()
        }

        // Bật DND nếu người dùng bật tùy chọn và đã cấp quyền
        if (state.autoDndEnabled && dndHelper.hasPermission()) {
            dndHelper.enableDnd()
        }

        delayedResumeJob?.cancel()
        if (state.remainingSeconds > 30) {
            hasAutoPausedAt30s = false
            wasAutoPausedBy30sRule = false
        }

        _uiState.update { it.copy(isRunning = true, isFinished = false) }

        // Tính mốc thời gian kết thúc thực tế để đếm chuẩn xác, không bị trôi giây
        val endTimeMs = SystemClock.elapsedRealtime() + state.remainingSeconds * 1000L

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val leftMs = endTimeMs - SystemClock.elapsedRealtime()
                if (leftMs <= 0L) {
                    onTimerCompleted()
                    break
                }
                val leftSeconds = ((leftMs + 999L) / 1000L).toInt()
                _uiState.update { it.copy(remainingSeconds = leftSeconds) }

                // Quy tắc: Khi còn <= 30 giây cuối thì tự động dừng nhạc
                val currentState = _uiState.value
                if (currentState.autoPauseMusicAt30s &&
                    !hasAutoPausedAt30s &&
                    leftSeconds in 1..30
                ) {
                    hasAutoPausedAt30s = true
                    if (!systemMedia.playbackState.value.isPaused) {
                        wasAutoPausedBy30sRule = true
                        systemMedia.pause()
                    }
                }

                delay(300L)
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        timerJob = null
        dndHelper.restoreDnd()
        _uiState.update { it.copy(isRunning = false) }
    }

    private fun onTimerCompleted() {
        timerJob = null
        // Tắt DND ngay khi hết phiên tập trung để nhận lại thông báo
        dndHelper.restoreDnd()
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isRunning = false,
                isFinished = true,
                remainingSeconds = 0
            )
        }
        // Rung và kêu chuông nhẹ, sau đó chờ người dùng bấm xác nhận
        alertHelper.playAlert(playSound = state.soundEnabled, vibrate = state.vibrateEnabled)

        // Khi chuông rung xong, đợi thêm 2 giây rồi tự động phát lại nhạc
        delayedResumeJob?.cancel()
        if (state.autoPauseMusicAt30s && wasAutoPausedBy30sRule) {
            delayedResumeJob = viewModelScope.launch {
                if (state.soundEnabled || state.vibrateEnabled) {
                    delay(1800L) // Chờ nhịp rung + chuông báo kết thúc
                    alertHelper.stopAlert()
                }
                delay(2000L) // Đợi đúng 2 giây sau khi chuông rung xong
                systemMedia.play()
                wasAutoPausedBy30sRule = false
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        hasAutoPausedAt30s = false
        wasAutoPausedBy30sRule = false
        alertHelper.stopAlert()
        dndHelper.restoreDnd()
        _uiState.update {
            it.copy(
                isRunning = false,
                isFinished = false,
                remainingSeconds = it.focusMinutes * 60
            )
        }
    }

    fun acknowledgeFinish() {
        resetTimer()
    }

    // --- Cài đặt Pomodoro & Báo thức ---

    fun setFocusMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 120)
        prefs.focusMinutes = clamped
        _uiState.update { state ->
            // Nếu chưa chạy thì cập nhật ngay số giây hiển thị
            val newRemaining = if (!state.isRunning && !state.isFinished) {
                clamped * 60
            } else {
                state.remainingSeconds
            }
            state.copy(focusMinutes = clamped, remainingSeconds = newRemaining)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.soundEnabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun setVibrateEnabled(enabled: Boolean) {
        prefs.vibrateEnabled = enabled
        _uiState.update { it.copy(vibrateEnabled = enabled) }
    }

    fun testAlert() {
        val state = _uiState.value
        alertHelper.playAlert(playSound = state.soundEnabled, vibrate = state.vibrateEnabled)
    }

    // --- Cài đặt Không làm phiền (DND) ---

    fun setAutoDndEnabled(enabled: Boolean) {
        prefs.autoDndEnabled = enabled
        _uiState.update { it.copy(autoDndEnabled = enabled) }

        // Đồng bộ DND ngay nếu phiên Tập trung đang chạy
        if (_uiState.value.isRunning) {
            if (enabled && dndHelper.hasPermission()) {
                dndHelper.enableDnd()
            } else {
                dndHelper.restoreDnd()
            }
        }
    }

    fun openDndPermissionSettings() {
        dndHelper.openPermissionSettings()
    }

    fun refreshDndPermission() {
        val granted = dndHelper.hasPermission()
        _uiState.update { it.copy(hasDndPermission = granted) }
    }

    // Gọi khi người dùng thoát app ra màn hình chính
    fun onAppBackgrounded() {
        dndHelper.restoreDnd()
    }

    // Gọi khi người dùng quay lại app
    fun onAppForegrounded() {
        refreshDndPermission()
        val state = _uiState.value
        if (state.isRunning && state.autoDndEnabled && dndHelper.hasPermission()) {
            dndHelper.enableDnd()
        }
        // Làm mới quyền đọc nhạc nền & tự động kiểm tra ảnh mới trong Folder
        systemMedia.refreshSessions()
        syncLinkedFolder()
    }

    // --- Quản lý kho nhiều ảnh nền ---

    // Thêm ảnh hoặc video lẻ từ thư viện
    fun addWallpapers(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingWallpapers = true) }
            try {
                val addedNames = withContext(Dispatchers.IO) {
                    wallpaperHelper.saveMediaFromUris(uris)
                }
                appendSavedWallpapers(addedNames)
            } finally {
                _uiState.update { it.copy(isImportingWallpapers = false) }
            }
        }
    }

    // Liên kết Folder và tự động đồng bộ toàn bộ ảnh trong Folder đó
    fun addWallpapersFromFolder(treeUri: Uri) {
        try {
            // Giữ quyền đọc Folder lâu dài kể cả sau khi tắt mở lại app
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }

        prefs.linkedFolderUri = treeUri.toString()
        _uiState.update { it.copy(linkedFolderName = extractFolderDisplayName(treeUri)) }
        syncLinkedFolder()
    }

    // Quét Folder đã liên kết để nạp thêm các ảnh mới (bỏ qua ảnh đã nạp trước đó)
    fun syncLinkedFolder() {
        val rawUri = prefs.linkedFolderUri ?: return
        if (isSyncingFolder) return

        val treeUri = Uri.parse(rawUri)
        isSyncingFolder = true
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingWallpapers = true) }
            try {
                val result = withContext(Dispatchers.IO) {
                    val items = wallpaperHelper.extractMediaItemsFromFolder(treeUri)
                    val importedIds = prefs.importedFolderDocIds
                    val newItems = items.filter { it.docId !in importedIds }

                    val savedNames = mutableListOf<String>()
                    val newlyImportedIds = mutableSetOf<String>()
                    for (item in newItems) {
                        val saved = wallpaperHelper.saveMediaFromUri(item.uri)
                        if (saved != null) {
                            savedNames.add(saved)
                            newlyImportedIds.add(item.docId)
                        }
                    }
                    savedNames to (importedIds + newlyImportedIds)
                }

                val (addedNames, updatedIds) = result
                if (addedNames.isNotEmpty()) {
                    prefs.importedFolderDocIds = updatedIds
                    appendSavedWallpapers(addedNames)
                }
            } finally {
                isSyncingFolder = false
                _uiState.update { it.copy(isImportingWallpapers = false) }
            }
        }
    }

    private fun appendSavedWallpapers(addedNames: List<String>) {
        if (addedNames.isEmpty()) return
        val wasEmpty = _uiState.value.wallpaperNames.isEmpty()
        val updatedList = _uiState.value.wallpaperNames + addedNames
        prefs.wallpaperNames = updatedList
        _uiState.update { it.copy(wallpaperNames = updatedList) }

        if (wasEmpty) {
            loadWallpaperAt(0)
        }
        restartSlideshowIfNeeded()
    }

    private fun extractFolderDisplayName(treeUri: Uri): String {
        val last = Uri.decode(treeUri.lastPathSegment ?: "")
        return last.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder đã chọn" }
    }

    fun clearAllWallpapers() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                wallpaperHelper.clearAllImages()
            }
            prefs.wallpaperNames = emptyList()
            prefs.linkedFolderUri = null
            prefs.importedFolderDocIds = emptySet()
            _uiState.update {
                it.copy(
                    wallpaperNames = emptyList(),
                    currentWallpaperIndex = 0,
                    currentWallpaperBitmap = null,
                    currentWallpaperFilePath = null,
                    currentWallpaperIsVideo = false,
                    linkedFolderName = null
                )
            }
            restartSlideshowIfNeeded()
        }
    }

    fun deleteWallpaper(fileName: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                wallpaperHelper.deleteImage(fileName)
            }
            val currentList = _uiState.value.wallpaperNames
            val updatedList = currentList.filterNot { it == fileName }
            prefs.wallpaperNames = updatedList

            if (updatedList.isEmpty()) {
                _uiState.update {
                    it.copy(
                        wallpaperNames = emptyList(),
                        currentWallpaperIndex = 0,
                        currentWallpaperBitmap = null,
                        currentWallpaperFilePath = null,
                        currentWallpaperIsVideo = false
                    )
                }
            } else {
                val safeIndex = _uiState.value.currentWallpaperIndex.coerceIn(0, updatedList.lastIndex)
                _uiState.update {
                    it.copy(wallpaperNames = updatedList, currentWallpaperIndex = safeIndex)
                }
                loadWallpaperAt(safeIndex)
            }
            restartSlideshowIfNeeded()
        }
    }

    fun selectWallpaper(index: Int) {
        val list = _uiState.value.wallpaperNames
        if (index in list.indices) {
            loadWallpaperAt(index)
        }
    }

    fun nextWallpaper() {
        val list = _uiState.value.wallpaperNames
        if (list.size <= 1) return
        val nextIndex = (_uiState.value.currentWallpaperIndex + 1) % list.size
        loadWallpaperAt(nextIndex)
    }

    fun setSlideshowInterval(seconds: Int) {
        prefs.slideshowIntervalSec = seconds
        _uiState.update { it.copy(slideshowIntervalSec = seconds) }
        restartSlideshowIfNeeded()
    }

    fun setWallpaperFitMode(mode: String) {
        prefs.wallpaperFitMode = mode
        _uiState.update { it.copy(wallpaperFitMode = mode) }
    }

    private fun restartSlideshowIfNeeded() {
        slideshowJob?.cancel()
        val intervalSec = _uiState.value.slideshowIntervalSec
        val count = _uiState.value.wallpaperNames.size
        if (intervalSec > 0 && count > 1) {
            slideshowJob = viewModelScope.launch {
                while (true) {
                    delay(intervalSec * 1000L)
                    nextWallpaper()
                }
            }
        }
    }

    private fun loadWallpaperAt(index: Int) {
        val list = _uiState.value.wallpaperNames
        val fileName = list.getOrNull(index) ?: return
        val isVideo = wallpaperHelper.isVideoFile(fileName)
        val filePath = wallpaperHelper.getMediaFile(fileName).absolutePath

        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                wallpaperHelper.loadBitmap(fileName, maxSize = 1080)
            }
            _uiState.update {
                it.copy(
                    currentWallpaperIndex = index,
                    currentWallpaperBitmap = bitmap,
                    currentWallpaperFilePath = filePath,
                    currentWallpaperIsVideo = isVideo
                )
            }
        }
    }

    fun isVideoFile(fileName: String): Boolean = wallpaperHelper.isVideoFile(fileName)

    // Đọc ảnh nhỏ làm thumbnail trong màn hình Cài đặt
    suspend fun loadThumbnail(fileName: String): ImageBitmap? = withContext(Dispatchers.IO) {
        wallpaperHelper.loadBitmap(fileName, maxSize = 260)
    }

    // --- Quản lý Điều khiển Nhạc (MediaSession hệ thống) ---

    fun setAutoPauseMusicAt30s(enabled: Boolean) {
        prefs.autoPauseMusicAt30s = enabled
        _uiState.update { it.copy(autoPauseMusicAt30s = enabled) }
    }

    fun openMediaPermissionSettings() {
        systemMedia.openPermissionSettings()
    }

    fun toggleMediaPlayPause() {
        delayedResumeJob?.cancel()
        systemMedia.togglePlayPause()
    }

    fun skipNextMedia() {
        systemMedia.skipNext()
    }

    fun skipPreviousMedia() {
        systemMedia.skipPrevious()
    }

    fun openSpotifyApp() {
        systemMedia.openSpotifyApp()
    }

    override fun onCleared() {
        super.onCleared()
        dndHelper.restoreDnd()
        alertHelper.stopAlert()
        systemMedia.release()
    }
}
