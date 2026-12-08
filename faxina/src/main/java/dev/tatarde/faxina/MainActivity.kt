package dev.tatarde.faxina

import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.tatarde.common.AppTheme
import dev.tatarde.common.Good
import dev.tatarde.faxina.domain.Category
import dev.tatarde.faxina.ui.CategoryScreen
import dev.tatarde.faxina.ui.HomeScreen
import dev.tatarde.faxina.ui.PermissionScreen
import dev.tatarde.faxina.ui.ResultScreen
import dev.tatarde.faxina.ui.ReviewScreen

class MainActivity : ComponentActivity() {
    private val vm: FaxinaViewModel by viewModels()
    private val hasAccess = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme(accent = Good) {
                if (!hasAccess.value) { PermissionScreen(); return@AppTheme }

                // "home" | "cat:<NAME>" | "review" | "result"
                var route by rememberSaveable { mutableStateOf("home") }
                BackHandler(route != "home") { route = "home" }

                when {
                    route == "home" -> HomeScreen(vm, onCategory = { route = "cat:${it.name}" }, onReview = { route = "review" })
                    route.startsWith("cat:") -> CategoryScreen(vm, Category.valueOf(route.removePrefix("cat:"))) { route = "home" }
                    route == "review" -> ReviewScreen(vm, onBack = { route = "home" }, onDeleted = { route = "result" })
                    route == "result" -> ResultScreen(vm) { route = "home" }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val ok = Environment.isExternalStorageManager()
        if (ok && !hasAccess.value) vm.startScan()
        hasAccess.value = ok
    }
}
