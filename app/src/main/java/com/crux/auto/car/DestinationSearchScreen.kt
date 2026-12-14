package com.crux.auto.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarLocation
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.Metadata
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Place
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.PlaceListNavigationTemplate
import androidx.car.app.navigation.model.RoutePreviewNavigationTemplate
import com.crux.auto.AppContainer
import com.crux.auto.R
import com.crux.core.NavBridge

class DestinationSearchScreen(
    carContext: CarContext,
    private val container: AppContainer,
    private val initialCategory: String? = null
) : Screen(carContext) {

    private var loading = false
    private var statusMessage = "Choose a quick category or search"
    private var places: List<NavBridge.PlaceResult> = emptyList()

    init {
        if (initialCategory != null) {
            loadCategory(initialCategory)
        } else {
            places = NavBridge.getRecents(carContext)
        }
    }

    override fun onGetTemplate(): Template {
        val nav = container.locationNavRepository.state.value
        val builder = PlaceListNavigationTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle(
                        if (initialCategory != null) "Nearby ${initialCategory.replaceFirstChar { it.uppercase() }}"
                        else "Navigate"
                    )
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setLoading(loading)

        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Search")
                    .setOnClickListener(
                        ParkedOnlyOnClickListener.create {
                            screenManager.push(TextSearchScreen(carContext, container))
                        }
                    )
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Fuel")
                    .setOnClickListener { loadCategory("fuel") }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Worship")
                    .setOnClickListener {
                        val cat = container.faithRepository.state.value.snapshot?.worshipCategory
                            ?.takeIf { it.isNotBlank() } ?: "masjid"
                        loadCategory(cat)
                    }
                    .build()
            )
        if (nav.navActive) {
            strip.addAction(
                Action.Builder()
                    .setTitle("End Route")
                    .setOnClickListener {
                        container.locationNavRepository.stopNavigation()
                        screenManager.popToRoot()
                    }
                    .build()
            )
        }
        builder.setActionStrip(strip.build())

        if (!loading) {
            val listBuilder = ItemList.Builder().setNoItemsMessage(statusMessage)
            places.take(6).forEach { place ->
                val distM = NavBridge.distanceMeters(nav.lat, nav.lon, place.lat, place.lon)
                val sub = place.subtitle.ifBlank { formatDistanceShort(distM, nav.mph) }
                val meta = Metadata.Builder()
                    .setPlace(Place.Builder(CarLocation.create(place.lat, place.lon)).build())
                    .build()
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(place.name.ifBlank { "Place" })
                        .addText(distanceSpannable(sub, distM, nav.mph))
                        .setMetadata(meta)
                        .setOnClickListener {
                            screenManager.push(RoutePreviewScreen(carContext, container, place))
                        }
                        .build()
                )
            }
            builder.setItemList(listBuilder.build())
        }

        return builder.build()
    }

    private fun loadCategory(category: String) {
        loading = true
        statusMessage = "Searching nearby $category..."
        invalidate()
        container.locationNavRepository.searchCategory(category) { results, err ->
            loading = false
            places = results
            statusMessage = err ?: if (results.isEmpty()) "No nearby places found" else ""
            invalidate()
        }
    }
}

class TextSearchScreen(
    carContext: CarContext,
    private val container: AppContainer
) : Screen(carContext) {

    private var results: List<NavBridge.PlaceResult> = emptyList()
    private var hint = "Search address or POI"

    override fun onGetTemplate(): Template {
        val nav = container.locationNavRepository.state.value
        val listBuilder = ItemList.Builder().setNoItemsMessage(hint)
        results.take(6).forEach { place ->
            val distM = NavBridge.distanceMeters(nav.lat, nav.lon, place.lat, place.lon)
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(place.name)
                    .addText(place.subtitle.ifBlank { formatDistanceShort(distM, nav.mph) })
                    .setOnClickListener {
                        screenManager.push(RoutePreviewScreen(carContext, container, place))
                    }
                    .build()
            )
        }

        return SearchTemplate.Builder(object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {}
            override fun onSearchSubmitted(searchText: String) {
                hint = "Searching \"$searchText\"..."
                invalidate()
                container.locationNavRepository.searchPlaces(searchText) { list, err ->
                    results = list
                    hint = err ?: if (list.isEmpty()) "No matches for \"$searchText\"" else ""
                    invalidate()
                }
            }
        })
            .setHeaderAction(Action.BACK)
            .setSearchHint("Destination or address")
            .setShowKeyboardByDefault(true)
            .setItemList(listBuilder.build())
            .build()
    }
}

class RoutePreviewScreen(
    carContext: CarContext,
    private val container: AppContainer,
    private val dest: NavBridge.PlaceResult
) : Screen(carContext) {

    private var loading = true
    private var route: NavBridge.RouteSummary? = null
    private var errorMsg: String? = null

    init {
        container.locationNavRepository.computeRoute(dest) { r, err ->
            loading = false
            route = r
            errorMsg = err
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val nav = container.locationNavRepository.state.value
        val builder = RoutePreviewNavigationTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle(dest.name.ifBlank { "Route Preview" })
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setLoading(loading)

        if (!loading) {
            val r = route
            if (r == null) {
                val emptyList = ItemList.Builder()
                    .setNoItemsMessage(errorMsg ?: "Unable to calculate route")
                    .build()
                builder.setItemList(emptyList)
            } else {
                val etaStr = formatDurationShort(r.totalDurS)
                val distStr = formatDistanceShort(r.totalDistM, nav.mph)
                val modeStr = if (r.offline) "Offline map A*" else r.source.uppercase()
                val itemList = ItemList.Builder()
                    .addItem(
                        Row.Builder()
                            .setTitle("$etaStr · $distStr")
                            .addText(distanceSpannable("$modeStr route", r.totalDistM, nav.mph))
                            .build()
                    )
                    .setSelectedIndex(0)
                    .build()
                builder.setItemList(itemList)
                builder.setNavigateAction(
                    Action.Builder()
                        .setTitle("Start")
                        .setOnClickListener {
                            container.locationNavRepository.startNavigation(r)
                            CarToast.makeText(carContext, "Navigating to ${dest.name}", CarToast.LENGTH_SHORT).show()
                            screenManager.popToRoot()
                        }
                        .build()
                )
            }
        }

        return builder.build()
    }
}
