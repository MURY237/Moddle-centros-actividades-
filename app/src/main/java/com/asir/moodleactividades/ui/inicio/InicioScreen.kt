package com.asir.moodleactividades.ui.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Agenda
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.Cita
import com.asir.moodleactividades.domain.DiaAgenda
import com.asir.moodleactividades.domain.HorariosBus
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.ui.actualizacion.BannerActualizacion
import com.asir.moodleactividades.ui.avisos.FilaMovimiento
import com.asir.moodleactividades.ui.bus.LineaConSalida
import com.asir.moodleactividades.ui.componentes.AvisoSinActualizar
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.Cargando
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.FilaAjuste
import com.asir.moodleactividades.ui.componentes.FilaEntrega
import com.asir.moodleactividades.ui.componentes.FilaExamen
import com.asir.moodleactividades.ui.componentes.IconoTonal
import com.asir.moodleactividades.ui.componentes.PuntosDia
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.componentes.marcasDe
import com.asir.moodleactividades.ui.cuando
import com.asir.moodleactividades.ui.cuandoEsElDia
import com.asir.moodleactividades.ui.fechaDeHoy
import com.asir.moodleactividades.ui.notas.tonoDe
import com.asir.moodleactividades.ui.theme.LocalTemaOscuro
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colores
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Adónde se puede ir desde Inicio. Todo con valor por defecto, para las capturas. */
data class AccionesInicio(
    val refrescar: () -> Unit = {},
    val buscar: () -> Unit = {},
    val verAvisos: () -> Unit = {},
    val verTareas: () -> Unit = {},
    val verPerdidas: () -> Unit = {},
    val verCalendario: () -> Unit = {},
    val verNotas: () -> Unit = {},
    val verBus: () -> Unit = {},
    val verGrupos: () -> Unit = {},
    val verFaltas: () -> Unit = {},
    val verHorario: () -> Unit = {},
    val verNetacad: () -> Unit = {},
    val abrirActividad: (Actividad) -> Unit = {},
    val abrirNota: (Calificacion) -> Unit = {},
    val abrirMovimiento: (Movimiento) -> Unit = {},
    val instalarActualizacion: () -> Unit = {},
    val descartarActualizacion: () -> Unit = {}
)

private val ESPANOL = Locale.forLanguageTag("es-ES")

/** Lo que hay que hacer, lo que ha pasado y a qué hora sale el autobús, de un vistazo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioContenido(
    estado: InicioUiState,
    acciones: AccionesInicio,
    modifier: Modifier = Modifier,
    lista: LazyListState = rememberLazyListState(),
    ahora: Long = System.currentTimeMillis() / 1000,
    zona: ZoneId = ZoneId.systemDefault()
) {
    val momento = Instant.ofEpochSecond(ahora).atZone(zona)
    val hoy = momento.toLocalDate()
    val saludo = Agenda.saludo(momento.hour) + if (estado.nombre.isBlank()) "" else ", ${estado.nombre}"

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(titulo = saludo, subtitulo = fechaDeHoy(hoy)) {
            IconButton(onClick = acciones.buscar) {
                Icon(Icons.Default.Search, contentDescription = "Buscar en las asignaturas")
            }
            IconButton(onClick = acciones.verAvisos) {
                BadgedBox(
                    badge = {
                        if (estado.sinLeer > 0) Badge { Text(if (estado.sinLeer > 99) "99+" else estado.sinLeer.toString()) }
                    }
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = if (estado.sinLeer > 0) "Avisos, ${estado.sinLeer} sin leer" else "Avisos"
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = estado.cargando && estado.hayDatos,
            onRefresh = acciones.refrescar,
            modifier = Modifier.fillMaxSize()
        ) {
            if (!estado.hayDatos && estado.cargando) {
                Cargando()
                return@PullToRefreshBox
            }
            LazyColumn(
                state = lista,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = Espacio.xl),
                verticalArrangement = Arrangement.spacedBy(Espacio.s)
            ) {
                avisosDeArriba(estado, acciones)

                if (!estado.hayDatos) {
                    item(key = "error") {
                        EstadoVacio(
                            icono = Icons.Default.CloudOff,
                            titulo = "No se ha podido leer Moodle",
                            detalle = estado.error ?: "Vuelve a intentarlo en un momento."
                        ) { Button(onClick = acciones.refrescar) { Text("Reintentar") } }
                    }
                } else {
                    item(key = "siguiente") {
                        Siguiente(estado, ahora, acciones, Modifier.padding(horizontal = Espacio.lateral))
                    }
                    if (estado.conRetraso.isNotEmpty()) {
                        item(key = "retraso") { ConRetraso(estado.conRetraso, ahora, acciones) }
                    }
                    item(key = "agenda") { ProximosDias(estado, hoy, ahora, acciones) }
                }

                if (estado.movimientos.isNotEmpty()) {
                    item(key = "novedades") {
                        Bloque("Novedades", "Ver todas", acciones.verAvisos) {
                            Tarjeta(relleno = PaddingValues(0.dp)) {
                                estado.movimientos.forEachIndexed { indice, movimiento ->
                                    if (indice > 0) DivisorFila()
                                    FilaMovimiento(movimiento, ahora) { acciones.abrirMovimiento(movimiento) }
                                }
                            }
                        }
                    }
                }

                if (estado.notas.isNotEmpty()) {
                    item(key = "notas") { UltimasNotas(estado.notas, acciones) }
                }

                estado.bus?.let { bus ->
                    item(key = "bus") {
                        Bloque("Próximo autobús", null, {}) { Autobus(bus, estado.minutoAhora, acciones.verBus) }
                    }
                }

                item(key = "accesos") { Accesos(acciones) }
            }
        }
    }
}

private fun LazyListScope.avisosDeArriba(estado: InicioUiState, acciones: AccionesInicio) {
    if (estado.actualizacion.visible) {
        item(key = "actualizacion") {
            BannerActualizacion(
                estado = estado.actualizacion,
                alInstalar = acciones.instalarActualizacion,
                alDescartar = acciones.descartarActualizacion,
                modifier = Modifier.padding(horizontal = Espacio.lateral)
            )
        }
    }
    if (estado.hayDatos && estado.error != null) {
        item(key = "sin-actualizar") {
            AvisoSinActualizar(
                error = estado.error,
                alReintentar = acciones.refrescar,
                momento = estado.momento,
                modifier = Modifier.padding(horizontal = Espacio.lateral)
            )
        }
    }
}

/** Un apartado de Inicio: rótulo, enlace a la pantalla entera y su contenido. */
@Composable
private fun Bloque(titulo: String, enlace: String?, alVerTodo: () -> Unit, contenido: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Espacio.lateral)) {
        RotuloConEnlace(titulo, enlace, alVerTodo)
        contenido()
    }
}

@Composable
private fun RotuloConEnlace(titulo: String, enlace: String?, alVerTodo: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        TituloSeccion(titulo, modifier = Modifier.weight(1f))
        if (enlace != null) {
            Text(
                text = enlace,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = alVerTodo)
                    .padding(start = Espacio.s, end = Espacio.xs, top = Espacio.s, bottom = 6.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------- lo siguiente

/** La próxima entrega, en grande: es la pregunta con la que se abre la app. */
@Composable
private fun Siguiente(estado: InicioUiState, ahora: Long, acciones: AccionesInicio, modifier: Modifier = Modifier) {
    val siguiente = estado.proximas.firstOrNull()
    if (siguiente == null) {
        Tarjeta(modifier = modifier, alPulsar = acciones.verTareas) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoTonal(Icons.Default.TaskAlt, Tono.EXITO, tamano = 44.dp)
                Column(modifier = Modifier.padding(start = Espacio.m)) {
                    Text("Nada pendiente con fecha", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Cuando el profesorado ponga una entrega, saldrá aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    // El único bloque de color lleno de la pantalla: por eso se ve antes que nada.
    val fondo = if (LocalTemaOscuro.current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val texto = if (LocalTemaOscuro.current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button) { acciones.abrirActividad(siguiente) },
        shape = MaterialTheme.shapes.large,
        color = fondo,
        contentColor = texto
    ) {
        Column(modifier = Modifier.padding(Espacio.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Lo siguiente",
                    style = MaterialTheme.typography.labelLarge,
                    color = texto.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(texto.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = Espacio.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = Agenda.cuantoQueda(siguiente.fechaLimite ?: ahora, ahora),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = Espacio.xs)
                    )
                }
            }
            Text(
                text = siguiente.nombre,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Espacio.s)
            )
            Text(
                text = siguiente.curso,
                style = MaterialTheme.typography.bodyMedium,
                color = texto.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = cuando(siguiente.fechaLimite, ahora),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = Espacio.m)
            )
        }
    }
}

@Composable
private fun ConRetraso(actividades: List<Actividad>, ahora: Long, acciones: AccionesInicio) {
    Bloque("Fuera de plazo, pero aún se admite", null, {}) {
        Tarjeta(relleno = PaddingValues(0.dp)) {
            actividades.take(3).forEachIndexed { indice, actividad ->
                if (indice > 0) DivisorFila()
                FilaEntrega(
                    actividad = actividad,
                    ahora = ahora,
                    detalle = "Se admite hasta: " + cuando(actividad.cierre, ahora).replaceFirstChar { it.lowercase(ESPANOL) }
                ) { acciones.abrirActividad(actividad) }
            }
        }
    }
}

// ---------------------------------------------------------------------- los próximos días

@Composable
private fun ProximosDias(estado: InicioUiState, hoy: LocalDate, ahora: Long, acciones: AccionesInicio) {
    var elegido by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val semana = Agenda.semana(estado.porDia, hoy)
    val dia = semana.firstOrNull { it.dia == elegido }

    Bloque("Próximos 7 días", "Calendario", acciones.verCalendario) {
        Tarjeta(relleno = PaddingValues(0.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Espacio.xs, vertical = Espacio.s)) {
                semana.forEach { deEseDia ->
                    CasillaDia(
                        dia = deEseDia,
                        esHoy = deEseDia.dia == hoy,
                        elegido = deEseDia.dia == elegido,
                        modifier = Modifier.weight(1f)
                    ) { elegido = if (elegido == deEseDia.dia) null else deEseDia.dia }
                }
            }
            if (dia != null) {
                EntradasDelDia(dia, ahora, acciones)
            } else {
                Siguientes(estado, ahora, acciones)
            }
        }
    }
}

/** Sin un día elegido, lo que sigue a la entrega de arriba, caiga esta semana o más tarde. */
@Composable
private fun Siguientes(estado: InicioUiState, ahora: Long, acciones: AccionesInicio) {
    val primera = estado.proximas.firstOrNull()?.clave
    val resto = estado.citas.filterNot { (it as? Cita.Entrega)?.actividad?.clave == primera }
    val visibles = resto.take(4)
    visibles.forEach { cita ->
        DivisorFila()
        when (cita) {
            is Cita.Entrega -> FilaEntrega(cita.actividad, ahora) { acciones.abrirActividad(cita.actividad) }
            is Cita.Prueba -> FilaExamen(
                examen = cita.examen,
                cuando = if (cita.conHora) cuando(cita.momento, ahora) else cuandoEsElDia(cita.momento, ahora),
                alPulsar = acciones.verGrupos
            )
        }
    }
    val quedan = resto.drop(visibles.size).count { it is Cita.Entrega }
    if (quedan > 0) {
        DivisorFila()
        FilaEnlace(if (quedan == 1) "Y 1 pendiente más" else "Y $quedan pendientes más", acciones.verTareas)
    }
    if (estado.perdidas > 0) {
        DivisorFila()
        FilaEnlace(
            if (estado.perdidas == 1) "1 sin entregar con el plazo vencido" else "${estado.perdidas} sin entregar con el plazo vencido",
            acciones.verPerdidas
        )
    }
}

@Composable
private fun FilaEnlace(texto: String, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EntradasDelDia(dia: DiaAgenda, ahora: Long, acciones: AccionesInicio) {
    if (dia.vacio) {
        DivisorFila()
        Text(
            text = "Nada apuntado para ese día.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(Espacio.l)
        )
        return
    }
    dia.examenes.forEach { examen ->
        DivisorFila()
        FilaExamen(examen, alPulsar = acciones.verGrupos)
    }
    dia.entregas.forEach { actividad ->
        DivisorFila()
        FilaEntrega(actividad, ahora) { acciones.abrirActividad(actividad) }
    }
}

@Composable
private fun CasillaDia(dia: DiaAgenda, esHoy: Boolean, elegido: Boolean, modifier: Modifier, alPulsar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    val marcas = marcasDe(dia)
    val lectura = listOfNotNull(
        if (esHoy) "Hoy" else dia.dia.dayOfWeek.getDisplayName(TextStyle.FULL, ESPANOL) + " " + dia.dia.dayOfMonth,
        marcas?.texto ?: "nada apuntado"
    ).joinToString(", ")
    val contenido = when {
        elegido -> colores.onPrimary
        esHoy -> colores.primary
        else -> colores.onSurface
    }
    Column(
        modifier = modifier
            .padding(2.dp)
            .clip(MaterialTheme.shapes.medium)
            .then(if (elegido) Modifier.background(colores.primary) else Modifier)
            .then(if (esHoy && !elegido) Modifier.border(1.5.dp, colores.primary, MaterialTheme.shapes.medium) else Modifier)
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics(mergeDescendants = true) {
                contentDescription = lectura
                selected = elegido
            }
            .padding(vertical = Espacio.s),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = dia.dia.dayOfWeek.getDisplayName(TextStyle.SHORT, ESPANOL).take(3).trimEnd('.'),
            style = MaterialTheme.typography.labelSmall,
            color = if (elegido) colores.onPrimary else colores.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = dia.dia.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = contenido
        )
        PuntosDia(marcas, if (elegido) colores.onPrimary else null, Modifier.padding(top = 3.dp))
    }
}

// ---------------------------------------------------------------------- notas

@Composable
private fun UltimasNotas(notas: List<NotaReciente>, acciones: AccionesInicio) {
    Column {
        RotuloConEnlace("Últimas notas", "Ver todas", acciones.verNotas, Modifier.padding(horizontal = Espacio.lateral))
        LazyRow(
            contentPadding = PaddingValues(horizontal = Espacio.lateral),
            horizontalArrangement = Arrangement.spacedBy(Espacio.s)
        ) {
            // Sin clave propia: dos notas puestas a mano pueden llamarse igual y no llevan enlace.
            items(notas) { nota ->
                TarjetaNota(nota) { acciones.abrirNota(nota.calificacion) }
            }
        }
    }
}

@Composable
private fun TarjetaNota(nota: NotaReciente, alPulsar: () -> Unit) {
    val calificacion = nota.calificacion
    val tono = tonoDe(calificacion, nota.veredicto)
    Tarjeta(modifier = Modifier.width(152.dp), alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(
                    text = calificacion.nota,
                    style = MaterialTheme.typography.headlineSmall,
                    color = tono.colores().contenido,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val maxima = nota.veredicto.notaMaxima
                if (maxima != null && Aprobado.valorDe(calificacion.nota) != null) {
                    Text(
                        text = "/" + Aprobado.cifra(maxima),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp, bottom = 3.dp)
                    )
                }
            }
            SiglasAsignatura(calificacion.curso, tamano = 32.dp)
        }
        Text(
            text = calificacion.nombre,
            style = MaterialTheme.typography.bodySmall,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Espacio.xs)
        )
    }
}

// ---------------------------------------------------------------------- autobús y accesos

@Composable
private fun Autobus(bus: LineaConSalida, minutoAhora: Int, alPulsar: () -> Unit) {
    val salida = bus.proxima ?: return
    val faltan = salida.minutosQueFaltan(minutoAhora)
    Tarjeta(relleno = PaddingValues(0.dp)) {
        FilaAjuste(
            titulo = bus.linea.nombre,
            detalle = when (salida.diasDeEspera) {
                0 -> "Sale a las " + HorariosBus.formatearHora(salida.minutoDelDia)
                1 -> "Mañana a las " + HorariosBus.formatearHora(salida.minutoDelDia)
                else -> "En ${salida.diasDeEspera} días, a las " + HorariosBus.formatearHora(salida.minutoDelDia)
            },
            icono = Icons.Default.DirectionsBus,
            tono = if (faltan <= 15) Tono.AVISO else Tono.INFO,
            alPulsar = alPulsar,
            final = if (salida.diasDeEspera > 0 || faltan >= 24 * 60) {
                null
            } else {
                {
                    Text(
                        text = if (faltan < 60) "$faltan min" else "${faltan / 60} h ${faltan % 60} min",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (faltan <= 15) Tono.AVISO.colores().contenido else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )
    }
}

@Composable
private fun Accesos(acciones: AccionesInicio) {
    Bloque("Accesos", null, {}) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
            Acceso("Horario", Icons.Default.CalendarMonth, acciones.verHorario, Modifier.weight(1f))
            Acceso("Faltas", Icons.Default.EventBusy, acciones.verFaltas, Modifier.weight(1f))
            Acceso("Grupos", Icons.Default.Groups, acciones.verGrupos, Modifier.weight(1f))
            Acceso("NetAcad", Icons.Default.Hub, acciones.verNetacad, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Acceso(texto: String, icono: ImageVector, alPulsar: () -> Unit, modifier: Modifier) {
    Tarjeta(modifier = modifier, alPulsar = alPulsar, relleno = PaddingValues(vertical = Espacio.m, horizontal = Espacio.xs)) {
        Icon(
            icono,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Text(
            text = texto,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = Espacio.s)
        )
    }
}
