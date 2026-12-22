package com.asir.moodleactividades.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Contenidos
import com.asir.moodleactividades.domain.DiaAgenda
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.ExamenDeGrupo
import com.asir.moodleactividades.ui.cuando
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colorDeAsignatura
import com.asir.moodleactividades.ui.theme.colores

/** Las siglas de la asignatura en su color: se reconoce antes que un nombre de dos líneas. */
@Composable
fun SiglasAsignatura(nombre: String, modifier: Modifier = Modifier, tamano: Dp = 48.dp) {
    val colores = colorDeAsignatura(nombre)
    val siglas = Contenidos.siglas(nombre)
    Box(
        modifier = modifier
            .size(tamano)
            .clip(MaterialTheme.shapes.medium)
            .background(colores.contenedor)
            // El nombre entero va siempre al lado: que TalkBack no deletree las siglas.
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = siglas,
            // Del tamaño de la ficha y no del de la letra del móvil: «ASGBD» tiene que caber en
            // la pequeña, y con la letra grande se saldría hasta «PAR».
            fontSize = with(LocalDensity.current) { tamanoDeSiglas(siglas, tamano).toSp() },
            fontWeight = FontWeight.Bold,
            color = colores.contenido,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun tamanoDeSiglas(siglas: String, ficha: Dp): Dp = minOf(ficha * 0.3f, ficha * 1.3f / siglas.length.coerceAtLeast(1))

/** Una entrega en dos líneas: qué es, de qué asignatura y cuándo vence. */
@Composable
fun FilaEntrega(
    actividad: Actividad,
    ahora: Long,
    modifier: Modifier = Modifier,
    detalle: String = cuando(actividad.fechaLimite, ahora),
    alPulsar: () -> Unit
) {
    val hecha = actividad.estado == EstadoActividad.ENTREGADA
    FilaAgenda(
        titulo = actividad.nombre,
        detalle = detalle,
        urgente = !hecha && (actividad.fechaLimite ?: Long.MAX_VALUE) - ahora < UN_DIA,
        modifier = modifier,
        alPulsar = alPulsar,
        delante = { SiglasAsignatura(actividad.curso, tamano = 40.dp) },
        detras = if (hecha) {
            {
                Icon(
                    Icons.Default.TaskAlt,
                    contentDescription = "Entregada",
                    tint = Tono.EXITO.colores().contenido,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            null
        }
    )
}

/** [cuando] sobra si el día ya se está diciendo en otro sitio: entonces basta la hora. */
@Composable
fun FilaExamen(
    examen: ExamenDeGrupo,
    modifier: Modifier = Modifier,
    cuando: String? = examen.examen.horaLocal?.let { "A las %02d:%02d".format(it.hour, it.minute) },
    alPulsar: () -> Unit
) = FilaAgenda(
    titulo = "Examen de " + examen.examen.asignatura,
    detalle = listOfNotNull(cuando, examen.grupo, examen.examen.notas.takeIf { it.isNotBlank() }).joinToString(" · "),
    urgente = false,
    modifier = modifier,
    alPulsar = alPulsar,
    delante = { IconoTonal(Icons.Default.EditCalendar, Tono.PELIGRO) }
)

@Composable
private fun FilaAgenda(
    titulo: String,
    detalle: String,
    urgente: Boolean,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    delante: @Composable () -> Unit,
    detras: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        delante()
        Column(modifier = Modifier.weight(1f).padding(start = Espacio.m)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalle,
                style = MaterialTheme.typography.bodySmall,
                color = if (urgente) Tono.AVISO.colores().contenido else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        detras?.invoke()
    }
}

/** Los puntos de un día: rojo para los exámenes y el color de la asignatura para lo demás. */
@Composable
internal fun marcasDe(dia: DiaAgenda): MarcasDia? {
    if (dia.vacio) return null
    val examen = Tono.PELIGRO.colores().contenido
    val porHacer = dia.porHacer
    val puntos = dia.examenes.map { Marca(examen, examen = true) } + porHacer.map { Marca(colorDeAsignatura(it.curso).contenido) }
    return MarcasDia(
        // Con todo entregado queda un punto gris: algo había, pero no hay nada que hacer.
        marcas = puntos.ifEmpty { listOf(Marca(MaterialTheme.colorScheme.outline)) },
        texto = listOfNotNull(
            contar(dia.examenes, "un examen", "exámenes"),
            contar(porHacer, "una entrega", "entregas"),
            "todo entregado".takeIf { dia.examenes.isEmpty() && porHacer.isEmpty() }
        ).joinToString(" y ")
    )
}

private fun contar(cosas: List<Any>, una: String, varias: String): String? = when (cosas.size) {
    0 -> null
    1 -> una
    else -> "${cosas.size} $varias"
}

private const val UN_DIA = 24 * 3600L
