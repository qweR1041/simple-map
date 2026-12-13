package com.simplemap.china

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.simplemap.china.data.GeoCoordinate
import com.simplemap.china.ui.MapScreen
import com.simplemap.china.ui.MapViewModel
import com.simplemap.china.ui.theme.SimpleMapTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MapViewModel by viewModels()
    private var locationManager: LocationManager? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            viewModel.onUserLocationUpdate(
                coord = GeoCoordinate(location.latitude, location.longitude),
                bearing = location.bearing
            )
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startLocationUpdates()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager

        requestLocationPermissionIfNeeded()

        setContent {
            val uiState by viewModel.uiState.collectAsState()

            // Keep screen awake during active turn-by-turn navigation
            LaunchedEffect(uiState.isNavigating) {
                if (uiState.isNavigating) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            SimpleMapTheme(darkTheme = uiState.layerStyle.isDark) {
                MapScreen(
                    viewModel = viewModel,
                    onRequestLocationPermission = ::requestLocationPermissionIfNeeded
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasLocationPermission()) {
            startLocationUpdates()
        }
    }

    override fun onPause() {
        super.onPause()
        stopLocationUpdates()
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestLocationPermissionIfNeeded() {
        if (hasLocationPermission()) {
            startLocationUpdates()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val lm = locationManager ?: return
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )

        var bestLast: Location? = null
        for (provider in providers) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    val last = lm.getLastKnownLocation(provider)
                    if (last != null && (bestLast == null || last.accuracy < bestLast!!.accuracy)) {
                        bestLast = last
                    }
                    lm.requestLocationUpdates(provider, 1500L, 3f, locationListener)
                }
            }
        }

        bestLast?.let {
            viewModel.onUserLocationUpdate(
                coord = GeoCoordinate(it.latitude, it.longitude),
                bearing = it.bearing
            )
        }
    }

    private fun stopLocationUpdates() {
        runCatching {
            locationManager?.removeUpdates(locationListener)
        }
    }
}
