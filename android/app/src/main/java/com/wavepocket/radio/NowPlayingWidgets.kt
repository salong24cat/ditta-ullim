package com.wavepocket.radio

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/** Receivers for the two separately selectable launcher-widget sizes. */
class NowPlayingMiniWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NowPlayingWidgetSupport.refresh(context, manager, ids, false)
}

class NowPlayingCoverWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NowPlayingWidgetSupport.refresh(context, manager, ids, true)
}

/** Receives only explicit, immutable-token widget commands; playback remains owned by Media3. */
class NowPlayingWidgetActionReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val token = SessionToken(context, ComponentName(context, ScheduledPlaybackService::class.java))
        val future = runCatching { MediaController.Builder(context, token).buildAsync() }.getOrNull() ?: return
        future.addListener({
            runCatching {
                val controller = future.get()
                try {
                    when (action) {
                        ACTION_PLAY_PAUSE -> if (controller.isPlaying) controller.pause() else controller.play()
                        ACTION_PREVIOUS -> controller.seekToPreviousMediaItem()
                        ACTION_NEXT -> controller.seekToNextMediaItem()
                    }
                } finally {
                    controller.release()
                }
            }
            NowPlayingWidgetSupport.refreshAll(context)
        }, ContextCompat.getMainExecutor(context))
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.wavepocket.radio.widget.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.wavepocket.radio.widget.PREVIOUS"
        const val ACTION_NEXT = "com.wavepocket.radio.widget.NEXT"
    }
}

internal object NowPlayingWidgetSupport {
    private val pendingControllers = mutableMapOf<String, ListenableFuture<MediaController>>()

    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        refresh(context, manager, manager.getAppWidgetIds(ComponentName(context, NowPlayingMiniWidgetProvider::class.java)), false)
        refresh(context, manager, manager.getAppWidgetIds(ComponentName(context, NowPlayingCoverWidgetProvider::class.java)), true)
    }

    fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray, cover: Boolean) {
        if (ids.isEmpty()) return
        val key = if (cover) "cover" else "mini"
        synchronized(pendingControllers) {
            if (pendingControllers[key]?.isDone == false) return
            val token = SessionToken(context, ComponentName(context, ScheduledPlaybackService::class.java))
            val future = runCatching { MediaController.Builder(context, token).buildAsync() }.getOrElse {
                ids.forEach { id -> manager.updateAppWidget(id, render(context, id, cover, null, false)) }
                return
            }
            pendingControllers[key] = future
            future.addListener({
                val player = runCatching { future.get() }.getOrNull()
                ids.forEach { id -> manager.updateAppWidget(id, render(context, id, cover, player?.mediaMetadata, player?.isPlaying == true)) }
                player?.release()
                synchronized(pendingControllers) { pendingControllers.remove(key) }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    fun updateFromPlayer(context: Context, player: Player) {
        val manager = AppWidgetManager.getInstance(context)
        val metadata = player.mediaMetadata
        val playing = player.isPlaying
        listOf(
            NowPlayingMiniWidgetProvider::class.java to false,
            NowPlayingCoverWidgetProvider::class.java to true
        ).forEach { (provider, cover) ->
            manager.getAppWidgetIds(ComponentName(context, provider)).forEach { id ->
                manager.updateAppWidget(id, render(context, id, cover, metadata, playing))
            }
        }
    }

    private fun render(context: Context, id: Int, cover: Boolean, metadata: MediaMetadata?, playing: Boolean): RemoteViews {
        val layout = if (cover) R.layout.widget_now_playing_cover_4x2 else R.layout.widget_now_playing_mini_4x1
        val views = RemoteViews(context.packageName, layout)
        val title = metadata?.title?.toString()?.takeIf(String::isNotBlank) ?: "재생 중인 곡 없음"
        val artist = metadata?.artist?.toString()?.takeIf(String::isNotBlank) ?: "디따울림"
        views.setTextViewText(R.id.widget_track_title, title)
        views.setTextViewText(R.id.widget_track_artist, artist)
        views.setImageViewResource(R.id.widget_play_pause, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        val artBytes = metadata?.artworkData
        val artUri = metadata?.artworkUri
        val bitmap = runCatching {
            when {
                artBytes != null -> BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size)
                artUri != null -> context.contentResolver.openInputStream(artUri)?.use(BitmapFactory::decodeStream)
                else -> null
            }?.let { centerCrop(it, 256) }
        }.getOrNull()
        if (cover) {
            if (bitmap != null) views.setImageViewBitmap(R.id.widget_album_art, bitmap)
            else views.setImageViewResource(R.id.widget_album_art, R.drawable.ic_wavepocket_foreground)
        }
        listOf(R.id.widget_previous to NowPlayingWidgetActionReceiver.ACTION_PREVIOUS,
            R.id.widget_play_pause to NowPlayingWidgetActionReceiver.ACTION_PLAY_PAUSE,
            R.id.widget_next to NowPlayingWidgetActionReceiver.ACTION_NEXT).forEach { (viewId, action) ->
            val intent = Intent(context, NowPlayingWidgetActionReceiver::class.java).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            val pi = PendingIntent.getBroadcast(context, id * 10 + action.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(viewId, pi)
        }
        val launch = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_track_title, launch)
        return views
    }

    private fun centerCrop(source: Bitmap, size: Int): Bitmap {
        val scale = maxOf(size.toFloat() / source.width, size.toFloat() / source.height)
        val width = (source.width * scale).toInt().coerceAtLeast(size)
        val height = (source.height * scale).toInt().coerceAtLeast(size)
        val scaled = Bitmap.createScaledBitmap(source, width, height, true)
        val x = (width - size) / 2
        val y = (height - size) / 2
        return Bitmap.createBitmap(scaled, x, y, size, size)
    }
}
