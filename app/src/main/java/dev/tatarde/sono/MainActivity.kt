package dev.tatarde.sono

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.tatarde.sono.checkin.Notifications
import dev.tatarde.sono.checkin.Scheduler
import dev.tatarde.sono.sleep.SleepSubscriber
import dev.tatarde.sono.ui.HistoryScreen
import dev.tatarde.sono.ui.OnboardingScreen
import dev.tatarde.sono.ui.PatternsScreen
import dev.tatarde.sono.ui.SettingsScreen
import dev.tatarde.sono.ui.TodayScreen
import dev.tatarde.sono.ui.theme.SonoTheme
import dev.tatarde.sono.ui.theme.Surface1

private enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Hoje", Icons.Outlined.Bedtime),
    HISTORY("Histórico", Icons.Outlined.CalendarMonth),
    PATTERNS("Padrões", Icons.Outlined.Insights),
    SETTINGS("Ajustes", Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifications.createChannel(this)
        Scheduler.schedule(this)

        setContent {
            SonoTheme {
                var onboarding by rememberSaveable { mutableStateOf(!vm.prefs.onboarded) }
                var tab by rememberSaveable { mutableIntStateOf(0) }

                if (onboarding) {
                    OnboardingScreen(onDone = {
                        vm.prefs.onboarded = true
                        SleepSubscriber.subscribe(this)
                        onboarding = false
                    })
                    return@SonoTheme
                }

                Scaffold(
                    bottomBar = {
                        NavigationBar(containerColor = Surface1) {
                            Tab.entries.forEachIndexed { i, t ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Icon(t.icon, null) },
                                    label = { Text(t.label) },
                                    colors = NavigationBarItemDefaults.colors(),
                                )
                            }
                        }
                    },
                ) { pad ->
                    val m = Modifier.padding(pad)
                    when (Tab.entries[tab]) {
                        Tab.TODAY -> TodayScreen(vm, m)
                        Tab.HISTORY -> HistoryScreen(vm, m)
                        Tab.PATTERNS -> PatternsScreen(vm, m)
                        Tab.SETTINGS -> SettingsScreen(vm, m, onPermissions = { onboarding = true })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // cheap and idempotent; covers reboots the boot receiver missed
        SleepSubscriber.subscribe(this)
    }
}
