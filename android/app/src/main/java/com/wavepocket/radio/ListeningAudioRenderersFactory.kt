package com.wavepocket.radio

import android.content.Context
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/** Uses Media3's standard sink by default; PCM processing is an explicit, local opt-in. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal class ListeningAudioRenderersFactory(
    context: Context,
    private val pcmOptIn: Boolean,
    private val observeForUi: Boolean = true
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean
    ): AudioSink? {
        if (!pcmOptIn) {
            return super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)
        }
        return try {
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .setAudioProcessors(arrayOf<AudioProcessor>(ListeningAudioProcessor(observeForUi)))
                .build()
        } catch (error: RuntimeException) {
            android.util.Log.w("ListeningAudio", "PCM sink initialization failed; using Media3 default", error)
            super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)
        }
    }
}
