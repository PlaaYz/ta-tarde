package dev.tatarde.sono.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.tatarde.sono.ui.theme.Good

private fun granted(ctx: Context, p: String) =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

private fun batteryFree(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@SuppressLint("BatteryLife")
private fun requestBattery(ctx: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
    try { ctx.startActivity(direct) } catch (_: ActivityNotFoundException) {
        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

/** Opens One UI's "Never auto sleeping apps" list (activity_type 2); falls back to the app's own settings page. */
fun openSamsungNeverSleep(ctx: Context) {
    val samsung = Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY")
        .setPackage("com.samsung.android.lool")
        .putExtra("activity_type", 2)
    try { ctx.startActivity(samsung) } catch (_: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    // bump to re-read permission state after returning from system screens
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val activityOk = remember(tick) { granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION) }
    val notifOk = remember(tick) { granted(ctx, Manifest.permission.POST_NOTIFICATIONS) }
    val batteryOk = remember(tick) { batteryFree(ctx) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Sono", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Hint(
            "O app anota sozinho quando tu dorme e acorda, usando a detecção de sono do próprio Google. " +
                "Ele não fica rodando a noite toda, então quase não gasta bateria. Precisa de 3 liberações:",
        )

        Step(
            n = 1, done = activityOk,
            title = "Atividade física",
            why = "É por essa permissão que o Android avisa o app quando tu dormiu e acordou.",
            action = "Permitir",
        ) { permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) }

        Step(
            n = 2, done = notifOk,
            title = "Notificações",
            why = "Só uma por dia, de manhã, pra lembrar do check-in. Nada de madrugada.",
            action = "Permitir",
        ) { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }

        Step(
            n = 3, done = batteryOk,
            title = "Bateria sem restrição",
            why = "A Samsung adormece apps que ela acha que não são usados, e aí os dados da noite se perdem. " +
                "Isso não faz o app gastar mais: ele continua sem rodar nada sozinho.",
            action = "Liberar",
        ) { requestBattery(ctx) }

        SonoCard {
            SectionTitle("Extra: lista \"Nunca suspender\"")
            Hint("Bateria → Limites de uso em segundo plano → Apps que nunca são suspensos → adiciona o Sono.")
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { openSamsungNeverSleep(ctx) }) { Text("Abrir configuração") }
        }

        SonoCard {
            SectionTitle("Pra funcionar melhor")
            Hint("• Deixa o celular na mesa de cabeceira ou na cama, não em outro cômodo.\n• Carregando ou não, tanto faz.\n• Os primeiros dados aparecem depois da primeira noite.")
        }

        Button(
            onClick = onDone,
            enabled = activityOk,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (activityOk) "Começar" else "Libera a permissão 1 pra começar") }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Step(n: Int, done: Boolean, title: String, why: String, action: String, onClick: () -> Unit) {
    SonoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$n. $title", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            if (done) Icon(Icons.Filled.CheckCircle, "feito", tint = Good)
        }
        Spacer(Modifier.height(6.dp))
        Hint(why)
        if (!done) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onClick) { Text(action) }
        }
    }
}
