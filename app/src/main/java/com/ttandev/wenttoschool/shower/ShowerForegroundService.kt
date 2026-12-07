package com.ttandev.wenttoschool.shower

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ttandev.wenttoschool.MainActivity
import com.ttandev.wenttoschool.R

/**
 * Android 端实时活动替代方案：
 * 常驻前台服务通知（自带 Chronometer 实时计时 + 停止用水操作按钮 + 点击直达使用页），
 * 并前向兼容 Android 16 (API 36) Live Updates 推广通知标记。
 */
class ShowerForegroundService : Service() {
    companion object {
        const val CHANNEL_ID = "shower_live_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.ttandev.wenttoschool.SHOWER_START"
        const val ACTION_STOP_SERVICE = "com.ttandev.wenttoschool.SHOWER_STOP_SERVICE"
        const val ACTION_REQUEST_CLOSE = "com.ttandev.wenttoschool.SHOWER_REQUEST_CLOSE"
        const val EXTRA_DEVICE_NAME = "device_name"
        const val EXTRA_STARTED_AT = "started_at"

        @Volatile
        var onStopRequested: (() -> Unit)? = null

        fun start(context: Context, deviceName: String, startedAtMillis: Long) {
            val intent = Intent(context, ShowerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DEVICE_NAME, deviceName)
                putExtra(EXTRA_STARTED_AT, startedAtMillis)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ShowerForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REQUEST_CLOSE -> {
                onStopRequested?.invoke()
                return START_STICKY
            }
            ACTION_START -> {
                ensureChannel()
                val deviceName = intent.getStringExtra(EXTRA_DEVICE_NAME) ?: "洗刷刷设备"
                val startedAt = intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis())
                val notification = buildNotification(deviceName, startedAt)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "用水实时状态",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "正在用水时在通知栏和锁屏实时显示计时"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(deviceName: String, startedAtMillis: Long): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_shower_active", true)
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, ShowerForegroundService::class.java).apply {
            action = ACTION_REQUEST_CLOSE
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extras = Bundle().apply {
            // Android 16+ Live Updates 推广通知标记（低版本自动忽略）
            putBoolean("android.requestPromotedOngoing", true)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("正在用水 · $deviceName")
            .setContentText("点击返回洗刷刷页面或直接停止用水")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(startedAtMillis)
            .setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openPending)
            .addAction(0, "停止用水", stopPending)
            .addExtras(extras)
            .build()
    }
}
