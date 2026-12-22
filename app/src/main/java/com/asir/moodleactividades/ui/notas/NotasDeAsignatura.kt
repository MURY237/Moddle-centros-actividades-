package com.asir.moodleactividades.ui.notas

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.EstadisticaCurso
import com.asir.moodleactividades.domain.EstadisticasNotas
import com.asir.moodleactividades.domain.NotaNecesaria
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.Veredicto
import com.asir.moodleactividades.ui.componentes.ChipFiltro
import com.asir.moodleactividades.ui.componentes.EntreFiltros
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.FranjaResumen
import com.asir.moodleactividades.ui.componentes.Metrica
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colorDeAsignatura
import com.asir.moodleactividades.ui.theme.colores

/** Los números de una asignatura: cómo va, cómo ha ido y qué hace falta para llegar. */
@Composable
internal fun NumerosDeAsignatura(
    curso: NotasDeCurso,
    datos: EstadisticaCurso,
    veredictoTotal: Veredicto?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        FranjaResumen(
            listOfNotNull(
                curso.total?.takeIf { it.calificada }?.let { total ->
                    Metrica(total.nota, "Total en Moodle", veredictoTotal?.let { tonoDe(total, it) } ?: Tono.NEUTRO)
                },
                datos.media?.let { Metrica(cifraCorta(it), "Media", if (it >= 5) Tono.EXITO else Tono.PELIGRO) },
                Metrica("${curso.calificadas}/${curso.calificaciones.size}", "Con nota")
            )
        )
        if (datos.media != null) {
            Text(
                text = "La media la calcula la app con todas las notas sobre 10 y el mismo peso" +
                    (if (datos.ocultas > 0) ", sin las ocultas" else "") + ". La que vale es la de Moodle.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Espacio.xs, vertical = Espacio.s)
            )
        }
        if (datos.notas.size >= 2) {
            TituloSeccion("Evolución")
            Tarjeta { GraficaNotas(datos.notas, colorDeAsignatura(curso.curso).contenido) }
        }
        if (datos.media != null) {
            TituloSeccion("¿Qué necesito?")
            Calculadora(datos, clave = curso.curso)
        }
    }
}

private val OBJETIVOS = listOf(5, 6, 7, 8, 9)

@Composable
private fun Calculadora(datos: EstadisticaCurso, clave: String) {
    var objetivo by rememberSaveable(clave) { mutableIntStateOf(5) }
    // Las que ya están puestas en Moodle son un buen principio, pero puede faltar alguna.
    var quedan by rememberSaveable(clave, datos.porCalificar) { mutableIntStateOf(datos.porCalificar.coerceIn(1, 30)) }

    Tarjeta {
        Text("Para terminar con un", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = EntreFiltros
        ) {
            OBJETIVOS.forEach { nota ->
                ChipFiltro(nota.toString(), elegido = objetivo == nota, alPulsar = { objetivo = nota })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Espacio.s)) {
            Text(
                text = "Notas que faltan por poner",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(onClick = { quedan-- }, enabled = quedan > 1) {
                Icon(Icons.Default.Remove, contentDescription = "Una menos")
            }
            Text(
                text = quedan.toString(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Espacio.m)
            )
            FilledTonalIconButton(onClick = { quedan++ }, enabled = quedan < 30) {
                Icon(Icons.Default.Add, contentDescription = "Una más")
            }
        }
        Resultado(EstadisticasNotas.necesaria(datos, objetivo.toDouble(), quedan), objetivo, quedan)
    }
}

@Composable
private fun Resultado(necesaria: NotaNecesaria, objetivo: Int, quedan: Int) {
    val enLasQueQuedan = if (quedan == 1) "en la que queda" else "de media en las $quedan que quedan"
    val (titulo, detalle, tono) = when (necesaria) {
        is NotaNecesaria.Hace -> Triple(
            "Un ${cifraCorta(redondeoArriba(necesaria.media))}",
            enLasQueQuedan.replaceFirstChar { it.uppercase() } + ".",
            if (necesaria.media <= 7) Tono.INFO else Tono.AVISO
        )
        NotaNecesaria.YaLoTienes -> Triple(
            "Ya lo tienes",
            "Llegas al $objetivo aunque saques un 0 ${if (quedan == 1) "en la que queda" else "en las $quedan que quedan"}.",
            Tono.EXITO
        )
        is NotaNecesaria.NoLlega -> Triple(
            "No llega",
            "Con un 10 ${if (quedan == 1) "en la que queda" else "en las $quedan que quedan"} te quedarías en un ${cifraCorta(necesaria.maxima)}.",
            Tono.PELIGRO
        )
        NotaNecesaria.SinCuenta -> return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Espacio.m),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(titulo, style = MaterialTheme.typography.headlineSmall, color = tono.colores().contenido)
        Text(detalle, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "Contando que todas valgan lo mismo. Si los exámenes pesan más, cambia.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Espacio.xs)
        )
    }
}

/** Un 6,04 no llega con un 6,0: la nota que hace falta se redondea siempre hacia arriba. */
internal fun redondeoArriba(valor: Double): Double = kotlin.math.ceil(valor * 10 - 1e-9) / 10
