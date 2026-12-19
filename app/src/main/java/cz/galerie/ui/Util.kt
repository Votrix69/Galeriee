package cz.galerie.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import cz.galerie.data.MediaItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val CZ: Locale = Locale.forLanguageTag("cs-CZ")

private fun String.cap() = replaceFirstChar { if (it.isLowerCase()) it.titlecase(CZ) else it.toString() }

private fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun dayKey(ms: Long): Long = dayStart(ms)

fun monthKey(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun dayLabel(ms: Long): String {
    val today = dayStart(System.currentTimeMillis())
    val d = dayStart(ms)
    val thisYear = Calendar.getInstance().get(Calendar.YEAR)
    val year = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR)
    return when {
        d == today -> "Dnes"
        today - d in 1..(26L * 3600_000L) -> "Včera"
        year == thisYear -> SimpleDateFormat("EEEE d. MMMM", CZ).format(Date(ms)).cap()
        else -> SimpleDateFormat("EEEE d. MMMM yyyy", CZ).format(Date(ms)).cap()
    }
}

fun monthLabel(ms: Long): String =
    SimpleDateFormat("LLLL yyyy", CZ).format(Date(ms)).cap()

fun dateTimeLabel(ms: Long): String =
    SimpleDateFormat("d. M. yyyy, H:mm", CZ).format(Date(ms))

fun timeLabel(ms: Long): String = SimpleDateFormat("H:mm", CZ).format(Date(ms))

fun formatDuration(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(CZ, bytes / 1e9)
    bytes >= 1_000_000 -> "%.1f MB".format(CZ, bytes / 1e6)
    bytes >= 1_000 -> "%.0f kB".format(CZ, bytes / 1e3)
    else -> "$bytes B"
}

fun countLabel(n: Int): String = when {
    n == 1 -> "1 položka"
    n in 2..4 -> "$n položky"
    else -> "$n položek"
}

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, "Žádná aplikace to neumí otevřít", Toast.LENGTH_SHORT).show()
    }
}

fun shareItems(context: Context, items: List<MediaItem>) {
    if (items.isEmpty()) return
    val intent = if (items.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items[0].mimeType.ifBlank { "image/*" }
            putExtra(Intent.EXTRA_STREAM, items[0].uri)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = when {
                items.none { it.isVideo } -> "image/*"
                items.all { it.isVideo } -> "video/*"
                else -> "*/*"
            }
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(items.map { it.uri }))
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startSafely(Intent.createChooser(intent, "Sdílet"))
}

fun openWith(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(item.uri, item.mimeType.ifBlank { if (item.isVideo) "video/*" else "image/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startSafely(Intent.createChooser(intent, "Otevřít v aplikaci"))
}

fun useAs(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_ATTACH_DATA)
        .setDataAndType(item.uri, item.mimeType.ifBlank { "image/*" })
        .putExtra("mimeType", item.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startSafely(Intent.createChooser(intent, "Použít jako"))
}
