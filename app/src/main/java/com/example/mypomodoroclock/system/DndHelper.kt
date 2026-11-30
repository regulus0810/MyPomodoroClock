package com.example.mypomodoroclock.system

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Điều khiển chế độ Không làm phiền (Do Not Disturb) của hệ thống Android.
 */
class DndHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    // Lưu lại trạng thái DND trước khi app can thiệp để khôi phục đúng như ban đầu
    private var previousFilter: Int? = null
    private var isManagedByApp = false

    /**
     * Kiểm tra xem người dùng đã cấp quyền quản lý DND cho app chưa.
     */
    fun hasPermission(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    /**
     * Mở trang Cài đặt hệ thống để người dùng gạt công tắc cấp quyền DND.
     */
    fun openPermissionSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Bật chế độ Không làm phiền (chặn thông báo thường, vẫn giữ báo thức & cuộc gọi ưu tiên).
     */
    fun enableDnd() {
        if (!hasPermission() || isManagedByApp) return
        try {
            previousFilter = notificationManager.currentInterruptionFilter
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            isManagedByApp = true
        } catch (_: SecurityException) {
            isManagedByApp = false
        }
    }

    /**
     * Tắt DND và trả lại trạng thái thông báo trước đó cho máy.
     */
    fun restoreDnd() {
        if (!hasPermission() || !isManagedByApp) return
        try {
            val targetFilter = previousFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            notificationManager.setInterruptionFilter(targetFilter)
        } catch (_: SecurityException) {
            // Bỏ qua nếu quyền bị thu hồi đột ngột
        } finally {
            isManagedByApp = false
            previousFilter = null
        }
    }
}
