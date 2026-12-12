package com.wavepocket.radio

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.cast.Cast

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class WavePocketApplication : Application() {
    lateinit var localMediaServer: LocalMediaServer
        private set
    internal val telegramSavedMessagesClient: TelegramSavedMessagesClient by lazy { TelegramSavedMessagesClient(this) }

    override fun onCreate() {
        super.onCreate()
        Cast.getSingletonInstance(this).initialize()
        localMediaServer = LocalMediaServer(this)
    }

    override fun onTerminate() {
        localMediaServer.stop()
        super.onTerminate()
    }
}
