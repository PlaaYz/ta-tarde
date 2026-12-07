package dev.tatarde.sono.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.sono.MainViewModel
import dev.tatarde.sono.data.Repository
import dev.tatarde.sono.ui.theme.Bad
import java.time.LocalTime

@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier, onPermissions: () -> Unit) {
    val ctx = LocalContext.current
    val time by vm.checkinTime.collectAsStateWithLifecycle()
    var pickTime by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        SonoCard {
            SectionTitle("Lembrete do check-in")
            Hint("Uma notificação por dia, só se tu ainda não fez o check-in. Nunca de madrugada.")
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { pickTime = true }) { Text("%02d:%02d".format(time.first, time.second)) }
        }

        SonoCard {
            SectionTitle("Permissões e bateria")
            Hint("Se as noites pararem de aparecer, quase sempre é a Samsung que adormeceu o app.")
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onPermissions) { Text("Revisar permissões") }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { openSamsungNeverSleep(ctx) }) { Text("Lista \"Nunca suspender\"") }
        }

        SonoCard {
            SectionTitle("Como funciona")
            Hint("O Google Play Services detecta o sono pelo movimento e pela luz que o celular sente, e de tempos em tempos manda o resultado pro app. " +
                "O app não roda nada sozinho de noite. Tudo fica só no teu celular, sem internet e sem conta. " +
                "Leituras detalhadas ficam guardadas por ${Repository.RETENTION_DAYS} dias. Noites e check-ins ficam pra sempre.")
        }

        SonoCard {
            SectionTitle("Aviso")
            Hint("Isso não é um aparelho médico. Ronco alto, acordar sem ar ou muito sono de dia pedem consulta.")
        }

        SonoCard {
            SectionTitle("Apagar tudo")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmWipe = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Bad)) { Text("Apagar todos os dados") }
        }
    }

    if (pickTime) {
        TimeDialog("Horário do lembrete", LocalTime.of(time.first, time.second), { pickTime = false }) {
            // the morning check-in must not fire during the night
            val t = if (it.hour < 5) LocalTime.of(5, 0) else if (it.hour >= 14) LocalTime.of(13, 0) else it
            vm.setCheckinTime(t.hour, t.minute)
            pickTime = false
        }
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Apagar tudo?") },
            text = { Text("Noites, check-ins e leituras somem. Não tem como desfazer.") },
            confirmButton = { TextButton(onClick = { vm.wipe(); confirmWipe = false }) { Text("Apagar", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancelar") } },
        )
    }
}
