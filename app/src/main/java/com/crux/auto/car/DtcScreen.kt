package com.crux.auto.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import kotlinx.coroutines.launch

class DtcScreen(
    carContext: CarContext,
    private val container: AppContainer
) : Screen(carContext) {

    init {
        lifecycleScope.launch {
            container.telemetryRepository.state.collect { invalidate() }
        }
    }

    override fun onGetTemplate(): Template {
        val tel = container.telemetryRepository.state.value
        val allCodes = (tel.storedDtcs.map { it to false } + tel.pendingDtcs.map { it to true }).take(6)

        val listBuilder = ItemList.Builder()
            .setNoItemsMessage(
                if (tel.isLive) "No trouble codes found. Engine nominal."
                else "Connect OBD-II or start Demo to scan codes."
            )

        allCodes.forEach { (code, pending) ->
            val detail = container.telemetryRepository.lookupDtc(code)
            val sevTag = when (detail.severity) {
                3 -> "CRITICAL"
                2 -> "CHECK SOON"
                1 -> "OK TO DRIVE"
                else -> detail.system
            }
            val title = if (pending) "$code (Pending) · $sevTag" else "$code · $sevTag"
            val desc = detail.aiText?.takeIf { it.isNotBlank() } ?: detail.title
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(title)
                    .addText(desc.ifBlank { detail.advice })
                    .build()
            )
        }

        val builder = ListTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle("Diagnostic Codes")
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setSingleList(listBuilder.build())

        if (allCodes.isNotEmpty()) {
            builder.setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setTitle("Clear Codes")
                            .setOnClickListener(
                                ParkedOnlyOnClickListener.create {
                                    container.telemetryRepository.clearDtcs()
                                    CarToast.makeText(carContext, "Clearing fault codes...", CarToast.LENGTH_SHORT).show()
                                }
                            )
                            .build()
                    )
                    .build()
            )
        }

        return builder.build()
    }
}
