package dev.tatarde.sono.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.sono.MainViewModel
import dev.tatarde.sono.data.CheckinEntity
import dev.tatarde.sono.data.NightRow
import dev.tatarde.sono.domain.Habit
import dev.tatarde.sono.ui.theme.Muted
import java.time.LocalDate
import java.time.LocalTime

private val RATING_WORDS = listOf("Péssimo", "Ruim", "Ok", "Bem", "Ótimo")

@Composable
fun TodayScreen(vm: MainViewModel, modifier: Modifier) {
    val nights by vm.nights.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()
    val samples by vm.lastNightSamples.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val last = nights.firstOrNull()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Tua noite", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        if (last == null) {
            SonoCard {
                SectionTitle("Nenhuma noite registrada ainda")
                Spacer(Modifier.height(6.dp))
                Hint("Deixa o celular perto da cama e dorme normal. Amanhã cedo a noite aparece aqui. " +
                    "Às vezes o Google demora umas horas pra mandar o resultado.")
                Spacer(Modifier.height(10.dp))
                ManualAdd(onSave = { s, e -> vm.editNight(today, s, e) }, night = today)
            }
        } else {
            LastNightCard(last, samples, onEdit = { s, e -> vm.editNight(last.date, s, e) })
            if (last.date != today && today !in nights.map { it.date }) {
                SonoCard {
                    Hint("A noite de hoje ainda não chegou. Se demorar, dá pra lançar na mão.")
                    Spacer(Modifier.height(8.dp))
                    ManualAdd(onSave = { s, e -> vm.editNight(today, s, e) }, night = today)
                }
            }
        }

        val existing = checkins[today.toString()]
        CheckinCard(today, existing, onSave = vm::saveCheckin)
    }
}

@Composable
private fun LastNightCard(
    row: NightRow,
    samples: List<dev.tatarde.sono.domain.ClassifySample>,
    onEdit: (Long, Long) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    SonoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayLabel(row.date), color = Muted, style = MaterialTheme.typography.labelLarge)
                Text(duration(row.span.durationMin), style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold)
            }
            AssistChip(onClick = {}, label = { Text(sourceLabel(row.span.source)) })
            IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, "editar horários") }
        }
        Text("Dormiu ${timeOf(row.span.start)}  ·  Acordou ${timeOf(row.span.end)}",
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(14.dp))
        NightChart(row.span, samples)
    }
    if (editing) {
        EditNightDialogs(
            night = row.date,
            bed = localTimeOf(row.span.start),
            wake = localTimeOf(row.span.end),
            onDismiss = { editing = false },
            onSave = { s, e -> onEdit(s, e); editing = false },
        )
    }
}

@Composable
private fun ManualAdd(night: LocalDate, onSave: (Long, Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) { Text("Lançar horários na mão") }
    if (open) EditNightDialogs(night, LocalTime.of(23, 0), LocalTime.of(7, 0), { open = false }) { s, e ->
        onSave(s, e); open = false
    }
}

/** Two time pickers in a row: bedtime, then wake time. */
@Composable
fun EditNightDialogs(
    night: LocalDate,
    bed: LocalTime,
    wake: LocalTime,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit,
) {
    var pickedBed by remember { mutableStateOf<LocalTime?>(null) }
    if (pickedBed == null) {
        TimeDialog("Que horas dormiu?", bed, onDismiss) { pickedBed = it }
    } else {
        TimeDialog("Que horas acordou?", wake, onDismiss) { w ->
            val (s, e) = nightTimes(night, pickedBed!!, w)
            onSave(s, e)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckinCard(date: LocalDate, existing: CheckinEntity?, onSave: (CheckinEntity) -> Unit) {
    var editing by rememberSaveable(existing) { mutableStateOf(existing == null) }

    SonoCard {
        if (!editing && existing != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionTitle("Check-in feito")
                    Hint("Acordou: ${RATING_WORDS[existing.rating - 1].lowercase()} (${existing.rating}/5)")
                }
                TextButton(onClick = { editing = true }) { Text("Mudar") }
            }
            return@SonoCard
        }

        var rating by rememberSaveable { mutableStateOf(existing?.rating ?: 0) }
        var caffeine by rememberSaveable { mutableStateOf(existing?.caffeine ?: false) }
        var alcohol by rememberSaveable { mutableStateOf(existing?.alcohol ?: false) }
        var screen by rememberSaveable { mutableStateOf(existing?.screen ?: false) }
        var exercise by rememberSaveable { mutableStateOf(existing?.exercise ?: false) }
        var nap by rememberSaveable { mutableStateOf(existing?.nap ?: false) }
        var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }

        SectionTitle("Como tu acordou?")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            (1..5).forEach { r ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val sel = rating == r
                    Button(
                        onClick = { rating = r },
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        colors = if (sel) androidx.compose.material3.ButtonDefaults.buttonColors()
                        else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(),
                    ) { Text("$r", style = MaterialTheme.typography.titleLarge) }
                    Text(RATING_WORDS[r - 1], style = MaterialTheme.typography.labelSmall, color = Muted)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("Ontem teve...")
        Hint("Toca no que aconteceu. O que ficar apagado conta como não.")
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(caffeine, { caffeine = !caffeine }, { Text(Habit.CAFFEINE.label) })
            FilterChip(alcohol, { alcohol = !alcohol }, { Text(Habit.ALCOHOL.label) })
            FilterChip(screen, { screen = !screen }, { Text(Habit.SCREEN.label) })
            FilterChip(exercise, { exercise = !exercise }, { Text(Habit.EXERCISE.label) })
            FilterChip(nap, { nap = !nap }, { Text(Habit.NAP.label) })
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = note, onValueChange = { note = it.take(280) },
            label = { Text("Algo mais? (opcional)") },
            modifier = Modifier.fillMaxWidth(), maxLines = 3,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSave(CheckinEntity(date.toString(), rating, caffeine, alcohol, screen, exercise, nap, note.trim()))
                editing = false
            },
            enabled = rating > 0,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text(if (rating > 0) "Salvar" else "Escolhe uma nota") }
    }
}
