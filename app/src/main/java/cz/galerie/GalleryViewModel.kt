package cz.galerie

import android.app.Application
import android.content.IntentSender
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.galerie.data.Album
import cz.galerie.data.MediaItem
import cz.galerie.data.MediaRepository
import cz.galerie.data.Prefs
import cz.galerie.data.Settings
import cz.galerie.data.Source
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = MediaRepository(app)
    private val prefs = Prefs(app)

    private val _all = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _trash = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _loading = MutableStateFlow(true)
    private val _settings = MutableStateFlow(prefs.loadSettings())
    private val _favorites = MutableStateFlow(prefs.loadFavorites())
    private val _message = MutableStateFlow<String?>(null)

    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()
    val trash: StateFlow<List<MediaItem>> = _trash.asStateFlow()
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Všechny položky po použití filtru „zobrazovat videa“. */
    val items: StateFlow<List<MediaItem>> = combine(_all, _settings) { all, s ->
        if (s.showVideos) all else all.filter { !it.isVideo }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<Album>> = combine(_all, _settings) { all, s ->
        repo.albumsOf(if (s.showVideos) all else all.filter { !it.isVideo })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var reloadJob: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // Při hromadných změnách přijde hodně událostí – počkáme a načteme jednou.
            reloadJob?.cancel()
            reloadJob = viewModelScope.launch {
                delay(400)
                reload()
            }
        }
    }
    private var observing = false

    fun start() {
        if (!observing) {
            getApplication<Application>().contentResolver
                .registerContentObserver(repo.filesUri, true, observer)
            observing = true
        }
        viewModelScope.launch { reload() }
    }

    suspend fun reload() {
        _all.value = repo.load()
        _loading.value = false
        _trash.value = repo.load(trashed = true)
        // Uklidíme oblíbené, které už neexistují.
        val ids = _all.value.mapTo(HashSet()) { it.id }
        val fav = _favorites.value.filterTo(HashSet()) { it in ids }
        if (fav.size != _favorites.value.size && _all.value.isNotEmpty()) {
            _favorites.value = fav
            prefs.saveFavorites(fav)
        }
    }

    fun refresh() {
        viewModelScope.launch { reload() }
    }

    fun itemsFor(source: Source, all: List<MediaItem>, fav: Set<Long>, trash: List<MediaItem>): List<MediaItem> =
        when (source) {
            Source.All -> all
            Source.Favorites -> all.filter { it.id in fav }
            Source.Videos -> all.filter { it.isVideo }
            Source.Trash -> trash
            is Source.InAlbum -> all.filter { it.bucketId == source.albumId }
        }

    // ---------- Oblíbené (lokálně, bez systémového dialogu) ----------

    fun toggleFavorite(id: Long) {
        val f = _favorites.value.toMutableSet()
        if (!f.add(id)) f.remove(id)
        _favorites.value = f
        prefs.saveFavorites(f)
    }

    fun setFavorite(ids: Collection<Long>, favorite: Boolean) {
        val f = _favorites.value.toMutableSet()
        if (favorite) f.addAll(ids) else f.removeAll(ids.toSet())
        _favorites.value = f
        prefs.saveFavorites(f)
        _message.value = if (favorite) "Přidáno do oblíbených" else "Odebráno z oblíbených"
    }

    // ---------- Systémové žádosti (koš, mazání, zápis) ----------

    private val resolver get() = getApplication<Application>().contentResolver

    fun trashRequest(uris: List<Uri>, toTrash: Boolean = true): IntentSender =
        MediaStore.createTrashRequest(resolver, uris, toTrash).intentSender

    fun deleteRequest(uris: List<Uri>): IntentSender =
        MediaStore.createDeleteRequest(resolver, uris).intentSender

    private var pendingMove: Pair<List<Uri>, String>? = null

    fun moveRequest(uris: List<Uri>, targetPath: String): IntentSender {
        pendingMove = uris to targetPath
        return MediaStore.createWriteRequest(resolver, uris).intentSender
    }

    fun onMoveApproved() {
        val (uris, path) = pendingMove ?: return
        pendingMove = null
        viewModelScope.launch {
            val n = repo.move(uris, path)
            _message.value = "Přesunuto: $n"
            reload()
        }
    }

    fun onRequestDone(ok: Boolean, text: String) {
        if (ok) {
            _message.value = text
            refresh()
        }
    }

    // ---------- Editor ----------

    fun saveEdited(bitmap: Bitmap, originalName: String, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val uri = repo.saveBitmap(bitmap, originalName)
            _message.value = if (uri != null) "Uloženo do Obrázky/Galerie" else "Uložení se nepovedlo"
            reload()
            done(uri != null)
        }
    }

    // ---------- Nastavení ----------

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(_settings.value)
        _settings.value = s
        prefs.saveSettings(s)
    }

    fun setColumns(n: Int) = updateSettings { it.copy(columns = n.coerceIn(2, 7)) }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun messageShown() {
        _message.value = null
    }

    override fun onCleared() {
        if (observing) getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
