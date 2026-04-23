package com.wordflow

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var stripView: FloatingStripView? = null

    val stagingWords = mutableListOf<String>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                "com.wordflow.SILENT_CAPTURE" -> {
                    val word = intent.getStringExtra("captured_word") ?: return
                    if (word.isNotBlank() && word !in stagingWords) {
                        stagingWords.add(word)
                        stripView?.updateBadge(stagingWords.size)
                        stripView?.playPulse()
                        vibrate()
                    }
                }
                "com.wordflow.REMOVE_STAGING" -> {
                    val word = intent.getStringExtra("remove_word") ?: return
                    stagingWords.remove(word)
                    stripView?.updateBadge(stagingWords.size)
                }
                "com.wordflow.CLEAR_STAGING" -> {
                    stagingWords.clear()
                    stripView?.updateBadge(0)
                }
                "com.wordflow.SAVE_SUCCESS" -> {
                    stripView?.playPulse()
                    vibrate()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        showStrip()

        val filter = IntentFilter().apply {
            addAction("com.wordflow.SILENT_CAPTURE")
            addAction("com.wordflow.REMOVE_STAGING")
            addAction("com.wordflow.CLEAR_STAGING")
            addAction("com.wordflow.SAVE_SUCCESS")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    private fun startForegroundNotification() {
        val channelId = "wordflow_floating"
        val channel = NotificationChannel(
            channelId, "WordFlow 悬浮条",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "悬浮条服务运行中"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("WordFlow")
            .setContentText("复制单词后点击右侧细条收录")
            .setSmallIcon(android.R.drawable.ic_menu_add)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .build()

        startForeground(1, notification)
    }

    private fun showStrip() {
        stripView = FloatingStripView(this)

        // 单击：静默收录
        stripView?.onStripClick = {
            val intent = Intent(this, CaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("mode", "silent")
            }
            startActivity(intent)
        }

        // 拉出：展开暂存列表
        stripView?.onStripPullOut = {
            if (stagingWords.isNotEmpty()) {
                val intent = Intent(this, CaptureActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("mode", "staging")
                    putStringArrayListExtra("words", ArrayList(stagingWords))
                }
                startActivity(intent)
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20   // 正值=从右边缘往内偏移
            y = 400
        }

        windowManager.addView(stripView, params)
        stripView?.enableDrag(windowManager, params)
    }

    private fun vibrate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager.defaultVibrator.vibrate(
                VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        stripView?.let { windowManager.removeView(it) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
