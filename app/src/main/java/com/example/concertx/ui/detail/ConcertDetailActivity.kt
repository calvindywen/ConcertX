package com.example.concertx.ui.detail

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.concertx.R
import com.example.concertx.data.Concert
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.Route
import com.example.concertx.data.RoutePoint
import com.example.concertx.data.SessionManager
import com.example.concertx.data.TravelMode
import com.example.concertx.databinding.ActivityConcertDetailBinding
import com.example.concertx.network.RouteClient
import com.example.concertx.network.VolleyClient
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.exceptions.InvalidLatLngBoundsException
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

class ConcertDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConcertDetailBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var concert: Concert
    private var userId = SessionManager.NO_USER
    private var map: MapLibreMap? = null
    private var userLocation: Location? = null
    private var isReceivingLocation = false
    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private val locationListener = LocationListener { location -> onUserLocationChanged(location) }
    private var selectedMode = TravelMode.CAR
    private var routeOrigin: Location? = null
    private val routeCache = mutableMapOf<Int, Route>()
    private var routeSource: GeoJsonSource? = null
    private var routeLayer: LineLayer? = null

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
                startLocationUpdates()
            } else {
                showToast(R.string.location_permission_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MapLibre.getInstance(this)
        binding = ActivityConcertDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.mapView.onCreate(savedInstanceState)

        databaseHelper = DatabaseHelper.getInstance(this)
        userId = SessionManager(this).userId
        val loadedConcert = databaseHelper.getConcert(intent.getIntExtra(EXTRA_CONCERT_ID, -1))
        if (loadedConcert == null || userId == SessionManager.NO_USER) {
            showToast(R.string.error_concert_not_found)
            finish()
            return
        }
        concert = loadedConcert

        binding.toolbar.setNavigationOnClickListener { finish() }
        bindConcert()
        setUpPurchase()
        binding.buttonCenterVenue.setOnClickListener {
            moveCamera(LatLng(concert.latitude, concert.longitude))
        }
        binding.buttonCenterMe.setOnClickListener {
            userLocation?.let { moveCamera(LatLng(it.latitude, it.longitude)) }
        }
        setUpTrip(savedInstanceState)
        binding.mapView.getMapAsync(::onMapReady)
        if (!hasPreciseLocationPermission() && savedInstanceState == null) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    override fun onStart() {
        super.onStart()
        binding.mapView.onStart()
        startLocationUpdates()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        binding.mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        stopLocationUpdates()
        binding.mapView.onStop()
        super.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        binding.mapView.onLowMemory()
    }

    override fun onDestroy() {
        VolleyClient.getRequestQueue(this).cancelAll(ROUTE_REQUEST_TAG)
        binding.mapView.onDestroy()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_TRAVEL_MODE, selectedMode.name)
        binding.mapView.onSaveInstanceState(outState)
    }

    private fun bindConcert() {
        PosterLoader.load(binding.imagePoster, concert.image)
        binding.textTitle.text = concert.title
        binding.textArtist.text = concert.artist
        binding.textVenue.text = concert.venue
        binding.textCity.text = concert.city
        binding.textDate.text = Formatters.date(concert.date)
        binding.textPrice.text = Formatters.rupiah(this, concert.price)
        binding.textDescription.text = concert.description
        showStock(concert.stock)
    }

    private fun showStock(stock: Int) {
        binding.textStock.text = getString(R.string.detail_stock, stock)
    }

    private fun setUpPurchase() {
        binding.buttonBuy.isEnabled = binding.editQuantity.trimmedText().isNotEmpty()
        binding.editQuantity.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                binding.buttonBuy.isEnabled = !s.isNullOrEmpty()
            }
        })
        binding.buttonBuy.setOnClickListener { buyTickets() }
    }

    private fun buyTickets() {
        val rawQuantity = binding.editQuantity.trimmedText()
        val quantity = rawQuantity.toIntOrNull()
        val currentStock = databaseHelper.getConcert(concert.id)?.stock ?: 0
        when {
            rawQuantity.isEmpty() -> showToast(R.string.error_quantity_required)
            quantity == null -> showToast(R.string.error_quantity_not_number)
            quantity <= 0 -> showToast(R.string.error_quantity_not_positive)
            quantity > currentStock ->
                showToast(
                    resources.getQuantityString(
                        R.plurals.error_quantity_exceeds_stock,
                        currentStock,
                        currentStock
                    )
                )
            databaseHelper.buyTickets(userId, concert.id, quantity) -> {
                showToast(R.string.purchase_success)
                showStock(databaseHelper.getConcert(concert.id)?.stock ?: 0)
                binding.editQuantity.text?.clear()
            }
            else -> showToast(R.string.purchase_failed)
        }
    }

    private fun onMapReady(readyMap: MapLibreMap) {
        readyMap.setStyle(Style.Builder().fromUri(MAP_STYLE_URL)) { style ->
            addRouteLayer(style)
            addVenueMarker(style)
            readyMap.cameraPosition = CameraPosition.Builder()
                .target(LatLng(concert.latitude, concert.longitude))
                .zoom(MAP_ZOOM)
                .build()
            readyMap.locationComponent.apply {
                activateLocationComponent(
                    LocationComponentActivationOptions.builder(this@ConcertDetailActivity, style)
                        .useDefaultLocationEngine(false)
                        .build()
                )
                cameraMode = CameraMode.NONE
                renderMode = RenderMode.NORMAL
            }
            map = readyMap
            startLocationUpdates()
        }
    }

    private fun hasPreciseLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun startLocationUpdates() {
        val readyMap = map ?: return
        if (isReceivingLocation || !hasPreciseLocationPermission()) return
        val manager = locationManager ?: return
        val providers = LOCATION_PROVIDERS.filter { provider ->
            provider in manager.allProviders && manager.isProviderEnabled(provider)
        }
        if (providers.isEmpty()) {
            binding.textDistance.isVisible = false
            showTripMessage(R.string.trip_need_location)
            showToast(R.string.location_off)
            return
        }
        try {
            readyMap.locationComponent.isLocationComponentEnabled = true
            providers.forEach { provider ->
                manager.requestLocationUpdates(
                    provider,
                    LOCATION_INTERVAL_MILLIS,
                    LOCATION_MIN_DISTANCE_METERS,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            isReceivingLocation = true
            if (userLocation == null) {
                binding.textDistance.isVisible = true
                binding.textDistance.setText(R.string.location_searching)
            }
            providers.mapNotNull { manager.getLastKnownLocation(it) }
                .filter { isRecent(it) }
                .forEach(::onUserLocationChanged)
        } catch (_: SecurityException) {
            showToast(R.string.location_permission_denied)
        }
    }

    private fun stopLocationUpdates() {
        if (!isReceivingLocation) return
        locationManager?.removeUpdates(locationListener)
        isReceivingLocation = false
    }

    private fun isRecent(location: Location): Boolean =
        SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos <= MAX_FIX_AGE_NANOS

    private fun isBetterFix(candidate: Location, current: Location?): Boolean {
        if (current == null) return true
        val ageDifference = candidate.elapsedRealtimeNanos - current.elapsedRealtimeNanos
        if (ageDifference > MAX_FIX_AGE_NANOS) return true
        if (ageDifference < -MAX_FIX_AGE_NANOS) return false
        if (!candidate.hasAccuracy()) return false
        if (!current.hasAccuracy()) return true
        return candidate.accuracy <= current.accuracy || ageDifference > 0 &&
            candidate.accuracy <= current.accuracy + ACCURACY_TOLERANCE_METERS
    }

    private fun onUserLocationChanged(location: Location) {
        if (!isBetterFix(location, userLocation)) return
        userLocation = location
        map?.locationComponent?.forceLocationUpdate(location)
        val results = FloatArray(1)
        Location.distanceBetween(
            location.latitude,
            location.longitude,
            concert.latitude,
            concert.longitude,
            results
        )
        binding.textDistance.isVisible = true
        val distanceText = getString(
            R.string.location_distance,
            Formatters.distance(this, results[0].toDouble()),
            concert.venue
        )
        binding.textDistance.text = if (location.hasAccuracy()) {
            getString(
                R.string.location_with_accuracy,
                distanceText,
                Formatters.distance(this, location.accuracy.toDouble())
            )
        } else {
            distanceText
        }
        binding.buttonCenterMe.isEnabled = true

        val previousOrigin = routeOrigin
        if (previousOrigin == null || previousOrigin.distanceTo(location) > ROUTE_REFRESH_METERS) {
            routeOrigin = location
            routeCache.clear()
            loadRoute(fitCamera = previousOrigin == null)
        }
    }

    private fun setUpTrip(savedInstanceState: Bundle?) {
        val savedMode = savedInstanceState?.getString(STATE_TRAVEL_MODE)
        selectedMode = TravelMode.entries.firstOrNull { it.name == savedMode } ?: TravelMode.CAR
        binding.chipGroupMode.check(chipIdFor(selectedMode))
        binding.chipGroupMode.setOnCheckedStateChangeListener { _, checkedIds ->
            val chipId = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            selectedMode = modeForChip(chipId)
            loadRoute(fitCamera = true)
        }
    }

    private fun chipIdFor(mode: TravelMode): Int = when (mode) {
        TravelMode.CAR -> R.id.chip_car
        TravelMode.MOTORBIKE -> R.id.chip_motorbike
        TravelMode.WALK -> R.id.chip_walk
    }

    private fun modeForChip(chipId: Int): TravelMode = when (chipId) {
        R.id.chip_motorbike -> TravelMode.MOTORBIKE
        R.id.chip_walk -> TravelMode.WALK
        else -> TravelMode.CAR
    }

    private fun loadRoute(fitCamera: Boolean) {
        val origin = routeOrigin
        if (origin == null) {
            showTripMessage(R.string.trip_need_location)
            return
        }
        val mode = selectedMode
        routeCache[mode.routeUrlRes]?.let { cached ->
            showRoute(cached, mode, fitCamera)
            return
        }
        VolleyClient.getRequestQueue(this).cancelAll(ROUTE_REQUEST_TAG)
        binding.progressTrip.isVisible = true
        binding.textTripStatus.isVisible = true
        binding.textTripStatus.setText(R.string.trip_loading)
        RouteClient.requestRoute(
            context = this,
            mode = mode,
            from = RoutePoint(origin.latitude, origin.longitude),
            to = RoutePoint(concert.latitude, concert.longitude),
            tag = ROUTE_REQUEST_TAG,
            onSuccess = { route ->
                routeCache[mode.routeUrlRes] = route
                if (selectedMode.routeUrlRes == mode.routeUrlRes) {
                    showRoute(route, selectedMode, fitCamera)
                }
            },
            onFailure = { noRoute ->
                clearRouteLine()
                showTripMessage(if (noRoute) R.string.trip_no_route else R.string.trip_error)
            }
        )
    }

    private fun showTripMessage(@StringRes messageRes: Int) {
        binding.progressTrip.isVisible = false
        binding.textTripDistance.setText(R.string.trip_value_empty)
        binding.textTripDuration.setText(R.string.trip_value_empty)
        binding.textTripStatus.isVisible = true
        binding.textTripStatus.setText(messageRes)
    }

    private fun showRoute(route: Route, mode: TravelMode, fitCamera: Boolean) {
        binding.progressTrip.isVisible = false
        binding.textTripDistance.text = Formatters.distance(this, route.distanceMeters)
        binding.textTripDuration.text =
            Formatters.duration(this, route.durationSeconds * mode.durationFactor)
        binding.textTripStatus.isVisible = mode == TravelMode.MOTORBIKE
        binding.textTripStatus.setText(R.string.trip_motorbike_note)

        val points = route.path.map { Point.fromLngLat(it.longitude, it.latitude) }
        routeSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(points)))
        val colorRes = if (mode == TravelMode.WALK) R.color.map_route_walk else R.color.map_route
        routeLayer?.setProperties(PropertyFactory.lineColor(ContextCompat.getColor(this, colorRes)))

        if (fitCamera && route.path.size >= 2) {
            try {
                val bounds = LatLngBounds.Builder()
                    .includes(route.path.map { LatLng(it.latitude, it.longitude) })
                    .build()
                map?.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(
                        bounds,
                        resources.getDimensionPixelSize(R.dimen.map_route_padding)
                    )
                )
            } catch (_: InvalidLatLngBoundsException) {
                moveCamera(LatLng(concert.latitude, concert.longitude))
            }
        }
    }

    private fun clearRouteLine() {
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    private fun addRouteLayer(style: Style) {
        val source = GeoJsonSource(ROUTE_SOURCE_ID)
        style.addSource(source)
        routeSource = source
        val layer = LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(ContextCompat.getColor(this, R.color.map_route)),
            PropertyFactory.lineWidth(ROUTE_LINE_WIDTH),
            PropertyFactory.lineOpacity(ROUTE_LINE_OPACITY),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
        style.addLayer(layer)
        routeLayer = layer
    }

    private fun moveCamera(target: LatLng) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(target, MAP_ZOOM))
    }

    private fun addVenueMarker(style: Style) {
        ContextCompat.getDrawable(this, R.drawable.ic_map_pin)?.let { pin ->
            style.addImage(PIN_IMAGE_ID, pin)
        }
        style.addSource(
            GeoJsonSource(
                VENUE_SOURCE_ID,
                Feature.fromGeometry(Point.fromLngLat(concert.longitude, concert.latitude))
            )
        )
        style.addLayer(
            SymbolLayer(VENUE_LAYER_ID, VENUE_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(PIN_IMAGE_ID),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.textField(concert.venue),
                PropertyFactory.textFont(arrayOf(MAP_LABEL_FONT)),
                PropertyFactory.textSize(MAP_LABEL_SIZE),
                PropertyFactory.textColor(ContextCompat.getColor(this, R.color.map_label)),
                PropertyFactory.textHaloColor(ContextCompat.getColor(this, R.color.map_label_halo)),
                PropertyFactory.textHaloWidth(MAP_LABEL_HALO_WIDTH),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textOffset(arrayOf(0f, MAP_LABEL_OFFSET)),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
        )
    }

    companion object {
        private const val EXTRA_CONCERT_ID = "extra_concert_id"
        private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
        private const val MAP_ZOOM = 15.0
        private const val LOCATION_INTERVAL_MILLIS = 2000L
        private const val LOCATION_MIN_DISTANCE_METERS = 5f
        private const val ROUTE_REFRESH_METERS = 200f
        private const val MAX_FIX_AGE_NANOS = 120_000_000_000L
        private const val ACCURACY_TOLERANCE_METERS = 50f
        private val LOCATION_PROVIDERS = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        private const val ROUTE_LINE_WIDTH = 5f
        private const val ROUTE_LINE_OPACITY = 0.85f
        private const val ROUTE_REQUEST_TAG = "detail_route"
        private const val ROUTE_SOURCE_ID = "route_source"
        private const val ROUTE_LAYER_ID = "route_layer"
        private const val STATE_TRAVEL_MODE = "state_travel_mode"
        private const val MAP_LABEL_FONT = "Noto Sans Regular"
        private const val MAP_LABEL_SIZE = 14f
        private const val MAP_LABEL_HALO_WIDTH = 1.5f
        private const val MAP_LABEL_OFFSET = 0.4f
        private const val PIN_IMAGE_ID = "venue_pin"
        private const val VENUE_SOURCE_ID = "venue_source"
        private const val VENUE_LAYER_ID = "venue_layer"

        fun newIntent(context: Context, concertId: Int): Intent =
            Intent(context, ConcertDetailActivity::class.java).putExtra(EXTRA_CONCERT_ID, concertId)
    }
}
