package dev.freeform.launcher

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class FavoritesTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "FreeForm Favorites"
            state = Tile.STATE_ACTIVE
            icon = Icon.createWithResource(this@FavoritesTileService, android.R.drawable.ic_menu_view)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, FavoritesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            this, 7102, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pending)
    }
}
