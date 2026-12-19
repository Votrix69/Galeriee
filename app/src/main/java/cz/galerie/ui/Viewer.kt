package cz.galerie.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import cz.galerie.GalleryViewModel
import cz.galerie.data.MediaItem
import cz.galerie.data.Source
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    vm: GalleryViewModel,
    launcher: RequestLauncher,
    source: Source,
    startId: Long,
    onBack: () -> Unit,
    onEdit: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val all by vm.items.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val trash by vm.trash.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val list = remember(all, favorites, trash, source) { vm.itemsFor(source, all, favorites, trash) }
    val isTrash = source == Source.Trash

    if (list.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val startIndex = remember { list.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startIndex) { list.size }
    val current = list[pager.currentPage.coerceIn(0, list.lastIndex)]

    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<MediaItem?>(null) }

    // Celoobrazovkový režim: schová systémové lišty, když jsou schované ovládací prvky.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = view.context.findActivity()?.window
        val ctrl = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLight = ctrl?.isAppearanceLightStatusBars ?: false
        ctrl?.isAppearanceLightStatusBars = false
        ctrl?.isAppearanceLightNavigationBars = false
        ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
            ctrl?.isAppearanceLightStatusBars = prevLight
            ctrl?.isAppearanceLightNavigationBars = prevLight
        }
    }
    LaunchedEffect(chrome) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val ctrl = WindowCompat.getInsetsController(window, view)
        if (chrome) ctrl.show(WindowInsetsCompat.Type.systemBars())
        else ctrl.hide(WindowInsetsCompat.Type.systemBars())
    }

    // Prezentace
    LaunchedEffect(playing, pager.currentPage) {
        if (playing) {
            chrome = false
            delay(settings.slideshowSeconds * 1000L)
            if (pager.currentPage < list.lastIndex) pager.animateScrollToPage(pager.currentPage + 1)
            else {
                playing = false
                chrome = true
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager,
            key = { list.getOrNull(it)?.id ?: it },
            beyondViewportPageCount = 1,
            pageSpacing = 16.dp,
            userScrollEnabled = !zoomed,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = list[page]
            if (item.isVideo) {
                VideoPage(item, onTap = { chrome = !chrome; playing = false })
            } else {
                ZoomableImage(
                    item = item,
                    onTap = { chrome = !chrome; playing = false },
                    onZoomChange = { if (page == pager.currentPage) zoomed = it },
                )
            }
        }

        // Horní lišta
        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zpět", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(
                        dayLabel(current.date),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                    Text(
                        "${timeLabel(current.date)} · ${current.bucketName} · ${pager.currentPage + 1}/${list.size}",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!isTrash) {
                    IconButton(onClick = { playing = !playing }) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Outlined.Slideshow,
                            "Prezentace", tint = Color.White,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Další", tint = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Informace") },
                            leadingIcon = { Icon(Icons.Outlined.Info, null) },
                            onClick = { menu = false; info = current },
                        )
                        DropdownMenuItem(
                            text = { Text("Otevřít v…") },
                            leadingIcon = { Icon(Icons.Outlined.OpenInNew, null) },
                            onClick = { menu = false; openWith(context, current) },
                        )
                        if (!current.isVideo && !isTrash) {
                            DropdownMenuItem(
                                text = { Text("Nastavit jako…") },
                                leadingIcon = { Icon(Icons.Outlined.Wallpaper, null) },
                                onClick = { menu = false; useAs(context, current) },
                            )
                        }
                    }
                }
            }
        }

        // Spodní lišta
        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrash) {
                    ViewerAction(Icons.Outlined.Restore, "Obnovit") {
                        launcher.launch(vm.trashRequest(listOf(current.uri), toTrash = false), "Obnoveno") {}
                    }
                    ViewerAction(Icons.Outlined.DeleteForever, "Smazat") {
                        launcher.launch(vm.deleteRequest(listOf(current.uri)), "Smazáno natrvalo") {}
                    }
                } else {
                    val fav = current.id in favorites
                    val heartScale by animateFloatAsState(
                        if (fav) 1.15f else 1f,
                        spring(dampingRatio = Spring.DampingRatioHighBouncy),
                        label = "heart",
                    )
                    ViewerAction(Icons.Outlined.Share, "Sdílet") { shareItems(context, listOf(current)) }
                    if (!current.isVideo) {
                        ViewerAction(Icons.Outlined.Edit, "Upravit") { onEdit(current) }
                    }
                    ViewerAction(
                        if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        "Oblíbit",
                        tint = if (fav) Color(0xFFFF6B81) else Color.White,
                        iconScale = heartScale,
                    ) { vm.toggleFavorite(current.id) }
                    ViewerAction(Icons.Outlined.Info, "Info") { info = current }
                    ViewerAction(Icons.Outlined.Delete, "Smazat") {
                        launcher.launch(vm.trashRequest(listOf(current.uri)), "Přesunuto do koše") {}
                    }
                }
            }
        }
    }

    info?.let { item ->
        ModalBottomSheet(onDismissRequest = { info = null }) {
            InfoSheet(item)
        }
    }
}

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    iconScale: Float = 1f,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(icon, label, tint = tint, modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale })
        }
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun InfoSheet(item: MediaItem) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
        Text(item.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        InfoRow(Icons.Outlined.DateRange, "Pořízeno", dateTimeLabel(item.date))
        if (item.width > 0) {
            val mp = item.width.toLong() * item.height / 1_000_000.0
            InfoRow(
                Icons.Outlined.PhotoSizeSelectLarge, "Rozlišení",
                "${item.width} × ${item.height}" + if (!item.isVideo) " (%.1f Mpx)".format(CZ, mp) else "",
            )
        }
        InfoRow(Icons.Outlined.SdStorage, "Velikost", formatSize(item.size))
        if (item.isVideo) InfoRow(Icons.Outlined.Timer, "Délka", formatDuration(item.duration))
        InfoRow(Icons.Outlined.Image, "Typ", item.mimeType.ifBlank { "neznámý" })
        InfoRow(Icons.Outlined.Folder, "Umístění", item.relativePath.ifBlank { item.bucketName })
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun VideoPage(item: MediaItem, onTap: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.uri).size(1440).build(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = { openWith(context, item) },
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f)),
        ) {
            Icon(Icons.Filled.PlayArrow, "Přehrát", tint = Color.White, modifier = Modifier.size(48.dp))
        }
    }
}

/** Fotka s přibližováním dvěma prsty, posunem a dvojklepnutím. */
@Composable
fun ZoomableImage(item: MediaItem, onTap: () -> Unit, onZoomChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val isZoomed = scale > 1.01f
    LaunchedEffect(isZoomed) { onZoomChange(isZoomed) }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = size.width * (s - 1f) / 2f
        val my = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        scope.launch {
                            val target = if (scale > 1.01f) 1f else 2.5f
                            val s0 = scale
                            val o0 = offset
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val o1 = if (target == 1f) Offset.Zero
                            else clamp((center - tap) * (target - 1f), target)
                            animate(0f, 1f, animationSpec = tween(260)) { v, _ ->
                                scale = s0 + (target - s0) * v
                                offset = lerp(o0, o1, v)
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers > 1 || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val newScale = (scale * zoom).coerceIn(1f, 6f)
                            val z = newScale / scale
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val anchor = if (centroid == Offset.Unspecified) center else centroid
                            val newOffset = offset * z + (anchor - center) * (1f - z) + pan
                            scale = newScale
                            offset = clamp(newOffset, newScale)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (scale < 1.02f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.uri).size(2560).crossfade(true).build(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}
