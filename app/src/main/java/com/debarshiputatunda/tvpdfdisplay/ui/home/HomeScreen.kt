package com.debarshiputatunda.tvpdfdisplay.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.debarshiputatunda.tvpdfdisplay.R
import com.debarshiputatunda.tvpdfdisplay.ui.components.TvActionButton

data class HomeUiState(
    val documentCount: Int,
    val selectedCount: Int,
    val isLoading: Boolean = false,
    val message: String? = null,
) {
    val canStart: Boolean get() = selectedCount > 0 && !isLoading

    companion object {
        fun ready(documentCount: Int): HomeUiState = HomeUiState(documentCount, documentCount)

        fun empty(): HomeUiState = HomeUiState(documentCount = 0, selectedCount = 0)
    }
}

enum class HomeAction {
    START,
    MANAGE_PLAYLIST,
    DISPLAY_SETTINGS,
    SELECT_PDFS,
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val startFocus = androidx.compose.runtime.remember { FocusRequester() }
    val selectFocus = androidx.compose.runtime.remember { FocusRequester() }
    LaunchedEffect(state.canStart) {
        withFrameNanos { }
        if (state.canStart) startFocus.requestFocus() else selectFocus.requestFocus()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val safeHorizontal = maxWidth * 0.05f
        val safeVertical = maxHeight * 0.04f
        val compact = maxHeight < 700.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = safeHorizontal, vertical = safeVertical),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.tv_pdf_display_icon),
                contentDescription = "TV PDF Display icon",
                modifier = Modifier.size(if (compact) 64.dp else 96.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(if (compact) 8.dp else 20.dp))
            Text(
                text = "TV PDF Display",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = if (compact) 26.sp else 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Offline PDF slideshows for Android TV",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = if (compact) 15.sp else 18.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    state.isLoading -> "Preparing the document library…"
                    state.documentCount == 0 -> "No PDFs selected"
                    else -> "${state.selectedCount} selected • ${state.documentCount} available"
                },
                modifier = Modifier.padding(
                    top = if (compact) 2.dp else 8.dp,
                    bottom = if (compact) 8.dp else 22.dp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
            ) {
                TvActionButton(
                    text = "Start slideshow",
                    onClick = { onAction(HomeAction.START) },
                    enabled = state.canStart,
                    primary = true,
                    modifier = Modifier.focusRequester(startFocus),
                )
                TvActionButton(
                    text = "Manage playlist",
                    onClick = { onAction(HomeAction.MANAGE_PLAYLIST) },
                )
                TvActionButton(
                    text = "Display settings",
                    onClick = { onAction(HomeAction.DISPLAY_SETTINGS) },
                )
                TvActionButton(
                    text = "Select PDFs",
                    onClick = { onAction(HomeAction.SELECT_PDFS) },
                    modifier = Modifier.focusRequester(selectFocus),
                )
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(top = 16.dp),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
