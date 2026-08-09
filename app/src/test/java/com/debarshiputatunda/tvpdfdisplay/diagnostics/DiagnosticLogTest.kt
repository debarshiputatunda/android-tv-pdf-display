package com.debarshiputatunda.tvpdfdisplay.diagnostics

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DiagnosticLogTest {
    @Test
    fun entries_are_capped_ordered_and_sanitized() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = context.preferencesDataStoreFile("diagnostics-${System.nanoTime()}")
        val store = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { file },
        )
        val log = DataStoreDiagnosticLog(store)

        repeat(510) { index ->
            log.append(
                eventCode = "event-$index",
                documentId = "bundled-$index",
                pageIndex = index,
                error = IllegalStateException("content://usb/private/$index.pdf"),
            )
        }

        val entries = log.entries.first()
        assertEquals(500, entries.size)
        assertEquals("event-10", entries.first().eventCode)
        assertEquals("event-509", entries.last().eventCode)
        assertTrue(entries.all { it.exceptionClass == "IllegalStateException" })
        assertFalse(entries.joinToString().contains("content://"))
        assertFalse(entries.joinToString().contains("/private/"))
        log.clear()
        assertTrue(log.entries.first().isEmpty())
    }
}
