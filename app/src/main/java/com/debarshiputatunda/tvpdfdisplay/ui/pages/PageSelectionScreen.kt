package com.debarshiputatunda.tvpdfdisplay.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem

data class PageSelectionUiState(
    val item: PlaylistItem?,
    val message: String? = null,
)

sealed interface PageSelectionAction {
    data class TogglePage(val pageIndex: Int) : PageSelectionAction

    data object ShowAllPages : PageSelectionAction

    data object Done : PageSelectionAction
}

@Composable
fun PageSelectionScreen(
    state: PageSelectionUiState,
    onAction: (PageSelectionAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = state.item
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = item?.let { "Pages in ${it.document.title}" } ?: "PDF pages unavailable",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        if (item == null) {
            Text("Return to the playlist and select an available PDF.")
        } else {
            val visibleCount = item.document.pageCount - item.hiddenPageIndices.size
            Text("$visibleCount of ${item.document.pageCount} pages shown")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = { onAction(PageSelectionAction.ShowAllPages) },
                    modifier = Modifier.weight(1f),
                    enabled = item.hiddenPageIndices.isNotEmpty(),
                ) { Text("Show all pages") }
                Button(
                    onClick = { onAction(PageSelectionAction.Done) },
                    modifier = Modifier.weight(1f),
                ) { Text("Done") }
            }
            state.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 132.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items((0 until item.document.pageCount).toList()) { pageIndex ->
                    val hidden = pageIndex in item.hiddenPageIndices
                    Button(
                        onClick = { onAction(PageSelectionAction.TogglePage(pageIndex)) },
                        colors = if (hidden) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Page ${pageIndex + 1}\n${if (hidden) "Hidden" else "Shown"}")
                    }
                }
            }
        }
        if (item == null) {
            Button(
                onClick = { onAction(PageSelectionAction.Done) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Done") }
        }
    }
}
