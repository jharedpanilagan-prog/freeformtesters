package dev.freeform.launcher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class FavoritesTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "FreeForm Favorites"
            state = Tile.STATE_ACTIVE
            icon = android.graphics.drawable.Icon.createWithResource(this@FavoritesTileService, android.R.drawable.ic_menu_view)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            val settings = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivityAndCollapse(settings)
            return
        }
        try {
            startForegroundService(Intent(this, FloatingFavoritesService::class.java))
        } catch (_: Throwable) {
            val intent = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivityAndCollapse(intent)
        }
    }
}
