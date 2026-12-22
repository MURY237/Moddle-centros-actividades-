package com.asir.moodleactividades.ui.actividades

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Agenda
import com.asir.moodleactividades.domain.DiaAgenda
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.ExamenDeGrupo
import com.asir.moodleactividades.domain.FiltroEstado
import com.asir.moodleactividades.domain.ListaTareas
import com.asir.moodleactividades.domain.TipoActividad
import com.asir.moodleactividades.ui.componentes.AvisoSinActualizar
import com.asir.moodleactividades.ui.componentes.BotonActualizar
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.CalendarioMes
import com.asir.moodleactividades.ui.componentes.Cargando
import com.asir.moodleactividades.ui.componentes.ChipAsignatura
import com.asir.moodleactividades.ui.componentes.ChipFiltro
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.EntreFiltros
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.FilaEntrega
import com.asir.moodleactividades.ui.componentes.FilaExamen
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.componentes.marcasDe
import com.asir.moodleactividades.ui.componentes.tono
import com.asir.moodleactividades.ui.cuando
import com.asir.moodleactividades.ui.esEnlaceWeb
import com.asir.moodleactividades.ui.fechaDeHoy
import com.asir.moodleactividades.ui.haceCuanto
import com.asir.moodleactividades.ui.horaDe
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colores
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Lo que se puede hacer desde la pantalla. Todo con valor por defecto, para las capturas. */
data class AccionesTareas(
    val refrescar: () -> Unit = {},
    val cambiarFiltro: (FiltroEstado) -> Unit = {},
    val cambiarVista: (VistaTareas) -> Unit = {},
    val cambiarAsignatura: (String?) -> Unit = {},
    val abrirDetalle: (Actividad) -> Unit = {},
    val verGrupos: () -> Unit = {}
)

@Composable
fun ActividadesScreen(
    viewModel: ActividadesViewModel,
    examenes: List<ExamenDeGrupo>,
    alVerGrupos: () -> Unit,
    modifier: Modifier = Modifier,
    lista: LazyListState = rememberLazyListState()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    TareasContenido(
        estado = estado,
        examenes = examenes,
        acciones = AccionesTareas(
            refrescar = viewModel::refrescar,
            cambiarFiltro = viewModel::cambiarFiltro,
            cambiarVista = viewModel::cambiarVista,
            cambiarAsignatura = viewModel::cambiarAsignatura,
            abrirDetalle = viewModel::abrirDetalle,
            verGrupos = alVerGrupos
        ),
        lista = lista,
        modifier = modifier
    )
}

/**
 * La ficha de la actividad abierta. Va aparte de la lista porque se abre desde cualquier sitio
 * —Inicio, una asignatura, un aviso— sin moverse de donde se estaba.
 */
@Composable
fun FichaActividad(viewModel: ActividadesViewModel) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val actividad = estado.detalle ?: return
    val contexto = LocalContext.current

    val abrirIntent: (Intent, String) -> Unit = { intento, siFalla ->
        // Puede no haber ningún visor instalado para ese tipo de archivo: sin capturarlo,
        // tocar «Abrir» tumbaría la aplicación.
        if (runCatching { contexto.startActivity(intento) }.isFailure) {
            Toast.makeText(contexto, siFalla, Toast.LENGTH_LONG).show()
        }
    }

    HojaDetalleActividad(
        actividad = estado.conMarca(actividad),
        entrega = estado.entregas[actividad.clave] ?: EntregaUi(),
        descargas = estado.descargas,
        acciones = AccionesFicha(
            descargar = viewModel::descargar,
            abrirArchivo = { adjunto, archivo -> abrirIntent(viewModel.intentAbrir(adjunto, archivo), SIN_VISOR) },
            compartirArchivo = { adjunto, archivo -> abrirIntent(viewModel.intentCompartir(adjunto, archivo), SIN_VISOR) },
            abrirEnMoodle = {
                actividad.url?.takeIf { esEnlaceWeb(it) }
                    ?.let { enlace -> abrirIntent(Intent(Intent.ACTION_VIEW, enlace.toUri()), "No hay navegador.") }
            },
            marcarEntregada = { viewModel.marcarEntregada(actividad, it) },
            abrirFichero = { adjunto ->
                viewModel.abrirFichero(adjunto) { archivo ->
                    if (archivo == null) {
                        Toast.makeText(contexto, "No se pudo descargar.", Toast.LENGTH_LONG).show()
                    } else {
                        abrirIntent(viewModel.intentAbrir(adjunto, archivo), SIN_VISOR)
                    }
                }
            },
            alCalendario = {
                AlCalendario.evento(actividad)?.let { abrirIntent(it, "No hay ninguna aplicación de calendario.") }
            }
        ),
        alCerrar = viewModel::cerrarDetalle
    )
}

private const val SIN_VISOR = "No hay ninguna aplicación que pueda abrir este archivo."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TareasContenido(
    estado: ActividadesUiState,
    acciones: AccionesTareas,
    modifier: Modifier = Modifier,
    examenes: List<ExamenDeGrupo> = emptyList(),
    lista: LazyListState = rememberLazyListState(),
    ahora: Long = System.currentTimeMillis() / 1000,
    zona: ZoneId = ZoneId.systemDefault()
) {
    val enCalendario = estado.vista == VistaTareas.CALENDARIO

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(
            titulo = "Tareas",
            subtitulo = estado.momentoDatos?.let { "Actualizado: " + haceCuanto(it, ahora).lowercase() }
                ?: "Entregas y cuestionarios"
        ) {
            IconButton(
                onClick = { acciones.cambiarVista(if (enCalendario) VistaTareas.LISTA else VistaTareas.CALENDARIO) }
            ) {
                if (enCalendario) {
                    Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Ver como lista")
                } else {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Ver en el calendario")
                }
            }
            BotonActualizar(estado.cargando, acciones.refrescar)
        }

        if (estado.todas.isNotEmpty()) Filtros(estado, acciones, conEstados = !enCalendario)

        // Tirar de la lista hacia abajo recarga, como en cualquier app.
        PullToRefreshBox(
            isRefreshing = estado.cargando && estado.todas.isNotEmpty(),
            onRefresh = acciones.refrescar,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                estado.todas.isEmpty() && estado.cargando -> Cargando()
                enCalendario -> Calendario(estado, examenes, acciones, ahora, zona)
                else -> Lista(estado, acciones, lista, ahora)
            }
        }
    }
}

/** Una sola fila: la asignatura y, con su número, en qué estado están. */
@Composable
private fun Filtros(estado: ActividadesUiState, acciones: AccionesTareas, conEstados: Boolean) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Espacio.lateral),
        horizontalArrangement = EntreFiltros,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (estado.asignaturas.isNotEmpty()) {
            ChipAsignatura(estado.asignaturas, estado.asignatura, acciones.cambiarAsignatura)
        }
        if (conEstados) {
            FiltroEstado.entries.forEach { filtro ->
                val cuantas = estado.cuentas[filtro] ?: 0
                ChipFiltro(
                    texto = if (cuantas > 0) "${filtro.etiqueta} · $cuantas" else filtro.etiqueta,
                    elegido = estado.filtroEstado == filtro,
                    alPulsar = { acciones.cambiarFiltro(filtro) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Lista(estado: ActividadesUiState, acciones: AccionesTareas, lista: LazyListState, ahora: Long) {
    LazyColumn(
        state = lista,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        if (estado.mostrandoDatosAntiguos) {
            item(key = "sin-conexion") {
                AvisoSinActualizar(
                    error = estado.error.orEmpty(),
                    alReintentar = acciones.refrescar,
                    momento = estado.momentoDatos,
                    modifier = Modifier.padding(start = Espacio.lateral, end = Espacio.lateral, top = Espacio.s)
                )
            }
        }

        when {
            estado.error != null && estado.todas.isEmpty() -> item(key = "error") {
                EstadoVacio(
                    icono = Icons.Default.CloudOff,
                    titulo = "No se pudieron cargar las actividades",
                    detalle = estado.error
                ) { Button(onClick = acciones.refrescar) { Text("Reintentar") } }
            }

            estado.apartados.isEmpty() -> item(key = "vacio") { SinResultados(estado) }

            else -> estado.apartados.forEach { apartado ->
                stickyHeader(key = "apartado-" + apartado.clave) {
                    TituloSeccion(
                        texto = apartado.titulo,
                        extra = apartado.actividades.size.toString(),
                        modifier = Modifier.padding(horizontal = Espacio.lateral)
                    )
                }
                // El id de una tarea y el de un evento de calendario pueden coincidir, y dos
                // claves iguales rompen la lista.
                items(apartado.actividades, key = { "${apartado.clave}-${it.clave}" }) { actividad ->
                    TarjetaActividad(
                        actividad = actividad,
                        ahora = ahora,
                        modifier = Modifier
                            .padding(horizontal = Espacio.lateral)
                            .animateItem()
                    ) { acciones.abrirDetalle(actividad) }
                }
            }
        }
    }
}

@Composable
private fun SinResultados(estado: ActividadesUiState) {
    // Una asignatura recién creada aparece en el filtro sin tener nada dentro: decir
    // «ninguna actividad encaja» ahí sería engañoso.
    val asignaturaVacia = estado.asignatura != null && estado.todas.none { it.curso == estado.asignatura }
    val nadaPendiente = estado.filtroEstado == FiltroEstado.PENDIENTES
    EstadoVacio(
        icono = if (nadaPendiente && !asignaturaVacia) Icons.Default.DoneAll else Icons.Default.SearchOff,
        titulo = when {
            asignaturaVacia -> "Asignatura sin actividades"
            nadaPendiente -> "Nada pendiente"
            else -> "Ninguna"
        },
        detalle = when {
            asignaturaVacia -> "«${estado.asignatura}» todavía no tiene ninguna actividad publicada."
            estado.todas.isEmpty() -> "No hay ninguna actividad en tu Moodle ahora mismo."
            nadaPendiente && estado.asignatura != null -> "No te queda nada por entregar de esta asignatura."
            nadaPendiente -> "No te queda nada por entregar."
            else -> "No hay ninguna con este filtro."
        }
    )
}

// ---------------------------------------------------------------------- calendario

@Composable
private fun Calendario(
    estado: ActividadesUiState,
    examenes: List<ExamenDeGrupo>,
    acciones: AccionesTareas,
    ahora: Long,
    zona: ZoneId
) {
    val hoy = Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate()
    var mes by rememberSaveable { mutableStateOf(YearMonth.from(hoy)) }
    var elegido by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    // Los exámenes de los grupos llevan la asignatura escrita a mano: con una elegida, no se
    // sabe si son suyos, así que solo salen con todas.
    val porDia = remember(estado.todas, estado.marcadas, estado.asignatura, examenes, zona) {
        Agenda.porDia(estado.deLaAsignatura, if (estado.asignatura == null) examenes else emptyList(), zona)
    }
    val delMes = porDia.filterKeys { YearMonth.from(it) == mes }.toSortedMap()
    val visibles = elegido?.let { listOf(porDia[it] ?: DiaAgenda(it)) } ?: delMes.values.toList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, top = Espacio.s, bottom = Espacio.xl)
    ) {
        item(key = "mes") {
            CalendarioMes(
                mes = mes,
                marcas = delMes.mapNotNull { (dia, cosas) -> marcasDe(cosas)?.let { dia to it } }.toMap(),
                hoy = hoy,
                seleccionado = elegido,
                alCambiarMes = {
                    mes = it
                    elegido = null
                },
                alElegirDia = { elegido = it }
            )
        }
        if (visibles.isEmpty()) {
            item(key = "vacio") {
                EstadoVacio(Icons.Default.Event, "Nada este mes", "No hay entregas ni exámenes con fecha en este mes.")
            }
        }
        items(visibles, key = { it.dia.toString() }) { dia ->
            TituloSeccion(if (dia.dia == hoy) "Hoy" else fechaDeHoy(dia.dia))
            Tarjeta(relleno = PaddingValues(0.dp)) {
                if (dia.vacio) {
                    Text(
                        text = "Nada apuntado para ese día.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Espacio.l)
                    )
                }
                dia.examenes.forEachIndexed { indice, examen ->
                    if (indice > 0) DivisorFila()
                    FilaExamen(examen, alPulsar = acciones.verGrupos)
                }
                dia.entregas.forEachIndexed { indice, actividad ->
                    if (indice > 0 || dia.examenes.isNotEmpty()) DivisorFila()
                    FilaEntrega(actividad, ahora, detalle = horaDe(actividad.fechaLimite, zona)) { acciones.abrirDetalle(actividad) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- tarjeta

fun iconoDe(tipo: TipoActividad) = when (tipo) {
    TipoActividad.TAREA -> Icons.AutoMirrored.Filled.Assignment
    TipoActividad.CUESTIONARIO -> Icons.Default.Quiz
    TipoActividad.FORO -> Icons.Default.Forum
    TipoActividad.OTRA -> Icons.Default.Event
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaActividad(
    actividad: Actividad,
    ahora: Long,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit
) {
    val porHacer = ListaTareas.porHacer(actividad, ahora)
    val conRetraso = ListaTareas.admiteRetraso(actividad, ahora)
    // Lo que aprieta: vence en menos de un día o ya va con retraso.
    val urgente = porHacer && (conRetraso || (actividad.fechaLimite ?: Long.MAX_VALUE) - ahora < 24 * 3600)

    Tarjeta(modifier = modifier, alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row {
            SiglasAsignatura(actividad.curso, tamano = 44.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Espacio.m)
            ) {
                Text(
                    text = actividad.nombre,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(
                        iconoDe(actividad.tipo),
                        contentDescription = actividad.tipo.etiqueta,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = actividad.curso,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = Espacio.xs)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Espacio.s)) {
                    Text(
                        text = when {
                            conRetraso -> "Se admite hasta: " + cuando(actividad.cierre, ahora).minusculaInicial()
                            else -> cuando(actividad.fechaLimite, ahora)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            urgente -> Tono.AVISO.colores().contenido
                            porHacer -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (actividad.adjuntos.isNotEmpty()) Adjuntos(actividad.adjuntos.size)
                }
                val hayEtiquetas = !porHacer || actividad.nota != null || actividad.notaOculta || actividad.prorroga != null
                if (hayEtiquetas) {
                    FlowRow(
                        modifier = Modifier.padding(top = Espacio.s),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (actividad.estado != EstadoActividad.PENDIENTE && !conRetraso) {
                            EtiquetaEstado(actividad.estado.etiqueta, actividad.estado.tono())
                        }
                        EtiquetaNota(actividad)
                        if (actividad.prorroga != null) EtiquetaEstado("Prórroga", Tono.INFO, conPunto = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun Adjuntos(cuantos: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.AttachFile,
            contentDescription = if (cuantos == 1) "Un adjunto" else "$cuantos adjuntos",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            cuantos.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun String.minusculaInicial(): String = replaceFirstChar { it.lowercase() }
