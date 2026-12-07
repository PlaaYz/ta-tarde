package dev.tatarde.sono.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.tatarde.sono.domain.ClassifySample
import dev.tatarde.sono.domain.NightAssembler
import dev.tatarde.sono.domain.NightSpan
import dev.tatarde.sono.ui.theme.Lilac
import dev.tatarde.sono.ui.theme.Muted
import dev.tatarde.sono.ui.theme.Surface2

/** Sleep confidence over the night; the shaded band is the night as stored. */
@Composable
fun NightChart(span: NightSpan, samples: List<ClassifySample>, modifier: Modifier = Modifier) {
    if (samples.size < 2) {
        Hint("Sem leituras detalhadas dessa noite ainda.", modifier)
        return
    }
    val from = minOf(samples.first().ts, span.start)
    val to = maxOf(samples.last().ts, span.end)
    val range = (to - from).coerceAtLeast(1).toFloat()

    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width
            val h = size.height
            fun x(ts: Long) = (ts - from) / range * w
            fun y(c: Int) = h - c / 100f * h

            drawRect(Surface2, Offset(x(span.start), 0f), Size(x(span.end) - x(span.start), h))

            val line = Path()
            val fill = Path()
            samples.forEachIndexed { i, s ->
                val p = Offset(x(s.ts), y(s.confidence))
                if (i == 0) { line.moveTo(p.x, p.y); fill.moveTo(p.x, h); fill.lineTo(p.x, p.y) }
                else { line.lineTo(p.x, p.y); fill.lineTo(p.x, p.y) }
            }
            fill.lineTo(x(samples.last().ts), h)
            fill.close()
            drawPath(fill, Brush.verticalGradient(listOf(Lilac.copy(alpha = 0.35f), Lilac.copy(alpha = 0f))))
            drawPath(line, Lilac, style = Stroke(width = 2.dp.toPx()))

            val ty = y(NightAssembler.ASLEEP_CONFIDENCE)
            drawLine(Muted.copy(alpha = 0.5f), Offset(0f, ty), Offset(w, ty), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(timeOf(from), style = MaterialTheme.typography.labelSmall, color = Muted)
            Spacer(Modifier.weight(1f))
            Text("quanto mais alto, mais certeza de que tu tava dormindo",
                style = MaterialTheme.typography.labelSmall, color = Muted)
            Spacer(Modifier.weight(1f))
            Text(timeOf(to), style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}
