package com.simplemap.china.ui.components

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.Bitmap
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

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = ChinaBounds.MIN_ZOOM
            maxZoomLevel = ChinaBounds.MAX_ZOOM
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
            controller.setCenter(
                GeoPoint(ChinaBounds.DEFAULT_CENTER.lat, ChinaBounds.DEFAULT_CENTER.lon)
            )

            // Enable two-finger map rotation
            val rotationOverlay = RotationGestureOverlay(this).apply {
                isEnabled = true
            }
            overlays.add(rotationOverlay)

            // Long-press to drop pin and reverse-geocode
            val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                override fun longPressHelper(p: GeoPoint?): Boolean {
                    p?.let { latestLongPress(GeoCoordinate(it.latitude, it.longitude)) }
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

    // Lifecycle management for osmdroid MapView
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

    // Switch map tile layer
    LaunchedEffect(layerStyle) {
        val target = ChinaTileSources.forStyle(layerStyle)
        if (mapView.tileProvider.tileSource.name() != target.name()) {
            mapView.setTileSource(target)
            mapView.invalidate()
        }
    }

    // Execute camera commands
    LaunchedEffect(cameraCommand?.id) {
        val cmd = cameraCommand ?: return@LaunchedEffect
        when {
            cmd.resetNorth -> {
                mapView.mapOrientation = 0f
            }
            cmd.zoomDelta != null -> {
                val targetZoom = (mapView.zoomLevelDouble + cmd.zoomDelta)
                    .coerceIn(ChinaBounds.MIN_ZOOM, ChinaBounds.MAX_ZOOM)
                mapView.controller.animateTo(mapView.mapCenter, targetZoom, 250L)
            }
            !cmd.boundingBox.isNullOrEmpty() -> {
                val geoPoints = cmd.boundingBox.map { GeoPoint(it.lat, it.lon) }
                val box = BoundingBox.fromGeoPointsSafe(geoPoints)
                mapView.post {
                    mapView.zoomToBoundingBox(box, true, 120)
                }
            }
            cmd.center != null -> {
                val pt = GeoPoint(cmd.center.lat, cmd.center.lon)
                if (cmd.zoom != null) {
                    mapView.controller.animateTo(pt, cmd.zoom, 420L)
                } else {
                    mapView.controller.animateTo(pt)
                }
            }
        }
        onCameraCommandConsumed()
    }

    // Sync route polyline & markers
    LaunchedEffect(userLocation, selectedPlace, activeRoute, layerStyle) {
        // Keep base overlays (RotationGestureOverlay + MapEventsOverlay)
        val baseCount = 2
        while (mapView.overlays.size > baseCount) {
            mapView.overlays.removeAt(mapView.overlays.lastIndex)
        }

        // Route polyline
        activeRoute?.let { route ->
            if (route.polyline.size >= 2) {
                val geoPts = route.polyline.map { GeoPoint(it.lat, it.lon) }

                // Outer casing for contrast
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

            // Destination marker
            val destMarker = Marker(mapView).apply {
                position = GeoPoint(route.destination.lat, route.destination.lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = destDrawable
                title = route.destination.name
                setInfoWindow(null)
            }
            mapView.overlays.add(destMarker)
        }

        // Selected place marker (when not showing route)
        if (activeRoute == null && selectedPlace != null) {
            val placeMarker = Marker(mapView).apply {
                position = GeoPoint(selectedPlace.lat, selectedPlace.lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = pinDrawable
                title = selectedPlace.name
                setInfoWindow(null)
            }
            mapView.overlays.add(placeMarker)
        }

        // User location dot
        userLocation?.let { loc ->
            val userMarker = Marker(mapView).apply {
                position = GeoPoint(loc.lat, loc.lon)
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
