package com.debarshiputatunda.tvpdfdisplay.ui.playlist

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.data.catalog.MoveTarget
import com.debarshiputatunda.tvpdfdisplay.ui.components.TvActionButton
import com.debarshiputatunda.tvpdfdisplay.ui.theme.AccentOrange

data class PlaylistUiState(
    val items: List<PlaylistItem> = emptyList(),
    val importMessages: List<String> = emptyList(),
    val importing: Boolean = false,
)

sealed interface PlaylistAction {
    data class Toggle(val documentId: String, val selected: Boolean) : PlaylistAction

    data class Move(val documentId: String, val target: MoveTarget) : PlaylistAction

    data class SetVariant(val familyId: String, val variant: PdfVariant) : PlaylistAction

    data class ManagePages(val documentId: String) : PlaylistAction

    data class ConfirmRemove(val documentId: String) : PlaylistAction

    data object DismissImportResults : PlaylistAction

    data object Back : PlaylistAction
}

@Composable
fun PlaylistScreen(
    state: PlaylistUiState,
    onAction: (PlaylistAction) -> Unit,
    onImportUris: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var removeCandidate by remember { mutableStateOf<PlaylistItem?>(null) }
    var expandedDocumentId by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
        onResult = onImportUris,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        Text(
            text = "Manage playlist",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Select PDFs and set their continuous display order.",
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { importLauncher.launch(arrayOf("application/pdf")) },
                enabled = !state.importing,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (state.importing) "Importing…" else "Import PDFs")
            }
            Button(
                onClick = { onAction(PlaylistAction.Back) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Return home")
            }
        }
        if (state.importMessages.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(Modifier.padding(12.dp)) {
                    state.importMessages.forEach { Text(it) }
                    TextButton(onClick = { onAction(PlaylistAction.DismissImportResults) }) {
                        Text("Dismiss results")
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.items, key = { it.document.id }) { item ->
                PlaylistRow(
                    item = item,
                    onToggle = {
                        onAction(PlaylistAction.Toggle(item.document.id, !item.selected))
                    },
                    expanded = expandedDocumentId == item.document.id,
                    onExpand = { expandedDocumentId = item.document.id },
                    onMove = { target ->
                        onAction(PlaylistAction.Move(item.document.id, target))
                    },
                    onSetVariant = { variant ->
                        onAction(
                            PlaylistAction.SetVariant(
                                requireNotNull(item.document.familyId),
                                variant,
                            ),
                        )
                    },
                    onManagePages = {
                        onAction(PlaylistAction.ManagePages(item.document.id))
                    },
                    onRemove = { removeCandidate = item },
                )
            }
        }
    }

    removeCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { removeCandidate = null },
            title = { Text("Remove ${item.document.title}?") },
            text = { Text("The imported private copy will be deleted from this TV.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(PlaylistAction.ConfirmRemove(item.document.id))
                        removeCandidate = null
                    },
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removeCandidate = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistRow(
    item: PlaylistItem,
    onToggle: () -> Unit,
    expanded: Boolean,
    onExpand: () -> Unit,
    onMove: (MoveTarget) -> Unit,
    onSetVariant: (PdfVariant) -> Unit,
    onManagePages: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = item.selected, onCheckedChange = { onToggle() })
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.document.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                    )
                    val variantLabel = when (item.document.variant) {
                        PdfVariant.PORTRAIT -> "Portrait 9:16"
                        PdfVariant.ORIGINAL -> "Original"
                        null -> item.document.source.name.lowercase().replaceFirstChar(Char::uppercase)
                    }
                    Text(
                        text = "$variantLabel • ${item.document.pageCount} pages",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.hiddenPageIndices.isNotEmpty()) {
                        Text(
                            text = "${item.hiddenPageIndices.size} hidden",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "${item.order + 1}",
                    color = AccentOrange,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = { onMove(MoveTarget.UP) }) { Text("Move up") }
                    TextButton(onClick = { onMove(MoveTarget.DOWN) }) { Text("Move down") }
                    TextButton(onClick = { onMove(MoveTarget.TOP) }) { Text("Move to top") }
                    TextButton(onClick = onManagePages) { Text("Manage pages") }
                    if (item.document.source == PdfSource.IMPORTED) {
                        TextButton(onClick = onRemove) { Text("Remove imported PDF") }
                    }
                }
                if (item.variantOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = { onSetVariant(PdfVariant.PORTRAIT) },
                            enabled = item.document.variant != PdfVariant.PORTRAIT &&
                                item.variantOptions.any {
                                    it.variant == PdfVariant.PORTRAIT && it.available
                                },
                        ) { Text("Use Portrait") }
                        TextButton(
                            onClick = { onSetVariant(PdfVariant.ORIGINAL) },
                            enabled = item.document.variant != PdfVariant.ORIGINAL &&
                                item.variantOptions.any {
                                    it.variant == PdfVariant.ORIGINAL && it.available
                                },
                        ) { Text("Use Original") }
                    }
                }
            }
        }
    }
}
