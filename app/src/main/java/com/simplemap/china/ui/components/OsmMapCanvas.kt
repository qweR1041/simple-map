package com.simplemap.china.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.ChinaTileSources
import com.simplemap.china.data.CoordinateTransform
import com.simplemap.china.data.GeoCoordinate
import com.simplemap.china.data.MapLayerStyle
import com.simplemap.china.data.PlaceResult
import com.simplemap.china.data.RouteResult
import com.simplemap.china.ui.CameraCommand
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay

@Composable
fun OsmMapCanvas(
    modifier: Modifier = Modifier,
    layerStyle: MapLayerStyle,
    userLocation: GeoCoordinate?,
    selectedPlace: PlaceResult?,
    activeRoute: RouteResult?,
    cameraCommand: CameraCommand?,
    onCameraCommandConsumed: () -> Unit,
    onMapLongPress: (GeoCoordinate) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestLongPress by rememberUpdatedState(onMapLongPress)
    val latestLayerStyle by rememberUpdatedState(layerStyle)

    fun toMapGeoPoint(wgs: GeoCoordinate, isGcj02: Boolean): GeoPoint {
        val c = if (isGcj02) CoordinateTransform.wgs84ToGcj02(wgs) else wgs
        return GeoPoint(c.lat, c.lon)
    }

    val darkTileFilter = remember {
        // Sleek dark-slate inversion filter for domestic tile layers
        val matrix = ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 238f,
                0f, -0.88f, 0f, 0f, 240f,
                0f, 0f, -0.82f, 0f, 248f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorMatrixColorFilter(matrix)
    }

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = ChinaBounds.MIN_ZOOM
            maxZoomLevel = 18.0
            isTilesScaledToDpi = true
            setScrollableAreaLimitDouble(
                BoundingBox(
                    ChinaBounds.MAX_LAT,
                    ChinaBounds.MAX_LON,
                    ChinaBounds.MIN_LAT,
                    ChinaBounds.MIN_LON
                )
            )
            setTileSource(ChinaTileSources.forStyle(layerStyle))
            controller.setZoom(ChinaBounds.DEFAULT_ZOOM)
            controller.setCenter(toMapGeoPoint(ChinaBounds.DEFAULT_CENTER, layerStyle.isGcj02))

            // Enable two-finger map rotation
            val rotationOverlay = RotationGestureOverlay(this).apply {
                isEnabled = true
            }
            overlays.add(rotationOverlay)

            // Long-press to drop pin (convert GCJ-02 map tap back to WGS-84)
            val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                override fun longPressHelper(p: GeoPoint?): Boolean {
                    p?.let {
                        val tapped = GeoCoordinate(it.latitude, it.longitude)
                        val wgs = if (latestLayerStyle.isGcj02) {
                            CoordinateTransform.gcj02ToWgs84(tapped)
                        } else {
                            tapped
                        }
                        latestLongPress(wgs)
                    }
                    return true
                }
            })
            overlays.add(eventsOverlay)
        }
    }

    val userDotDrawable = remember {
        createCircleDrawable(context.resources, 38, AndroidColor.parseColor("#2563EB"), AndroidColor.WHITE, 6f)
    }
    val pinDrawable = remember {
        createCircleDrawable(context.resources, 42, AndroidColor.parseColor("#111827"), AndroidColor.WHITE, 7f)
    }
    val destDrawable = remember {
        createCircleDrawable(context.resources, 44, AndroidColor.parseColor("#DC2626"), AndroidColor.WHITE, 7f)
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // Switch map tile layer & dark filter
    LaunchedEffect(layerStyle) {
        val target = ChinaTileSources.forStyle(layerStyle)
        if (mapView.tileProvider.tileSource.name() != target.name()) {
            mapView.setTileSource(target)
        }
        mapView.overlayManager.tilesOverlay.setColorFilter(
            if (layerStyle.applyDarkFilter) darkTileFilter else null
        )
        mapView.invalidate()
    }

    // Execute camera commands with automatic WGS-84 -> GCJ-02 alignment
    LaunchedEffect(cameraCommand?.id) {
        val cmd = cameraCommand ?: return@LaunchedEffect
        val useGcj = layerStyle.isGcj02
        when {
            cmd.resetNorth -> {
                mapView.mapOrientation = 0f
            }
            cmd.zoomDelta != null -> {
                val targetZoom = (mapView.zoomLevelDouble + cmd.zoomDelta)
                    .coerceIn(ChinaBounds.MIN_ZOOM, 18.0)
                mapView.controller.animateTo(mapView.mapCenter, targetZoom, 250L)
            }
            !cmd.boundingBox.isNullOrEmpty() -> {
                val geoPoints = cmd.boundingBox.map { toMapGeoPoint(it, useGcj) }
                val box = BoundingBox.fromGeoPointsSafe(geoPoints)
                mapView.post {
                    mapView.zoomToBoundingBox(box, true, 120)
                }
            }
            cmd.center != null -> {
                val pt = toMapGeoPoint(cmd.center, useGcj)
                if (cmd.zoom != null) {
                    mapView.controller.animateTo(pt, cmd.zoom.coerceAtMost(18.0), 420L)
                } else {
                    mapView.controller.animateTo(pt)
                }
            }
        }
        onCameraCommandConsumed()
    }

    // Sync route polyline & markers with automatic WGS-84 -> GCJ-02 alignment
    LaunchedEffect(userLocation, selectedPlace, activeRoute, layerStyle) {
        val baseCount = 2
        while (mapView.overlays.size > baseCount) {
            mapView.overlays.removeAt(mapView.overlays.lastIndex)
        }
        val useGcj = layerStyle.isGcj02

        activeRoute?.let { route ->
            if (route.polyline.size >= 2) {
                val geoPts = route.polyline.map { toMapGeoPoint(it, useGcj) }

                val casing = Polyline(mapView).apply {
                    setPoints(geoPts)
                    outlinePaint.color = if (layerStyle.isDark) {
                        AndroidColor.parseColor("#1E3A8A")
                    } else {
                        AndroidColor.parseColor("#FFFFFF")
                    }
                    outlinePaint.strokeWidth = 20f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                mapView.overlays.add(casing)

                val line = Polyline(mapView).apply {
                    setPoints(geoPts)
                    outlinePaint.color = AndroidColor.parseColor("#2563EB")
                    outlinePaint.strokeWidth = 12f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                mapView.overlays.add(line)
            }

            val destMarker = Marker(mapView).apply {
                position = toMapGeoPoint(route.destination.coordinate, useGcj)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = destDrawable
                title = route.destination.name
                setInfoWindow(null)
            }
            mapView.overlays.add(destMarker)
        }

        if (activeRoute == null && selectedPlace != null) {
            val placeMarker = Marker(mapView).apply {
                position = toMapGeoPoint(selectedPlace.coordinate, useGcj)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = pinDrawable
                title = selectedPlace.name
                setInfoWindow(null)
            }
            mapView.overlays.add(placeMarker)
        }

        userLocation?.let { loc ->
            val userMarker = Marker(mapView).apply {
                position = toMapGeoPoint(loc, useGcj)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = userDotDrawable
                setInfoWindow(null)
            }
            mapView.overlays.add(userMarker)
        }

        mapView.invalidate()
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView }
    )
}

private fun createCircleDrawable(
    resources: android.content.res.Resources,
    sizePx: Int,
    fillColor: Int,
    strokeColor: Int,
    strokeWidth: Float
): BitmapDrawable {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = (sizePx / 2f) - strokeWidth

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, sizePx / 2f - 1f, strokePaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius, fillPaint)
    return BitmapDrawable(resources, bmp)
}
