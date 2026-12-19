package cz.galerie.data

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    /** Datum pořízení v milisekundách. */
    val date: Long,
    val bucketId: Long,
    val bucketName: String,
    val mimeType: String,
    val size: Long,
    val width: Int,
    val height: Int,
    /** Délka videa v ms (0 u fotek). */
    val duration: Long,
    val isVideo: Boolean,
    val relativePath: String,
)

data class Album(
    val id: Long,
    val name: String,
    val cover: MediaItem,
    val count: Int,
    val relativePath: String,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val columns: Int = 4,
    val groupByDate: Boolean = true,
    val slideshowSeconds: Int = 3,
    val showVideos: Boolean = true,
)

/** Odkud prohlížeč bere seznam položek. */
sealed interface Source {
    data object All : Source
    data object Favorites : Source
    data object Videos : Source
    data object Trash : Source
    data class InAlbum(val albumId: Long) : Source
}
