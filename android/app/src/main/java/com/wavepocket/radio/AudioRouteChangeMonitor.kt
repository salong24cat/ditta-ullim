package com.wavepocket.radio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.bluetooth.BluetoothA2dp
import androidx.core.content.ContextCompat

/**
 * Registers audio-route and internal command receivers only while the playback service is alive.
 * Call [close] from service teardown. It intentionally does not start a service or player itself.
 */
internal class AudioRouteChangeMonitor(
    context: Context,
    onPlaybackCommand: (String) -> Unit
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val routeReceiver = AudioRouteChangeReceiver()
    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val command = intent?.getStringExtra(AudioRouteChangeReceiver.EXTRA_COMMAND) ?: return
            if (command == AudioRouteChangeReceiver.COMMAND_PLAY || command == AudioRouteChangeReceiver.COMMAND_PAUSE) {
                onPlaybackCommand(command)
            }
        }
    }
    private var closed = false

    init {
        val routeFilter = IntentFilter().apply {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
        }
        // registerReceiver may deliver the sticky ACTION_HEADSET_PLUG immediately. Treat an
        // already-connected headset as baseline state, never as a request to start playback.
        val stickyHeadsetState = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_HEADSET_PLUG))
            ?.getIntExtra("state", -1)
        routeReceiver.suppressInitialHeadsetConnection = stickyHeadsetState == 1
        ContextCompat.registerReceiver(appContext, routeReceiver, routeFilter, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(
            appContext,
            commandReceiver,
            IntentFilter(AudioRouteChangeReceiver.ACTION_PLAYBACK_COMMAND),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun close() {
        if (closed) return
        closed = true
        appContext.unregisterReceiver(commandReceiver)
        appContext.unregisterReceiver(routeReceiver)
    }
}
