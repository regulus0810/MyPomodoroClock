package com.example.mypomodoroclock.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mypomodoroclock.data.AppPreferences
import com.example.mypomodoroclock.viewmodel.ClockUiState
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Trang Cài đặt chi tiết hiển thị khi mở màn hình chính của Z Flip 5.
 */
@Composable
fun SettingsScreen(
    state: ClockUiState,
    onSetFocusMinutes: (Int) -> Unit,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onAddWallpapers: (List<Uri>) -> Unit,
    onAddWallpapersFromFolder: (Uri) -> Unit,
    onSyncLinkedFolder: () -> Unit,
    onSelectWallpaper: (Int) -> Unit,
    onDeleteWallpaper: (String) -> Unit,
    onClearAllWallpapers: () -> Unit,
    onSetSlideshowInterval: (Int) -> Unit,
    onSetWallpaperFitMode: (String) -> Unit,
    onSetAutoDnd: (Boolean) -> Unit,
    onOpenDndPermission: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrateEnabled: (Boolean) -> Unit,
    onTestAlert: () -> Unit,
    onOpenMediaPermission: () -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onSetAutoPauseAt30s: (Boolean) -> Unit,
    isVideoFile: (String) -> Boolean,
    loadThumbnail: suspend (String) -> ImageBitmap?
) {
    // Bộ chọn nhiều ảnh lẻ từ thư viện điện thoại
    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddWallpapers(uris)
        }
    }

    // Bộ chọn cả thư mục (Folder) chứa nhiều ảnh
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onAddWallpapersFromFolder(treeUri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Cài đặt Pomodoro & Z Flip 5",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Gập máy lại để dùng giao diện đồng hồ tối giản ở màn hình ngoài.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 1. Thẻ xem nhanh trạng thái bộ đếm hiện tại
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Bộ đếm hiện tại", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val mins = state.remainingSeconds / 60
                    val secs = state.remainingSeconds % 60
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onToggleStartPause) {
                        Text(
                            when {
                                state.isFinished -> "Xác nhận"
                                state.isRunning -> "Tạm dừng"
                                else -> "Bắt đầu"
                            }
                        )
                    }
                    OutlinedButton(onClick = onReset) {
                        Text("Đặt lại")
                    }
                }
            }
        }

        // 2. Cài đặt thời gian Tập trung (1 chế độ)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Thời gian Tập trung: ${state.focusMinutes} phút",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Các nút chọn nhanh phổ biến
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 15, 25, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = state.focusMinutes == mins,
                            onClick = { onSetFocusMinutes(mins) },
                            label = { Text("${mins}p") }
                        )
                    }
                }

                // Thanh kéo chỉnh tự do từ 1 đến 120 phút
                Slider(
                    value = state.focusMinutes.toFloat(),
                    onValueChange = { onSetFocusMinutes(it.roundToInt()) },
                    valueRange = 1f..120f
                )
            }
        }

        // 3. Kho nhiều ảnh nền & chu kỳ tự đổi
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kho ảnh & video nền (${state.wallpaperNames.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.wallpaperNames.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAllWallpapers,
                            enabled = !state.isImportingWallpapers,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Xóa hết", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 2 nút chọn kết hợp: Chọn ảnh/video lẻ & Chọn cả Folder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            multiImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        enabled = !state.isImportingWallpapers,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("+ Chọn ảnh/video", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = { folderPicker.launch(null) },
                        enabled = !state.isImportingWallpapers,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("+ Chọn Folder", fontSize = 13.sp)
                    }
                }

                if (state.linkedFolderName != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tự động đồng bộ: ${state.linkedFolderName}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onSyncLinkedFolder,
                            enabled = !state.isImportingWallpapers,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Đồng bộ", fontSize = 12.sp)
                        }
                    }
                }

                if (state.isImportingWallpapers) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Đang nạp ảnh/video từ máy...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (state.wallpaperNames.isEmpty()) {
                    Text(
                        text = "Chưa có ảnh/video nào. Hãy chọn lẻ hoặc chọn cả Folder chứa ảnh và video .mp4.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(state.wallpaperNames, key = { _, name -> name }) { index, name ->
                            WallpaperThumbnailItem(
                                fileName = name,
                                isVideo = isVideoFile(name),
                                isSelected = index == state.currentWallpaperIndex,
                                loadThumbnail = loadThumbnail,
                                onSelect = { onSelectWallpaper(index) },
                                onDelete = { onDeleteWallpaper(name) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Tự động đổi ảnh nền:", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))

                val intervalOptions = listOf(
                    AppPreferences.SLIDESHOW_OFF to "Không tự đổi",
                    60 to "1 phút",
                    300 to "5 phút",
                    AppPreferences.SLIDESHOW_ON_SESSION_START to "Mỗi phiên mới"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    intervalOptions.forEach { (sec, label) ->
                        FilterChip(
                            selected = state.slideshowIntervalSec == sec,
                            onClick = { onSetSlideshowInterval(sec) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Hiển thị ảnh trên màn hình ngoài:", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))

                val fitOptions = listOf(
                    AppPreferences.FIT_BLUR to "Vừa khít (Nền mờ)",
                    AppPreferences.CROP_FILL to "Lấp đầy màn hình"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fitOptions.forEach { (mode, label) ->
                        FilterChip(
                            selected = state.wallpaperFitMode == mode,
                            onClick = { onSetWallpaperFitMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // 4. Chặn thông báo (Không làm phiền - DND)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tự động Không làm phiền (DND)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Bật khi Tập trung, tự tắt khi dừng hoặc thoát app.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.autoDndEnabled,
                        onCheckedChange = onSetAutoDnd
                    )
                }

                if (!state.hasDndPermission) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenDndPermission,
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Chưa cấp quyền DND — Bấm để cấp ngay")
                    }
                }
            }
        }

        // 5. Chuông & Rung báo hết giờ
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Báo khi hết giờ", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kêu chuông nhẹ", fontSize = 14.sp)
                    Switch(checked = state.soundEnabled, onCheckedChange = onSetSoundEnabled)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rung nhẹ", fontSize = 14.sp)
                    Switch(checked = state.vibrateEnabled, onCheckedChange = onSetVibrateEnabled)
                }

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = onTestAlert) {
                    Text("Thử chuông & rung")
                }
            }
        }

        // 6. Điều khiển nhạc qua hệ thống (Spotify Free & Media khác)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Điều khiển Nhạc (Spotify & Media)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))

                val playback = state.mediaPlayback
                if (!playback.hasPermission) {
                    Text(
                        text = "Cấp quyền 'Truy cập thông báo' để app đọc tên bài hát, ảnh bìa và điều khiển nhạc Spotify chạy nền (không cần tài khoản Premium).",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onOpenMediaPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cấp quyền đọc nhạc ngay")
                    }
                } else {
                    val statusText = if (playback.hasActiveSession) {
                        val stateWord = if (playback.isPaused) "Đang tạm dừng" else "Đang phát"
                        "$stateWord (${playback.sourceAppName}): ${playback.trackName.ifBlank { "Không rõ tên bài" }}"
                    } else {
                        "Đã cấp quyền đọc nhạc. Hãy mở Spotify phát 1 bài để đồng bộ."
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = onOpenSpotifyApp) {
                        Text("Mở ứng dụng Spotify")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dừng nhạc ở 30s cuối", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Tự tạm dừng ở 30s cuối và bật lại sau khi chuông rung xong 2s.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.autoPauseMusicAt30s,
                        onCheckedChange = onSetAutoPauseAt30s
                    )
                }
            }
        }
    }
}

/**
 * Ô ảnh nhỏ (thumbnail) trong danh sách kho ảnh nền, có nút X để xóa.
 */
@Composable
private fun WallpaperThumbnailItem(
    fileName: String,
    isVideo: Boolean,
    isSelected: Boolean,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = fileName) {
        value = loadThumbnail(fileName)
    }

    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onSelect() }
    ) {
        val bitmap = bitmapState.value
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.DarkGray)
            )
        }

        // Nhãn nhỏ phân biệt file Video .mp4 với ảnh tĩnh
        if (isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text("▶", color = Color.White, fontSize = 10.sp)
            }
        }

        // Nút xóa ở góc trên bên phải
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.7f))
                .clickable { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Text("×", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
