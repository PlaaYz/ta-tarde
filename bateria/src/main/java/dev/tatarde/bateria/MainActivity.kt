package dev.tatarde.bateria

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.tatarde.bateria.ui.AppsScreen
import dev.tatarde.bateria.ui.NowScreen
import dev.tatarde.common.AppTheme
import dev.tatarde.common.Surface1

class MainActivity : ComponentActivity() {
    private val vm: BateriaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SampleWorker.schedule(this)
        setContent {
            AppTheme(accent = Color(0xFF9CC8FF)) {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(bottomBar = {
                    NavigationBar(containerColor = Surface1) {
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Outlined.BatteryStd, null) }, label = { Text("Agora") })
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Outlined.Apps, null) }, label = { Text("Apps") })
                    }
                }) { pad ->
                    if (tab == 0) NowScreen(vm, Modifier.padding(pad)) else AppsScreen(vm, Modifier.padding(pad))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }
}
