package com.debarshiputatunda.tvpdfdisplay

import android.content.Context
import androidx.compose.ui.unit.IntSize
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.debarshiputatunda.tvpdfdisplay.data.catalog.AndroidAssetSource
import com.debarshiputatunda.tvpdfdisplay.data.catalog.AndroidPdfMetadataReader
import com.debarshiputatunda.tvpdfdisplay.data.catalog.BundledPdfSeeder
import com.debarshiputatunda.tvpdfdisplay.data.catalog.ContentResolverPdfUriSource
import com.debarshiputatunda.tvpdfdisplay.data.catalog.PdfImporter
import com.debarshiputatunda.tvpdfdisplay.data.catalog.RoomCatalogRepository
import com.debarshiputatunda.tvpdfdisplay.data.catalog.AppDatabase
import com.debarshiputatunda.tvpdfdisplay.data.settings.DataStoreSettingsRepository
import com.debarshiputatunda.tvpdfdisplay.diagnostics.DataStoreDiagnosticLog
import com.debarshiputatunda.tvpdfdisplay.playback.AndroidPdfPageRenderer
import com.debarshiputatunda.tvpdfdisplay.playback.PlaybackController
import com.debarshiputatunda.tvpdfdisplay.startup.AndroidTvStartupController
import com.debarshiputatunda.tvpdfdisplay.startup.TvStartupController
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

class AppContainer(context: Context) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val tvStartupController: TvStartupController = AndroidTvStartupController(context)
    private val database = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "tv-pdf-display.db",
    ).addMigrations(AppDatabase.MIGRATION_1_2).build()
    val catalogRepository = RoomCatalogRepository(database.catalogDao())
    private val dataStore = PreferenceDataStoreFactory.create(
        scope = applicationScope,
        produceFile = { context.preferencesDataStoreFile("display_settings") },
    )
    val settingsRepository = DataStoreSettingsRepository(dataStore)
    private val diagnosticStore = PreferenceDataStoreFactory.create(
        scope = applicationScope,
        produceFile = { context.preferencesDataStoreFile("local_diagnostics") },
    )
    val diagnosticLog = DataStoreDiagnosticLog(diagnosticStore)
    private val metadataReader = AndroidPdfMetadataReader()
    val bundledSeeder = BundledPdfSeeder(
        assets = AndroidAssetSource(context.assets),
        destination = File(context.filesDir, "bundled_pdfs"),
        catalog = catalogRepository,
        metadataReader = metadataReader,
    )
    val pdfImporter = PdfImporter(
        uriSource = ContentResolverPdfUriSource(context.contentResolver),
        destination = File(context.filesDir, "imported_pdfs"),
        catalog = catalogRepository,
        metadataReader = metadataReader,
    )
    val viewport = MutableStateFlow(IntSize(1080, 1920))
    val playbackController = PlaybackController(
        playlist = catalogRepository.observePlaylist(),
        settingsRepository = settingsRepository,
        renderer = AndroidPdfPageRenderer(),
        viewport = viewport,
        parentScope = applicationScope,
    )
}
