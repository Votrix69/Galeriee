package cz.galerie.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Tonality
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.WbIncandescent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.galerie.GalleryViewModel
import cz.galerie.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------- Barevné matice (4×5, stejný formát pro Android i Compose) ----------------

private fun identity() = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

/** Výsledek = a ∘ b (nejdřív b, potom a). */
private fun mul(a: FloatArray, b: FloatArray): FloatArray {
    val r = FloatArray(20)
    for (i in 0..3) {
        for (j in 0..4) {
            var s = 0f
            for (k in 0..3) s += a[i * 5 + k] * b[k * 5 + j]
            if (j == 4) s += a[i * 5 + 4]
            r[i * 5 + j] = s
        }
    }
    return r
}

private fun saturation(sat: Float): FloatArray {
    val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
    val inv = 1f - sat
    return floatArrayOf(
        lr * inv + sat, lg * inv, lb * inv, 0f, 0f,
        lr * inv, lg * inv + sat, lb * inv, 0f, 0f,
        lr * inv, lg * inv, lb * inv + sat, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

private fun contrast(c: Float): FloatArray {
    val t = 128f * (1f - c)
    return floatArrayOf(
        c, 0f, 0f, 0f, t,
        0f, c, 0f, 0f, t,
        0f, 0f, c, 0f, t,
        0f, 0f, 0f, 1f, 0f,
    )
}

private fun offsetRgb(r: Float, g: Float, b: Float) = floatArrayOf(
    1f, 0f, 0f, 0f, r,
    0f, 1f, 0f, 0f, g,
    0f, 0f, 1f, 0f, b,
    0f, 0f, 0f, 1f, 0f,
)

private fun scaleRgb(r: Float, g: Float, b: Float) = floatArrayOf(
    r, 0f, 0f, 0f, 0f,
    0f, g, 0f, 0f, 0f,
    0f, 0f, b, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

private val sepia = floatArrayOf(
    0.393f, 0.769f, 0.189f, 0f, 0f,
    0.349f, 0.686f, 0.168f, 0f, 0f,
    0.272f, 0.534f, 0.131f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

private data class Filter(val name: String, val matrix: FloatArray)

private val filters = listOf(
    Filter("Původní", identity()),
    Filter("Živé", mul(contrast(1.08f), saturation(1.45f))),
    Filter("Jasné", mul(offsetRgb(18f, 18f, 18f), contrast(1.05f))),
    Filter("Teplé", mul(scaleRgb(1.08f, 1.0f, 0.88f), saturation(1.1f))),
    Filter("Studené", mul(scaleRgb(0.9f, 1.0f, 1.1f), contrast(1.04f))),
    Filter("Drama", mul(contrast(1.4f), mul(saturation(0.85f), offsetRgb(-12f, -12f, -12f)))),
    Filter("Vintage", mul(offsetRgb(20f, 10f, -10f), mul(contrast(0.88f), saturation(0.65f)))),
    Filter("Sépie", sepia),
    Filter("Č/B", saturation(0f)),
    Filter("Noir", mul(contrast(1.5f), saturation(0f))),
    Filter("Pastel", mul(offsetRgb(25f, 25f, 30f), mul(contrast(0.8f), saturation(0.8f)))),
)

private data class Adjust(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val highlights: Float = 0f,
)

private fun adjustMatrix(a: Adjust): FloatArray {
    var m = identity()
    if (a.saturation != 0f) m = mul(saturation(1f + a.saturation), m)
    if (a.contrast != 0f) m = mul(contrast(1f + a.contrast * 0.6f), m)
    if (a.highlights != 0f) {
        val k = 1f + a.highlights * 0.35f
        m = mul(scaleRgb(k, k, k), m)
    }
    if (a.brightness != 0f) m = mul(offsetRgb(a.brightness * 70f, a.brightness * 70f, a.brightness * 70f), m)
    if (a.warmth != 0f) m = mul(offsetRgb(a.warmth * 28f, a.warmth * 6f, -a.warmth * 28f), m)
    return m
}

// ---------------- Ořez ----------------

private enum class Handle { NONE, MOVE, TL, TR, BL, BR }

private const val MIN_CROP = 0.08f

/** Poměry stran: null = volný. */
private val aspects = listOf<Pair<String, Float?>>(
    "Volný" to null, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f,
    "16:9" to 16f / 9f, "9:16" to 9f / 16f,
)

/** k = kolikrát je normalizovaná výška větší než normalizovaná šířka. */
private fun ratioK(imgW: Int, imgH: Int, aspect: Float) = (imgW.toFloat() / imgH) / aspect

private fun centeredCrop(imgW: Int, imgH: Int, aspect: Float?): Rect {
    if (aspect == null) return Rect(0f, 0f, 1f, 1f)
    val k = ratioK(imgW, imgH, aspect)
    var w = 1f
    var h = k
    if (h > 1f) { h = 1f; w = 1f / k }
    return Rect((1f - w) / 2f, (1f - h) / 2f, (1f + w) / 2f, (1f + h) / 2f)
}

private fun dragCrop(r: Rect, h: Handle, dx: Float, dy: Float, k: Float?): Rect {
    if (h == Handle.MOVE) {
        val nx = (r.left + dx).coerceIn(0f, 1f - r.width)
        val ny = (r.top + dy).coerceIn(0f, 1f - r.height)
        return Rect(nx, ny, nx + r.width, ny + r.height)
    }
    var l = r.left; var t = r.top; var rr = r.right; var b = r.bottom
    when (h) {
        Handle.TL -> { l += dx; t += dy }
        Handle.TR -> { rr += dx; t += dy }
        Handle.BL -> { l += dx; b += dy }
        Handle.BR -> { rr += dx; b += dy }
        else -> {}
    }
    l = l.coerceIn(0f, r.right - MIN_CROP)
    rr = rr.coerceIn(r.left + MIN_CROP, 1f)
    t = t.coerceIn(0f, r.bottom - MIN_CROP)
    b = b.coerceIn(r.top + MIN_CROP, 1f)
    if (k != null) {
        // Pevný poměr: výška se odvodí od šířky, protější roh zůstává na místě.
        var w = rr - l
        var hh = w * k
        val anchorTop = h == Handle.BL || h == Handle.BR
        val maxH = if (anchorTop) 1f - r.top else r.bottom
        if (hh > maxH) { hh = maxH; w = hh / k }
        if (h == Handle.TL || h == Handle.BL) l = r.right - w else rr = r.left + w
        if (anchorTop) { t = r.top; b = r.top + hh } else { b = r.bottom; t = r.bottom - hh }
    }
    return Rect(l, t, rr, b)
}

private fun transformBitmap(src: Bitmap, rotation: Int, flip: Boolean): Bitmap {
    if (rotation == 0 && !flip) return src
    val m = android.graphics.Matrix()
    if (flip) m.postScale(-1f, 1f)
    m.postRotate(rotation.toFloat())
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

private fun render(src: Bitmap, crop: Rect, matrix: FloatArray): Bitmap {
    val x = (crop.left * src.width).roundToInt().coerceIn(0, src.width - 1)
    val y = (crop.top * src.height).roundToInt().coerceIn(0, src.height - 1)
    val w = (crop.width * src.width).roundToInt().coerceIn(1, src.width - x)
    val h = (crop.height * src.height).roundToInt().coerceIn(1, src.height - y)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(matrix))
    }
    canvas.drawBitmap(src, android.graphics.Rect(x, y, x + w, y + h), android.graphics.Rect(0, 0, w, h), paint)
    return out
}

// ---------------- Obrazovka ----------------

private data class Tool(val name: String, val icon: ImageVector, val get: (Adjust) -> Float, val set: (Adjust, Float) -> Adjust)

private val tools = listOf(
    Tool("Jas", Icons.Outlined.WbSunny, { it.brightness }, { a, v -> a.copy(brightness = v) }),
    Tool("Kontrast", Icons.Outlined.Tonality, { it.contrast }, { a, v -> a.copy(contrast = v) }),
    Tool("Sytost", Icons.Outlined.InvertColors, { it.saturation }, { a, v -> a.copy(saturation = v) }),
    Tool("Teplota", Icons.Outlined.WbIncandescent, { it.warmth }, { a, v -> a.copy(warmth = v) }),
    Tool("Světla", Icons.Outlined.BrightnessMedium, { it.highlights }, { a, v -> a.copy(highlights = v) }),
)

@Composable
fun EditorScreen(vm: GalleryViewModel, item: MediaItem, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var rotation by remember { mutableIntStateOf(0) }
    var flip by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(Rect(0f, 0f, 1f, 1f)) }
    var aspectIndex by remember { mutableIntStateOf(0) }
    var filterIndex by remember { mutableIntStateOf(0) }
    var adjust by remember { mutableStateOf(Adjust()) }
    var toolIndex by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    val changed = rotation != 0 || flip || crop != Rect(0f, 0f, 1f, 1f) || filterIndex != 0 || adjust != Adjust()

    BackHandler { if (changed) confirmExit = true else onClose() }

    LaunchedEffect(item.uri) {
        source = withContext(Dispatchers.IO) {
            runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, item.uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = 3200
                    val longest = maxOf(w, h)
                    if (longest > maxSide) {
                        val f = maxSide.toFloat() / longest
                        decoder.setTargetSize((w * f).toInt().coerceAtLeast(1), (h * f).toInt().coerceAtLeast(1))
                    }
                }
            }.getOrNull()
        }
        if (source == null) failed = true
    }

    val transformed = remember(source, rotation, flip) { source?.let { transformBitmap(it, rotation, flip) } }
    val image = remember(transformed) { transformed?.asImageBitmap() }
    val thumb = remember(transformed) {
        transformed?.let {
            val s = 160f / maxOf(it.width, it.height)
            Bitmap.createScaledBitmap(it, (it.width * s).toInt().coerceAtLeast(1), (it.height * s).toInt().coerceAtLeast(1), true)
                .asImageBitmap()
        }
    }
    val matrix = remember(filterIndex, adjust) { mul(adjustMatrix(adjust), filters[filterIndex].matrix) }
    val colorFilter = remember(matrix) { ColorFilter.colorMatrix(ColorMatrix(matrix)) }
    val k: Float? = transformed?.let { t -> aspects[aspectIndex].second?.let { ratioK(t.width, t.height, it) } }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F12))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Horní lišta
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (changed) confirmExit = true else onClose() }) {
                Icon(Icons.Filled.Close, "Zavřít", tint = Color.White)
            }
            Text("Upravit", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(
                enabled = changed && !saving,
                onClick = {
                    rotation = 0; flip = false; crop = Rect(0f, 0f, 1f, 1f)
                    aspectIndex = 0; filterIndex = 0; adjust = Adjust()
                },
            ) { Text("Obnovit") }
            Button(
                enabled = changed && !saving && transformed != null,
                onClick = {
                    val t = transformed ?: return@Button
                    saving = true
                    scope.launch {
                        val out = withContext(Dispatchers.Default) { render(t, crop, matrix) }
                        vm.saveEdited(out, item.name) { ok ->
                            saving = false
                            if (ok) onClose()
                        }
                    }
                },
                modifier = Modifier.padding(end = 8.dp),
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Uložit kopii")
            }
        }

        // Náhled
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val img = image
            val t = transformed
            if (img == null || t == null) {
                if (failed) Text("Fotku se nepodařilo otevřít", color = Color.White)
                else CircularProgressIndicator()
            } else {
                val density = LocalDensity.current
                val bw = constraints.maxWidth.toFloat()
                val bh = constraints.maxHeight.toFloat()
                val ia = t.width.toFloat() / t.height
                val dw = if (bw / bh > ia) bh * ia else bw
                val dh = if (bw / bh > ia) bh else bw / ia
                val cropMode = tab == 2
                Box(Modifier.size(with(density) { dw.toDp() }, with(density) { dh.toDp() })) {
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize(),
                    )
                    CropOverlay(
                        crop = crop,
                        active = cropMode,
                        onCrop = { crop = it },
                        k = k,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Záložky nástrojů
        TabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = Color.White,
        ) {
            listOf(
                Icons.Outlined.AutoAwesome to "Filtry",
                Icons.Outlined.Tune to "Úpravy",
                Icons.Outlined.Crop to "Ořez",
            ).forEachIndexed { i, (icon, label) ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(label) },
                    icon = { Icon(icon, null) },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = Color.White.copy(alpha = 0.7f),
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            when (tab) {
                0 -> LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                ) {
                    itemsIndexed(filters) { i, f ->
                        val sel = i == filterIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { filterIndex = i }
                                .padding(4.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        if (sel) 3.dp else 0.dp,
                                        if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .background(Color.DarkGray),
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = f.name,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(ColorMatrix(f.matrix)),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                f.name,
                                color = if (sel) MaterialTheme.colorScheme.primary else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }

                1 -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    val tool = tools[toolIndex]
                    val value = tool.get(adjust)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tool.name, color = Color.White, modifier = Modifier.width(80.dp))
                        Slider(
                            value = value,
                            onValueChange = { v -> adjust = tool.set(adjust, if (abs(v) < 0.03f) 0f else v) },
                            valueRange = -1f..1f,
                            colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(value * 100).roundToInt()}",
                            color = Color.White,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(44.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(tools) { i, tl ->
                            val active = tl.get(adjust) != 0f
                            FilterChip(
                                selected = i == toolIndex,
                                onClick = { toolIndex = i },
                                label = { Text(if (active) "${tl.name} •" else tl.name) },
                                leadingIcon = { Icon(tl.icon, null, Modifier.size(18.dp)) },
                            )
                        }
                    }
                }

                else -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(aspects) { i, (label, ratio) ->
                            FilterChip(
                                selected = i == aspectIndex,
                                onClick = {
                                    aspectIndex = i
                                    val tr = transformed
                                    if (tr != null) crop = centeredCrop(tr.width, tr.height, ratio)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        EditorIconButton(Icons.Outlined.RotateLeft, "Doleva") {
                            rotation = (rotation + 270) % 360
                            crop = Rect(0f, 0f, 1f, 1f); aspectIndex = 0
                        }
                        EditorIconButton(Icons.Outlined.RotateRight, "Doprava") {
                            rotation = (rotation + 90) % 360
                            crop = Rect(0f, 0f, 1f, 1f); aspectIndex = 0
                        }
                        EditorIconButton(Icons.Outlined.Flip, "Zrcadlit") {
                            flip = !flip
                            crop = Rect(1f - crop.right, crop.top, 1f - crop.left, crop.bottom)
                        }
                    }
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Zahodit úpravy?") },
            text = { Text("Změny, které jsi neuložil, se ztratí.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onClose() }) { Text("Zahodit") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Pokračovat") } },
        )
    }
}

@Composable
private fun EditorIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(icon, label, tint = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CropOverlay(
    crop: Rect,
    active: Boolean,
    onCrop: (Rect) -> Unit,
    k: Float?,
    modifier: Modifier,
) {
    var handle by remember { mutableStateOf(Handle.NONE) }
    val current = remember { mutableStateOf(crop) }
    current.value = crop
    val touch = with(LocalDensity.current) { 36.dp.toPx() }

    Canvas(
        modifier.then(
            if (!active) Modifier
            else Modifier.pointerInput(k) {
                detectDragGestures(
                    onDragStart = { p ->
                        val c = current.value
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val l = c.left * w; val t = c.top * h; val r = c.right * w; val b = c.bottom * h
                        fun near(x: Float, y: Float) = abs(p.x - x) < touch && abs(p.y - y) < touch
                        handle = when {
                            near(l, t) -> Handle.TL
                            near(r, t) -> Handle.TR
                            near(l, b) -> Handle.BL
                            near(r, b) -> Handle.BR
                            p.x in l..r && p.y in t..b -> Handle.MOVE
                            else -> Handle.NONE
                        }
                    },
                    onDragEnd = { handle = Handle.NONE },
                    onDragCancel = { handle = Handle.NONE },
                    onDrag = { change, d ->
                        if (handle != Handle.NONE) {
                            change.consume()
                            val next = dragCrop(current.value, handle, d.x / size.width, d.y / size.height, k)
                            current.value = next
                            onCrop(next)
                        }
                    },
                )
            }
        )
    ) {
        val l = crop.left * size.width
        val t = crop.top * size.height
        val r = crop.right * size.width
        val b = crop.bottom * size.height
        val dim = if (active) Color.Black.copy(alpha = 0.6f) else Color(0xFF0B0F12)
        // Ztmavení mimo výřez (mimo režim ořezu ho úplně schová = náhled výsledku).
        drawRect(dim, Offset.Zero, Size(size.width, t))
        drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(dim, Offset(0f, t), Size(l, b - t))
        drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
        if (active) {
            val line = Color.White.copy(alpha = 0.45f)
            for (i in 1..2) {
                val x = l + (r - l) * i / 3f
                val y = t + (b - t) * i / 3f
                drawLine(line, Offset(x, t), Offset(x, b), 1.dp.toPx())
                drawLine(line, Offset(l, y), Offset(r, y), 1.dp.toPx())
            }
            drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(2.dp.toPx()))
            val hl = 22.dp.toPx()
            val sw = 4.dp.toPx()
            listOf(Offset(l, t) to Offset(1f, 1f), Offset(r, t) to Offset(-1f, 1f),
                Offset(l, b) to Offset(1f, -1f), Offset(r, b) to Offset(-1f, -1f)).forEach { (p, dir) ->
                drawLine(Color.White, p, Offset(p.x + hl * dir.x, p.y), sw)
                drawLine(Color.White, p, Offset(p.x, p.y + hl * dir.y), sw)
            }
        }
    }
}
