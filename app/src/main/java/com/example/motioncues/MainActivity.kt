package com.example.motioncues

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var toggle: Button
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Motion Cues"
            textSize = 28f
        })
        status = TextView(this).apply { textSize = 14f; setPadding(0, pad / 2, 0, pad) }
        root.addView(status)

        toggle = Button(this).apply { setOnClickListener { onToggle() } }
        root.addView(toggle)

        addSlider(root, "Sensitivity", Prefs.SENSITIVITY, 1, 100, 50)
        addSlider(root, "Dot size", Prefs.DOT_SIZE, 3, 14, 7)
        addSlider(root, "Opacity", Prefs.OPACITY, 20, 100, 70)
        addSlider(root, "Dots per side", Prefs.DOT_COUNT, 3, 12, 6)

        root.addView(TextView(this).apply {
            text = "Tip: portrait or landscape both work. Dots slide opposite to the " +
                "vehicle's acceleration, so they match what your inner ear feels."
            textSize = 12f
            gravity = Gravity.START
            setPadding(0, pad, 0, 0)
        })

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val canOverlay = Settings.canDrawOverlays(this)
        toggle.text = if (MotionCueService.running) "Turn off" else "Turn on"
        status.text = when {
            !canOverlay -> "Needs \"Display over other apps\" permission."
            MotionCueService.running -> "Running. Dots are showing over other apps."
            else -> "Off."
        }
    }

    private fun onToggle() {
        if (MotionCueService.running) {
            MotionCueService.stop(this)
            toggle.postDelayed({ refreshUi() }, 200)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        MotionCueService.start(this)
        toggle.postDelayed({ refreshUi() }, 300)
    }

    private fun addSlider(root: LinearLayout, label: String, key: String, min: Int, max: Int, def: Int) {
        val title = TextView(this).apply { setPadding(0, 40, 0, 0) }
        val bar = SeekBar(this)
        bar.max = max - min
        bar.progress = Prefs.get(this, key, def) - min
        title.text = "$label: ${bar.progress + min}"
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                title.text = "$label: ${p + min}"
                Prefs.set(this@MainActivity, key, p + min)
                MotionCueService.refresh(this@MainActivity)
            }
            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = Unit
        })
        root.addView(title)
        root.addView(bar)
    }
}
