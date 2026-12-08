package dev.tatarde.bateria.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.bateria.BateriaViewModel
import dev.tatarde.bateria.data.AppTotal
import dev.tatarde.bateria.data.Sampler
import dev.tatarde.bateria.domain.Drain
import dev.tatarde.bateria.domain.Interval
import dev.tatarde.common.AppCard
import dev.tatarde.common.Bad
import dev.tatarde.common.Good
import dev.tatarde.common.Hint
import dev.tatarde.common.Muted
import dev.tatarde.common.ScreenTitle
import dev.tatarde.common.SectionTitle
import dev.tatarde.common.Surface2
import dev.tatarde.common.minutes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val hm = DateTimeFormatter.ofPattern("HH:mm")
private fun time(ts: Long) = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(hm)
private fun pct(v: Double) = "%.1f%%".format(dev.tatarde.common.ptBR, v)
private fun mins(ms: Long) = minutes(ms / 60_000)

@Composable
fun AccessCard() {
    val ctx = LocalContext.current
    AppCard {
        SectionTitle("Falta uma liberação")
        Hint("Pra saber quais apps estavam ativos, o Bateria precisa do \"acesso ao uso\". Sem ele, só mede quanto a bateria caiu.")
        Spacer(Modifier.height(10.dp))
        Button(onClick = {
            val i = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            runCatching { ctx.startActivity(i) }.onFailure { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }) { Text("Liberar acesso ao uso") }
        Hint("Na lista, procura Bateria e liga a chave.", Modifier.padding(top = 6.dp))
    }
}

@Composable
fun NowScreen(vm: BateriaViewModel, modifier: Modifier) {
    val now by vm.now.collectAsStateWithLifecycle()
    val access by vm.hasAccess.collectAsStateWithLifecycle()
    val intervals by vm.intervals.collectAsStateWithLifecycle()
    val (nFrom, nTo) = remember(intervals) { vm.nightWindow() }
    val night = remember(intervals) { Drain.night(intervals, nFrom, nTo) }
    val rates = remember(intervals) { Drain.rates(intervals) }
    val nightApps by remember(nFrom, nTo) { vm.nightApps(nFrom, nTo) }.collectAsState(emptyList())

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("Bateria")
        if (!access) AccessCard()

        AppCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${now.level}%", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Hint(if (now.charging) "carregando" else "na bateria", Modifier.padding(bottom = 10.dp))
            }
            Spacer(Modifier.height(10.dp))
            LevelChart(intervals.filter { it.end > System.currentTimeMillis() - 86_400_000L })
        }

        AppCard {
            SectionTitle("Essa noite (0h–7h)")
            Spacer(Modifier.height(6.dp))
            when {
                night == null -> Hint("Ainda sem dados da noite. Amanhã de manhã aparece aqui.")
                night.hours < 0.5 && night.chargedMeanwhile -> Hint("Ficou carregando a noite toda, não dá pra medir.")
                else -> {
                    Text("−${night.drop}% em ${"%.1f".format(dev.tatarde.common.ptBR, night.hours)}h",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = if (night.hours > 0 && night.drop / night.hours > 2) Bad else Good)
                    Hint(
                        when {
                            night.hours <= 0 -> ""
                            night.drop / night.hours <= 1 -> "Normal. Celular parado costuma gastar até ~1% por hora."
                            night.drop / night.hours <= 2 -> "Um pouco alto pra celular parado."
                            else -> "Alto. Algo ficou trabalhando enquanto tu dormia."
                        } + if (night.chargedMeanwhile) " (parte da noite foi carregando e não conta)" else "",
                    )
                    val bg = nightApps.filter { it.bgOffMs > 60_000 }.sortedByDescending { it.bgOffMs }.take(5)
                    if (bg.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Ativos com a tela apagada:", fontWeight = FontWeight.SemiBold)
                        bg.forEach { a -> AppLine(vm, a.pkg, mins(a.bgOffMs)) }
                    } else if (access) {
                        Hint("Nenhum app ficou ativo de forma visível com a tela apagada.", Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        AppCard {
            SectionTitle("Ritmo de gasto")
            Spacer(Modifier.height(6.dp))
            Row {
                Column(Modifier.weight(1f)) {
                    Hint("Tela ligada")
                    Text(rates.screenOnPerHour?.let { "${pct(it)}/h" } ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Hint("Tela apagada")
                    Text(rates.screenOffPerHour?.let { "${pct(it)}/h" } ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            Hint("Média dos últimos 7 dias, sem contar o tempo carregando.", Modifier.padding(top = 6.dp))
        }

        AppCard {
            SectionTitle("Como funciona")
            Hint("A cada 30 min o app anota a bateria e quais apps estavam abertos ou rodando em segundo plano. É uma leitura rápida, sem gasto relevante. " +
                "O Android não deixa app comum ver o consumo exato de cada app, então isso mostra quem estava ativo quando a bateria caiu, não a conta exata. " +
                "Dados guardados por ${Sampler.RETENTION_DAYS} dias, só no teu celular.")
        }
    }
}

@Composable
private fun LevelChart(iv: List<Interval>) {
    if (iv.isEmpty()) { Hint("O gráfico aparece depois das primeiras leituras (até 30 min)."); return }
    val primary = MaterialTheme.colorScheme.primary
    val from = iv.first().start
    val to = iv.last().end
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val w = size.width
        val h = size.height
        fun x(t: Long) = (t - from).toFloat() / (to - from).coerceAtLeast(1) * w
        fun y(l: Int) = h - l / 100f * h
        listOf(25, 50, 75).forEach { drawLine(Surface2, Offset(0f, y(it)), Offset(w, y(it)), 1f) }
        iv.forEach { i ->
            drawLine(if (i.charging) Good else primary, Offset(x(i.start), y(i.levelStart)), Offset(x(i.end), y(i.levelEnd)),
                strokeWidth = 3.dp.toPx())
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text(time(from), style = MaterialTheme.typography.labelSmall, color = Muted)
        Spacer(Modifier.weight(1f))
        Text("verde = carregando", style = MaterialTheme.typography.labelSmall, color = Muted)
        Spacer(Modifier.weight(1f))
        Text(time(to), style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable
private fun AppIcon(vm: BateriaViewModel, pkg: String) {
    val info = remember(pkg) { vm.info(pkg) }
    val bmp = remember(pkg) { info.icon?.toBitmap(96, 96)?.asImageBitmap() }
    if (bmp != null) Image(bmp, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
    else Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Surface2))
}

@Composable
private fun AppLine(vm: BateriaViewModel, pkg: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(vm, pkg)
        Spacer(Modifier.width(10.dp))
        Text(vm.info(pkg).label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AppsScreen(vm: BateriaViewModel, modifier: Modifier) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val lastDay by vm.lastDay.collectAsStateWithLifecycle()
    val access by vm.hasAccess.collectAsStateWithLifecycle()
    val max = apps.maxOfOrNull { it.fgMs + it.bgMs }?.coerceAtLeast(1) ?: 1

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle("Apps") }
        if (!access) item { AccessCard() }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(lastDay, { vm.lastDay.value = true }, { Text("24 horas") })
                FilterChip(!lastDay, { vm.lastDay.value = false }, { Text("7 dias") })
            }
        }
        item { Hint("Tempo ativo por app. Segundo plano é quando ele roda escondido (música, GPS, sincronização). É o que mais pesa com a tela apagada.") }
        if (apps.isEmpty()) item { Hint("Sem dados ainda. As primeiras leituras saem em até 30 min.") }
        items(apps, key = { it.pkg }) { a -> AppRow(vm, a, max) }
    }
}

@Composable
private fun AppRow(vm: BateriaViewModel, a: AppTotal, max: Long) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(vm, a.pkg)
            Spacer(Modifier.width(10.dp))
            Text(vm.info(a.pkg).label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(mins(a.fgMs + a.bgMs), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Surface2)) {
            Row(Modifier.fillMaxHeight().fillMaxWidth((a.fgMs + a.bgMs).toFloat() / max)) {
                if (a.fgMs > 0) Box(Modifier.fillMaxHeight().weight(a.fgMs.toFloat()).background(MaterialTheme.colorScheme.primary))
                if (a.bgMs > 0) Box(Modifier.fillMaxHeight().weight(a.bgMs.toFloat()).background(Bad))
            }
        }
        Spacer(Modifier.height(6.dp))
        Hint(buildString {
            append("Na tela: ${mins(a.fgMs)}")
            if (a.bgMs > 0) append(" · Segundo plano: ${mins(a.bgMs)}")
            if (a.bgOffMs > 60_000) append(" (${mins(a.bgOffMs)} com a tela apagada)")
        })
    }
}
