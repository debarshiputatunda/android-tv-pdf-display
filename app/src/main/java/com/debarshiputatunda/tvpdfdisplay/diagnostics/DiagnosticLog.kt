package com.debarshiputatunda.tvpdfdisplay.diagnostics

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

data class DiagnosticEntry(
    val eventCode: String,
    val timestampEpochMs: Long,
    val documentId: String?,
    val pageIndex: Int?,
    val exceptionClass: String?,
    val safeMessage: String,
)

interface DiagnosticLog {
    val entries: Flow<List<DiagnosticEntry>>

    suspend fun append(
        eventCode: String,
        documentId: String? = null,
        pageIndex: Int? = null,
        error: Throwable? = null,
    )

    suspend fun clear()
}

class DataStoreDiagnosticLog(
    private val dataStore: DataStore<Preferences>,
) : DiagnosticLog {
    private val mutex = Mutex()
    private val preferences = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    override val entries: Flow<List<DiagnosticEntry>> = preferences.map { values ->
        decode(values[ENTRIES_JSON])
    }

    override suspend fun append(
        eventCode: String,
        documentId: String?,
        pageIndex: Int?,
        error: Throwable?,
    ) {
        mutex.withLock {
            val current = decode(preferences.first()[ENTRIES_JSON]).toMutableList()
            current += DiagnosticEntry(
                eventCode = eventCode.safeToken(),
                timestampEpochMs = System.currentTimeMillis(),
                documentId = documentId?.safeToken(),
                pageIndex = pageIndex?.coerceAtLeast(0),
                exceptionClass = error?.javaClass?.simpleName?.safeToken(),
                safeMessage = "The operation failed safely.",
            )
            val capped = current.takeLast(MAX_ENTRIES)
            dataStore.edit { it[ENTRIES_JSON] = encode(capped) }
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            dataStore.edit { it.remove(ENTRIES_JSON) }
        }
    }

    private fun encode(entries: List<DiagnosticEntry>): String = JSONArray().apply {
        entries.forEach { entry ->
            put(
                JSONObject().apply {
                    put("event", entry.eventCode)
                    put("timestamp", entry.timestampEpochMs)
                    entry.documentId?.let { put("document", it) }
                    entry.pageIndex?.let { put("page", it) }
                    entry.exceptionClass?.let { put("exception", it) }
                    put("message", entry.safeMessage)
                },
            )
        }
    }.toString()

    private fun decode(json: String?): List<DiagnosticEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                DiagnosticEntry(
                    eventCode = item.getString("event").safeToken(),
                    timestampEpochMs = item.getLong("timestamp"),
                    documentId = item.optString("document").takeIf(String::isNotBlank)?.safeToken(),
                    pageIndex = if (item.has("page")) item.getInt("page").coerceAtLeast(0) else null,
                    exceptionClass = item.optString("exception")
                        .takeIf(String::isNotBlank)
                        ?.safeToken(),
                    safeMessage = "The operation failed safely.",
                )
            }.takeLast(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    private fun String.safeToken(): String =
        filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }.take(MAX_TOKEN_LENGTH)

    private companion object {
        const val MAX_ENTRIES = 500
        const val MAX_TOKEN_LENGTH = 80
        val ENTRIES_JSON = stringPreferencesKey("diagnostic_entries_json")
    }
}
