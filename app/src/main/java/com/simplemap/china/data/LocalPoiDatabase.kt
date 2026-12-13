package com.simplemap.china.data

import android.content.Context
import org.json.JSONArray

/**
 * Bundled offline index of major Mainland China cities, hubs, and landmarks.
 * Provides zero-latency search suggestions and offline nearest-place fallback.
 */
class LocalPoiDatabase(context: Context) {

    private val places: List<PlaceResult> by lazy {
        runCatching {
            val raw = context.assets.open("china_poi_seed.json")
                .bufferedReader()
                .use { it.readText() }
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val name = obj.getString("name")
                    val lat = obj.getDouble("lat")
                    val lon = obj.getDouble("lon")
                    add(
                        PlaceResult(
                            id = "seed_${i}_$name",
                            name = name,
                            address = obj.optString("address", ""),
                            lat = lat,
                            lon = lon,
                            category = obj.optString("category", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun search(query: String, limit: Int = 8): List<PlaceResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return places.take(limit)

        return places
            .filter {
                it.name.lowercase().contains(q) ||
                    it.address.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
            .sortedByDescending { it.name.lowercase().startsWith(q) }
            .take(limit)
    }

    fun nearestPlace(coord: GeoCoordinate): Pair<PlaceResult, Double>? {
        var best: PlaceResult? = null
        var bestDist = Double.MAX_VALUE
        for (p in places) {
            val d = ChinaBounds.distanceMeters(coord, p.coordinate)
            if (d < bestDist) {
                bestDist = d
                best = p
            }
        }
        return best?.let { it to bestDist }
    }
}
