package com.example.motioncues

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: tap to toggle the dots from the notification shade. */
class MotionTileService : TileService() {

    override fun onStartListening() = refreshTile()

    override fun onClick() {
        if (MotionCueService.running) {
            MotionCueService.stop(this)
        } else if (!Settings.canDrawOverlays(this)) {
            openOverlaySettings()
            return
        } else {
            MotionCueService.start(this)
        }
        // Service updates the tile itself once it starts/stops; set optimistic state now.
        qsTile?.apply {
            state = if (MotionCueService.running) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            updateTile()
        }
    }

    private fun refreshTile() {
        qsTile?.apply {
            state = if (MotionCueService.running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Motion Cues"
            updateTile()
        }
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestUpdate(ctx: Context) {
            requestListeningState(ctx, ComponentName(ctx, MotionTileService::class.java))
        }
    }
}
