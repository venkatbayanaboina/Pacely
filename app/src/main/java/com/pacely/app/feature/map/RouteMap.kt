package com.pacely.app.feature.map

import android.graphics.PointF
import android.os.Bundle
import android.view.Gravity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pacely.app.domain.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Free tiles, no API key (docs/04-maps.md). Attribution stays visible. */
private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

private const val SRC_ROUTE = "route"
private const val SRC_ME = "me"
private const val SRC_ENDS = "ends"

enum class CameraMode { FOLLOW, FIT_ROUTE, NONE }

/**
 * MapLibre map drawing route [segments] (gaps = pauses), a position dot and optional start/finish markers.
 *
 * Performance: route GeoJSON is rebuilt only when [routeKey] changes (pass the tracking routeVersion),
 * and it is built on Dispatchers.Default. In FOLLOW mode the camera only re-centres when the dot leaves
 * the central 40 % of the viewport, so the map isn't animating every second.
 *
 * @param contentPadding keeps the route/dot clear of floating UI (glass sheets, top bars).
 */
@Composable
fun RouteMap(
    segments: List<List<GeoPoint>>,
    modifier: Modifier = Modifier,
    routeKey: Any? = segments,
    currentLocation: GeoPoint? = null,
    cameraMode: CameraMode = CameraMode.FOLLOW,
    showEndpoints: Boolean = false,
    interactive: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    attributionTop: Dp = 56.dp,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val ltr = LocalLayoutDirection.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(Bundle())
            getMapAsync { m ->
                m.uiSettings.apply {
                    isCompassEnabled = false
                    isRotateGesturesEnabled = false
                    isTiltGesturesEnabled = false
                    isScrollGesturesEnabled = interactive
                    isZoomGesturesEnabled = interactive
                    isDoubleTapGesturesEnabled = interactive
                    isLogoEnabled = false
                    // OSM licence: attribution must stay visible — top-right, clear of bottom sheets.
                    isAttributionEnabled = true
                    attributionGravity = Gravity.TOP or Gravity.END
                }
                m.cameraPosition = CameraPosition.Builder().target(LatLng(20.0, 78.0)).zoom(3.0).build()
                map = m
            }
        }
    }

    // Attribution offset follows the caller's top inset.
    LaunchedEffect(map, attributionTop) {
        val m = map ?: return@LaunchedEffect
        with(density) { m.uiSettings.setAttributionMargins(0, attributionTop.roundToPx(), 12.dp.roundToPx(), 0) }
    }

    // Style follows the system theme (re-applied when dark mode toggles).
    LaunchedEffect(map, dark) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { s ->
            addRouteLayers(s, dark)
            style = s
        }
    }

    // Camera padding keeps content clear of floating UI.
    LaunchedEffect(map, contentPadding) {
        val m = map ?: return@LaunchedEffect
        with(density) {
            m.moveCamera(
                CameraUpdateFactory.paddingTo(
                    contentPadding.calculateLeftPadding(ltr).toPx().toDouble(),
                    contentPadding.calculateTopPadding().toPx().toDouble(),
                    contentPadding.calculateRightPadding(ltr).toPx().toDouble(),
                    contentPadding.calculateBottomPadding().toPx().toDouble(),
                ),
            )
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)

    // Route + endpoints: only when the route actually changed.
    LaunchedEffect(style, routeKey, showEndpoints) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        val (route, ends, all) = withContext(Dispatchers.Default) {
            val all = segments.flatten()
            val route = FeatureCollection.fromFeatures(
                segments.filter { it.size >= 2 }.map { seg -> Feature.fromGeometry(LineString.fromLngLats(seg.map { it.toPoint() })) },
            )
            val ends = FeatureCollection.fromFeatures(
                if (showEndpoints && all.size >= 2) listOf(
                    Feature.fromGeometry(all.first().toPoint()).apply { addStringProperty("kind", "start") },
                    Feature.fromGeometry(all.last().toPoint()).apply { addStringProperty("kind", "finish") },
                ) else emptyList(),
            )
            Triple(route, ends, all)
        }
        s.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(route)
        s.getSourceAs<GeoJsonSource>(SRC_ENDS)?.setGeoJson(ends)
        if (cameraMode == CameraMode.FIT_ROUTE) {
            when {
                all.size >= 2 -> {
                    val bounds = LatLngBounds.Builder().apply { all.forEach { include(it.toLatLng()) } }.build()
                    m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, with(density) { 48.dp.roundToPx() }))
                }
                all.size == 1 -> m.moveCamera(CameraUpdateFactory.newLatLngZoom(all[0].toLatLng(), 16.0))
            }
        }
    }

    // Position dot + follow camera.
    LaunchedEffect(style, currentLocation) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(SRC_ME)?.setGeoJson(
            FeatureCollection.fromFeatures(listOfNotNull(currentLocation?.let { Feature.fromGeometry(it.toPoint()) })),
        )
        val target = currentLocation ?: segments.lastOrNull()?.lastOrNull() ?: return@LaunchedEffect
        if (cameraMode != CameraMode.FOLLOW) return@LaunchedEffect
        val ll = target.toLatLng()
        if (m.cameraPosition.zoom < 14) {
            m.animateCamera(CameraUpdateFactory.newLatLngZoom(ll, 16.0), 900)
        } else if (!isInCentre(m, mapView, ll)) {
            m.easeCamera(CameraUpdateFactory.newLatLng(ll), 700)
        }
    }
}

/** True if [ll] is inside the central 40 % of the map view. */
private fun isInCentre(m: MapLibreMap, view: MapView, ll: LatLng): Boolean {
    if (view.width == 0 || view.height == 0) return false
    val p: PointF = m.projection.toScreenLocation(ll)
    val cx = view.width / 2f; val cy = view.height / 2f
    return kotlin.math.abs(p.x - cx) < view.width * 0.2f && kotlin.math.abs(p.y - cy) < view.height * 0.2f
}

private fun addRouteLayers(style: Style, dark: Boolean) {
    style.addSource(GeoJsonSource(SRC_ROUTE))
    style.addSource(GeoJsonSource(SRC_ME))
    style.addSource(GeoJsonSource(SRC_ENDS))
    style.addLayer(
        LineLayer("route-casing", SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(if (dark) "#0A0C11" else "#FFFFFF"),
            PropertyFactory.lineWidth(9f),
            PropertyFactory.lineOpacity(0.9f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer("route-line", SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(if (dark) "#FF7A4D" else "#FF5B2E"),
            PropertyFactory.lineWidth(5.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        CircleLayer("ends", SRC_ENDS).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleColor(
                Expression.match(Expression.get("kind"), Expression.literal("#E5484D"), Expression.stop("start", "#12B76A")),
            ),
        ),
    )
    style.addLayer(
        CircleLayer("me-halo", SRC_ME).withProperties(
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleColor("#2E7BFF"),
            PropertyFactory.circleOpacity(0.18f),
        ),
    )
    style.addLayer(
        CircleLayer("me", SRC_ME).withProperties(
            PropertyFactory.circleRadius(7.5f),
            PropertyFactory.circleColor("#2E7BFF"),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
        ),
    )
}

private fun GeoPoint.toPoint(): Point = Point.fromLngLat(lng, lat)
private fun GeoPoint.toLatLng() = LatLng(lat, lng)
