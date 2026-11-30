package edu.utcj.acceso.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.AndroidEntryPoint
import edu.utcj.acceso.MainActivity
import edu.utcj.acceso.R
import edu.utcj.acceso.data.device.DeviceRole
import edu.utcj.acceso.data.device.DeviceStore
import javax.inject.Inject

/**
 * Accesos directos al reverso de la credencial (el código): atajo del launcher y tile de
 * Ajustes rápidos. Ambos abren [MainActivity] con [ACTION_SHOW_CODE].
 */
object QuickAccess {
    const val ACTION_SHOW_CODE = "edu.utcj.acceso.action.SHOW_CODE"
    private const val SHORTCUT_ID = "show_code"

    fun showCodeIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_SHOW_CODE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    /** Atajo dinámico: solo existe en teléfonos de alumno (el ID de la app cambia en debug). */
    fun publishShortcut(context: Context) {
        val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(context.getString(R.string.shortcut_show_code_short))
            .setLongLabel(context.getString(R.string.shortcut_show_code_long))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_code))
            .setIntent(showCodeIntent(context))
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
    }

    fun removeShortcut(context: Context) {
        ShortcutManagerCompat.removeAllDynamicShortcuts(context)
    }
}

/** Tile «Mi código UTCJ». En un teléfono de caseta aparece como no disponible. */
@AndroidEntryPoint
class ShowCodeTileService : TileService() {

    @Inject lateinit var device: DeviceStore

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val student = device.role.value == DeviceRole.STUDENT
        tile.state = if (student) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(if (student) R.string.tile_show_code_subtitle else R.string.tile_show_code_unavailable)
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (device.role.value != DeviceRole.STUDENT) return
        val intent = QuickAccess.showCodeIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
