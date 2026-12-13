package com.wavepocket.radio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineArtworkMatcherTest {
    @Test fun acceptsExactTitleAndArtistIgnoringCaseAndWhitespace() {
        assertTrue(OnlineArtworkMatcher.matches("  Song  Name ", "The Artist", "song name", " the artist "))
    }

    @Test fun rejectsTitleOrArtistMismatchInsteadOfReturningWrongCover() {
        assertFalse(OnlineArtworkMatcher.matches("Song", "Artist", "Song (Live)", "Artist"))
        assertFalse(OnlineArtworkMatcher.matches("Song", "Artist", "Song", "Guest Artist"))
    }

    @Test fun rejectsBlankMetadata() {
        assertFalse(OnlineArtworkMatcher.matches("", "Artist", "", "Artist"))
        assertFalse(OnlineArtworkMatcher.matches("Song", " ", "Song", " "))
    }
}
