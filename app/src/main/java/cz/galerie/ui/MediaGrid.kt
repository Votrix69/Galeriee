package cz.galerie.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import cz.galerie.data.MediaItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.min

private sealed interface Cell {
    data class Header(val key: Long, val title: String, val ids: List<Long>) : Cell
    data class Photo(val index: Int, val item: MediaItem) : Cell
}

private fun buildCells(items: List<MediaItem>, group: Boolean, byMonth: Boolean): List<Cell> {
    if (!group) return items.mapIndexed { i, it -> Cell.Photo(i, it) }
    val out = ArrayList<Cell>(items.size + 64)
    var currentKey = Long.MIN_VALUE
    var headerPos = -1
    val ids = ArrayList<Long>()
    fun closeHeader() {
        if (headerPos >= 0) {
            val h = out[headerPos] as Cell.Header
            out[headerPos] = h.copy(ids = ArrayList(ids))
        }
        ids.clear()
    }
    items.forEachIndexed { i, item ->
        val key = if (byMonth) monthKey(item.date) else dayKey(item.date)
        if (key != currentKey) {
            closeHeader()
            currentKey = key
            headerPos = out.size
            out += Cell.Header(key, if (byMonth) monthLabel(item.date) else dayLabel(item.date), emptyList())
        }
        ids += item.id
        out += Cell.Photo(i, item)
    }
    closeHeader()
    return out
}

/**
 * Mřížka fotek:
 *  - klepnutí otevře fotku (v režimu výběru ji označí),
 *  - podržení + tažení plynule označuje rozsah (i s automatickým posunem u okraje),
 *  - roztažení / stažení dvěma prsty mění počet sloupců.
 */
@Composable
fun MediaGrid(
    items: List<MediaItem>,
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    groupByDate: Boolean,
    selected: Set<Long>,
    onSelectedChange: (Set<Long>) -> Unit,
    favorites: Set<Long>,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: (LazyGridScope.() -> Unit)? = null,
) {
    val cells = remember(items, groupByDate, columns >= 5) {
        buildCells(items, groupByDate, byMonth = columns >= 5)
    }
    val selectionMode = selected.isNotEmpty()
    val haptic = LocalHapticFeedback.current

    val currentItems by rememberUpdatedState(items)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelected by rememberUpdatedState(onSelectedChange)
    val currentColumns by rememberUpdatedState(columns)
    val currentOnColumns by rememberUpdatedState(onColumnsChange)

    val autoScroll = remember { mutableFloatStateOf(0f) }
    val dragGuard = remember { DragGuard() }

    LaunchedEffect(autoScroll.floatValue) {
        val speed = autoScroll.floatValue
        if (speed != 0f) {
            while (isActive) {
                state.scrollBy(speed)
                delay(10)
            }
        }
    }

    val dragSelect = Modifier.pointerInput(Unit) {
        var startIndex = -1
        var lastIndex = -1
        var base: Set<Long> = emptySet()
        var deselect = false
        val edge = 72.dp.toPx()

        fun indexAt(p: Offset): Int? = state.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            p.x >= info.offset.x && p.x < info.offset.x + info.size.width &&
                p.y >= info.offset.y && p.y < info.offset.y + info.size.height
        }?.key as? Int

        fun applyRange(to: Int) {
            val list = currentItems
            val lo = min(startIndex, to)
            val hi = max(startIndex, to)
            val range = (lo..hi).mapNotNull { list.getOrNull(it)?.id }.toSet()
            currentOnSelected(if (deselect) base - range else base + range)
        }

        detectDragGesturesAfterLongPress(
            onDragStart = { p ->
                val idx = indexAt(p)
                if (idx != null) {
                    dragGuard.active = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    base = currentSelected
                    val id = currentItems.getOrNull(idx)?.id
                    deselect = id != null && id in base
                    startIndex = idx
                    lastIndex = idx
                    applyRange(idx)
                }
            },
            onDrag = { change, _ ->
                if (startIndex >= 0) {
                    change.consume()
                    val y = change.position.y
                    val h = state.layoutInfo.viewportSize.height
                    autoScroll.floatValue = when {
                        y > h - edge -> ((y - (h - edge)) / 4f).coerceAtMost(30f)
                        y < edge -> (-(edge - y) / 4f).coerceAtLeast(-30f)
                        else -> 0f
                    }
                    val idx = indexAt(change.position)
                    if (idx != null && idx != lastIndex) {
                        lastIndex = idx
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        applyRange(idx)
                    }
                }
            },
            onDragEnd = {
                startIndex = -1
                autoScroll.floatValue = 0f
                dragGuard.end()
            },
            onDragCancel = {
                startIndex = -1
                autoScroll.floatValue = 0f
                dragGuard.end()
            },
        )
    }

    val pinch = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var acc = 1f
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    acc *= event.calculateZoom()
                    if (acc > 1.3f) {
                        currentOnColumns(currentColumns - 1)
                        acc = 1f
                    } else if (acc < 0.77f) {
                        currentOnColumns(currentColumns + 1)
                        acc = 1f
                    }
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        contentPadding = contentPadding,
        modifier = modifier.then(pinch).then(dragSelect),
    ) {
        header?.invoke(this)
        cells.forEach { cell ->
            when (cell) {
                is Cell.Header -> item(
                    key = "h${cell.key}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header",
                ) {
                    val allSelected = cell.ids.isNotEmpty() && selected.containsAll(cell.ids)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            cell.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        AnimatedVisibility(selectionMode, enter = fadeIn(), exit = fadeOut()) {
                            Icon(
                                if (allSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Označit den",
                                tint = if (allSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onSelectedChange(
                                            if (allSelected) selected - cell.ids.toSet()
                                            else selected + cell.ids
                                        )
                                    }
                                    .padding(8.dp)
                                    .size(22.dp),
                            )
                        }
                    }
                }

                is Cell.Photo -> item(key = cell.index, contentType = "photo") {
                    val id = cell.item.id
                    MediaThumb(
                        item = cell.item,
                        selected = id in selected,
                        selectionMode = selectionMode,
                        favorite = id in favorites,
                        onClick = {
                            if (dragGuard.shouldIgnoreClick()) return@MediaThumb
                            if (selectionMode) {
                                onSelectedChange(if (id in selected) selected - id else selected + id)
                            } else {
                                onOpen(cell.item)
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Po podržení prstu systém ještě pošle „klepnutí“ – to nechceme brát jako přepnutí výběru. */
private class DragGuard {
    var active = false
    private var endedAt = 0L
    fun end() {
        active = false
        endedAt = SystemClock.uptimeMillis()
    }
    fun shouldIgnoreClick(): Boolean =
        active || SystemClock.uptimeMillis() - endedAt < 250
}

@Composable
fun MediaThumb(
    item: MediaItem,
    selected: Boolean,
    selectionMode: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scale by animateFloatAsState(
        if (selected) 0.84f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "scale",
    )
    val corner by animateDpAsState(if (selected) 16.dp else 3.dp, label = "corner")
    val request = remember(item.uri) {
        ImageRequest.Builder(context).data(item.uri).size(384).crossfade(180).build()
    }
    Box(
        modifier
            .aspectRatio(1f)
            .padding(1.dp)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else Color.Transparent
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = request,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.isVideo || favorite) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.6f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.55f),
                            )
                        )
                )
            }
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (favorite) {
                    Icon(Icons.Filled.Favorite, null, tint = Color.White, modifier = Modifier.size(14.dp))
                } else Spacer(Modifier.width(1.dp))
                if (item.isVideo) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatDuration(item.duration),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        AnimatedVisibility(
            selectionMode,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
        ) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.surface else Color.Black.copy(alpha = 0.25f)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
