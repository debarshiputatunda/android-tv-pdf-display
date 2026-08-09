package com.debarshiputatunda.tvpdfdisplay

import android.app.Application
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TvPdfDisplayApplication : Application() {
    lateinit var container: AppContainer
        private set
    private val seedingStarted = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    fun ensureBundledPdfsSeeded() {
        if (!seedingStarted.compareAndSet(false, true)) return
        container.applicationScope.launch(Dispatchers.IO) {
            try {
                container.bundledSeeder.seed()
            } catch (error: RuntimeException) {
                container.diagnosticLog.append(
                    eventCode = "bundled_seed_failed",
                    error = error,
                )
            }
        }
    }
}
