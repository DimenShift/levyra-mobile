package com.dimension.levyra.mobile

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import java.net.URL

// Widgets da tela inicial: tocando agora, controles compactos e atalhos.
// Tocam/pausam/pulam sem abrir o app; tocar no widget abre o Levyra.

object WidgetUpdater {
    private var lastSignature = ""

    fun updateAll(ctx: Context?) {
        if (ctx == null) return
        try {
            val song = PlayerController.current
            val signature = (song?.id ?: "") + "|" + PlayerController.playing +
                "|" + (song?.title ?: "")
            if (signature == lastSignature) return
            lastSignature = signature
            val manager = AppWidgetManager.getInstance(ctx)
            listOf(NowPlayingWidget::class.java, ControlsWidget::class.java,
                ShortcutsWidget::class.java).forEach { cls ->
                val ids = manager.getAppWidgetIds(ComponentName(ctx, cls))
                ids.forEach { id ->
                    val provider = cls.getDeclaredConstructor().newInstance()
                        as AppWidgetProvider
                    provider.onUpdate(ctx, manager, intArrayOf(id))
                }
            }
            // capa em segundo plano, depois redesenha com a imagem
            val thumb = song?.thumb?.replace("w120-h120", "w300-h300")
            if (!thumb.isNullOrEmpty()) {
                Thread {
                    try {
                        val bmp = URL(thumb).openStream().use {
                            BitmapFactory.decodeStream(it) }
                        if (bmp != null) {
                            WidgetArt.bitmap = bmp
                            WidgetArt.songId = song.id
                            lastSignature = ""
                            updateAll(ctx)
                        }
                    } catch (e: Exception) { /* capa e enfeite */ }
                }.start()
            }
        } catch (e: Exception) { /* widget nunca quebra o app */ }
    }
}

object WidgetArt {
    var bitmap: android.graphics.Bitmap? = null
    var songId: String = ""
}

abstract class LevyraWidget : AppWidgetProvider() {
    abstract fun layoutId(): Int

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> { PlayerController.ensure(context); PlayerController.toggle() }
            ACTION_NEXT -> { PlayerController.ensure(context); PlayerController.next() }
            ACTION_PREV -> { PlayerController.ensure(context); PlayerController.prev() }
            else -> return
        }
        WidgetUpdater.updateAll(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager,
                          ids: IntArray) {
        ids.forEach { id -> manager.updateAppWidget(id, build(context)) }
    }

    private fun actionIntent(ctx: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(ctx, javaClass).setAction(action)
        return PendingIntent.getBroadcast(ctx, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openIntent(ctx: Context, tab: Int, openPlayer: Boolean): PendingIntent {
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("tab", tab).putExtra("openPlayer", openPlayer)
        return PendingIntent.getActivity(ctx, 100 + tab * 10 + if (openPlayer) 1 else 0,
            intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun build(ctx: Context): RemoteViews {
        val views = RemoteViews(ctx.packageName, layoutId())
        val song = PlayerController.current
        try {
            views.setTextViewText(R.id.widget_title,
                song?.title ?: "Levyra")
            views.setTextViewText(R.id.widget_artist,
                song?.artist ?: "Toca pra escolher uma musica")
            views.setImageViewResource(R.id.widget_play,
                if (PlayerController.playing) R.drawable.ic_notif_pause
                else R.drawable.ic_notif_play)
            val bmp = WidgetArt.bitmap
            if (bmp != null && song != null && WidgetArt.songId == song.id)
                views.setImageViewBitmap(R.id.widget_cover, bmp)
            views.setOnClickPendingIntent(R.id.widget_root, openIntent(ctx, 0, true))
            views.setOnClickPendingIntent(R.id.widget_play,
                actionIntent(ctx, ACTION_TOGGLE, 1))
            views.setOnClickPendingIntent(R.id.widget_next,
                actionIntent(ctx, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev,
                actionIntent(ctx, ACTION_PREV, 3))
            if (layoutId() == R.layout.widget_shortcuts) {
                views.setOnClickPendingIntent(R.id.widget_fav, openIntent(ctx, 2, false))
                views.setOnClickPendingIntent(R.id.widget_search, openIntent(ctx, 1, false))
                views.setOnClickPendingIntent(R.id.widget_party, openIntent(ctx, 3, false))
                views.setOnClickPendingIntent(R.id.widget_home, openIntent(ctx, 0, false))
            }
        } catch (e: Exception) { /* layout sem esse id: ignora */ }
        return views
    }

    companion object {
        const val ACTION_TOGGLE = "com.dimension.levyra.mobile.WIDGET_TOGGLE"
        const val ACTION_NEXT = "com.dimension.levyra.mobile.WIDGET_NEXT"
        const val ACTION_PREV = "com.dimension.levyra.mobile.WIDGET_PREV"
    }
}

class NowPlayingWidget : LevyraWidget() {
    override fun layoutId() = R.layout.widget_now_playing
}

class ControlsWidget : LevyraWidget() {
    override fun layoutId() = R.layout.widget_controls
}

class ShortcutsWidget : LevyraWidget() {
    override fun layoutId() = R.layout.widget_shortcuts
}
