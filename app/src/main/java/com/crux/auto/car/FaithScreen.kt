package com.crux.auto.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import com.crux.core.Faith
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class FaithScreen(
    carContext: CarContext,
    private val container: AppContainer
) : Screen(carContext) {

    init {
        lifecycleScope.launch {
            container.faithRepository.state.collect { invalidate() }
        }
    }

    override fun onGetTemplate(): Template {
        val faith = container.faithRepository.state.value
        val nav = container.locationNavRepository.state.value
        val snap = faith.snapshot

        val listBuilder = ItemList.Builder()
            .setNoItemsMessage("Faith companion is Off. Enable a tradition in the phone app or tap Islam below.")

        if (faith.mode == Faith.OFF || snap == null) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Enable Islam Mode")
                    .addText("Prayer times, Qibla, Travel Du'a & Nearest Masjid")
                    .setOnClickListener {
                        container.faithRepository.setMode(Faith.ISLAM, nav.lat, nav.lon)
                    }
                    .build()
            )
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Enable Christianity Mode")
                    .addText("Liturgy hours, Traveler's Prayer & Nearest Church")
                    .setOnClickListener {
                        container.faithRepository.setMode(Faith.CHRISTIAN, nav.lat, nav.lon)
                    }
                    .build()
            )
        } else {
            val nextSummary = if (snap.nextTitle.isNotBlank()) "${snap.nextTitle} in ${snap.countdown}" else snap.badge
            val subSummary = buildString {
                if (snap.calendarLine.isNotBlank()) append(snap.calendarLine)
                if (snap.hasCompass) {
                    if (isNotEmpty()) append(" · ")
                    append("${snap.compassTargetName} ${snap.compassDeg.roundToInt()}°")
                }
            }
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(nextSummary)
                    .addText(subSummary.ifBlank { snap.badge })
                    .build()
            )

            snap.rows.take(4).forEach { row ->
                val title = if (row.active) "▶ ${row.label} — ${row.time}" else "${row.label} — ${row.time}"
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(title)
                        .apply { if (row.note.isNotBlank()) addText(row.note) }
                        .build()
                )
            }

            listBuilder.addItem(
                Row.Builder()
                    .setTitle(snap.worshipLabel.ifBlank { "Nearest Place of Worship" })
                    .addText("Search & route on Crux Auto")
                    .setOnClickListener {
                        val cat = snap.worshipCategory.ifBlank { "masjid" }
                        screenManager.push(DestinationSearchScreen(carContext, container, cat))
                    }
                    .build()
            )
        }

        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Travel Prayer")
                    .setOnClickListener {
                        if (faith.mode == Faith.OFF) {
                            CarToast.makeText(carContext, "Enable Faith mode first", CarToast.LENGTH_SHORT).show()
                        } else {
                            container.faithRepository.speakTravelPrayer()
                            CarToast.makeText(carContext, "Speaking travel prayer", CarToast.LENGTH_SHORT).show()
                        }
                    }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle(if (faith.mode == Faith.OFF) "Faith Companion" else faith.modeName)
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setActionStrip(strip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
