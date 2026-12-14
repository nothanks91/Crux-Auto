package com.crux.auto.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.crux.auto.AppContainer
import com.crux.auto.BuildConfig
import com.crux.auto.ui.screens.AdasScreen
import com.crux.auto.ui.screens.FaithScreen
import com.crux.auto.ui.screens.HomeScreen
import com.crux.auto.ui.screens.MapsScreen
import com.crux.auto.ui.screens.VehicleScreen

enum class PhoneTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    MAPS("Maps", Icons.Rounded.Map),
    VEHICLE("Vehicle", Icons.Rounded.DirectionsCar),
    FAITH("Faith", Icons.Rounded.Mosque),
    ADAS("ADAS", Icons.Rounded.Visibility)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CruxPhoneApp(
    container: AppContainer,
    permissionRevision: Int,
    missingPermissions: () -> List<String>,
    onRequestPermissions: () -> Unit
) {
    var currentTab by rememberSaveable { mutableStateOf(PhoneTab.HOME) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = if (currentTab == PhoneTab.HOME) "Crux Auto" else currentTab.label,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    Surface(
                        color = if (BuildConfig.IS_POWER_BUILD)
                            MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = if (BuildConfig.IS_POWER_BUILD) "POWER" else "PLAY",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (BuildConfig.IS_POWER_BUILD)
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                PhoneTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                when (tab) {
                    PhoneTab.HOME -> HomeScreen(
                        container = container,
                        permissionRevision = permissionRevision,
                        missingPermissions = missingPermissions,
                        onRequestPermissions = onRequestPermissions,
                        onNavigateTab = { currentTab = it }
                    )
                    PhoneTab.MAPS -> MapsScreen(container = container)
                    PhoneTab.VEHICLE -> VehicleScreen(container = container)
                    PhoneTab.FAITH -> FaithScreen(container = container)
                    PhoneTab.ADAS -> AdasScreen(container = container)
                }
            }
        }
    }
}
