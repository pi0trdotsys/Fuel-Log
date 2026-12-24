package app.tankowanie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.AppLanguage
import app.tankowanie.tr
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

class Bar(val label: String, val value: Double, val text: String)

/** Słupki od zera, z wartością nad każdym, więc oś pionowa jest niepotrzebna. */
@Composable
fun BarChart(bars: List<Bar>, description: String) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val valueStyle = numbers(15.sp).copy(color = colors.onSurface)
    val labelStyle = TextStyle(fontSize = 13.sp, color = colors.onSurfaceVariant)
    val summary = "$description. " + bars.joinToString { "${it.label}: ${it.text}" }
    Canvas(Modifier.fillMaxWidth().height(168.dp).semantics { contentDescription = summary }) {
        val top = 24.sp.toPx()
        val bottom = size.height - 24.sp.toPx()
        val slot = size.width / bars.size
        val width = minOf(slot - 8.dp.toPx(), 28.dp.toPx())
        val max = bars.maxOf { it.value }.takeIf { it > 0 } ?: 1.0
        bars.forEachIndexed { i, bar ->
            val center = slot * (i + 0.5f)
            val height = ((bottom - top) * bar.value / max).toFloat()
            if (height > 0) {
                val radius = CornerRadius(minOf(4.dp.toPx(), height))
                val rect = Rect(center - width / 2, bottom - height, center + width / 2, bottom)
                drawPath(Path().apply { addRoundRect(RoundRect(rect, radius, radius)) }, colors.onSurface)
            }
            centered(measurer, bar.text, valueStyle, center, bottom - height - 20.sp.toPx())
            centered(measurer, bar.label, labelStyle, center, bottom + 5.dp.toPx())
        }
        drawLine(colors.outline, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
    }
}

private fun DrawScope.centered(measurer: TextMeasurer, text: String, style: TextStyle, x: Float, y: Float) {
    val layout = measurer.measure(text, style, maxLines = 1)
    val left = (x - layout.size.width / 2).coerceIn(0f, maxOf(0f, size.width - layout.size.width))
    drawText(layout, topLeft = Offset(left, y))
}

class Point(val date: LocalDate, val value: Double)

/** Linia średniej ceny, a na niej kropki z ceną zapłaconą przy każdym tankowaniu. */
@Composable
fun PriceChart(average: List<Point>, own: List<Point>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = numbers(14.sp).copy(color = colors.onSurfaceVariant)
    val from = average.first().date
    val span = ChronoUnit.DAYS.between(from, today).coerceAtLeast(1)
    val all = (average + own).map { it.value }
    // Zmiany cen są małe wobec samej ceny, więc oś nie zaczyna się od zera i ma podpisane linie.
    val step = listOf(0.1, 0.2, 0.5, 1.0, 2.0).first { (all.max() - all.min()) / it <= 4 || it == 2.0 }
    val low = floor(all.min() / step) * step
    val high = maxOf(ceil(all.max() / step) * step, low + step)
    val format = { v: Double -> "%.2f".format(AppLanguage.locale, v) }

    val summary = tr(
        "Średnia cena w Polsce od ${formatShort(from)}: teraz ${format(average.last().value)} zł za litr, " +
            "najniżej ${format(average.minOf { it.value })}, najwyżej ${format(average.maxOf { it.value })}.",
        "Average price in Poland since ${formatShort(from)}: now ${format(average.last().value)} zł per litre, " +
            "lowest ${format(average.minOf { it.value })}, highest ${format(average.maxOf { it.value })}.",
    )
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = summary }) {
        val left = measurer.measure(format(high), style).size.width + 10.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 10.sp.toPx()
        val bottom = size.height - 26.sp.toPx()
        fun x(date: LocalDate) = left + (right - left) * ChronoUnit.DAYS.between(from, date) / span
        fun y(value: Double) = (bottom - (bottom - top) * (value - low) / (high - low)).toFloat()

        for (i in 0..Math.round((high - low) / step).toInt()) {
            val value = low + i * step
            drawLine(colors.outlineVariant, Offset(left, y(value)), Offset(right, y(value)), 1.dp.toPx())
            val text = measurer.measure(format(value), style)
            drawText(text, topLeft = Offset(0f, y(value) - text.size.height / 2))
        }
        val line = Path()
        average.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p.date), y(p.value)) else line.lineTo(x(p.date), y(p.value)) }
        drawPath(line, colors.onSurface, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        own.forEach { p -> dot(Offset(x(p.date), y(p.value))) }

        drawText(measurer, formatShort(from), Offset(left, bottom + 8.dp.toPx()), style, size = Size.Unspecified)
        val end = measurer.measure(formatShort(today), style)
        drawText(end, topLeft = Offset(right - end.size.width, bottom + 8.dp.toPx()))
    }
    Row(
        Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(20.dp, 12.dp)) {
            drawLine(colors.onSurface, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx())
        }
        Text(tr("Średnia w Polsce", "Average in Poland"), fontSize = 14.sp, color = colors.onSurfaceVariant)
        if (own.isNotEmpty()) {
            Canvas(Modifier.padding(start = 12.dp).size(12.dp)) { dot(center) }
            Text(tr("Twoje tankowania", "Your refuels"), fontSize = 14.sp, color = colors.onSurfaceVariant)
        }
    }
}

private fun DrawScope.dot(at: Offset) {
    // Czarna obwódka, bo sam żółty jest na białym ledwo widoczny.
    drawCircle(SignInk, 6.dp.toPx(), at)
    drawCircle(SignYellow, 4.5.dp.toPx(), at)
}
