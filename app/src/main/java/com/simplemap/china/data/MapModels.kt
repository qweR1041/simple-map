package com.simplemap.china.data

data class GeoCoordinate(
    val lat: Double,
    val lon: Double
)

data class PlaceResult(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lon: Double,
    val category: String = ""
) {
    val coordinate: GeoCoordinate get() = GeoCoordinate(lat, lon)
}

enum class TravelMode(
    val label: String,
    val osrmHostPrefix: String
) {
    DRIVING("驾车", "routed-car"),
    CYCLING("骑行", "routed-bike"),
    WALKING("步行", "routed-foot")
}

enum class MapLayerStyle(
    val label: String,
    val isDark: Boolean
) {
    ESRI_STREET("极简街道", false),
    OSM_STANDARD("标准中文", false),
    ESRI_LIGHT_GRAY("极简浅灰", false),
    ESRI_DARK_GRAY("暗夜模式", true),
    ESRI_SATELLITE("卫星影像", true)
}

enum class ManeuverIconType {
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    DEPART,
    ARRIVE
}

data class RouteStep(
    val index: Int,
    val instruction: String,
    val roadName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuverLocation: GeoCoordinate,
    val iconType: ManeuverIconType,
    val geometry: List<GeoCoordinate>
)

data class RouteResult(
    val origin: PlaceResult,
    val destination: PlaceResult,
    val mode: TravelMode,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val polyline: List<GeoCoordinate>,
    val steps: List<RouteStep>
)

data class NavigationProgress(
    val currentStepIndex: Int,
    val currentStep: RouteStep,
    val nextStep: RouteStep?,
    val distanceToManeuverMeters: Double,
    val remainingDistanceMeters: Double,
    val remainingDurationSeconds: Double,
    val arrived: Boolean = false,
    val offRoute: Boolean = false
)
