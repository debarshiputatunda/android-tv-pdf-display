package com.debarshiputatunda.tvpdfdisplay.data.settings

import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DataStoreSettingsRepositoryTest {
    @Test
    fun defaults_updates_and_snapshot_round_trip() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = context.preferencesDataStoreFile("settings-${System.nanoTime()}")
        val store = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { file },
        )
        val repository = DataStoreSettingsRepository(store)

        assertEquals(DisplaySettings(), repository.settings.first())
        repository.updateSettings(
            DisplaySettings(
                dwellMs = 45_000L,
                orientation = OrientationMode.PORTRAIT_CLOCKWISE,
                slideshowBackground = SlideshowBackground.ACCENT_RED,
                bootResume = true,
            ),
        )
        repository.saveSnapshot(
            PlaybackSnapshot(
                cursor = PlaybackCursor("bundled-abg-values", 3),
                remainingMs = 12_500L,
                checkpointElapsedMs = 100L,
            ),
        )

        assertEquals(45_000L, repository.settings.first().dwellMs)
        assertEquals(
            SlideshowBackground.ACCENT_RED,
            repository.settings.first().slideshowBackground,
        )
        assertEquals(3, repository.snapshot.first()!!.cursor.pageIndex)
        repository.clearSnapshot()
        assertNull(repository.snapshot.first())
    }
}
