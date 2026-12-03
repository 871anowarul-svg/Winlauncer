package com.example.winlauncher

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
class OrientationService : Service() {
    private var overlay: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("land", "Landscape", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "land") else Notification.Builder(this)
        startForeground(
            1,
            n.setContentTitle("Landscape mode on")
                .setSmallIcon(android.R.drawable.ic_menu_rotate)
                .build()
        )
        if (overlay == null) addOverlay()
        return START_STICKY
    }

    private fun addOverlay() {
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val lp = WindowManager.LayoutParams(
                1, 1,
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.TOP or Gravity.START
            lp.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            val v = View(this)
            wm.addView(v, lp)
            overlay = v
        } catch (e: Exception) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        try {
            overlay?.let { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) }
        } catch (_: Exception) {}
        overlay = null
        super.onDestroy()
    }
}