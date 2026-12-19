package cz.galerie.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarViewDay
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.galerie.GalleryViewModel
import cz.galerie.data.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: GalleryViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var canManage by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        canManage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zpět") }
                },
                title = { Text("Nastavení") },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Section("Vzhled") {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Outlined.Palette)
                    Column(Modifier.weight(1f)) {
                        Text("Motiv", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        val modes = listOf(ThemeMode.SYSTEM to "Systém", ThemeMode.LIGHT to "Světlý", ThemeMode.DARK to "Tmavý")
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { i, (mode, label) ->
                                SegmentedButton(
                                    selected = s.theme == mode,
                                    onClick = { vm.updateSettings { it.copy(theme = mode) } },
                                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                                ) { Text(label) }
                            }
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow(
                        Icons.Outlined.ColorLens, "Barvy podle tapety",
                        "Aplikace převezme barvy z tvé tapety (Material You)",
                        s.dynamicColor,
                    ) { v -> vm.updateSettings { it.copy(dynamicColor = v) } }
                }
            }

            Section("Mřížka") {
                SliderRow(
                    Icons.Outlined.GridOn, "Počet sloupců", "${s.columns}",
                    s.columns.toFloat(), 2f..7f, 4,
                ) { v -> vm.setColumns(v.roundToInt()) }
                Text(
                    "Tip: v mřížce můžeš počet sloupců měnit i roztažením dvěma prsty.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 72.dp, end = 16.dp, bottom = 12.dp),
                )
                SwitchRow(
                    Icons.Outlined.CalendarViewDay, "Seskupovat podle data",
                    "Nadpisy dnů (při 5+ sloupcích měsíců)", s.groupByDate,
                ) { v -> vm.updateSettings { it.copy(groupByDate = v) } }
                SwitchRow(
                    Icons.Outlined.Movie, "Zobrazovat videa", null, s.showVideos,
                ) { v -> vm.updateSettings { it.copy(showVideos = v) } }
            }

            Section("Prezentace") {
                SliderRow(
                    Icons.Outlined.Slideshow, "Doba jedné fotky", "${s.slideshowSeconds} s",
                    s.slideshowSeconds.toFloat(), 2f..10f, 7,
                ) { v -> vm.updateSettings { it.copy(slideshowSeconds = v.roundToInt()) } }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Section("Mazání a přesouvání") {
                    ClickRow(
                        Icons.Outlined.Security,
                        "Bez potvrzovacích dialogů",
                        if (canManage) "Povoleno – mazání a přesun proběhnou rovnou"
                        else "Klepni a povol „Správa médií“. Android pak nebude u každé akce vyskakovat s dotazem.",
                    ) {
                        runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_REQUEST_MANAGE_MEDIA)
                                    .setData(Uri.parse("package:" + context.packageName))
                            )
                        }
                    }
                }
            }

            Section("O aplikaci") {
                ClickRow(Icons.Outlined.Info, "Galerie 2.0", "Fotky zůstávají jen v telefonu, aplikace nic neodesílá.") {}
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
    Spacer(Modifier.width(24.dp))
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Row {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(valueLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
        }
    }
}

@Composable
private fun ClickRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
