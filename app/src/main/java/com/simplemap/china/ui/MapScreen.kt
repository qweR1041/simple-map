package com.simplemap.china.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.simplemap.china.ui.components.NavigationBottomHud
import com.simplemap.china.ui.components.NavigationTopBanner
import com.simplemap.china.ui.components.OsmMapCanvas
import com.simplemap.china.ui.components.PlaceDetailSheet
import com.simplemap.china.ui.components.RoutePlanSheet
import com.simplemap.china.ui.components.SearchOverlay

@Composable
fun MapScreen(
    viewModel: MapViewModel,
    onRequestLocationPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    val topPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 14.dp

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-bleed Mainland China map canvas
        OsmMapCanvas(
            modifier = Modifier.fillMaxSize(),
            layerStyle = state.layerStyle,
            userLocation = state.userLocation,
            selectedPlace = state.selectedPlace,
            activeRoute = state.activeRoute,
            cameraCommand = state.cameraCommand,
            onCameraCommandConsumed = viewModel::consumeCameraCommand,
            onMapLongPress = viewModel::onMapLongPress
        )

        // 2. Top Area: either Search Capsule or Active Navigation Banner
        if (state.isNavigating && state.navigationProgress != null) {
            NavigationTopBanner(
                progress = state.navigationProgress!!,
                isSimulating = state.isSimulating,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding, start = 14.dp, end = 14.dp)
            )
        } else {
            SearchOverlay(
                query = state.searchQuery,
                isActive = state.isSearchActive,
                isSearching = state.isSearching,
                results = state.searchResults,
                favorites = state.favorites,
                recentPlaces = state.recentPlaces,
                onActiveChange = viewModel::onSearchActiveChange,
                onQueryChange = viewModel::onSearchQueryChange,
                onSubmit = viewModel::submitSearch,
                onSelectPlace = viewModel::selectPlace,
                onClearRecent = viewModel::clearRecentHistory,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding, start = 14.dp, end = 14.dp)
            )
        }

        // 3. Minimal right-side floating map controls (hidden when search dropdown is open)
        AnimatedVisibility(
            visible = !state.isSearchActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MapMiniFab(
                    icon = Icons.Rounded.Layers,
                    contentDescription = "切换地图风格",
                    onClick = viewModel::cycleMapLayer
                )
                MapMiniFab(
                    icon = Icons.Rounded.Explore,
                    contentDescription = "指北复位",
                    onClick = viewModel::resetNorth
                )
                MapMiniFab(
                    icon = Icons.Rounded.MyLocation,
                    contentDescription = "定位当前位置",
                    onClick = {
                        onRequestLocationPermission()
                        viewModel.centerOnUserLocation()
                    }
                )
                // Compact zoom pill
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 4.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.material3.IconButton(
                            onClick = viewModel::zoomIn,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "放大",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        androidx.compose.material3.IconButton(
                            onClick = viewModel::zoomOut,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "缩小",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Bottom Area: Navigation HUD -> Route Plan Sheet -> Place Detail Card
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding, start = 14.dp, end = 14.dp)
        ) {
            when {
                state.isNavigating && state.navigationProgress != null -> {
                    NavigationBottomHud(
                        progress = state.navigationProgress!!,
                        isVoiceMuted = state.isVoiceMuted,
                        onToggleMute = viewModel::toggleVoiceMute,
                        onExitNavigation = viewModel::stopNavigation
                    )
                }

                state.routeDestination != null -> {
                    RoutePlanSheet(
                        origin = state.routeOrigin,
                        destination = state.routeDestination,
                        travelMode = state.travelMode,
                        isRouting = state.isRouting,
                        route = state.activeRoute,
                        onModeChange = viewModel::changeTravelMode,
                        onSwap = viewModel::swapOriginAndDestination,
                        onStartNavigation = { viewModel.startNavigation(simulate = false) },
                        onSimulateNavigation = { viewModel.startNavigation(simulate = true) },
                        onClose = viewModel::clearSelection
                    )
                }

                state.selectedPlace != null && !state.isSearchActive -> {
                    AnimatedVisibility(
                        visible = true,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        PlaceDetailSheet(
                            place = state.selectedPlace!!,
                            userLocation = state.userLocation,
                            isFavorite = state.isSelectedFavorite,
                            onToggleFavorite = viewModel::toggleFavoriteSelected,
                            onRouteClick = { viewModel.planRouteTo(state.selectedPlace!!) },
                            onDismiss = viewModel::clearSelection
                        )
                    }
                }
            }
        }

        // 5. Subtle status Snackbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding + 80.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@Composable
private fun MapMiniFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
