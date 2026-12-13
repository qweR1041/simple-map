package com.simplemap.china.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.FavoritesRepository
import com.simplemap.china.data.GeoCoordinate
import com.simplemap.china.data.GeocodingRepository
import com.simplemap.china.data.LocalPoiDatabase
import com.simplemap.china.data.MapLayerStyle
import com.simplemap.china.data.NavigationProgress
import com.simplemap.china.data.PlaceResult
import com.simplemap.china.data.RouteResult
import com.simplemap.china.data.RoutingRepository
import com.simplemap.china.data.TravelMode
import com.simplemap.china.navigation.NavigationEngine
import com.simplemap.china.navigation.VoiceGuide
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CameraCommand(
    val id: Long = System.nanoTime(),
    val center: GeoCoordinate? = null,
    val zoom: Double? = null,
    val boundingBox: List<GeoCoordinate>? = null,
    val resetNorth: Boolean = false,
    val zoomDelta: Double? = null
)

data class MapUiState(
    val layerStyle: MapLayerStyle = MapLayerStyle.AMAP_STANDARD,
    val userLocation: GeoCoordinate? = null,
    val userBearing: Float = 0f,
    val isFollowingUser: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSearching: Boolean = false,
    val searchResults: List<PlaceResult> = emptyList(),
    val favorites: List<PlaceResult> = emptyList(),
    val recentPlaces: List<PlaceResult> = emptyList(),
    val selectedPlace: PlaceResult? = null,
    val isSelectedFavorite: Boolean = false,
    val routeOrigin: PlaceResult? = null,
    val routeDestination: PlaceResult? = null,
    val travelMode: TravelMode = TravelMode.DRIVING,
    val isRouting: Boolean = false,
    val activeRoute: RouteResult? = null,
    val isNavigating: Boolean = false,
    val isSimulating: Boolean = false,
    val navigationProgress: NavigationProgress? = null,
    val isVoiceMuted: Boolean = false,
    val statusMessage: String? = null,
    val cameraCommand: CameraCommand? = null
)

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val localPoiDb = LocalPoiDatabase(application)
    private val geocodingRepo = GeocodingRepository(localPoiDb)
    private val routingRepo = RoutingRepository()
    private val favoritesRepo = FavoritesRepository(application)
    private val voiceGuide = VoiceGuide(application)

    private val _uiState = MutableStateFlow(
        MapUiState(
            favorites = favoritesRepo.getFavorites(),
            recentPlaces = favoritesRepo.getRecentPlaces()
        )
    )
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private var simJob: Job? = null
    private var navEngine: NavigationEngine? = null
    private var lastRerouteTimestamp: Long = 0L

    fun onSearchActiveChange(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                searchResults = if (!active) emptyList() else it.searchResults
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320) // Debounce for gentle public API usage
            _uiState.update { it.copy(isSearching = true) }
            val results = geocodingRepo.search(query)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = results,
                    statusMessage = if (results.isEmpty()) "未在中国大陆找到相关地点" else null
                )
            }
        }
    }

    fun submitSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            val results = geocodingRepo.search(query)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = results,
                    statusMessage = if (results.isEmpty()) "未在中国大陆找到相关地点" else null
                )
            }
        }
    }

    fun selectPlace(place: PlaceResult) {
        val updatedRecent = favoritesRepo.addRecentPlace(place)
        val isFav = favoritesRepo.isFavorite(place)
        _uiState.update {
            it.copy(
                isSearchActive = false,
                searchQuery = place.name,
                searchResults = emptyList(),
                recentPlaces = updatedRecent,
                selectedPlace = place,
                isSelectedFavorite = isFav,
                activeRoute = null,
                routeDestination = null,
                isFollowingUser = false,
                cameraCommand = CameraCommand(center = place.coordinate, zoom = 15.5)
            )
        }
    }

    fun onMapLongPress(coord: GeoCoordinate) {
        if (_uiState.value.isNavigating) return
        if (!ChinaBounds.isWithinChina(coord.lat, coord.lon)) {
            showToast("当前仅支持中国大陆地区地图与导航")
            return
        }
        val placeholder = PlaceResult(
            id = "pin_${coord.lat}_${coord.lon}",
            name = "正在识别地点...",
            address = String.format("%.5f, %.5f", coord.lat, coord.lon),
            lat = coord.lat,
            lon = coord.lon
        )
        _uiState.update {
            it.copy(
                selectedPlace = placeholder,
                isSelectedFavorite = false,
                activeRoute = null
            )
        }
        viewModelScope.launch {
            val resolved = geocodingRepo.reverseGeocode(coord)
            _uiState.update {
                it.copy(
                    selectedPlace = resolved,
                    isSelectedFavorite = favoritesRepo.isFavorite(resolved)
                )
            }
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedPlace = null,
                activeRoute = null,
                routeDestination = null,
                routeOrigin = null,
                searchQuery = ""
            )
        }
    }

    fun toggleFavoriteSelected() {
        val place = _uiState.value.selectedPlace ?: return
        val updated = favoritesRepo.toggleFavorite(place)
        _uiState.update {
            it.copy(
                favorites = updated,
                isSelectedFavorite = favoritesRepo.isFavorite(place)
            )
        }
    }

    fun clearRecentHistory() {
        favoritesRepo.clearRecentPlaces()
        _uiState.update { it.copy(recentPlaces = emptyList()) }
    }

    fun cycleMapLayer() {
        val styles = MapLayerStyle.entries
        val next = styles[(_uiState.value.layerStyle.ordinal + 1) % styles.size]
        _uiState.update {
            it.copy(
                layerStyle = next,
                statusMessage = "已切换为${next.label}"
            )
        }
    }

    fun selectMapLayer(style: MapLayerStyle) {
        _uiState.update { it.copy(layerStyle = style) }
    }

    fun centerOnUserLocation() {
        val loc = _uiState.value.userLocation
        if (loc != null && ChinaBounds.isWithinChina(loc.lat, loc.lon)) {
            _uiState.update {
                it.copy(
                    isFollowingUser = true,
                    cameraCommand = CameraCommand(center = loc, zoom = 16.0)
                )
            }
        } else {
            // Fallback to Beijing if outside China or GPS not yet acquired
            _uiState.update {
                it.copy(
                    cameraCommand = CameraCommand(center = ChinaBounds.DEFAULT_CENTER, zoom = 12.0),
                    statusMessage = if (loc == null) "正在获取定位..." else "当前位置不在中国大陆，已定位至北京"
                )
            }
        }
    }

    fun resetNorth() {
        _uiState.update { it.copy(cameraCommand = CameraCommand(resetNorth = true)) }
    }

    fun zoomIn() {
        _uiState.update { it.copy(cameraCommand = CameraCommand(zoomDelta = 1.0)) }
    }

    fun zoomOut() {
        _uiState.update { it.copy(cameraCommand = CameraCommand(zoomDelta = -1.0)) }
    }

    fun onUserLocationUpdate(coord: GeoCoordinate, bearing: Float) {
        if (_uiState.value.isSimulating) return
        val prevLoc = _uiState.value.userLocation
        _uiState.update {
            it.copy(
                userLocation = coord,
                userBearing = if (bearing > 0f) bearing else it.userBearing
            )
        }

        if (prevLoc == null && ChinaBounds.isWithinChina(coord.lat, coord.lon) && _uiState.value.selectedPlace == null) {
            _uiState.update {
                it.copy(cameraCommand = CameraCommand(center = coord, zoom = 15.0))
            }
        }

        if (_uiState.value.isNavigating) {
            processNavigationLocation(coord)
        }
    }

    fun planRouteTo(destination: PlaceResult, mode: TravelMode = _uiState.value.travelMode) {
        val userLoc = _uiState.value.userLocation
        val origin = if (userLoc != null && ChinaBounds.isWithinChina(userLoc.lat, userLoc.lon)) {
            PlaceResult(
                id = "my_location",
                name = "我的位置",
                address = "当前定位",
                lat = userLoc.lat,
                lon = userLoc.lon
            )
        } else {
            PlaceResult(
                id = "default_beijing",
                name = "北京天安门（默认起点）",
                address = "北京市东城区",
                lat = ChinaBounds.DEFAULT_CENTER.lat,
                lon = ChinaBounds.DEFAULT_CENTER.lon
            )
        }
        planRoute(origin, destination, mode)
    }

    fun changeTravelMode(mode: TravelMode) {
        val origin = _uiState.value.routeOrigin ?: return
        val dest = _uiState.value.routeDestination ?: return
        planRoute(origin, dest, mode)
    }

    fun swapOriginAndDestination() {
        val origin = _uiState.value.routeOrigin ?: return
        val dest = _uiState.value.routeDestination ?: return
        planRoute(dest, origin, _uiState.value.travelMode)
    }

    private fun planRoute(origin: PlaceResult, destination: PlaceResult, mode: TravelMode) {
        routeJob?.cancel()
        _uiState.update {
            it.copy(
                routeOrigin = origin,
                routeDestination = destination,
                travelMode = mode,
                isRouting = true,
                statusMessage = null
            )
        }
        routeJob = viewModelScope.launch {
            val result = routingRepo.calculateRoute(origin, destination, mode)
            result.onSuccess { route ->
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        activeRoute = route,
                        statusMessage = if (route.isStraightLineFallback) "公开路径服务连接超时，已切换为直线方位引导" else null,
                        cameraCommand = CameraCommand(boundingBox = route.polyline)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        statusMessage = err.message ?: "路线规划失败，请稍后重试"
                    )
                }
            }
        }
    }

    fun startNavigation(simulate: Boolean = false) {
        val route = _uiState.value.activeRoute ?: return
        if (route.steps.isEmpty()) {
            showToast("当前路线无可用导航步骤")
            return
        }

        simJob?.cancel()
        val engine = NavigationEngine(route)
        navEngine = engine
        val initial = engine.start()
        voiceGuide.isMuted = _uiState.value.isVoiceMuted
        initial.voicePrompt?.let { voiceGuide.speak(it) }

        val startPoint = route.polyline.firstOrNull() ?: route.origin.coordinate
        _uiState.update {
            it.copy(
                isNavigating = true,
                isSimulating = simulate,
                isFollowingUser = true,
                navigationProgress = initial.progress,
                userLocation = if (simulate) startPoint else it.userLocation,
                cameraCommand = CameraCommand(center = startPoint, zoom = 17.5)
            )
        }

        if (simulate) {
            startSimulatedDrive(route)
        }
    }

    private fun startSimulatedDrive(route: RouteResult) {
        simJob = viewModelScope.launch {
            val densePoints = densifyPolyline(route.polyline, maxSegmentMeters = 35.0)
            for (i in densePoints.indices) {
                if (!isActive || !_uiState.value.isNavigating) break
                val curr = densePoints[i]
                val next = densePoints.getOrNull(i + 1)
                val bearing = if (next != null) ChinaBounds.bearingDegrees(curr, next) else _uiState.value.userBearing
                _uiState.update {
                    it.copy(
                        userLocation = curr,
                        userBearing = bearing,
                        cameraCommand = CameraCommand(center = curr, zoom = 17.5)
                    )
                }
                processNavigationLocation(curr)
                if (_uiState.value.navigationProgress?.arrived == true) break
                delay(650L)
            }
        }
    }

    private fun densifyPolyline(points: List<GeoCoordinate>, maxSegmentMeters: Double): List<GeoCoordinate> {
        if (points.size <= 1) return points
        val out = mutableListOf<GeoCoordinate>()
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            out.add(a)
            val dist = ChinaBounds.distanceMeters(a, b)
            if (dist > maxSegmentMeters) {
                val slices = (dist / maxSegmentMeters).toInt().coerceAtMost(25)
                for (s in 1 until slices) {
                    val t = s.toDouble() / slices
                    out.add(GeoCoordinate(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t))
                }
            }
        }
        out.add(points.last())
        return out
    }

    private fun processNavigationLocation(coord: GeoCoordinate) {
        val engine = navEngine ?: return
        val result = engine.updateLocation(coord)
        result.voicePrompt?.let { voiceGuide.speak(it) }

        _uiState.update {
            it.copy(
                navigationProgress = result.progress,
                cameraCommand = if (it.isFollowingUser) CameraCommand(center = coord, zoom = 17.5) else it.cameraCommand
            )
        }

        // Auto-reroute when off-route (throttled to every 12s, disabled during simulation)
        val now = System.currentTimeMillis()
        if (result.progress.offRoute && !_uiState.value.isSimulating && now - lastRerouteTimestamp > 12_000L) {
            lastRerouteTimestamp = now
            val dest = _uiState.value.routeDestination ?: return
            voiceGuide.speak("已偏离路线，正在为您重新规划")
            viewModelScope.launch {
                val newOrigin = PlaceResult("curr", "当前位置", "", coord.lat, coord.lon)
                routingRepo.calculateRoute(newOrigin, dest, _uiState.value.travelMode)
                    .onSuccess { newRoute ->
                        val newEngine = NavigationEngine(newRoute)
                        navEngine = newEngine
                        val init = newEngine.start()
                        _uiState.update {
                            it.copy(
                                activeRoute = newRoute,
                                navigationProgress = init.progress,
                                statusMessage = "已重新规划路线"
                            )
                        }
                    }
            }
        }
    }

    fun stopNavigation() {
        simJob?.cancel()
        navEngine = null
        voiceGuide.stop()
        _uiState.update {
            it.copy(
                isNavigating = false,
                isSimulating = false,
                isFollowingUser = false,
                navigationProgress = null
            )
        }
    }

    fun toggleVoiceMute() {
        val muted = !_uiState.value.isVoiceMuted
        voiceGuide.isMuted = muted
        if (muted) voiceGuide.stop()
        _uiState.update { it.copy(isVoiceMuted = muted) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun consumeCameraCommand() {
        _uiState.update { it.copy(cameraCommand = null) }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        simJob?.cancel()
        voiceGuide.shutdown()
    }
}
