package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumArtGesturesTest {
    @Test fun horizontalSwipesMoveToPreviousAndNext() {
        assertEquals(AlbumArtSwipe.Previous, classifyAlbumArtSwipe(100f, 10f, 48f, 300f))
        assertEquals(AlbumArtSwipe.Next, classifyAlbumArtSwipe(-100f, 10f, 48f, 300f))
    }

    @Test fun verticalSwipeChangesVolumeByProportionOfArtworkHeight() {
        assertEquals(AlbumArtSwipe.Volume(0.5f), classifyAlbumArtSwipe(5f, -150f, 48f, 300f))
        assertEquals(AlbumArtSwipe.Volume(-1f), classifyAlbumArtSwipe(0f, 400f, 48f, 300f))
    }

    @Test fun shortOrInvalidGesturesDoNothing() {
        assertNull(classifyAlbumArtSwipe(5f, 5f, 48f, 300f))
        assertNull(classifyAlbumArtSwipe(100f, 0f, 0f, 300f))
        assertNull(classifyAlbumArtSwipe(100f, 0f, 48f, 0f))
    }
}
