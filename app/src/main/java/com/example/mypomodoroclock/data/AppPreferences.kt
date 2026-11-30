package com.example.mypomodoroclock.data

import android.content.Context
import org.json.JSONArray

/**
 * Lưu trữ cài đặt của app vào SharedPreferences để mở lại không bị mất.
 */
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("pomodoro_clock_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_FOCUS_MINUTES = "focus_minutes"
        private const val KEY_AUTO_DND = "auto_dnd"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_VIBRATE_ENABLED = "vibrate_enabled"
        private const val KEY_SLIDESHOW_SEC = "slideshow_sec"
        private const val KEY_WALLPAPERS = "wallpapers_json"
        private const val KEY_WALLPAPER_FIT_MODE = "wallpaper_fit_mode"
        private const val KEY_LINKED_FOLDER_URI = "linked_folder_uri"
        private const val KEY_IMPORTED_DOC_IDS = "imported_doc_ids"
        private const val KEY_AUTO_PAUSE_30S = "auto_pause_music_30s"

        // Giá trị đặc biệt cho chế độ đổi ảnh
        const val SLIDESHOW_OFF = 0
        const val SLIDESHOW_ON_SESSION_START = -1

        // Kiểu căn chỉnh ảnh trên màn hình ngoài
        const val FIT_BLUR = "fit_blur"
        const val CROP_FILL = "crop_fill"
    }

    // Thời gian tập trung (mặc định 25 phút)
    var focusMinutes: Int
        get() = prefs.getInt(KEY_FOCUS_MINUTES, 25).coerceIn(1, 120)
        set(value) = prefs.edit().putInt(KEY_FOCUS_MINUTES, value.coerceIn(1, 120)).apply()

    // Tự động bật Không làm phiền khi đang tập trung
    var autoDndEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DND, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DND, value).apply()

    // Phát chuông báo khi hết giờ
    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    // Rung nhẹ khi hết giờ
    var vibrateEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATE_ENABLED, value).apply()

    // Chu kỳ đổi ảnh nền (giây): 0 = tắt, -1 = đổi mỗi phiên mới, >0 = số giây
    var slideshowIntervalSec: Int
        get() = prefs.getInt(KEY_SLIDESHOW_SEC, SLIDESHOW_OFF)
        set(value) = prefs.edit().putInt(KEY_SLIDESHOW_SEC, value).apply()

    // Kiểu hiển thị ảnh nền trên màn hình ngoài (mặc định: vừa khít không cắt/méo ảnh)
    var wallpaperFitMode: String
        get() = prefs.getString(KEY_WALLPAPER_FIT_MODE, FIT_BLUR) ?: FIT_BLUR
        set(value) = prefs.edit().putString(KEY_WALLPAPER_FIT_MODE, value).apply()

    // Danh sách tên file ảnh nền theo thứ tự (dùng JSONArray để giữ đúng thứ tự)
    var wallpaperNames: List<String>
        get() {
            val raw = prefs.getString(KEY_WALLPAPERS, "[]") ?: "[]"
            return try {
                val array = JSONArray(raw)
                List(array.length()) { index -> array.getString(index) }
            } catch (_: Exception) {
                emptyList()
            }
        }
        set(value) {
            val array = JSONArray()
            value.forEach { array.put(it) }
            prefs.edit().putString(KEY_WALLPAPERS, array.toString()).apply()
        }

    // Đường dẫn Folder đã liên kết để tự động cập nhật khi có ảnh mới
    var linkedFolderUri: String?
        get() = prefs.getString(KEY_LINKED_FOLDER_URI, null)
        set(value) = prefs.edit().putString(KEY_LINKED_FOLDER_URI, value).apply()

    // Lưu mã định danh (docId) các ảnh đã đồng bộ từ Folder để không nạp trùng
    var importedFolderDocIds: Set<String>
        get() = HashSet(prefs.getStringSet(KEY_IMPORTED_DOC_IDS, emptySet()) ?: emptySet())
        set(value) = prefs.edit().putStringSet(KEY_IMPORTED_DOC_IDS, HashSet(value)).apply()

    // Tự động dừng nhạc khi còn 30s cuối và phát lại sau khi chuông rung xong 2s
    var autoPauseMusicAt30s: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PAUSE_30S, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PAUSE_30S, value).apply()
}
