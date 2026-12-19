package cz.galerie.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    val filesUri: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    suspend fun load(trashed: Boolean = false): List<MediaItem> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            FileColumns._ID,
            MediaColumns.DISPLAY_NAME,
            MediaColumns.DATE_TAKEN,
            MediaColumns.DATE_ADDED,
            MediaColumns.BUCKET_ID,
            MediaColumns.BUCKET_DISPLAY_NAME,
            MediaColumns.MIME_TYPE,
            MediaColumns.SIZE,
            MediaColumns.WIDTH,
            MediaColumns.HEIGHT,
            MediaColumns.DURATION,
            FileColumns.MEDIA_TYPE,
            MediaColumns.RELATIVE_PATH,
        )
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${FileColumns.MEDIA_TYPE} IN (?, ?)"
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(
                    FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    FileColumns.MEDIA_TYPE_VIDEO.toString()
                )
            )
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaColumns.DATE_TAKEN} DESC, ${MediaColumns.DATE_ADDED} DESC"
            )
            if (trashed) putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }

        val result = ArrayList<MediaItem>()
        try {
            resolver.query(filesUri, projection, args, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(FileColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaColumns.DISPLAY_NAME)
                val iTaken = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
                val iAdded = c.getColumnIndexOrThrow(MediaColumns.DATE_ADDED)
                val iBucket = c.getColumnIndexOrThrow(MediaColumns.BUCKET_ID)
                val iBucketName = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
                val iMime = c.getColumnIndexOrThrow(MediaColumns.MIME_TYPE)
                val iSize = c.getColumnIndexOrThrow(MediaColumns.SIZE)
                val iW = c.getColumnIndexOrThrow(MediaColumns.WIDTH)
                val iH = c.getColumnIndexOrThrow(MediaColumns.HEIGHT)
                val iDur = c.getColumnIndexOrThrow(MediaColumns.DURATION)
                val iType = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
                val iPath = c.getColumnIndexOrThrow(MediaColumns.RELATIVE_PATH)

                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val isVideo = c.getInt(iType) == FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    var date = c.getLong(iTaken)
                    if (date <= 0L) date = c.getLong(iAdded) * 1000L
                    result += MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        name = c.getString(iName) ?: "",
                        date = date,
                        bucketId = c.getLong(iBucket),
                        bucketName = c.getString(iBucketName) ?: "Ostatní",
                        mimeType = c.getString(iMime) ?: "",
                        size = c.getLong(iSize),
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        duration = if (isVideo) c.getLong(iDur) else 0L,
                        isVideo = isVideo,
                        relativePath = c.getString(iPath) ?: "",
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        // DATE_TAKEN může chybět, takže seřadíme ještě jednou podle výsledného data.
        result.sortedByDescending { it.date }
    }

    fun albumsOf(items: List<MediaItem>): List<Album> =
        items.groupBy { it.bucketId }
            .map { (id, list) ->
                Album(
                    id = id,
                    name = list.first().bucketName,
                    cover = list.first(),
                    count = list.size,
                    relativePath = list.first().relativePath,
                )
            }
            .sortedWith(
                compareByDescending<Album> { it.name.equals("Camera", true) }
                    .thenByDescending { it.cover.date }
            )

    /** Přesune položky do jiné složky. Vyžaduje předchozí souhlas (createWriteRequest). */
    suspend fun move(uris: List<Uri>, relativePath: String): Int = withContext(Dispatchers.IO) {
        var ok = 0
        val path = if (relativePath.endsWith("/")) relativePath else "$relativePath/"
        for (uri in uris) {
            try {
                val v = ContentValues().apply { put(MediaColumns.RELATIVE_PATH, path) }
                ok += resolver.update(uri, v, null, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        ok
    }

    /** Uloží upravený obrázek jako novou fotku do Pictures/Galerie. */
    suspend fun saveBitmap(bitmap: Bitmap, originalName: String): Uri? = withContext(Dispatchers.IO) {
        val base = originalName.substringBeforeLast('.').ifBlank { "IMG" }
        val values = ContentValues().apply {
            put(MediaColumns.DISPLAY_NAME, "${base}_upraveno_${System.currentTimeMillis()}.jpg")
            put(MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Galerie")
            put(MediaColumns.DATE_TAKEN, System.currentTimeMillis())
            put(MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            values.clear()
            values.put(MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            e.printStackTrace()
            resolver.delete(uri, null, null)
            null
        }
    }
}
