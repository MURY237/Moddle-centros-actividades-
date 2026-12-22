package com.asir.moodleactividades.ui.actividades

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.DetalleEntrega
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.IntentoCuestionario
import com.asir.moodleactividades.domain.ListaTareas
import com.asir.moodleactividades.domain.TipoActividad
import com.asir.moodleactividades.ui.componentes.DescargaUi
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.FilaFichero
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TextoHtml
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.componentes.tono
import com.asir.moodleactividades.ui.formatearFecha
import com.asir.moodleactividades.ui.textoRelativo
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colores
import java.io.File

/** Lo que se puede hacer desde la ficha. Todo con valor por defecto, para las capturas. */
data class AccionesFicha(
    val descargar: (Adjunto) -> Unit = {},
    val abrirArchivo: (Adjunto, File) -> Unit = { _, _ -> },
    val compartirArchivo: (Adjunto, File) -> Unit = { _, _ -> },
    /** Un fichero enlazado dentro de un texto: se baja y se abre. */
    val abrirFichero: (Adjunto) -> Unit = {},
    val abrirEnMoodle: () -> Unit = {},
    val marcarEntregada: (Boolean) -> Unit = {},
    val alCalendario: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaDetalleActividad(
    actividad: Actividad,
    entrega: EntregaUi,
    descargas: Map<String, DescargaUi>,
    acciones: AccionesFicha,
    alCerrar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        DetalleActividadContenido(actividad, descargas, entrega, acciones)
    }
}

/** El contenido de la ficha, aparte de la hoja: así se puede capturar sin abrirla. */
@Composable
fun DetalleActividadContenido(
    actividad: Actividad,
    descargas: Map<String, DescargaUi>,
    entrega: EntregaUi = EntregaUi(),
    acciones: AccionesFicha = AccionesFicha(),
    ahora: Long = System.currentTimeMillis() / 1000
) {
    // La hoja no desplaza su contenido por sí sola: un enunciado largo con adjuntos se
    // saldría de la pantalla y el botón de Moodle quedaría fuera de alcance.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Espacio.xl)
            .padding(bottom = Espacio.xxl)
    ) {
        Cabecera(actividad, ahora)
        Fechas(actividad, ahora)

        // Lo del profesor va antes que el enunciado: si hay corrección, a eso se viene.
        entrega.detalle?.let { detalle ->
            Correccion(detalle, descargas, acciones)
            Entregado(detalle, descargas, acciones)
        }
        Intentos(entrega.intentos, actividad)
        if (entrega.cargando && entrega.detalle == null && entrega.intentos.isEmpty()) LeyendoEntrega()

        TituloEnHoja("Enunciado")
        if (actividad.descripcion.isBlank()) {
            Text(
                text = "Esta actividad no trae enunciado escrito en Moodle.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            TextoHtml(actividad.descripcion, alAbrirFichero = acciones.abrirFichero)
        }
        Ficheros("Documentos adjuntos", actividad.adjuntos, descargas, acciones)

        Botones(actividad, acciones, ahora)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cabecera(actividad: Actividad, ahora: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SiglasAsignatura(actividad.curso, tamano = 40.dp)
        Text(
            text = actividad.curso,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Espacio.m)
        )
    }
    Text(
        text = actividad.nombre,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = Espacio.m)
    )
    FlowRow(
        modifier = Modifier.padding(top = Espacio.m),
        horizontalArrangement = Arrangement.spacedBy(Espacio.s),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        when {
            actividad.marcadaEntregada -> EtiquetaEstado("Entregada a mano", Tono.EXITO)
            ListaTareas.admiteRetraso(actividad, ahora) -> EtiquetaEstado("Se admite con retraso", Tono.AVISO)
            else -> EtiquetaEstado(actividad.estado.etiqueta, actividad.estado.tono())
        }
        EtiquetaEstado(actividad.tipo.etiqueta, Tono.NEUTRO, conPunto = false)
        EtiquetaNota(actividad)
    }
}

/** Las fechas que cuentan, cada una con su nombre: el plazo solo es una de ellas. */
@Composable
private fun Fechas(actividad: Actividad, ahora: Long) {
    val filas = buildList {
        actividad.apertura?.takeIf { it > ahora }?.let { add("Se abre" to formatearFecha(it)) }
        val relativo = if (actividad.estado == EstadoActividad.ENTREGADA) "" else textoRelativo(actividad.fechaLimite, ahora)
        add(
            (if (actividad.tipo == TipoActividad.CUESTIONARIO) "Se cierra" else "Entrega") to
                listOf(formatearFecha(actividad.fechaLimite), relativo).filter { it.isNotBlank() }.joinToString(" · ")
        )
        if (actividad.prorroga != null) add("Prórroga" to "El profesor te ha ampliado el plazo")
        actividad.cierre?.let { cierre ->
            add("Con retraso" to (if (cierre > ahora) "Hasta el " else "Hasta el pasado ") + formatearFecha(cierre).minusculaInicial())
        }
        if (actividad.duracion > 0) add("Duración" to duracion(actividad.duracion))
        if (actividad.intentos > 0) add("Intentos" to if (actividad.intentos == 1) "Solo uno" else "Hasta ${actividad.intentos}")
    }
    Tarjeta(relleno = PaddingValues(0.dp), modifier = Modifier.padding(top = Espacio.l)) {
        filas.forEachIndexed { indice, (nombre, valor) ->
            if (indice > 0) DivisorFila()
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Espacio.m, vertical = 10.dp)) {
                Text(
                    text = nombre,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.34f)
                )
                Text(
                    text = valor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(0.66f)
                )
            }
        }
    }
}

internal fun duracion(segundos: Long): String {
    val minutos = (segundos / 60).coerceAtLeast(1)
    return when {
        minutos < 60 -> "$minutos min"
        minutos % 60 == 0L -> "${minutos / 60} h"
        else -> "${minutos / 60} h ${minutos % 60} min"
    }
}

// ---------------------------------------------------------------------- la entrega

@Composable
private fun LeyendoEntrega() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Espacio.l)) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text = "Leyendo tu entrega…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Espacio.s)
        )
    }
}

@Composable
private fun Correccion(detalle: DetalleEntrega, descargas: Map<String, DescargaUi>, acciones: AccionesFicha) {
    if (detalle.comentario.isBlank() && detalle.devueltos.isEmpty()) return
    TituloEnHoja("Corrección del profesor", detalle.corregida?.let { formatearFecha(it) })
    if (detalle.comentario.isNotBlank()) TextoHtml(detalle.comentario, alAbrirFichero = acciones.abrirFichero)
    if (detalle.devueltos.isNotEmpty()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Espacio.s),
            modifier = Modifier.padding(top = if (detalle.comentario.isBlank()) 0.dp else Espacio.m)
        ) { detalle.devueltos.forEach { Fichero(it, descargas, acciones) } }
    }
}

@Composable
private fun Entregado(detalle: DetalleEntrega, descargas: Map<String, DescargaUi>, acciones: AccionesFicha) {
    if (detalle.momento == null && detalle.ficheros.isEmpty() && detalle.texto.isBlank()) return
    TituloEnHoja("Tu entrega", if (detalle.intento > 1) "Intento ${detalle.intento}" else null)
    if (detalle.borrador) {
        Text(
            text = "Está guardada como borrador: falta enviarla desde Moodle.",
            style = MaterialTheme.typography.bodyMedium,
            color = Tono.AVISO.colores().contenido
        )
    }
    detalle.momento?.let { momento ->
        Text(
            text = (if (detalle.borrador) "Guardada: " else "Entregada: ") + formatearFecha(momento).minusculaInicial(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (detalle.texto.isNotBlank()) {
        TextoHtml(detalle.texto, alAbrirFichero = acciones.abrirFichero, modifier = Modifier.padding(top = Espacio.s))
    }
    if (detalle.ficheros.isNotEmpty()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Espacio.s),
            modifier = Modifier.padding(top = Espacio.s)
        ) { detalle.ficheros.forEach { Fichero(it, descargas, acciones) } }
    }
}

@Composable
private fun Intentos(intentos: List<IntentoCuestionario>, actividad: Actividad) {
    if (intentos.isEmpty()) return
    TituloEnHoja(
        "Tus intentos",
        if (actividad.intentos > 0) "${intentos.size} de ${actividad.intentos}" else intentos.size.toString()
    )
    Tarjeta(relleno = PaddingValues(0.dp)) {
        intentos.forEachIndexed { indice, intento ->
            if (indice > 0) DivisorFila()
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Espacio.m, vertical = 10.dp)) {
                Text("Intento ${intento.numero}", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = when {
                        !intento.terminado -> "Sin terminar · empezado el " + formatearFecha(intento.inicio).minusculaInicial()
                        else -> listOfNotNull(
                            formatearFecha(intento.fin),
                            intento.tardanza?.let { "tardaste " + duracion(it) }
                        ).joinToString(" · ")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (intento.terminado) MaterialTheme.colorScheme.onSurfaceVariant else Tono.AVISO.colores().contenido
                )
            }
        }
    }
}

@Composable
private fun Ficheros(titulo: String, adjuntos: List<Adjunto>, descargas: Map<String, DescargaUi>, acciones: AccionesFicha) {
    if (adjuntos.isEmpty()) return
    TituloEnHoja(titulo, adjuntos.size.toString())
    Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        adjuntos.forEach { Fichero(it, descargas, acciones) }
    }
}

@Composable
private fun Fichero(adjunto: Adjunto, descargas: Map<String, DescargaUi>, acciones: AccionesFicha) = FilaFichero(
    adjunto = adjunto,
    descarga = descargas[adjunto.url] ?: DescargaUi(),
    alDescargar = { acciones.descargar(adjunto) },
    alAbrir = { acciones.abrirArchivo(adjunto, it) },
    alCompartir = { acciones.compartirArchivo(adjunto, it) }
)

@Composable
private fun TituloEnHoja(texto: String, extra: String? = null) =
    TituloSeccion(texto = texto, extra = extra, fondo = MaterialTheme.colorScheme.surface)

// ---------------------------------------------------------------------- botones

/**
 * Un examen o una actividad sin nada que subir se queda en «No entregada» para siempre: aquí
 * se puede dar por entregada. Lo que ya consta como entregado en Moodle no se toca.
 */
@Composable
private fun Botones(actividad: Actividad, acciones: AccionesFicha, ahora: Long) {
    Spacer(Modifier.height(Espacio.xl))
    if (actividad.url != null) {
        Button(onClick = acciones.abrirEnMoodle, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            // Entregar se entrega en Moodle: que se vea que es ahí adonde lleva.
            Text(
                if (ListaTareas.porHacer(actividad, ahora) && actividad.tipo == TipoActividad.TAREA) "Entregar en Moodle" else "Abrir en Moodle",
                modifier = Modifier.padding(start = Espacio.s)
            )
        }
    }
    if (actividad.estado != EstadoActividad.ENTREGADA && (actividad.fechaLimite ?: 0) > ahora) {
        OutlinedButton(onClick = acciones.alCalendario, modifier = Modifier.fillMaxWidth().padding(top = Espacio.s)) {
            Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Añadir al calendario del móvil", modifier = Modifier.padding(start = Espacio.s))
        }
    }
    when {
        actividad.marcadaEntregada -> Row(
            modifier = Modifier.fillMaxWidth().padding(top = Espacio.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "La has marcado tú como entregada. En Moodle no cambia nada.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { acciones.marcarEntregada(false) }) { Text("Quitar marca") }
        }

        actividad.estado != EstadoActividad.ENTREGADA -> {
            OutlinedButton(
                onClick = { acciones.marcarEntregada(true) },
                modifier = Modifier.fillMaxWidth().padding(top = Espacio.s)
            ) {
                Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Marcar como entregada", modifier = Modifier.padding(start = Espacio.s))
            }
            Text(
                text = "Para exámenes o actividades sin nada que subir. Solo cambia en este móvil.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Espacio.xs)
            )
        }
    }
}

// ---------------------------------------------------------------------- la nota

/** «Nota 1,80 / 2»: sin el máximo, un 1,80 no dice nada. Si Moodle la oculta, se dice. */
internal fun textoNota(nota: String, maxima: Double?, oculta: Boolean = false): String =
    "Nota $nota" + maxima?.let { " / " + Aprobado.cifra(it) }.orEmpty() + if (oculta) " · oculta" else ""

/** En morado mientras Moodle la tenga oculta. */
internal fun tonoNota(actividad: Actividad): Tono = if (actividad.notaOculta) Tono.OCULTA else Tono.INFO

/** La nota, en morado si está oculta; «Nota oculta» si lo está y no se sabe cuál es. */
@Composable
internal fun EtiquetaNota(actividad: Actividad) {
    val nota = actividad.nota
    if (nota != null) {
        EtiquetaEstado(textoNota(nota, actividad.notaMaxima, actividad.notaOculta), tonoNota(actividad), conPunto = false)
    } else if (actividad.notaOculta) {
        EtiquetaEstado("Nota oculta", Tono.OCULTA, conPunto = false)
    }
}
