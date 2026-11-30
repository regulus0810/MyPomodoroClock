package com.example.mypomodoroclock.system

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Phát âm báo nhẹ và rung khi hết phiên Tập trung.
 */
class AlertHelper(private val context: Context) {

    private var activeRingtone: Ringtone? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /**
     * Kích hoạt chuông nhẹ và/hoặc rung theo tùy chọn trong Cài đặt.
     */
    fun playAlert(playSound: Boolean, vibrate: Boolean) {
        stopAlert()

        if (playSound) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

                if (uri != null) {
                    activeRingtone = RingtoneManager.getRingtone(context, uri)?.apply {
                        // Dùng luồng ALARM để đảm bảo âm báo không bị im lặng khi vừa thoát DND
                        audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        play()
                    }
                }
            } catch (_: Exception) {
                // Tránh crash nếu máy không có nhạc chuông mặc định
            }
        }

        if (vibrate) {
            try {
                // Nhịp rung 3 lần ngắn nhẹ nhàng (ngừng 0ms -> rung 350ms -> nghỉ 200ms -> ...)
                val pattern = longArrayOf(0, 350, 200, 350, 200, 500)
                val effect = VibrationEffect.createWaveform(pattern, -1) // -1 = không lặp vô hạn
                vibrator?.vibrate(effect)
            } catch (_: Exception) {
                // Bỏ qua nếu thiết bị không hỗ trợ rung
            }
        }
    }

    /**
     * Dừng ngay chuông và rung khi người dùng xác nhận.
     */
    fun stopAlert() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        } finally {
            activeRingtone = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }
}
