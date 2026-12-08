package dev.tatarde.habitos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.common.AppCard
import dev.tatarde.common.Bad
import dev.tatarde.common.Hint
import dev.tatarde.common.Muted
import dev.tatarde.common.ScreenTitle
import dev.tatarde.common.SectionTitle
import dev.tatarde.common.Surface2
import dev.tatarde.common.TimeDialog
import dev.tatarde.common.Warm
import dev.tatarde.habitos.HabitUi
import dev.tatarde.habitos.HabitsViewModel
import dev.tatarde.habitos.domain.HabitType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")

private val PRESETS = listOf(
    "Dormir antes da meia-noite" to HabitType.BUILD,
    "Sem energético" to HabitType.QUIT,
    "Sem celular na cama" to HabitType.QUIT,
    "Beber 2L de água" to HabitType.BUILD,
    "Exercício" to HabitType.BUILD,
    "Sem refri" to HabitType.QUIT,
)

private fun dias(n: Int) = if (n == 1) "1 dia" else "$n dias"

@Composable
fun HomeScreen(vm: HabitsViewModel, onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        ScreenTitle("Hábitos")
                        val today = LocalDate.now()
                        Hint(today.dayOfWeek.getDisplayName(TextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() } +
                            ", ${today.dayOfMonth}/${"%02d".format(today.monthValue)}")
                    }
                    IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "ajustes") }
                }
            }
            if (habits.isEmpty()) item { EmptyState { name, type -> vm.add(name, type) } }
            items(habits, key = { it.id }) { h -> HabitCard(h, onToggle = { vm.toggle(h, LocalDate.now()) }, onOpen = { onOpen(h.id) }) }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Novo hábito") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (adding) AddDialog(onDismiss = { adding = false }) { n, t -> vm.add(n, t); adding = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyState(onAdd: (String, HabitType) -> Unit) {
    AppCard {
        SectionTitle("Começa com um ou dois")
        Hint("Toca pra adicionar. Melhor poucos que tu mantém do que dez que tu abandona.")
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PRESETS.forEach { (n, t) -> AssistChip(onClick = { onAdd(n, t) }, label = { Text(n) }) }
        }
    }
}

@Composable
private fun HabitCard(h: HabitUi, onToggle: () -> Unit, onOpen: () -> Unit) {
    var confirmSlip by remember { mutableStateOf(false) }
    AppCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(h.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val lit = h.streak.current > 0
                    Icon(Icons.Outlined.LocalFireDepartment, null, tint = if (lit) Warm else Muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (h.type == HabitType.BUILD) "${dias(h.streak.current)} seguidos" else "${dias(h.streak.current)} sem",
                        color = if (lit) Warm else Muted,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                WeekDots(h)
            }
            if (h.type == HabitType.BUILD) {
                val done = h.markedToday
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(if (done) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(2.dp, if (done) MaterialTheme.colorScheme.primary else Muted, CircleShape)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) { if (done) Icon(Icons.Filled.Check, "feito hoje", tint = MaterialTheme.colorScheme.onPrimary) }
            } else {
                if (h.markedToday) OutlinedButton(onClick = onToggle) { Text("Desfazer") }
                else OutlinedButton(onClick = { confirmSlip = true }) { Text("Recaí") }
            }
        }
    }
    if (confirmSlip) {
        AlertDialog(
            onDismissRequest = { confirmSlip = false },
            title = { Text("Recaiu hoje?") },
            text = { Text("A contagem volta pra zero. Teu recorde de ${dias(h.streak.best)} fica guardado.") },
            confirmButton = { TextButton(onClick = { onToggle(); confirmSlip = false }) { Text("Recaí", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmSlip = false }) { Text("Cancelar") } },
        )
    }
}

/** Last 7 days, oldest first. BUILD: filled = done. QUIT: red = slip. */
@Composable
private fun WeekDots(h: HabitUi) {
    val today = LocalDate.now()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (6 downTo 0).forEach { back ->
            val d = today.minusDays(back.toLong())
            val marked = d in h.marks
            val color = when {
                h.type == HabitType.BUILD && marked -> MaterialTheme.colorScheme.primary
                h.type == HabitType.QUIT && marked -> Bad
                h.type == HabitType.QUIT && !d.isBefore(h.start) -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> Surface2
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, ptBR), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

@Composable
private fun AddDialog(onDismiss: () -> Unit, onAdd: (String, HabitType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(HabitType.BUILD) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo hábito") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == HabitType.BUILD, { type = HabitType.BUILD }, { Text("Fazer todo dia") })
                    FilterChip(type == HabitType.QUIT, { type = HabitType.QUIT }, { Text("Largar") })
                }
                Spacer(Modifier.height(6.dp))
                Hint(if (type == HabitType.BUILD) "Tu marca cada dia que fez." else "Conta sozinho os dias sem. Tu só marca quando recair.")
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, type) }, enabled = name.isNotBlank()) { Text("Adicionar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "voltar") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DetailScreen(vm: HabitsViewModel, id: Long, onBack: () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val h = habits.firstOrNull { it.id == id }
    if (h == null) {
        // deleted or archived: leave after composition, not during it
        LaunchedEffect(id) { onBack() }
        return
    }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        TopBar(h.name, onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Agora", dias(h.streak.current), Modifier.weight(1f))
                Stat("Recorde", dias(h.streak.best), Modifier.weight(1f))
                Stat(if (h.type == HabitType.BUILD) "Total feito" else "Recaídas", "${h.streak.total}", Modifier.weight(1f))
            }
            AppCard {
                SectionTitle("Últimas 16 semanas")
                Hint(if (h.type == HabitType.BUILD) "Toca num dia pra marcar ou desmarcar." else "Vermelho = recaída. Toca num dia pra corrigir.")
                Spacer(Modifier.height(12.dp))
                Heatmap(h) { vm.toggle(h, it) }
            }
            AppCard {
                SectionTitle("Editar")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { renaming = true }) { Text("Renomear") }
                    OutlinedButton(onClick = { vm.archive(h); onBack() }) { Text("Arquivar") }
                    OutlinedButton(onClick = { deleting = true }) { Text("Apagar", color = Bad) }
                }
                Hint("Arquivar esconde e guarda o histórico. Apagar some com tudo.", Modifier.padding(top = 6.dp))
            }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(h.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Renomear") },
            text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(h, name); renaming = false }, enabled = name.isNotBlank()) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Apagar \"${h.name}\"?") },
            text = { Text("O histórico todo some. Não tem como desfazer.") },
            confirmButton = { TextButton(onClick = { vm.delete(h); deleting = false; onBack() }) { Text("Apagar", color = Bad) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    AppCard(modifier) {
        Hint(label)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

/** 16 columns (weeks) × 7 rows (Mon–Sun), current week on the right. */
@Composable
private fun Heatmap(h: HabitUi, onTap: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val thisMonday = today.with(DayOfWeek.MONDAY)
    val firstMonday = thisMonday.minusWeeks(15)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
        (0 until 16).forEach { w ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                (0 until 7).forEach { dIdx ->
                    val d = firstMonday.plusWeeks(w.toLong()).plusDays(dIdx.toLong())
                    val future = d.isAfter(today)
                    val marked = d in h.marks
                    val color = when {
                        future -> Color.Transparent
                        h.type == HabitType.BUILD && marked -> MaterialTheme.colorScheme.primary
                        h.type == HabitType.QUIT && marked -> Bad
                        h.type == HabitType.QUIT && !d.isBefore(h.start) -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else -> Surface2
                    }
                    Box(
                        Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(3.dp)).background(color)
                            .then(if (d == today) Modifier.border(1.dp, Color.White, RoundedCornerShape(3.dp)) else Modifier)
                            .clickable(enabled = !future) { onTap(d) },
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: HabitsViewModel, onBack: () -> Unit) {
    val time by vm.reminder.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("Ajustes", onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                SectionTitle("Lembrete")
                Hint("Uma notificação por dia, só se faltar marcar algum hábito de \"fazer todo dia\".")
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { picking = true }) { Text("%02d:%02d".format(time.first, time.second)) }
            }
            AppCard {
                SectionTitle("Como conta")
                Hint("Fazer todo dia: a sequência só quebra se tu passar um dia inteiro sem marcar. Hoje fica aberto até meia-noite.\n\n" +
                    "Largar: conta sozinho os dias desde a última recaída. Tu não precisa abrir o app pra contar.")
            }
        }
    }
    if (picking) TimeDialog("Horário do lembrete", LocalTime.of(time.first, time.second), { picking = false }) {
        vm.setReminder(it.hour, it.minute); picking = false
    }
}
