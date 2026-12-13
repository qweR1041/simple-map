package com.simplemap.china.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence for starred places and recent search history.
 */
class FavoritesRepository(context: Context) {

    private val prefs = context.getSharedPreferences("simple_map_prefs", Context.MODE_PRIVATE)

    fun getFavorites(): List<PlaceResult> = readList(KEY_FAVORITES)

    fun isFavorite(place: PlaceResult): Boolean =
        getFavorites().any { samePlace(it, place) }

    fun toggleFavorite(place: PlaceResult): List<PlaceResult> {
        val current = getFavorites().toMutableList()
        val existingIdx = current.indexOfFirst { samePlace(it, place) }
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
        } else {
            current.add(0, place)
        }
        writeList(KEY_FAVORITES, current.take(50))
        return current
    }

    fun getRecentPlaces(): List<PlaceResult> = readList(KEY_RECENT)

    fun addRecentPlace(place: PlaceResult): List<PlaceResult> {
        val current = getRecentPlaces().toMutableList()
        current.removeAll { samePlace(it, place) }
        current.add(0, place)
        val trimmed = current.take(15)
        writeList(KEY_RECENT, trimmed)
        return trimmed
    }

    fun clearRecentPlaces() {
        prefs.edit().remove(KEY_RECENT).apply()
    }

    private fun samePlace(a: PlaceResult, b: PlaceResult): Boolean {
        return a.id == b.id ||
            (a.name == b.name && ChinaBounds.distanceMeters(a.coordinate, b.coordinate) < 50.0)
    }

    private fun readList(key: String): List<PlaceResult> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        PlaceResult(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            address = o.optString("address", ""),
                            lat = o.getDouble("lat"),
                            lon = o.getDouble("lon"),
                            category = o.optString("category", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeList(key: String, list: List<PlaceResult>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("address", p.address)
                    put("lat", p.lat)
                    put("lon", p.lon)
                    put("category", p.category)
                }
            )
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        private const val KEY_FAVORITES = "favorites_v1"
        private const val KEY_RECENT = "recent_v1"
    }
}
