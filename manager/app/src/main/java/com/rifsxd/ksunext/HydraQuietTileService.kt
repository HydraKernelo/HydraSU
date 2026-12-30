package com.rifsxd.ksunext

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.rifsxd.ksunext.ui.screen.enterQuietInspectionMode
import com.rifsxd.ksunext.ui.screen.exitQuietInspectionMode
import com.rifsxd.ksunext.ui.screen.isQuietModeActive
import java.util.concurrent.Executors

internal fun requestHydraQuietTileRefresh(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.packageName, HydraQuietTileService::class.java.name),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.N)
class HydraQuietTileService : TileService() {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var busy = false

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (busy) return
        val managerReady = runCatching { Natives.isManager }.getOrDefault(false)
        if (!managerReady) {
            Toast.makeText(
                applicationContext,
                getString(R.string.hydra_quiet_tile_unavailable),
                Toast.LENGTH_SHORT,
            ).show()
            updateTileState()
            return
        }
        busy = true
        val appCtx = applicationContext
        executor.execute {
            val message = runCatching {
                val active = isQuietModeActive(appCtx)
                val (_, msg) = if (active) {
                    exitQuietInspectionMode(appCtx)
                } else {
                    enterQuietInspectionMode(appCtx, alsoHideIcon = false)
                }
                msg
            }.getOrElse { err ->
                err.message ?: getString(R.string.hydra_quiet_tile_unavailable)
            }
            mainHandler.post {
                busy = false
                updateTileState()
                Toast.makeText(appCtx, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val managerReady = runCatching { Natives.isManager }.getOrDefault(false)
        tile.label = getString(R.string.hydra_quiet_tile_label)
        tile.icon = Icon.createWithResource(applicationContext, R.drawable.ic_hydra_quiet_tile)
        if (!managerReady) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.hydra_quiet_tile_unavailable)
            }
        } else {
            val active = runCatching { isQuietModeActive(applicationContext) }.getOrDefault(false)
            tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(
                    if (active) R.string.hydra_quiet_tile_on else R.string.hydra_quiet_tile_off
                )
            }
        }
        tile.updateTile()
    }
}
