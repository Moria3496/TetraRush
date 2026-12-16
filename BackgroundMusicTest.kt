package com.example

import com.example.game.BackgroundMusicPlayer
import com.example.game.MusicSelection
import com.example.game.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BackgroundMusicTest {

    @Test
    fun allFourRetroTracksGenerateNonSilentSeamlessLoops() {
        val player = BackgroundMusicPlayer()
        for (track in MusicTrack.entries) {
            val pcm = player.buildLoopPcm(track)
            assertEquals(256 * track.samplesPerStep, pcm.size)

            var maxAbs = 0
            for (sample in pcm) {
                val a = abs(sample.toInt())
                if (a > maxAbs) maxAbs = a
            }
            assertTrue("Expected audible amplitude for ${track.name}, got $maxAbs", maxAbs > 2500)
            assertEquals(0, pcm.first().toInt())
            assertEquals(0, pcm.last().toInt())
        }
        player.release()
    }

    @Test
    fun selectionAndSkipCycleThroughAllTracks() {
        val player = BackgroundMusicPlayer()
        player.setSelection(MusicSelection.NEON_HORIZON)
        assertEquals(MusicTrack.NEON_HORIZON, player.currentTrack.value)

        val first = player.currentTrack.value
        player.skipToNextTrack()
        val second = player.currentTrack.value
        assertNotEquals(first, second)
        player.release()
    }
}
