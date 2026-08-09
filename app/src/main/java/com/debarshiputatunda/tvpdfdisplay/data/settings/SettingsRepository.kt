package com.debarshiputatunda.tvpdfdisplay.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class PlaybackSnapshot(
    val cursor: PlaybackCursor,
    val remainingMs: Long,
    val checkpointElapsedMs: Long,
)

interface SettingsRepository {
    val settings: Flow<DisplaySettings>
    val snapshot: Flow<PlaybackSnapshot?>

    suspend fun updateSettings(settings: DisplaySettings)

    suspend fun saveSnapshot(snapshot: PlaybackSnapshot)

    suspend fun clearSnapshot()
}

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    private val preferences = dataStore.data.catch { error ->
        if (error is IOException) {
            emit(emptyPreferences())
        } else {
            throw error
        }
    }

    override val settings: Flow<DisplaySettings> = preferences.map { values ->
        DisplaySettings(
            dwellMs = values[Keys.DWELL_MS] ?: 20_000L,
            pageTransitionMs = values[Keys.PAGE_TRANSITION_MS] ?: 600,
            pdfTransitionMs = values[Keys.PDF_TRANSITION_MS] ?: 900,
            orientation = values[Keys.ORIENTATION]
                ?.let { stored -> OrientationMode.entries.find { it.name == stored } }
                ?: OrientationMode.AUTO,
            slideshowBackground = values[Keys.SLIDESHOW_BACKGROUND]
                ?.let { stored -> SlideshowBackground.entries.find { it.name == stored } }
                ?: SlideshowBackground.WHITE,
            bootResume = values[Keys.BOOT_RESUME] ?: false,
        ).validated()
    }

    override val snapshot: Flow<PlaybackSnapshot?> = preferences.map { values ->
        val documentId = values[Keys.SNAPSHOT_DOCUMENT_ID]
        val pageIndex = values[Keys.SNAPSHOT_PAGE_INDEX]
        val remainingMs = values[Keys.SNAPSHOT_REMAINING_MS]
        val checkpointElapsedMs = values[Keys.SNAPSHOT_CHECKPOINT_ELAPSED_MS]
        if (
            documentId.isNullOrBlank() ||
            pageIndex == null ||
            remainingMs == null ||
            checkpointElapsedMs == null
        ) {
            null
        } else {
            PlaybackSnapshot(
                cursor = PlaybackCursor(documentId, pageIndex.coerceAtLeast(0)),
                remainingMs = remainingMs.coerceAtLeast(0L),
                checkpointElapsedMs = checkpointElapsedMs.coerceAtLeast(0L),
            )
        }
    }

    override suspend fun updateSettings(settings: DisplaySettings) {
        val safe = settings.validated()
        dataStore.edit { values ->
            values[Keys.DWELL_MS] = safe.dwellMs
            values[Keys.PAGE_TRANSITION_MS] = safe.pageTransitionMs
            values[Keys.PDF_TRANSITION_MS] = safe.pdfTransitionMs
            values[Keys.ORIENTATION] = safe.orientation.name
            values[Keys.SLIDESHOW_BACKGROUND] = safe.slideshowBackground.name
            values[Keys.BOOT_RESUME] = safe.bootResume
        }
    }

    override suspend fun saveSnapshot(snapshot: PlaybackSnapshot) {
        dataStore.edit { values ->
            values[Keys.SNAPSHOT_DOCUMENT_ID] = snapshot.cursor.documentId
            values[Keys.SNAPSHOT_PAGE_INDEX] = snapshot.cursor.pageIndex.coerceAtLeast(0)
            values[Keys.SNAPSHOT_REMAINING_MS] = snapshot.remainingMs.coerceAtLeast(0L)
            values[Keys.SNAPSHOT_CHECKPOINT_ELAPSED_MS] =
                snapshot.checkpointElapsedMs.coerceAtLeast(0L)
        }
    }

    override suspend fun clearSnapshot() {
        dataStore.edit { values ->
            values.remove(Keys.SNAPSHOT_DOCUMENT_ID)
            values.remove(Keys.SNAPSHOT_PAGE_INDEX)
            values.remove(Keys.SNAPSHOT_REMAINING_MS)
            values.remove(Keys.SNAPSHOT_CHECKPOINT_ELAPSED_MS)
        }
    }

    private object Keys {
        val DWELL_MS = longPreferencesKey("dwell_ms")
        val PAGE_TRANSITION_MS = intPreferencesKey("page_transition_ms")
        val PDF_TRANSITION_MS = intPreferencesKey("pdf_transition_ms")
        val ORIENTATION = stringPreferencesKey("orientation")
        val SLIDESHOW_BACKGROUND = stringPreferencesKey("slideshow_background")
        val BOOT_RESUME = booleanPreferencesKey("boot_resume")
        val SNAPSHOT_DOCUMENT_ID = stringPreferencesKey("snapshot_document_id")
        val SNAPSHOT_PAGE_INDEX = intPreferencesKey("snapshot_page_index")
        val SNAPSHOT_REMAINING_MS = longPreferencesKey("snapshot_remaining_ms")
        val SNAPSHOT_CHECKPOINT_ELAPSED_MS = longPreferencesKey("snapshot_checkpoint_elapsed_ms")
    }
}
