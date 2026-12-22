package com.asir.moodleactividades.ui.notas

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.EstadisticasNotas
import com.asir.moodleactividades.domain.FiltroNotas
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.OrigenVeredicto
import com.asir.moodleactividades.domain.Veredicto
import com.asir.moodleactividades.ui.componentes.AvisoSinActualizar
import com.asir.moodleactividades.ui.componentes.BotonActualizar
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.Cargando
import com.asir.moodleactividades.ui.componentes.ChipAsignatura
import com.asir.moodleactividades.ui.componentes.ChipFiltro
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.EntreFiltros
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.FranjaResumen
import com.asir.moodleactividades.ui.componentes.Metrica
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.esEnlaceWeb
import com.asir.moodleactividades.ui.fechaCorta
import com.asir.moodleactividades.ui.formatearFecha
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colores

/** Lo que la pantalla de notas puede pedir; separado para poder pintarla sin ViewModel. */
data class AccionesNotas(
    val refrescar: () -> Unit = {},
    val cambiarFiltro: (FiltroNotas) -> Unit = {},
    val cambiarAsignatura: (String?) -> Unit = {},
    /** Volver del detalle de una asignatura a donde se abrió: esta pantalla u otra. */
    val cerrarAsignatura: () -> Unit = {},
    val abrirDetalle: (Calificacion) -> Unit = {},
    val diagnosticar: () -> Unit = {}
)

@Composable
fun NotasScreen(
    viewModel: NotasViewModel,
    modifier: Modifier = Modifier,
    /** Si la asignatura se ha abierto desde otra pantalla, cómo volver a ella. */
    alVolver: (() -> Unit)? = null,
    lista: LazyListState = rememberLazyListState()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    NotasContenido(
        estado = estado,
        acciones = AccionesNotas(
            refrescar = viewModel::refrescar,
            cambiarFiltro = viewModel::cambiarFiltro,
            cambiarAsignatura = viewModel::cambiarAsignatura,
            cerrarAsignatura = {
                viewModel.cambiarAsignatura(null)
                alVolver?.invoke()
            },
            abrirDetalle = viewModel::abrirDetalle,
            diagnosticar = viewModel::diagnosticarExamenes
        ),
        lista = lista,
        modifier = modifier
    )

    estado.diagnostico?.let { texto ->
        DialogoDiagnostico(texto = texto, alCerrar = viewModel::cerrarDiagnostico)
    }
}

/** La ficha de la nota abierta, que se puede abrir desde cualquier pantalla. */
@Composable
fun FichaNota(viewModel: NotasViewModel) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    estado.detalle?.let { calificacion ->
        HojaDetalleNota(
            calificacion = calificacion,
            ajuste = estado.ajustes[calificacion.clave],
            veredicto = estado.veredicto(calificacion),
            alAjustar = { viewModel.ajustar(calificacion, it) },
            alCerrar = viewModel::cerrarDetalle,
            alAbrirEnMoodle = {
                calificacion.url?.takeIf { esEnlaceWeb(it) }?.let { enlace ->
                    runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, enlace.toUri())) }
                }
            }
        )
    }
}

/** El diagnóstico de exámenes tipo test, seleccionable y copiable para mandarlo. */
@Composable
private fun DialogoDiagnostico(texto: String, alCerrar: () -> Unit) {
    val portapapeles = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Notas ocultas y exámenes") },
        text = {
            SelectionContainer {
                Text(
                    text = texto,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { portapapeles.setText(AnnotatedString(texto)) }) { Text("Copiar") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotasContenido(
    estado: NotasUiState,
    acciones: AccionesNotas,
    modifier: Modifier = Modifier,
    lista: LazyListState = rememberLazyListState()
) {
    val curso = estado.asignatura?.let { nombre -> estado.todos.firstOrNull { it.curso == nombre } }
    // La asignatura abierta empieza arriba, y al cerrarla la lista sigue por donde iba.
    val listaDelCurso = rememberSaveable(curso?.curso, saver = LazyListState.Saver) { LazyListState() }

    Column(modifier = modifier.fillMaxSize()) {
        if (curso != null) {
            BackHandler(onBack = acciones.cerrarAsignatura)
            CabeceraPantalla(titulo = curso.curso, alVolver = acciones.cerrarAsignatura, tituloLargo = true) {
                BotonActualizar(estado.cargando, acciones.refrescar)
            }
        } else {
            CabeceraPantalla(
                titulo = "Notas",
                subtitulo = if (estado.totalEvaluables == 0) {
                    "Calificaciones de tus asignaturas"
                } else {
                    "${estado.totalCalificadas} de ${estado.totalEvaluables} calificadas"
                }
            ) { BotonActualizar(estado.cargando, acciones.refrescar) }
        }

        if (estado.todos.isNotEmpty()) Filtros(estado, acciones)

        // Tirar de la lista hacia abajo recarga, como en cualquier app.
        PullToRefreshBox(
            isRefreshing = estado.cargando && estado.todos.isNotEmpty(),
            onRefresh = acciones.refrescar,
            modifier = Modifier.fillMaxSize()
        ) {
            if (estado.cargando && estado.todos.isEmpty()) {
                Cargando()
                return@PullToRefreshBox
            }
            LazyColumn(
                state = if (curso != null) listaDelCurso else lista,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, top = Espacio.s, bottom = Espacio.xl),
                verticalArrangement = Arrangement.spacedBy(Espacio.s)
            ) {
                if (estado.mostrandoDatosAntiguos) {
                    item(key = "sin-conexion") { AvisoSinActualizar(estado.error.orEmpty(), acciones.refrescar) }
                }
                when {
                    estado.todos.isEmpty() -> item(key = "vacio") { SinNotas(estado, acciones) }
                    curso != null -> unaAsignatura(curso, estado, acciones)
                    estado.filtro == FiltroNotas.TODAS -> resumenDeTodas(estado, acciones)
                    else -> porAsignatura(estado, acciones)
                }
                item(key = "diagnostico") {
                    TextButton(
                        onClick = acciones.diagnosticar,
                        enabled = !estado.diagnosticando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (estado.diagnosticando) "Comprobando…" else "¿Falta alguna nota oculta o examen? Comprobar",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SinNotas(estado: NotasUiState, acciones: AccionesNotas) {
    if (estado.error != null) {
        EstadoVacio(Icons.Default.CloudOff, "No se pudieron cargar las notas", estado.error) {
            Button(onClick = acciones.refrescar, enabled = !estado.cargando) { Text("Reintentar") }
        }
    } else {
        EstadoVacio(
            Icons.Default.Grade, "Todavía sin notas",
            "Cuando tus asignaturas tengan actividades evaluables aparecerán aquí."
        )
    }
}

/** De un vistazo: cómo se va, lo último que ha llegado y cada asignatura en una línea. */
private fun LazyListScope.resumenDeTodas(estado: NotasUiState, acciones: AccionesNotas) {
    item(key = "resumen") { Resumen(estado) }

    val ultimas = EstadisticasNotas.ultimas(estado.todos, ULTIMAS)
    if (ultimas.isNotEmpty()) {
        item(key = "ultimas") {
            TituloSeccion("Últimas notas")
            Tarjeta(relleno = PaddingValues(0.dp)) {
                ultimas.forEachIndexed { indice, calificacion ->
                    if (indice > 0) DivisorFila()
                    FilaUltima(calificacion, estado.veredicto(calificacion)) { acciones.abrirDetalle(calificacion) }
                }
            }
        }
    }

    item(key = "titulo-asignaturas") { TituloSeccion("Por asignatura", extra = estado.todos.size.toString()) }
    // Dos matrículas pueden resolverse al mismo nombre de curso: la posición entra en la clave
    // para que no se repita.
    itemsIndexed(estado.todos, key = { indice, curso -> "curso-$indice-${curso.curso}" }) { _, curso ->
        TarjetaAsignatura(curso, estado) { acciones.cambiarAsignatura(curso.curso) }
    }
}

private fun LazyListScope.unaAsignatura(curso: NotasDeCurso, estado: NotasUiState, acciones: AccionesNotas) {
    if (estado.filtro == FiltroNotas.TODAS) {
        item(key = "numeros") {
            NumerosDeAsignatura(
                curso = curso,
                datos = remember(curso, estado.ajustes) { EstadisticasNotas.de(curso, estado.ajustes) },
                veredictoTotal = curso.total?.let(estado::veredicto)
            )
        }
    }
    val visibles = estado.cursos.firstOrNull { it.curso == curso.curso }?.calificaciones.orEmpty()
    item(key = "notas") {
        if (estado.filtro == FiltroNotas.TODAS) TituloSeccion("Notas", extra = visibles.size.toString())
        if (visibles.isEmpty()) {
            EstadoVacio(
                Icons.Default.Grade, "Nada que enseñar",
                if (curso.calificaciones.isEmpty()) "Todavía sin actividades evaluables." else "Ninguna nota encaja con este filtro."
            )
        } else {
            Calificaciones(visibles, estado, acciones)
        }
    }
}

/** Con un filtro puesto se busca algo suelto: salen todas a la vista, con su asignatura. */
private fun LazyListScope.porAsignatura(estado: NotasUiState, acciones: AccionesNotas) {
    if (estado.cursos.isEmpty()) {
        item(key = "sin-resultados") {
            EstadoVacio(Icons.Default.Grade, "Sin resultados", "Ninguna calificación encaja con este filtro.")
        }
    }
    itemsIndexed(estado.cursos, key = { indice, curso -> "filtrado-$indice-${curso.curso}" }) { _, curso ->
        TituloSeccion(curso.curso, extra = curso.calificaciones.size.toString())
        Calificaciones(curso.calificaciones, estado, acciones)
    }
}

@Composable
private fun Calificaciones(calificaciones: List<Calificacion>, estado: NotasUiState, acciones: AccionesNotas) {
    Tarjeta(relleno = PaddingValues(0.dp)) {
        calificaciones.forEachIndexed { indice, calificacion ->
            if (indice > 0) DivisorFila()
            FilaCalificacion(calificacion, estado.veredicto(calificacion)) { acciones.abrirDetalle(calificacion) }
        }
    }
}

@Composable
private fun Resumen(estado: NotasUiState) {
    val calificaciones = estado.todos.flatMap { it.calificaciones }.filter { it.calificada }
    // Una nota oculta aún no cuenta como aprobada ni suspensa: Moodle no la ha publicado.
    val (ocultas, visibles) = calificaciones.partition { it.oculta }
    val veredictos = visibles.map { estado.veredicto(it).aprobada }

    FranjaResumen(
        listOfNotNull(
            Metrica(calificaciones.size.toString(), "Con nota", Tono.INFO),
            Metrica(veredictos.count { it == true }.toString(), "Aprobadas", Tono.EXITO),
            Metrica(veredictos.count { it == false }.toString(), "Suspensas", Tono.PELIGRO),
            Metrica(ocultas.size.toString(), "Ocultas", Tono.OCULTA).takeIf { ocultas.isNotEmpty() }
        )
    )
}

@Composable
private fun Filtros(estado: NotasUiState, acciones: AccionesNotas) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Espacio.lateral),
        horizontalArrangement = EntreFiltros
    ) {
        ChipAsignatura(estado.asignaturas, estado.asignatura, acciones.cambiarAsignatura)
        FiltroNotas.entries.forEach { filtro ->
            val cuantas = when (filtro) {
                FiltroNotas.TODAS -> 0
                FiltroNotas.CALIFICADAS -> estado.totalCalificadas
                FiltroNotas.SIN_CALIFICAR -> estado.totalEvaluables - estado.totalCalificadas
            }
            ChipFiltro(
                texto = when {
                    // Sin asignatura elegida lo que sale no es una lista, es el resumen.
                    filtro == FiltroNotas.TODAS -> if (estado.asignatura == null) "Resumen" else filtro.etiqueta
                    cuantas > 0 -> "${filtro.etiqueta} · $cuantas"
                    else -> filtro.etiqueta
                },
                elegido = estado.filtro == filtro,
                alPulsar = { acciones.cambiarFiltro(filtro) }
            )
        }
    }
}

/** Una asignatura en una línea: su media, cuántas notas lleva y el total de Moodle. */
@Composable
private fun TarjetaAsignatura(curso: NotasDeCurso, estado: NotasUiState, alPulsar: () -> Unit) {
    val media = remember(curso, estado.ajustes) { EstadisticasNotas.de(curso, estado.ajustes).media }
    Tarjeta(alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SiglasAsignatura(curso.curso, tamano = 44.dp)
            Column(modifier = Modifier.weight(1f).padding(horizontal = Espacio.m)) {
                Text(curso.curso, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (curso.calificaciones.isEmpty()) {
                        "Todavía sin actividades evaluables"
                    } else {
                        listOfNotNull(
                            media?.let { "Media " + cifraCorta(it) },
                            "${curso.calificadas} de ${curso.calificaciones.size} con nota"
                        ).joinToString(" · ")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val total = curso.total?.takeIf { it.calificada }
            if (total != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CasillaNota(total, estado.veredicto(total))
                    Text(
                        text = "Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FilaUltima(calificacion: Calificacion, veredicto: Veredicto, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = Espacio.m, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SiglasAsignatura(calificacion.curso, tamano = 40.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = Espacio.m)) {
            Text(calificacion.nombre, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = listOfNotNull(
                    calificacion.fecha?.let(::formatearFecha),
                    "oculta en Moodle".takeIf { calificacion.oculta }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CasillaNota(calificacion, veredicto)
    }
}

private const val ULTIMAS = 5

/** Tocarla abre su ficha: ahí se ve sobre cuánto es y se puede corregir el resultado. */
@Composable
private fun FilaCalificacion(calificacion: Calificacion, veredicto: Veredicto, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = calificacion.nombre,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalleDe(calificacion, veredicto),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CasillaNota(calificacion, veredicto, modifier = Modifier.padding(start = Espacio.m))
    }
}

@Composable
internal fun CasillaNota(calificacion: Calificacion, veredicto: Veredicto, modifier: Modifier = Modifier) {
    val colores = tonoDe(calificacion, veredicto).colores()
    val texto = calificacion.nota.ifBlank { if (calificacion.oculta) "Oculta" else "—" }
    Box(
        modifier = modifier
            .widthIn(min = 52.dp)
            .background(colores.contenedor, MaterialTheme.shapes.small)
            .padding(horizontal = Espacio.s, vertical = Espacio.xs + 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            // Una nota sobre 100 o un «Apto» no caben con el cuerpo grande.
            style = if (texto.length > 5) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            color = colores.contenido,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun detalleDe(calificacion: Calificacion, veredicto: Veredicto): String = buildString {
    if (calificacion.oculta) append("Oculta en Moodle · ")
    append(if (calificacion.calificada) calificacion.tipo.etiqueta else "Sin calificar")
    veredicto.notaMaxima?.let { maxima ->
        append(" · sobre ").append(Aprobado.cifra(maxima))
        // Que se vea cuándo el máximo es una suposición: es justo lo que hay que corregir.
        when (veredicto.origen) {
            OrigenVeredicto.SUPUESTO -> append(" (supuesto)")
            OrigenVeredicto.MAXIMA_PROPIA -> append(" (tuyo)")
            else -> Unit
        }
    }
    if (veredicto.origen == OrigenVeredicto.MANUAL) append(" · marcada a mano")
    if (calificacion.porcentaje.isNotBlank()) append(" · ").append(calificacion.porcentaje)
    calificacion.fecha?.let { append(" · ").append(fechaCorta(it)) }
}

/** Oculta en morado; cuando Moodle la publica, el color de aprobada o suspensa. */
internal fun tonoDe(calificacion: Calificacion, veredicto: Veredicto): Tono = when {
    calificacion.oculta -> Tono.OCULTA
    !calificacion.calificada -> Tono.NEUTRO
    else -> when (veredicto.aprobada) {
        true -> Tono.EXITO
        false -> Tono.PELIGRO
        null -> Tono.INFO
    }
}
