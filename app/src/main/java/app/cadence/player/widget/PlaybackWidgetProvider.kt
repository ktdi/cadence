package app.cadence.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.cadence.player.MainActivity
import app.cadence.player.R
import app.cadence.player.playback.PlaybackService

class PlaybackWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREV -> {
                val service = Intent(context, PlaybackService::class.java)
                context.startService(service)
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_WIDGET_ACTION, intent.action)
                }
                context.startActivity(launch)
                requestUpdate(context)
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.cadence.player.WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "app.cadence.player.WIDGET_NEXT"
        const val ACTION_PREV = "app.cadence.player.WIDGET_PREV"
        const val EXTRA_WIDGET_ACTION = "widget_action"

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlaybackWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it, title = null, artist = null, playing = null) }
        }

        fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            title: String? = WidgetState.title,
            artist: String? = WidgetState.artist,
            playing: Boolean? = WidgetState.playing,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_playback)
            views.setTextViewText(R.id.widget_title, title ?: "Cadence")
            views.setTextViewText(R.id.widget_artist, artist ?: "Nothing playing")
            views.setImageViewResource(
                R.id.widget_play,
                if (playing == true) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            views.setOnClickPendingIntent(R.id.widget_play, broadcast(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, broadcast(context, ACTION_PREV, 3))
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_title, open)
            manager.updateAppWidget(widgetId, views)
        }

        private fun broadcast(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, PlaybackWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}

object WidgetState {
    @Volatile var title: String = "Cadence"
    @Volatile var artist: String = "Nothing playing"
    @Volatile var playing: Boolean = false
}
