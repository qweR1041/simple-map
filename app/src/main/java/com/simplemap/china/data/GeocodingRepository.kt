package com.simplemap.china.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * China-friendly geocoding & POI search.
 * Uses short timeouts so blocked overseas servers never stall the UI:
 * - Search: Instant local China seed DB + parallel Photon & Nominatim.
 * - Reverse geocode: BigDataCloud (fast direct CDN, zero key) -> Nominatim -> Offline nearest city.
 */
class GeocodingRepository(
    private val localDb: LocalPoiDatabase
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val userAgent = "SimpleMapChina/1.0 (https://github.com/qweR1041/simple-map)"

    suspend fun search(query: String): List<PlaceResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val localMatches = localDb.search(trimmed, limit = 6)

        val remoteMatches = coroutineScope {
            val photonDeferred = async { searchPhoton(trimmed) }
            val nominatimDeferred = async { searchNominatim(trimmed) }
            val photon = photonDeferred.await()
            val nom = nominatimDeferred.await()
            if (nom.isNotEmpty()) nom + photon else photon
        }

        val combined = mutableListOf<PlaceResult>()
        val seenKeys = mutableSetOf<String>()
        for (item in remoteMatches + localMatches) {
            if (!ChinaBounds.isWithinChina(item.lat, item.lon)) continue
            val key = "${item.name}_${(item.lat * 100).toInt()}_${(item.lon * 100).toInt()}"
            if (seenKeys.add(key)) {
                combined.add(item)
            }
        }
        combined.take(12)
    }

    suspend fun reverseGeocode(coord: GeoCoordinate): PlaceResult = withContext(Dispatchers.IO) {
        // 1. Try BigDataCloud first (fast global CDN, direct access in Mainland China, zero API key)
        reverseBigDataCloud(coord)?.let { return@withContext it }

        // 2. Try Nominatim fallback
        reverseNominatim(coord)?.let { return@withContext it }

        // 3. Offline nearest city fallback
        val nearest = localDb.nearestPlace(coord)
        val offlineAddr = if (nearest != null) {
            "${nearest.first.name}附近 · ${String.format("%.5f, %.5f", coord.lat, coord.lon)}"
        } else {
            String.format("%.5f, %.5f", coord.lat, coord.lon)
        }
        PlaceResult(
            id = "pin_${coord.lat}_${coord.lon}",
            name = nearest?.first?.let { "${it.name}附近选点" } ?: "地图选点",
            address = offlineAddr,
            lat = coord.lat,
            lon = coord.lon
        )
    }

    private fun reverseBigDataCloud(coord: GeoCoordinate): PlaceResult? = runCatching {
        val url = "https://api.bigdatacloud.net/data/reverse-geocode-client".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", coord.lat.toString())
            .addQueryParameter("longitude", coord.lon.toString())
            .addQueryParameter("localityLanguage", "zh")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val json = JSONObject(body)
            val province = json.optString("principalSubdivision", "")
            val city = json.optString("city", "")
            val locality = json.optString("locality", "")
            val parts = listOf(province, city, locality).filter { it.isNotBlank() }.distinct()
            if (parts.isEmpty()) return@runCatching null

            val title = locality.ifBlank { city }.ifBlank { province }
            PlaceResult(
                id = "bdc_${coord.lat}_${coord.lon}",
                name = title,
                address = "${parts.joinToString(" · ")} (${String.format("%.4f, %.4f", coord.lat, coord.lon)})",
                lat = coord.lat,
                lon = coord.lon
            )
        }
    }.getOrNull()

    private fun reverseNominatim(coord: GeoCoordinate): PlaceResult? = runCatching {
        val url = "https://nominatim.openstreetmap.org/reverse".toHttpUrl().newBuilder()
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("lat", coord.lat.toString())
            .addQueryParameter("lon", coord.lon.toString())
            .addQueryParameter("accept-language", "zh-CN,zh")
            .addQueryParameter("zoom", "18")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val json = JSONObject(body)
            if (json.has("error")) return@runCatching null

            val name = json.optString("name").takeIf { it.isNotBlank() }
                ?: json.optJSONObject("address")?.let { addr ->
                    addr.optString("road")
                        .ifBlank { addr.optString("suburb") }
                        .ifBlank { addr.optString("city") }
                        .ifBlank { addr.optString("county") }
                }?.takeIf { it.isNotBlank() }
                ?: return@runCatching null

            val displayName = formatChineseAddress(json.optString("display_name", ""))
            PlaceResult(
                id = "rev_${json.optString("place_id", "${coord.lat}_${coord.lon}")}",
                name = name,
                address = displayName.ifBlank { String.format("%.5f, %.5f", coord.lat, coord.lon) },
                lat = coord.lat,
                lon = coord.lon,
                category = json.optString("category", "")
            )
        }
    }.getOrNull()

    private fun searchNominatim(query: String): List<PlaceResult> = runCatching {
        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("q", query)
            .addQueryParameter("countrycodes", "cn")
            .addQueryParameter("viewbox", ChinaBounds.NOMINATIM_VIEWBOX)
            .addQueryParameter("bounded", "1")
            .addQueryParameter("accept-language", "zh-CN,zh")
            .addQueryParameter("limit", "10")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string() ?: return@runCatching emptyList()
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                    val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                    val rawDisplay = obj.optString("display_name", "")
                    val name = obj.optString("name").ifBlank {
                        rawDisplay.substringBefore(",").trim()
                    }
                    if (name.isBlank()) continue
                    add(
                        PlaceResult(
                            id = "nom_${obj.optString("place_id", "$i")}",
                            name = name,
                            address = formatChineseAddress(rawDisplay),
                            lat = lat,
                            lon = lon,
                            category = obj.optString("type", "")
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun searchPhoton(query: String): List<PlaceResult> = runCatching {
        val url = "https://photon.komoot.io/api/".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("bbox", ChinaBounds.PHOTON_BBOX)
            .addQueryParameter("limit", "10")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string() ?: return@runCatching emptyList()
            val features = JSONObject(body).optJSONArray("features") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until features.length()) {
                    val feat = features.getJSONObject(i)
                    val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    if (coords.length() < 2) continue
                    val lon = coords.getDouble(0)
                    val lat = coords.getDouble(1)
                    val props = feat.optJSONObject("properties") ?: continue
                    val name = props.optString("name").ifBlank { props.optString("street") }
                    if (name.isBlank()) continue
                    val addrParts = listOf(
                        props.optString("state"),
                        props.optString("city"),
                        props.optString("district"),
                        props.optString("street")
                    ).filter { it.isNotBlank() }.distinct()
                    add(
                        PlaceResult(
                            id = "ph_${props.optString("osm_id", "$i")}",
                            name = name,
                            address = addrParts.joinToString(" "),
                            lat = lat,
                            lon = lon,
                            category = props.optString("osm_value", "")
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun formatChineseAddress(raw: String): String {
        if (raw.isBlank()) return ""
        val parts = raw.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.all { c -> c.isDigit() } }
        return parts.take(4).joinToString(" · ")
    }
}
