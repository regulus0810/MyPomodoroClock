package com.example.mypomodoroclock

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.example.mypomodoroclock.ui.CoverScreen
import com.example.mypomodoroclock.ui.SettingsScreen
import com.example.mypomodoroclock.ui.theme.MyPomodoroClockTheme
import com.example.mypomodoroclock.viewmodel.ClockViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: ClockViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Luôn giữ màn hình sáng khi app đang mở (kiểu đồng hồ để bàn)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // ViewModel giúp giữ nguyên bộ đếm khi gập/mở Z Flip 5
        viewModel = ViewModelProvider(this)[ClockViewModel::class.java]

        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsState()

            MyPomodoroClockTheme {
                // Tự động nhận diện kích thước màn hình để chia giao diện Z Flip 5
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isCoverScreen = maxWidth < 500.dp && maxHeight < 500.dp

                    if (isCoverScreen) {
                        CoverScreen(
                            state = state,
                            onToggleStartPause = viewModel::toggleStartPause,
                            onReset = viewModel::resetTimer,
                            onNextWallpaper = viewModel::nextWallpaper,
                            onOpenDndPermission = viewModel::openDndPermissionSettings,
                            onOpenMediaPermission = viewModel::openMediaPermissionSettings,
                            onOpenSpotifyApp = viewModel::openSpotifyApp,
                            onToggleMediaPlayPause = viewModel::toggleMediaPlayPause,
                            onSkipNextMedia = viewModel::skipNextMedia,
                            onSkipPrevMedia = viewModel::skipPreviousMedia
                        )
                    } else {
                        SettingsScreen(
                            state = state,
                            onSetFocusMinutes = viewModel::setFocusMinutes,
                            onToggleStartPause = viewModel::toggleStartPause,
                            onReset = viewModel::resetTimer,
                            onAddWallpapers = viewModel::addWallpapers,
                            onAddWallpapersFromFolder = viewModel::addWallpapersFromFolder,
                            onSyncLinkedFolder = viewModel::syncLinkedFolder,
                            onSelectWallpaper = viewModel::selectWallpaper,
                            onDeleteWallpaper = viewModel::deleteWallpaper,
                            onClearAllWallpapers = viewModel::clearAllWallpapers,
                            onSetSlideshowInterval = viewModel::setSlideshowInterval,
                            onSetWallpaperFitMode = viewModel::setWallpaperFitMode,
                            onSetAutoDnd = viewModel::setAutoDndEnabled,
                            onOpenDndPermission = viewModel::openDndPermissionSettings,
                            onSetSoundEnabled = viewModel::setSoundEnabled,
                            onSetVibrateEnabled = viewModel::setVibrateEnabled,
                            onTestAlert = viewModel::testAlert,
                            onOpenMediaPermission = viewModel::openMediaPermissionSettings,
                            onOpenSpotifyApp = viewModel::openSpotifyApp,
                            onSetAutoPauseAt30s = viewModel::setAutoPauseMusicAt30s,
                            isVideoFile = viewModel::isVideoFile,
                            loadThumbnail = viewModel::loadThumbnail
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Cập nhật lại quyền DND, quyền đọc nhạc & đồng bộ Folder ảnh khi quay về app
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        // Chỉ tắt DND khi người dùng thoát app thật sự (không tắt nếu chỉ đang gập/mở máy)
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }
}
