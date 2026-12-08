package dev.tatarde.habitos

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.tatarde.common.AppTheme
import dev.tatarde.common.Warm
import dev.tatarde.habitos.ui.DetailScreen
import dev.tatarde.habitos.ui.HomeScreen
import dev.tatarde.habitos.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val vm: HabitsViewModel by viewModels()
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reminder.createChannel(this)
        Reminder.schedule(this)
        if (savedInstanceState == null) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            AppTheme(accent = Warm) {
                // "home" | "settings" | "<habit id>"
                var route by rememberSaveable { mutableStateOf("home") }
                BackHandler(route != "home") { route = "home" }
                when (route) {
                    "home" -> HomeScreen(vm, onOpen = { route = it.toString() }, onSettings = { route = "settings" })
                    "settings" -> SettingsScreen(vm) { route = "home" }
                    else -> DetailScreen(vm, route.toLong()) { route = "home" }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()
    }
}
