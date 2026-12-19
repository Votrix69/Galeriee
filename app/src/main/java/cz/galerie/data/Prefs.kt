package cz.galerie.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("galerie", Context.MODE_PRIVATE)

    fun loadSettings(): Settings = Settings(
        theme = runCatching { ThemeMode.valueOf(sp.getString("theme", "SYSTEM")!!) }
            .getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = sp.getBoolean("dynamic", true),
        columns = sp.getInt("columns", 4),
        groupByDate = sp.getBoolean("group", true),
        slideshowSeconds = sp.getInt("slideshow", 3),
        showVideos = sp.getBoolean("videos", true),
    )

    fun saveSettings(s: Settings) {
        sp.edit()
            .putString("theme", s.theme.name)
            .putBoolean("dynamic", s.dynamicColor)
            .putInt("columns", s.columns)
            .putBoolean("group", s.groupByDate)
            .putInt("slideshow", s.slideshowSeconds)
            .putBoolean("videos", s.showVideos)
            .apply()
    }

    fun loadFavorites(): Set<Long> =
        sp.getStringSet("favorites", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun saveFavorites(ids: Set<Long>) {
        sp.edit().putStringSet("favorites", ids.map { it.toString() }.toSet()).apply()
    }
}
