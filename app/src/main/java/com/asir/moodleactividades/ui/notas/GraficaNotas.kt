package com.asir.moodleactividades.ui.notas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.NotaSobreDiez
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.fechaCorta
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colores
import kotlin.math.abs
import kotlin.math.roundToInt

private val MARGEN_IZQUIERDO = 24.dp
private val MARGEN_DERECHO = 12.dp
private val MARGEN_VERTICAL = 12.dp

/**
 * Cómo van las notas de una asignatura, de la primera a la última y todas sobre 10. Tocando o
 * arrastrando se señala una, y arriba se lee cuál es. Las que Moodle oculta van huecas.
 *
 * Van a la misma distancia, y no según la fecha: tres exámenes en una semana de evaluación
 * saldrían unos encima de otros.
 */
@Composable
fun GraficaNotas(notas: List<NotaSobreDiez>, color: Color, modifier: Modifier = Modifier) {
    if (notas.size < 2) return
    var elegida by rememberSaveable(notas.size) { mutableIntStateOf(notas.lastIndex) }
    val actual = notas[elegida.coerceIn(notas.indices)]

    val superficie = MaterialTheme.colorScheme.surface
    val rejilla = MaterialTheme.colorScheme.outlineVariant
    val tinta = MaterialTheme.colorScheme.onSurfaceVariant
    val oculta = Tono.OCULTA.colores().contenido
    val letra = MaterialTheme.typography.labelSmall.copy(color = tinta)
    val medidor = rememberTextMeasurer()
    val lectura = "Evolución de ${notas.size} notas sobre 10: " +
        notas.joinToString(", ") { cifraCorta(it.valor) } + ". Aprobado a partir de 5."

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = actual.calificacion.nombre,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        actual.calificacion.fecha?.let(::fechaCorta),
                        "oculta en Moodle".takeIf { actual.calificacion.oculta }
                    ).joinToString(" · ").ifBlank { "Sin fecha" },
                    style = MaterialTheme.typography.bodySmall,
                    color = tinta
                )
            }
            Text(
                text = cifraCorta(actual.valor),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = Espacio.m)
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .padding(top = Espacio.s)
                .semantics { contentDescription = lectura }
                .pointerInput(notas) {
                    val cual = { x: Float ->
                        val izquierda = MARGEN_IZQUIERDO.toPx()
                        val ancho = size.width - izquierda - MARGEN_DERECHO.toPx()
                        ((x - izquierda) / ancho * notas.lastIndex).roundToInt().coerceIn(notas.indices)
                    }
                    detectTapGestures { elegida = cual(it.x) }
                }
                .pointerInput(notas) {
                    detectHorizontalDragGestures { cambio, _ ->
                        val izquierda = MARGEN_IZQUIERDO.toPx()
                        val ancho = size.width - izquierda - MARGEN_DERECHO.toPx()
                        elegida = ((cambio.position.x - izquierda) / ancho * notas.lastIndex).roundToInt().coerceIn(notas.indices)
                        cambio.consume()
                    }
                }
        ) {
            val izquierda = MARGEN_IZQUIERDO.toPx()
            val derecha = size.width - MARGEN_DERECHO.toPx()
            val arriba = MARGEN_VERTICAL.toPx()
            val abajo = size.height - MARGEN_VERTICAL.toPx()
            fun x(indice: Int) = izquierda + (derecha - izquierda) * indice / notas.lastIndex
            fun y(valor: Double) = (abajo - (abajo - arriba) * valor / 10).toFloat()

            listOf(0, 5, 10).forEach { marca ->
                val texto = medidor.measure(marca.toString(), letra)
                drawText(texto, topLeft = Offset(izquierda - texto.size.width - 8.dp.toPx(), y(marca.toDouble()) - texto.size.height / 2f))
                if (marca != 5) drawLine(rejilla, Offset(izquierda, y(marca.toDouble())), Offset(derecha, y(marca.toDouble())), 1.dp.toPx())
            }

            // La raya del aprobado, con su nombre en el lado donde estorbe menos a los puntos.
            drawLine(
                color = tinta,
                start = Offset(izquierda, y(5.0)),
                end = Offset(derecha, y(5.0)),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            )
            val nombre = medidor.measure("Aprobado", letra)
            val aLaDerecha = hueco(notas.takeLast(2)) >= hueco(notas.take(2))
            val debajo = (if (aLaDerecha) notas.takeLast(2) else notas.take(2)).any { it.valor in 5.0..7.5 }
            drawText(
                nombre,
                topLeft = Offset(
                    if (aLaDerecha) derecha - nombre.size.width else izquierda + 4.dp.toPx(),
                    if (debajo) y(5.0) + 3.dp.toPx() else y(5.0) - nombre.size.height - 3.dp.toPx()
                )
            )

            val indice = elegida.coerceIn(notas.indices)
            drawLine(rejilla, Offset(x(indice), arriba), Offset(x(indice), abajo), 1.dp.toPx())

            val trazo = Path().apply {
                notas.forEachIndexed { i, nota -> if (i == 0) moveTo(x(i), y(nota.valor)) else lineTo(x(i), y(nota.valor)) }
            }
            drawPath(trazo, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            notas.forEachIndexed { i, nota ->
                val centro = Offset(x(i), y(nota.valor))
                val radio = if (i == indice) 6.dp.toPx() else 4.dp.toPx()
                // Un aro del color del fondo separa cada punto de la línea que lo cruza.
                drawCircle(superficie, radio + 2.dp.toPx(), centro)
                if (nota.calificacion.oculta) {
                    drawCircle(oculta, radio - 1.dp.toPx(), centro, style = Stroke(2.dp.toPx()))
                } else {
                    drawCircle(color, radio, centro)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(start = MARGEN_IZQUIERDO, end = MARGEN_DERECHO)) {
            Text(text = notas.first().calificacion.fecha?.let(::fechaCorta).orEmpty(), style = letra, modifier = Modifier.weight(1f))
            Text(text = notas.last().calificacion.fecha?.let(::fechaCorta).orEmpty(), style = letra)
        }
    }
}

/** Cuánto se separan de la raya del 5 las notas de un extremo. */
private fun hueco(notas: List<NotaSobreDiez>): Double = notas.minOf { abs(it.valor - 5.5) }

/** Una media con un decimal dice lo mismo que con dos y se lee antes: «6,9». */
internal fun cifraCorta(valor: Double): String = Aprobado.cifra((valor * 10).roundToInt() / 10.0)
