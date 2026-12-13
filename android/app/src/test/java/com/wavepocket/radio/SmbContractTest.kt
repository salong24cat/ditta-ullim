package com.wavepocket.radio

import org.junit.Assert.*
import org.junit.Test

class SmbContractTest {
    @Test fun trackRetainsServerAndRemoteIdentityForLibraryPersistence() {
        val server=SmbServer(name="NAS",host="192.168.1.2",share="music",username="reader")
        val track=SmbTrack(server,"Albums/Artist/song.flac","song.flac",1234)
        assertEquals(server,track.server); assertEquals("Albums/Artist/song.flac",track.remotePath)
        assertEquals(1234L,track.sizeBytes)
    }
    @Test fun sourceFactoryAndTrackAreAddressedByStableServerIdAndRelativeSharePath() {
        val server=SmbServer(id="nas-1",name="NAS",host="nas.local",share="music",username="u")
        val track=SmbTrack(server,"Album A/track #1.flac","track #1.flac",44)
        assertEquals("nas-1",track.server.id)
        assertTrue(track.remotePath.startsWith("Album A/")); assertTrue(track.remotePath.contains("#1"))
        assertFalse(track.remotePath.startsWith("/")); assertFalse(track.remotePath.contains(".."))
    }
}
