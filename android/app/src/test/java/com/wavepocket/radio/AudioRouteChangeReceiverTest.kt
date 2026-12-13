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
}
