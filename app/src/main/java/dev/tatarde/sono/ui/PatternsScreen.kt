package dev.tatarde.sono.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.sono.MainViewModel
import dev.tatarde.sono.domain.HabitEffect
import dev.tatarde.sono.domain.Insights
import dev.tatarde.sono.ui.theme.Bad
import dev.tatarde.sono.ui.theme.Good
import kotlin.math.abs

@Composable
fun PatternsScreen(vm: MainViewModel, modifier: Modifier) {
    val nights by vm.nights.collectAsStateWithLifecycle()
    val p by vm.patterns.collectAsStateWithLifecycle()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Padrões", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        val pat = p
        if (pat == null) {
            val left = Insights.MIN_NIGHTS - nights.size
            SonoCard {
                SectionTitle("Faltam $left ${if (left == 1) "noite" else "noites"}")
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { nights.size / Insights.MIN_NIGHTS.toFloat() })
                Spacer(Modifier.height(8.dp))
                Hint("Com uma semana de dados já dá pra ver tua média e o quanto teu horário varia. " +
                    "Fazer o check-in todo dia é o que libera a comparação dos hábitos.")
            }
            return@Column
        }

        SonoCard {
            SectionTitle("Quanto tu dorme")
            Text(duration(pat.avgDurationMin), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Hint(
                when {
                    pat.avgDurationMin < 360 -> "Em média por noite, nas últimas ${pat.nights}. Bem abaixo das 7h que adulto precisa."
                    pat.avgDurationMin < 420 -> "Em média por noite, nas últimas ${pat.nights}. Um pouco abaixo das 7h recomendadas."
                    else -> "Em média por noite, nas últimas ${pat.nights}. Dentro do recomendado (7–9h)."
                },
            )
        }

        SonoCard {
            SectionTitle("Regularidade")
            Text("± ${duration(pat.bedtimeSpreadMin)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Hint(
                if (pat.bedtimeSpreadMin > 60)
                    "É o quanto teu horário de dormir muda de um dia pro outro. Acima de 1h já atrapalha o relógio do corpo. " +
                        "Deitar e acordar sempre na mesma hora, inclusive no fim de semana, costuma ser o que mais ajuda."
                else "É o quanto teu horário de dormir muda de um dia pro outro. Tá regular, bom sinal.",
            )
        }

        SonoCard {
            SectionTitle("O que mexe com teu sono")
            Spacer(Modifier.height(6.dp))
            if (pat.effects.isEmpty()) {
                Hint("Ainda não dá pra comparar. Cada hábito precisa de pelo menos ${Insights.MIN_SIDE} noites com ele e " +
                    "${Insights.MIN_SIDE} sem, todas com check-in.")
            } else {
                pat.effects.forEach { EffectRow(it) }
                Spacer(Modifier.height(4.dp))
                Hint("Isso mostra o que acontece junto, não prova a causa. Mas se um hábito aparece sempre nas noites ruins, vale testar cortar por uma semana.")
            }
        }

        SonoCard {
            SectionTitle("Quando procurar médico")
            Hint("Ronco alto, acordar engasgado ou sem ar, ou muito sono durante o dia mesmo dormindo bastante podem ser apneia. Isso o app não detecta, então vale consultar.")
        }
    }
}

@Composable
private fun EffectRow(e: HabitEffect) {
    val diff = e.withAvg - e.withoutAvg
    val color = when {
        diff <= -0.5 -> Bad
        diff >= 0.5 -> Good
        else -> MaterialTheme.colorScheme.onSurface
    }
    val verdict = when {
        abs(diff) < 0.5 -> "quase não muda nada"
        diff < 0 -> "tu acorda pior"
        else -> "tu acorda melhor"
    }
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(e.habit.label, fontWeight = FontWeight.SemiBold)
        Text("Com: nota ${decimal(e.withAvg)} (${e.withN} noites) · Sem: ${decimal(e.withoutAvg)} (${e.withoutN})",
            style = MaterialTheme.typography.bodyMedium)
        Text(verdict, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
