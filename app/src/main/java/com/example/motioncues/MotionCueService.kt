package com.example.motioncues

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class MotionCueService : Service(), SensorEventListener {

    private lateinit var wm: WindowManager
    private lateinit var sm: SensorManager
    private var dots: DotsView? = null

    // Smoothed acceleration (m/s^2) in screen axes, plus spring state for the dots.
    private var ax = 0f
    private var ay = 0f
    private var posX = 0f
    private var posY = 0f
    private var velX = 0f
    private var velY = 0f
    private var lastTs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        startInForeground()
        addOverlay()
        val sensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        running = true
        MotionTileService.requestUpdate(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        applyPrefs()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        MotionTileService.requestUpdate(this)
        sm.unregisterListener(this)
        dots?.let { runCatching { wm.removeView(it) } }
        dots = null
        super.onDestroy()
    }

    private fun density() = resources.displayMetrics.density

    private fun applyPrefs() {
        dots?.apply {
            dotRadiusPx = Prefs.get(this@MotionCueService, Prefs.DOT_SIZE, 7) * density()
            alphaPercent = Prefs.get(this@MotionCueService, Prefs.OPACITY, 70)
            dotsPerEdge = Prefs.get(this@MotionCueService, Prefs.DOT_COUNT, 6)
            invalidate()
        }
    }

    private fun addOverlay() {
        val view = DotsView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Not touchable / focusable: taps pass through to the app underneath.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(view, params)
        dots = view
        applyPrefs()
    }

    override fun onSensorChanged(e: SensorEvent) {
        // Device axes: x = right, y = up (portrait). Remap to current screen rotation.
        var sx = e.values[0]
        var sy = e.values[1]
        @Suppress("DEPRECATION")
        when (wm.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> { val t = sx; sx = -sy; sy = t }
            Surface.ROTATION_180 -> { sx = -sx; sy = -sy }
            Surface.ROTATION_270 -> { val t = sx; sx = sy; sy = -t }
        }

        // Low-pass filter to ignore hand jitter and road buzz.
        val a = 0.12f
        ax += a * (sx - ax)
        ay += a * (sy - ay)

        val now = e.timestamp
        val dt = if (lastTs == 0L) 0.016f else ((now - lastTs) / 1e9f).coerceIn(0.001f, 0.05f)
        lastTs = now

        // Dots move opposite to the vehicle's acceleration (as on iOS Vehicle Motion Cues).
        // Screen x grows right, screen y grows down => x flips sign, y does not.
        val sens = Prefs.get(this, Prefs.SENSITIVITY, 50)
        val gainPx = (sens / 50f) * 14f * density() // px of travel per m/s^2
        val maxTravel = 60f * density()
        val targetX = (-ax * gainPx).coerceIn(-maxTravel, maxTravel)
        val targetY = (ay * gainPx).coerceIn(-maxTravel, maxTravel)

        // Critically-damped-ish spring so dots glide and settle back smoothly.
        val k = 90f
        val c = 18f
        velX += (k * (targetX - posX) - c * velX) * dt
        velY += (k * (targetY - posY) - c * velY) * dt
        posX += velX * dt
        posY += velY * dt

        dots?.apply {
            offsetX = posX
            offsetY = posY
            invalidate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startInForeground() {
        val channelId = "motion_cues"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Motion Cues", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Motion Cues is on")
            .setContentText("Tap to adjust")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(open)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel, "Turn off",
                PendingIntent.getService(
                    this, 1,
                    Intent(this, MotionCueService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOngoing(true)
            .build()
        startForeground(1, n)
    }

    companion object {
        @Volatile var running = false
        const val ACTION_STOP = "com.example.motioncues.STOP"

        fun start(ctx: Context) =
            ctx.startForegroundService(Intent(ctx, MotionCueService::class.java))

        fun refresh(ctx: Context) {
            if (running) ctx.startService(Intent(ctx, MotionCueService::class.java))
        }

        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, MotionCueService::class.java))
    }
}
