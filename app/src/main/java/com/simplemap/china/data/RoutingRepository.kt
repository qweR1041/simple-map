package com.simplemap.china.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Public OSRM routing client supporting driving, cycling, and walking across Mainland China.
 * Uses short timeouts and automatically falls back to direct compass-bearing guidance
 * if overseas public OSRM servers are unreachable without a proxy.
 */
class RoutingRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private val userAgent = "SimpleMapChina/1.0 (https://github.com/qweR1041/simple-map)"

    suspend fun calculateRoute(
        origin: PlaceResult,
        destination: PlaceResult,
        mode: TravelMode
    ): Result<RouteResult> = withContext(Dispatchers.IO) {
        val coordPair = "${origin.lon},${origin.lat};${destination.lon},${destination.lat}"
        val query = "overview=full&geometries=geojson&steps=true"

        val primaryUrl =
            "https://routing.openstreetmap.de/${mode.osrmHostPrefix}/route/v1/driving/$coordPair?$query"
        val fallbackUrl =
            "https://router.project-osrm.org/route/v1/driving/$coordPair?$query"

        val firstAttempt = fetchOsrmRoute(primaryUrl, origin, destination, mode)
        if (firstAttempt.isSuccess) return@withContext firstAttempt

        val secondAttempt = fetchOsrmRoute(fallbackUrl, origin, destination, mode)
        if (secondAttempt.isSuccess) return@withContext secondAttempt

        // Graceful fallback when public overseas routing servers cannot be reached directly
        Result.success(buildStraightLineFallback(origin, destination, mode))
    }

    private fun buildStraightLineFallback(
        origin: PlaceResult,
        destination: PlaceResult,
        mode: TravelMode
    ): RouteResult {
        val dist = ChinaBounds.distanceMeters(origin.coordinate, destination.coordinate)
        val speedMps = when (mode) {
            TravelMode.DRIVING -> 11.0  // ~40 km/h urban average
            TravelMode.CYCLING -> 4.2   // ~15 km/h
            TravelMode.WALKING -> 1.3   // ~4.7 km/h
        }
        val duration = (dist / speedMps).coerceAtLeast(60.0)
        val bearing = ChinaBounds.bearingDegrees(origin.coordinate, destination.coordinate)
        val dirText = bearingToChineseDirection(bearing)

        val steps = listOf(
            RouteStep(
                index = 0,
                instruction = "向${dirText}方向前往${destination.name}（直线引导）",
                roadName = "",
                distanceMeters = dist,
                durationSeconds = duration,
                maneuverLocation = origin.coordinate,
                iconType = ManeuverIconType.DEPART,
                geometry = listOf(origin.coordinate, destination.coordinate)
            ),
            RouteStep(
                index = 1,
                instruction = "到达目的地${destination.name}",
                roadName = "",
                distanceMeters = 0.0,
                durationSeconds = 0.0,
                maneuverLocation = destination.coordinate,
                iconType = ManeuverIconType.ARRIVE,
                geometry = listOf(destination.coordinate)
            )
        )

        return RouteResult(
            origin = origin,
            destination = destination,
            mode = mode,
            distanceMeters = dist,
            durationSeconds = duration,
            polyline = listOf(origin.coordinate, destination.coordinate),
            steps = steps,
            isStraightLineFallback = true
        )
    }

    private fun bearingToChineseDirection(bearing: Float): String {
        val dirs = arrayOf("正北", "东北", "正东", "东南", "正南", "西南", "正西", "西北")
        val idx = (((bearing + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    private fun fetchOsrmRoute(
        url: String,
        origin: PlaceResult,
        destination: PlaceResult,
        mode: TravelMode
    ): Result<RouteResult> = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("路线服务暂不可用 (HTTP ${resp.code})")
            }
            val body = resp.body?.string() ?: error("路线返回数据为空")
            val json = JSONObject(body)
            if (json.optString("code") != "Ok") {
                error("未找到可行路线")
            }

            val routes = json.optJSONArray("routes")
            if (routes == null || routes.length() == 0) {
                error("未规划出有效路线")
            }

            val routeObj = routes.getJSONObject(0)
            val totalDistance = routeObj.optDouble("distance", 0.0)
            val totalDuration = routeObj.optDouble("duration", 0.0)
            val geometryCoords = parseGeoJsonLine(routeObj.optJSONObject("geometry"))

            val steps = mutableListOf<RouteStep>()
            val legs = routeObj.optJSONArray("legs")
            if (legs != null && legs.length() > 0) {
                val rawSteps = legs.getJSONObject(0).optJSONArray("steps")
                if (rawSteps != null) {
                    for (i in 0 until rawSteps.length()) {
                        val stepObj = rawSteps.getJSONObject(i)
                        val maneuver = stepObj.optJSONObject("maneuver") ?: continue
                        val locArr = maneuver.optJSONArray("location") ?: continue
                        val mLon = locArr.getDouble(0)
                        val mLat = locArr.getDouble(1)

                        val mType = maneuver.optString("type", "turn")
                        val mModifier = maneuver.optString("modifier", "").takeIf { it.isNotBlank() }
                        val exitNum = if (maneuver.has("exit")) maneuver.optInt("exit") else null
                        val roadName = stepObj.optString("name", "")
                        val translated = ManeuverTranslator.translate(mType, mModifier, roadName, exitNum)

                        steps.add(
                            RouteStep(
                                index = i,
                                instruction = translated.text,
                                roadName = roadName,
                                distanceMeters = stepObj.optDouble("distance", 0.0),
                                durationSeconds = stepObj.optDouble("duration", 0.0),
                                maneuverLocation = GeoCoordinate(mLat, mLon),
                                iconType = translated.iconType,
                                geometry = parseGeoJsonLine(stepObj.optJSONObject("geometry"))
                            )
                        )
                    }
                }
            }

            RouteResult(
                origin = origin,
                destination = destination,
                mode = mode,
                distanceMeters = totalDistance,
                durationSeconds = totalDuration,
                polyline = geometryCoords,
                steps = steps,
                isStraightLineFallback = false
            )
        }
    }

    private fun parseGeoJsonLine(geometryObj: JSONObject?): List<GeoCoordinate> {
        val coords: JSONArray = geometryObj?.optJSONArray("coordinates") ?: return emptyList()
        return buildList(coords.length()) {
            for (i in 0 until coords.length()) {
                val pt = coords.optJSONArray(i) ?: continue
                if (pt.length() >= 2) {
                    add(GeoCoordinate(lat = pt.getDouble(1), lon = pt.getDouble(0)))
                }
            }
        }
    }
}
