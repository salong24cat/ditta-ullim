package com.wavepocket.radio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.bluetooth.BluetoothA2dp

/**
 * Optional audio-route playback policy adapter.
 *
 * Host integration: declare this receiver for [AudioManager.ACTION_AUDIO_BECOMING_NOISY],
 * [Intent.ACTION_HEADSET_PLUG], and [BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED]. Persist
 * [PREFS_NAME]/[PREF_AUTO_RESUME_KEY] as true only when the user enables this feature. The
 * receiver sends an explicit package-scoped [ACTION_PLAYBACK_COMMAND] broadcast with
 * [EXTRA_COMMAND] equal to [COMMAND_PLAY] or [COMMAND_PAUSE]. The host must register a handler
 * (or replace this adapter with a direct player callback) and call play/pause only when applicable.
 * Missing preference defaults to false; connection events never imply unconditional playback.
 *
 * For robust delivery to a dynamically registered receiver, register the host handler while its
 * playback UI/service is alive. A disconnected output requests pause only; it never requests play.
 */
class AudioRouteChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_AUTO_RESUME_KEY, false)) return

        val command = audioRouteCommand(intent.action, intent.getIntExtra(BluetoothA2dp.EXTRA_STATE, -1), intent.getIntExtra(BluetoothA2dp.EXTRA_PREVIOUS_STATE, -1), intent.getIntExtra("state", -1)) ?: return
        context.sendBroadcast(
            Intent(ACTION_PLAYBACK_COMMAND)
                .setPackage(context.packageName)
                .putExtra(EXTRA_COMMAND, command)
        )
    }

    companion object {
        const val PREFS_NAME = "audio_route_preferences"
        const val PREF_AUTO_RESUME_KEY = "auto_resume_on_audio_route"
        const val ACTION_PLAYBACK_COMMAND = "com.wavepocket.radio.action.AUDIO_ROUTE_PLAYBACK_COMMAND"
        const val EXTRA_COMMAND = "command"
        const val COMMAND_PLAY = "play"
        const val COMMAND_PAUSE = "pause"

        /** Pure policy function, separated for straightforward unit testing. */
        internal fun audioRouteCommand(action: String?, state: Int, previousState: Int, wiredState: Int): String? = when (action) {
            AudioManager.ACTION_AUDIO_BECOMING_NOISY -> COMMAND_PAUSE
            Intent.ACTION_HEADSET_PLUG -> when (wiredState) {
                1 -> COMMAND_PLAY
                0 -> COMMAND_PAUSE
                else -> null
            }
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> when (state) {
                BluetoothA2dp.STATE_CONNECTED -> if (previousState != BluetoothA2dp.STATE_CONNECTED) COMMAND_PLAY else null
                BluetoothA2dp.STATE_DISCONNECTED -> if (previousState != BluetoothA2dp.STATE_DISCONNECTED) COMMAND_PAUSE else null
                else -> null
            }
            else -> null
        }
    }
}
