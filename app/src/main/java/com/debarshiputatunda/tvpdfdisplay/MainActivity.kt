package com.debarshiputatunda.tvpdfdisplay

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.debarshiputatunda.tvpdfdisplay.startup.classifySystemLaunch
import com.debarshiputatunda.tvpdfdisplay.ui.AppViewModel
import com.debarshiputatunda.tvpdfdisplay.ui.StartupEffect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container: AppContainer
        get() = (application as TvPdfDisplayApplication).container
    private val viewModel: AppViewModel by viewModels {
        AppViewModel.Factory(container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as TvPdfDisplayApplication).ensureBundledPdfsSeeded()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.startupEffects.collect { effect ->
                    when (effect) {
                        is StartupEffect.OpenSystemSettings -> startActivity(effect.intent)
                    }
                }
            }
        }
        setContent {
            TvPdfDisplayApp(viewModel)
        }
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshStartupStatus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        viewModel.handleSystemLaunch(
            classifySystemLaunch(intent?.action, intent?.categories),
        )
    }
}
