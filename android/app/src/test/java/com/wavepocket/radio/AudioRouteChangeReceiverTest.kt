package com.wavepocket.radio

import android.bluetooth.BluetoothA2dp
import android.content.Intent
import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioRouteChangeReceiverTest {
    @Test
    fun wiredHeadsetConnectRequestsPlayAndDisconnectRequestsPause() {
        assertEquals(AudioRouteChangeReceiver.COMMAND_PLAY, AudioRouteChangeReceiver.audioRouteCommand(Intent.ACTION_HEADSET_PLUG, -1, -1, 1))
        assertEquals(AudioRouteChangeReceiver.COMMAND_PAUSE, AudioRouteChangeReceiver.audioRouteCommand(Intent.ACTION_HEADSET_PLUG, -1, -1, 0))
        assertNull(AudioRouteChangeReceiver.audioRouteCommand(Intent.ACTION_HEADSET_PLUG, -1, -1, -1))
    }

    @Test
    fun bluetoothTransitionsRequestPlayOrPauseOnlyOnActualStateChange() {
        assertEquals(AudioRouteChangeReceiver.COMMAND_PLAY, AudioRouteChangeReceiver.audioRouteCommand(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothA2dp.STATE_CONNECTED, BluetoothA2dp.STATE_CONNECTING, -1))
        assertEquals(AudioRouteChangeReceiver.COMMAND_PAUSE, AudioRouteChangeReceiver.audioRouteCommand(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothA2dp.STATE_DISCONNECTED, BluetoothA2dp.STATE_CONNECTED, -1))
        assertNull(AudioRouteChangeReceiver.audioRouteCommand(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothA2dp.STATE_CONNECTED, BluetoothA2dp.STATE_CONNECTED, -1))
    }

    @Test
    fun noisyOutputAlwaysRequestsPauseAndUnknownActionsAreIgnored() {
        assertEquals(AudioRouteChangeReceiver.COMMAND_PAUSE, AudioRouteChangeReceiver.audioRouteCommand(AudioManager.ACTION_AUDIO_BECOMING_NOISY, -1, -1, -1))
        assertNull(AudioRouteChangeReceiver.audioRouteCommand("unrelated", -1, -1, -1))
    }

    @Test
    fun legacyAutomaticRouteToggleControlsBothDirections() {
        assertEquals("auto_resume_on_audio_route", AudioRouteChangeReceiver.PREF_AUTO_RESUME_KEY)
        assertEquals("pause_on_audio_route_disconnect", AudioRouteChangeReceiver.PREF_AUTO_PAUSE_KEY)
        assertNull(AudioRouteChangeReceiver.audioRouteCommand(Intent.ACTION_HEADSET_PLUG, -1, -1, 2))
    }

    @Test
    fun reconnectOnlyResumesPlaybackPausedByRoute() {
        val policy = AudioRoutePlaybackPolicy()
        assertEquals(false, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = false))
        policy.markPausedByRoute()
        assertEquals(false, policy.shouldResumeOnConnect(hasMedia = false, castSessionActive = false))
        assertEquals(true, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = false))
        assertEquals(false, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = false))
    }

    @Test
    fun castAndManualPauseNeverBecomeAutomaticResumeRequests() {
        val policy = AudioRoutePlaybackPolicy()
        policy.markPausedByRoute()
        assertEquals(false, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = true))
        assertEquals(true, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = false))
        policy.markPausedByRoute()
        policy.markManualPause()
        assertEquals(false, policy.shouldResumeOnConnect(hasMedia = true, castSessionActive = false))
    }
}
