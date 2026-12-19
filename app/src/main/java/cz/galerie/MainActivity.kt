package cz.galerie

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.galerie.data.MediaItem
import cz.galerie.data.Source
import cz.galerie.ui.BrowseScreen
import cz.galerie.ui.EditorScreen
import cz.galerie.ui.HomeScreen
import cz.galerie.ui.SettingsScreen
import cz.galerie.ui.TrashScreen
import cz.galerie.ui.ViewerScreen
import cz.galerie.ui.rememberRequestLauncher
import cz.galerie.ui.theme.GalerieTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val vm: GalleryViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            GalerieTheme(settings) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Root(vm)
                }
            }
        }
    }
}

// ---------------- Oprávnění ----------------

private enum class Access { FULL, PARTIAL, NONE }

private fun permissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun Context.granted(p: String) =
    ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

private fun accessOf(ctx: Context): Access = when {
    Build.VERSION.SDK_INT >= 33 && ctx.granted(Manifest.permission.READ_MEDIA_IMAGES) -> Access.FULL
    Build.VERSION.SDK_INT < 33 && ctx.granted(Manifest.permission.READ_EXTERNAL_STORAGE) -> Access.FULL
    Build.VERSION.SDK_INT >= 34 && ctx.granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Access.PARTIAL
    else -> Access.NONE
}

// ---------------- Navigace ----------------

private sealed interface Route {
    data object Home : Route
    data class Browse(val source: Source, val title: String) : Route
    data class Viewer(val source: Source, val startId: Long) : Route
    data class Editor(val item: MediaItem) : Route
    data object Trash : Route
    data object Prefs : Route
}

@Composable
private fun Root(vm: GalleryViewModel) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(accessOf(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        asked = true
        access = accessOf(context)
    }
    LifecycleResumeEffect(Unit) {
        access = accessOf(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(access) {
        if (access != Access.NONE) vm.start()
    }

    if (access == Access.NONE) {
        PermissionScreen(
            showSettings = asked,
            onRequest = { permLauncher.launch(permissions()) },
            onOpenSettings = {
                context.startActivity(
                    Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", context.packageName, null))
                )
            },
        )
        return
    }

    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    fun push(r: Route) { stack.add(r) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(stack.size > 1) { pop() }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val photosState = rememberLazyGridState()
    val favState = rememberLazyGridState()
    val albumsState = rememberLazyGridState()
    val launcher = rememberRequestLauncher(vm)
    val snackbar = remember { SnackbarHostState() }

    val message by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        snackbar.showSnackbar(m)
        vm.messageShown()
    }
    LaunchedEffect(access) {
        if (access == Access.PARTIAL) {
            val r = snackbar.showSnackbar(
                "Vidíš jen fotky, které jsi vybral.",
                actionLabel = "Povolit vše",
                withDismissAction = true,
            )
            if (r == SnackbarResult.ActionPerformed) permLauncher.launch(permissions())
        }
    }

    val open: (Source, MediaItem) -> Unit = { src, item -> push(Route.Viewer(src, item.id)) }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = stack.last(),
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f)) togetherWith fadeOut(tween(150))
            },
            label = "nav",
        ) { route ->
            when (route) {
                Route.Home -> HomeScreen(
                    vm = vm,
                    launcher = launcher,
                    tab = tab,
                    onTab = { tab = it },
                    photosState = photosState,
                    favState = favState,
                    albumsState = albumsState,
                    onOpen = open,
                    onOpenAlbum = { push(Route.Browse(Source.InAlbum(it.id), it.name)) },
                    onOpenSource = { src, title -> push(Route.Browse(src, title)) },
                    onOpenTrash = { push(Route.Trash) },
                    onOpenSettings = { push(Route.Prefs) },
                )
                is Route.Browse -> BrowseScreen(vm, launcher, route.title, route.source, ::pop, open)
                is Route.Viewer -> ViewerScreen(
                    vm = vm,
                    launcher = launcher,
                    source = route.source,
                    startId = route.startId,
                    onBack = ::pop,
                    onEdit = { push(Route.Editor(it)) },
                )
                is Route.Editor -> EditorScreen(vm, route.item, onClose = ::pop)
                Route.Trash -> TrashScreen(vm, launcher, ::pop, open)
                Route.Prefs -> SettingsScreen(vm, ::pop)
            }
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp),
        )
    }
}

@Composable
private fun PermissionScreen(showSettings: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.PhotoLibrary, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(56.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        Text("Vítej v Galerii", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "Aby šlo zobrazit tvoje fotky a videa, potřebuje aplikace přístup k médiím v telefonu. " +
                "Nic se nikam neodesílá.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Povolit přístup")
        }
        if (showSettings) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) { Text("Otevřít nastavení aplikace") }
        }
    }
}
