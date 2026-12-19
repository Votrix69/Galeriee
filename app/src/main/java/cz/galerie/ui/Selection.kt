package cz.galerie.ui

import android.app.Activity
import android.content.IntentSender
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.galerie.GalleryViewModel
import cz.galerie.data.Album
import cz.galerie.data.MediaItem

/** Spouští systémové dialogy (koš, mazání, zápis) a po souhlasu provede akci. */
class RequestLauncher(val launch: (sender: IntentSender, successText: String, onApproved: () -> Unit) -> Unit)

@Composable
fun rememberRequestLauncher(vm: GalleryViewModel): RequestLauncher {
    val pending = remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val p = pending.value
        pending.value = null
        if (result.resultCode == Activity.RESULT_OK && p != null) {
            p.second()
            if (p.first.isNotBlank()) vm.showMessage(p.first)
            vm.refresh()
        }
    }
    return remember(launcher) {
        RequestLauncher { sender, text, onApproved ->
            pending.value = text to onApproved
            try {
                launcher.launch(IntentSenderRequest.Builder(sender).build())
            } catch (e: Exception) {
                pending.value = null
                vm.showMessage("Akci se nepodařilo spustit")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Zrušit výběr") }
        },
        title = { Text(if (count == 1) "1 vybraná" else "Vybráno: $count") },
        actions = {
            IconButton(onClick = onSelectAll) { Icon(Icons.Outlined.SelectAll, "Vybrat vše") }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    )
}

@Composable
fun ActionBar(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(72.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}

@Composable
fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** Spodní lišta pro vybrané položky: sdílet, oblíbit, přesunout, do koše. */
@Composable
fun SelectionActionBar(
    selectedItems: List<MediaItem>,
    albums: List<Album>,
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var showMove by remember { mutableStateOf(false) }
    val favs = vm.favorites.value
    val allFav = selectedItems.isNotEmpty() && selectedItems.all { it.id in favs }

    ActionBar {
        ActionButton(Icons.Outlined.Share, "Sdílet", { shareItems(context, selectedItems) })
        ActionButton(
            Icons.Outlined.FavoriteBorder,
            if (allFav) "Odebrat" else "Oblíbit",
            {
                vm.setFavorite(selectedItems.map { it.id }, !allFav)
                onDone()
            },
        )
        ActionButton(Icons.Outlined.DriveFileMove, "Přesunout", { showMove = true })
        ActionButton(Icons.Outlined.Delete, "Do koše", {
            val uris = selectedItems.map { it.uri }
            launcher.launch(vm.trashRequest(uris), "Přesunuto do koše: ${uris.size}") { onDone() }
        })
    }

    if (showMove) {
        MoveDialog(
            albums = albums,
            onDismiss = { showMove = false },
            onPick = { path ->
                showMove = false
                val uris = selectedItems.map { it.uri }
                launcher.launch(vm.moveRequest(uris, path), "") {
                    vm.onMoveApproved()
                    onDone()
                }
            },
        )
    }
}

@Composable
fun TrashActionBar(
    selectedItems: List<MediaItem>,
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    onDone: () -> Unit,
) {
    ActionBar {
        ActionButton(Icons.Outlined.Restore, "Obnovit", {
            launcher.launch(
                vm.trashRequest(selectedItems.map { it.uri }, toTrash = false),
                "Obnoveno: ${selectedItems.size}",
            ) { onDone() }
        })
        ActionButton(Icons.Outlined.DeleteForever, "Smazat navždy", {
            launcher.launch(
                vm.deleteRequest(selectedItems.map { it.uri }),
                "Smazáno: ${selectedItems.size}",
            ) { onDone() }
        })
    }
}

@Composable
fun MoveDialog(albums: List<Album>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Nové album" else "Přesunout do alba") },
        text = {
            if (creating) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.replace("/", "") },
                    label = { Text("Název alba") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    item {
                        PickRow(Icons.Outlined.CreateNewFolder, "Nové album…", null) { creating = true }
                    }
                    items(albums.filter { it.relativePath.isNotBlank() }, key = { it.id }) { a ->
                        PickRow(Icons.Outlined.Folder, a.name, countLabel(a.count)) { onPick(a.relativePath) }
                    }
                }
            }
        },
        confirmButton = {
            if (creating) {
                TextButton(
                    enabled = newName.isNotBlank(),
                    onClick = { onPick(Environment.DIRECTORY_PICTURES + "/" + newName.trim()) },
                ) { Text("Přesunout") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (creating) creating = false else onDismiss() }) {
                Text(if (creating) "Zpět" else "Zrušit")
            }
        },
    )
}

@Composable
private fun PickRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
