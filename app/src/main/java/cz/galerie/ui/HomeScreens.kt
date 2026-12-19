package cz.galerie.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import cz.galerie.GalleryViewModel
import cz.galerie.data.Album
import cz.galerie.data.MediaItem
import cz.galerie.data.Source

// ======================= Domovská obrazovka (3 záložky) =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    tab: Int,
    onTab: (Int) -> Unit,
    photosState: LazyGridState,
    favState: LazyGridState,
    albumsState: LazyGridState,
    onOpen: (Source, MediaItem) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenSource: (Source, String) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val trash by vm.trash.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf(setOf<Long>()) }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }
    LaunchedEffect(tab) { selected = emptySet() }

    val favItems = remember(items, favorites) { items.filter { it.id in favorites } }
    val visible = if (tab == 2) favItems else items
    val selectedItems = remember(selected, visible) { visible.filter { it.id in selected } }

    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(
                    count = selected.size,
                    onClose = { selected = emptySet() },
                    onSelectAll = { selected = visible.mapTo(HashSet()) { it.id } },
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                when (tab) { 0 -> "Fotky"; 1 -> "Alba"; else -> "Oblíbené" },
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            val sub = when (tab) {
                                0 -> countLabel(items.size)
                                1 -> "${albums.size} alb"
                                else -> countLabel(favItems.size)
                            }
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, "Nastavení") }
                    },
                    scrollBehavior = scroll,
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                SelectionActionBar(selectedItems, albums, vm, launcher) { selected = emptySet() }
            } else {
                NavigationBar {
                    NavTab(tab == 0, Icons.Filled.Photo, Icons.Outlined.Photo, "Fotky") { onTab(0) }
                    NavTab(tab == 1, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "Alba") { onTab(1) }
                    NavTab(tab == 2, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "Oblíbené") { onTab(2) }
                }
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tabs",
        ) { t ->
            when {
                loading -> Loading(pad)
                t == 0 && items.isEmpty() -> EmptyState(
                    Icons.Outlined.Photo, "Zatím tu nic není",
                    "Až vyfotíš nebo stáhneš první fotku, objeví se tady.", pad,
                )
                t == 0 -> MediaGrid(
                    items = items,
                    columns = settings.columns,
                    onColumnsChange = vm::setColumns,
                    groupByDate = settings.groupByDate,
                    selected = selected,
                    onSelectedChange = { selected = it },
                    favorites = favorites,
                    onOpen = { onOpen(Source.All, it) },
                    state = photosState,
                    contentPadding = pad,
                    modifier = Modifier.fillMaxSize(),
                )
                t == 1 -> AlbumsContent(
                    albums = albums,
                    favCount = favItems.size,
                    videoCount = items.count { it.isVideo },
                    trashCount = trash.size,
                    showVideos = settings.showVideos,
                    padding = pad,
                    state = albumsState,
                    favCover = favItems.firstOrNull(),
                    onOpenAlbum = onOpenAlbum,
                    onFavorites = { onTab(2) },
                    onVideos = { onOpenSource(Source.Videos, "Videa") },
                    onTrash = onOpenTrash,
                )
                favItems.isEmpty() -> EmptyState(
                    Icons.Outlined.FavoriteBorder, "Žádné oblíbené",
                    "Klepni na srdíčko u fotky a najdeš ji tady.", pad,
                )
                else -> MediaGrid(
                    items = favItems,
                    columns = settings.columns,
                    onColumnsChange = vm::setColumns,
                    groupByDate = false,
                    selected = selected,
                    onSelectedChange = { selected = it },
                    favorites = favorites,
                    onOpen = { onOpen(Source.Favorites, it) },
                    state = favState,
                    contentPadding = pad,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavTab(
    selected: Boolean,
    filled: ImageVector,
    outlined: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(if (selected) filled else outlined, label) },
        label = { Text(label) },
    )
}

// ======================= Alba =======================

@Composable
private fun AlbumsContent(
    albums: List<Album>,
    favCount: Int,
    videoCount: Int,
    trashCount: Int,
    showVideos: Boolean,
    padding: PaddingValues,
    state: LazyGridState,
    favCover: MediaItem?,
    onOpenAlbum: (Album) -> Unit,
    onFavorites: () -> Unit,
    onVideos: () -> Unit,
    onTrash: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(albums, query) {
        if (query.isBlank()) albums else albums.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        state = state,
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Hledat album") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Smazat") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "quick") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickCard(
                        Icons.Filled.Favorite, "Oblíbené", favCount,
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                        Modifier.weight(1f), onFavorites,
                    )
                    if (showVideos) {
                        QuickCard(
                            Icons.Outlined.Movie, "Videa", videoCount,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                            Modifier.weight(1f), onVideos,
                        )
                    }
                    QuickCard(
                        Icons.Outlined.Delete, "Koš", trashCount,
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                        Modifier.weight(1f), onTrash,
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "title") {
            Text(
                if (query.isBlank()) "Moje alba" else "Nalezeno: ${filtered.size}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        items(filtered, key = { it.id }) { album ->
            AlbumCard(album) { onOpenAlbum(album) }
        }
    }
}

@Composable
private fun QuickCard(
    icon: ImageVector,
    title: String,
    count: Int,
    container: Color,
    content: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text("$count", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit) {
    val context = LocalContext.current
    val req = remember(album.cover.uri) {
        ImageRequest.Builder(context).data(album.cover.uri).size(512).crossfade(true).build()
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = req,
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Text(
            album.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp),
        )
        Text(
            countLabel(album.count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
    }
}

// ======================= Album / Videa / libovolný seznam =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    title: String,
    source: Source,
    onBack: () -> Unit,
    onOpen: (Source, MediaItem) -> Unit,
) {
    val all by vm.items.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val trash by vm.trash.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val items = remember(all, favorites, trash, source) { vm.itemsFor(source, all, favorites, trash) }

    var selected by remember { mutableStateOf(setOf<Long>()) }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }
    val selectedItems = remember(selected, items) { items.filter { it.id in selected } }
    val gridState = rememberLazyGridState()

    Scaffold(
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(selected.size, { selected = emptySet() }, {
                    selected = items.mapTo(HashSet()) { it.id }
                })
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zpět") }
                    },
                    title = {
                        Column {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                countLabel(items.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                SelectionActionBar(selectedItems, albums, vm, launcher) { selected = emptySet() }
            }
        },
    ) { pad ->
        if (items.isEmpty()) {
            EmptyState(Icons.Outlined.Photo, "Prázdné", "Tady zatím nic není.", pad)
        } else {
            MediaGrid(
                items = items,
                columns = settings.columns,
                onColumnsChange = vm::setColumns,
                groupByDate = settings.groupByDate,
                selected = selected,
                onSelectedChange = { selected = it },
                favorites = favorites,
                onOpen = { onOpen(source, it) },
                state = gridState,
                contentPadding = pad,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ======================= Koš =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    onBack: () -> Unit,
    onOpen: (Source, MediaItem) -> Unit,
) {
    val trash by vm.trash.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }
    val selectedItems = remember(selected, trash) { trash.filter { it.id in selected } }

    Scaffold(
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(selected.size, { selected = emptySet() }, {
                    selected = trash.mapTo(HashSet()) { it.id }
                })
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zpět") }
                    },
                    title = { Text("Koš") },
                    actions = {
                        if (trash.isNotEmpty()) {
                            TextButton(onClick = { confirmEmpty = true }) {
                                Icon(Icons.Outlined.DeleteSweep, null)
                                Spacer(Modifier.size(6.dp))
                                Text("Vysypat")
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                TrashActionBar(selectedItems, vm, launcher) { selected = emptySet() }
            }
        },
    ) { pad ->
        if (trash.isEmpty()) {
            EmptyState(Icons.Outlined.Delete, "Koš je prázdný", "Smazané fotky tu zůstanou 30 dní, pak zmizí.", pad)
        } else {
            MediaGrid(
                items = trash,
                columns = settings.columns,
                onColumnsChange = vm::setColumns,
                groupByDate = false,
                selected = selected,
                onSelectedChange = { selected = it },
                favorites = emptySet(),
                onOpen = { onOpen(Source.Trash, it) },
                contentPadding = pad,
                modifier = Modifier.fillMaxSize(),
                header = {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "info") {
                        Row(
                            Modifier
                                .padding(12.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(12.dp))
                            Text(
                                "Položky v koši se po 30 dnech smažou natrvalo. Podrž fotku pro výběr.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                },
            )
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Vysypat koš?") },
            text = { Text("${countLabel(trash.size)} bude smazáno natrvalo. Tohle nejde vrátit.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmpty = false
                    launcher.launch(vm.deleteRequest(trash.map { it.uri }), "Koš vysypán") {}
                }) { Text("Vysypat") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Zrušit") } },
        )
    }
}

// ======================= Pomocné =======================

@Composable
fun Loading(pad: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, pad: PaddingValues) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(pad)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
