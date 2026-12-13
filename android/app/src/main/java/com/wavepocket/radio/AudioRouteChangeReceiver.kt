package com.wavepocket.radio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.bluetooth.BluetoothA2dp

/**
 * Audio-route playback policy adapter.
 *
 * Host integration: declare this receiver for [AudioManager.ACTION_AUDIO_BECOMING_NOISY],
 * [Intent.ACTION_HEADSET_PLUG], and [BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED]. Persist
 * [PREFS_NAME]/[PREF_AUTO_RESUME_KEY] as true only when the user enables the existing
 * auto-resume toggle. That legacy, default-off toggle controls both disconnect pause and
 * reconnect resume. [PREF_AUTO_PAUSE_KEY] is retained only for compatibility and is ignored. The
 * receiver sends an explicit package-scoped [ACTION_PLAYBACK_COMMAND] broadcast with
 * [EXTRA_COMMAND] equal to [COMMAND_PLAY] or [COMMAND_PAUSE]. The host must register a handler
 * (or replace this adapter with a direct player callback) and call play/pause only when applicable.
 * Missing preferences default to false; connection events never imply unconditional playback.
 *
 * For robust delivery to a dynamically registered receiver, register the host handler while its
 * playback UI/service is alive. A disconnected output requests pause only; it never requests play.
 */
class AudioRouteChangeReceiver : BroadcastReceiver() {
    /** A sticky headset-plug state observed when service registration begins is not a connect event. */
    internal var suppressInitialHeadsetConnection = false

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_HEADSET_PLUG && intent.getIntExtra("state", -1) == 1 && suppressInitialHeadsetConnection) {
            suppressInitialHeadsetConnection = false
            return
        }
        if (intent.action == Intent.ACTION_HEADSET_PLUG && intent.getIntExtra("state", -1) == 0) {
            suppressInitialHeadsetConnection = false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val command = audioRouteCommand(intent.action, intent.getIntExtra(BluetoothA2dp.EXTRA_STATE, -1), intent.getIntExtra(BluetoothA2dp.EXTRA_PREVIOUS_STATE, -1), intent.getIntExtra("state", -1)) ?: return
        // Keep the established toggle as the single source of truth for both directions.
        val enabled = command == COMMAND_PLAY || command == COMMAND_PAUSE
        val routeAutomationEnabled = enabled && prefs.getBoolean(PREF_AUTO_RESUME_KEY, false)
        if (!routeAutomationEnabled) return
        context.sendBroadcast(
            Intent(ACTION_PLAYBACK_COMMAND)
                .setPackage(context.packageName)
                .putExtra(EXTRA_COMMAND, command)
        )
    }

    companion object {
        const val PREFS_NAME = "audio_route_preferences"
        const val PREF_AUTO_RESUME_KEY = "auto_resume_on_audio_route"
        const val PREF_AUTO_PAUSE_KEY = "pause_on_audio_route_disconnect"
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

/** Small state policy shared by the service and JVM tests. */
internal class AudioRoutePlaybackPolicy {
    var pausedByRoute: Boolean = false
        private set

    fun markPausedByRoute() { pausedByRoute = true }
    fun markPlaybackStarted() { pausedByRoute = false }
    fun markManualPause() { pausedByRoute = false }

    /** Returns true only when a reconnect is allowed to resume route-paused playback. */
    fun shouldResumeOnConnect(hasMedia: Boolean, castSessionActive: Boolean): Boolean {
        if (!hasMedia || castSessionActive || !pausedByRoute) return false
        pausedByRoute = false
        return true
    }
}
