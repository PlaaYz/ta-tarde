package dev.tatarde.sono.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.sono.MainViewModel
import dev.tatarde.sono.data.NightRow
import dev.tatarde.sono.ui.theme.Bad
import dev.tatarde.sono.ui.theme.Good
import dev.tatarde.sono.ui.theme.Lilac
import dev.tatarde.sono.ui.theme.Muted
import dev.tatarde.sono.ui.theme.Surface2

@Composable
fun HistoryScreen(vm: MainViewModel, modifier: Modifier) {
    val nights by vm.nights.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<NightRow?>(null) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Histórico", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (nights.isEmpty()) item { Hint("Ainda vazio. Depois da primeira noite aparece aqui.") }
        items(nights, key = { it.date.toString() }) { row -> NightItem(row) { editing = row } }
        item { Hint("Toca numa noite pra corrigir os horários.", Modifier.padding(top = 4.dp)) }
    }

    editing?.let { row ->
        EditNightDialogs(
            night = row.date,
            bed = localTimeOf(row.span.start),
            wake = localTimeOf(row.span.end),
            onDismiss = { editing = null },
            onSave = { s, e -> vm.editNight(row.date, s, e); editing = null },
        )
    }
}

@Composable
private fun NightItem(row: NightRow, onClick: () -> Unit) {
    val min = row.span.durationMin
    SonoCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayLabel(row.date), fontWeight = FontWeight.SemiBold)
                Text("${timeOf(row.span.start)} → ${timeOf(row.span.end)} · ${sourceLabel(row.span.source)}",
                    style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(duration(min), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                row.checkin?.let {
                    Text("nota ${it.rating}/5", style = MaterialTheme.typography.labelMedium,
                        color = if (it.rating >= 4) Good else if (it.rating <= 2) Bad else Muted)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // bar scaled to 10h; full color from 7h (the low end of what adults need)
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Surface2)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((min / 600f).coerceIn(0f, 1f))
                .clip(RoundedCornerShape(4.dp)).background(if (min >= 420) Lilac else Lilac.copy(alpha = 0.55f)))
        }
    }
}
