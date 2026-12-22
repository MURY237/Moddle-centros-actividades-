package com.asir.moodleactividades.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.CalendarioExamenes
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val TITULO_MES = DateTimeFormatter.ofPattern("LLLL yyyy", ESPANOL)
internal val INICIALES_DIAS = listOf("L", "M", "X", "J", "V", "S", "D")

/** Una cosa de un día. Los exámenes van en cuadrado: el color solo no basta para distinguirlos. */
@Immutable
data class Marca(val color: Color, val examen: Boolean = false)

/** Lo que hay un día, y cómo se lee en voz alta. */
@Immutable
data class MarcasDia(val marcas: List<Marca>, val texto: String)

/**
 * Un mes en rejilla, de lunes a domingo. Los días con algo llevan un punto debajo por cada
 * cosa, hasta tres; hoy va rodeado y el día elegido, relleno. Tocar un día lo elige y tocarlo
 * otra vez lo suelta, para volver a la lista entera.
 */
@Composable
fun CalendarioMes(
    mes: YearMonth,
    marcas: Map<LocalDate, MarcasDia>,
    hoy: LocalDate,
    seleccionado: LocalDate?,
    alCambiarMes: (YearMonth) -> Unit,
    alElegirDia: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    Tarjeta(modifier = modifier, relleno = PaddingValues(Espacio.s)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { alCambiarMes(mes.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                }
                Text(
                    text = mes.format(TITULO_MES).replaceFirstChar { it.uppercase(ESPANOL) },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { alCambiarMes(YearMonth.from(hoy)) },
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = { alCambiarMes(mes.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
                INICIALES_DIAS.forEach { inicial ->
                    Text(
                        text = inicial,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CalendarioExamenes.celdas(mes).chunked(7).forEach { semana ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    semana.forEach { dia ->
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (dia != null) {
                                Dia(
                                    dia = dia,
                                    marcas = marcas[dia],
                                    esHoy = dia == hoy,
                                    elegido = dia == seleccionado,
                                    alPulsar = { alElegirDia(if (dia == seleccionado) null else dia) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dia(dia: LocalDate, marcas: MarcasDia?, esHoy: Boolean, elegido: Boolean, alPulsar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    val nombre = listOfNotNull(
        dia.dayOfWeek.getDisplayName(TextStyle.FULL, ESPANOL) + " " + dia.dayOfMonth,
        marcas?.texto
    ).joinToString(", ")

    // Ocupa la celda entera, que es cuadrada: ajustada al texto, el círculo salía ovalado.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(3.dp)
            .clip(CircleShape)
            .then(if (elegido) Modifier.background(colores.primary) else Modifier)
            .then(if (esHoy && !elegido) Modifier.border(1.5.dp, colores.primary, CircleShape) else Modifier)
            .clickable(onClick = alPulsar)
            .semantics { contentDescription = nombre }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = dia.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (marcas != null || esHoy) FontWeight.SemiBold else FontWeight.Normal,
            color = if (elegido) colores.onPrimary else colores.onSurface
        )
        PuntosDia(marcas, if (elegido) colores.onPrimary else null, Modifier.padding(top = 1.dp))
    }
}

/** Los puntos de un día. Sin ninguno se reserva el hueco: si no, los números bailarían. */
@Composable
internal fun PuntosDia(marcas: MarcasDia?, unico: Color?, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = modifier) {
        val puntos = marcas?.marcas.orEmpty().take(MAX_PUNTOS)
        puntos.forEach { marca ->
            Box(modifier = Modifier.size(5.dp).background(unico ?: marca.color, if (marca.examen) RoundedCornerShape(1.dp) else CircleShape))
        }
        if (puntos.isEmpty()) Box(modifier = Modifier.size(5.dp))
    }
}

private const val MAX_PUNTOS = 3
