package com.asir.moodleactividades.ui.asignaturas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Anuncio
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.Contenidos
import com.asir.moodleactividades.domain.Recurso
import com.asir.moodleactividades.domain.Tema
import com.asir.moodleactividades.domain.TipoRecurso
import com.asir.moodleactividades.ui.componentes.BotonActualizar
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.Cargando
import com.asir.moodleactividades.ui.componentes.DescargaUi
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoDescarga
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.FilaFichero
import com.asir.moodleactividades.ui.componentes.IconoTonal
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TextoHtml
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.componentes.extensionDe
import com.asir.moodleactividades.ui.componentes.iconoDeFichero
import com.asir.moodleactividades.ui.componentes.tamanoLegible
import com.asir.moodleactividades.ui.formatearFecha
import com.asir.moodleactividades.ui.theme.Tono
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Una asignatura por dentro, con la misma estructura de temas que en Moodle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AsignaturaAbierta(
    estado: AsignaturasUiState,
    asignatura: Asignatura,
    resumen: ResumenAsignatura,
    acciones: AccionesAsignaturas,
    modifier: Modifier,
    ahora: Long
) {
    val anuncios = estado.anunciosDe(asignatura.id)
    val contenido = estado.contenidos[asignatura.id]
    val visto = estado.vistos[asignatura.id]

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(titulo = asignatura.nombre, alVolver = acciones.cerrar, tituloLargo = true) {
            BotonActualizar(estado.cargando, acciones.refrescar)
        }

        Row(
            modifier = Modifier.padding(horizontal = Espacio.lateral),
            horizontalArrangement = Arrangement.spacedBy(Espacio.s)
        ) {
            BotonAcceso(
                icono = Icons.AutoMirrored.Filled.Assignment,
                texto = if (resumen.pendientes > 0) "Tareas · ${resumen.pendientes}" else "Tareas",
                modifier = Modifier.weight(1f)
            ) { acciones.verTareas(asignatura) }
            BotonAcceso(
                icono = Icons.Default.Grade,
                texto = resumen.total?.let { "Notas · $it" } ?: "Notas",
                modifier = Modifier.weight(1f)
            ) { acciones.verNotas(asignatura) }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Espacio.lateral, vertical = Espacio.s)
        ) {
            VistaAsignatura.entries.forEachIndexed { indice, vista ->
                val etiqueta = if (vista == VistaAsignatura.ANUNCIOS && anuncios.isNotEmpty()) {
                    "${vista.etiqueta} · ${anuncios.size}"
                } else {
                    vista.etiqueta
                }
                SegmentedButton(
                    selected = estado.vista == vista,
                    onClick = { acciones.cambiarVista(vista) },
                    shape = SegmentedButtonDefaults.itemShape(indice, VistaAsignatura.entries.size),
                    label = { Text(etiqueta, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        PullToRefreshBox(isRefreshing = estado.cargando && contenido != null, onRefresh = acciones.refrescar) {
            when {
                estado.vista == VistaAsignatura.ANUNCIOS -> ListaAnuncios(anuncios, estado, acciones, ahora)
                contenido == null && estado.cargando -> Cargando(Modifier.fillMaxWidth().padding(top = Espacio.xxl))
                contenido == null -> EstadoVacio(
                    icono = Icons.Default.CloudOff,
                    titulo = "Sin contenido guardado",
                    detalle = estado.error ?: "Todavía no se ha podido leer lo que hay en esta asignatura."
                )
                else -> Temas(contenido.temas, visto, estado, acciones)
            }
        }
    }
}

@Composable
private fun BotonAcceso(icono: ImageVector, texto: String, modifier: Modifier, alPulsar: () -> Unit) {
    OutlinedButton(onClick = alPulsar, modifier = modifier, contentPadding = PaddingValues(horizontal = Espacio.s)) {
        Icon(icono, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(texto, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Espacio.s))
    }
}

@Composable
private fun ListaAnuncios(
    anuncios: List<Anuncio>,
    estado: AsignaturasUiState,
    acciones: AccionesAsignaturas,
    ahora: Long
) {
    if (anuncios.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.Campaign,
            titulo = "Sin anuncios",
            detalle = "Aquí sale lo que el profesorado publica en el foro de avisos de la asignatura."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        items(anuncios, key = { it.id }) { anuncio ->
            Tarjeta(relleno = PaddingValues(0.dp)) {
                FilaAnuncio(anuncio, estado.esNuevo(anuncio), ahora, conAsignatura = false) { acciones.abrirAnuncio(anuncio) }
            }
        }
    }
}

@Composable
private fun Temas(temas: List<Tema>, visto: Long?, estado: AsignaturasUiState, acciones: AccionesAsignaturas) {
    val conAlgo = remember(temas) { Contenidos.conContenido(temas) }
    if (conAlgo.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.Inbox,
            titulo = "Nada publicado todavía",
            detalle = "Cuando el profesorado suba apuntes o actividades, saldrán aquí."
        )
        return
    }
    val esNuevo = { recurso: Recurso -> visto != null && recurso.novedad > visto && recurso.tipo.esMaterial }
    // De entrada, abiertos los que traen algo nuevo; con pocos temas, todos. Un curso de doce
    // temas desplegado entero es una lista de cien filas.
    val abiertosDeEntrada = remember(conAlgo, visto) {
        val conNovedades = conAlgo.filter { tema -> tema.recursos.any(esNuevo) }.map { it.id }.toSet()
        when {
            conAlgo.size <= 3 -> conAlgo.map { it.id }.toSet()
            conNovedades.isNotEmpty() -> conNovedades
            else -> setOf(conAlgo.first().id)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        items(conAlgo, key = { it.id }) { tema ->
            val abierto = estado.desplegados[tema.id] ?: (tema.id in abiertosDeEntrada)
            TarjetaTema(
                tema = tema,
                abierto = abierto,
                nuevos = tema.recursos.count(esNuevo),
                alAlternar = { acciones.desplegar(tema.id, !abierto) },
                alAbrirFichero = acciones.abrirEnlazado
            ) {
                tema.recursos.forEach { recurso ->
                    DivisorFila()
                    if (recurso.tipo == TipoRecurso.TEXTO) {
                        TextoDelTema(recurso.descripcion, acciones.abrirEnlazado)
                    } else {
                        FilaRecurso(
                            recurso = recurso,
                            nuevo = esNuevo(recurso),
                            descarga = recurso.ficheros.singleOrNull()?.let { estado.descargas[it.url] },
                            alPulsar = { acciones.abrirRecurso(recurso) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaTema(
    tema: Tema,
    abierto: Boolean,
    nuevos: Int,
    alAlternar: () -> Unit,
    alAbrirFichero: (Adjunto) -> Unit,
    contenido: @Composable () -> Unit
) {
    val cuantos = tema.recursos.count { it.tipo != TipoRecurso.TEXTO }
    Tarjeta(relleno = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (abierto) "Plegar el tema" else "Desplegar el tema", onClick = alAlternar)
                .padding(horizontal = Espacio.l, vertical = Espacio.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tema.nombre.ifBlank { "Tema ${tema.numero}" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        !tema.disponible -> tema.motivo.ifBlank { "Todavía no está disponible" }
                        cuantos == 0 -> "Solo texto"
                        cuantos == 1 -> "1 elemento"
                        else -> "$cuantos elementos"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (nuevos > 0) {
                EtiquetaEstado(
                    if (nuevos == 1) "1 nuevo" else "$nuevos nuevos",
                    Tono.INFO,
                    conPunto = false,
                    modifier = Modifier.padding(horizontal = Espacio.s)
                )
            }
            Icon(
                if (abierto) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (abierto) {
            if (tema.resumen.isNotBlank()) {
                DivisorFila()
                TextoDelTema(tema.resumen, alAbrirFichero)
            }
            contenido()
        }
    }
}

@Composable
private fun TextoDelTema(html: String, alAbrirFichero: (Adjunto) -> Unit) {
    if (html.isBlank()) return
    TextoHtml(
        html = html,
        tamano = 14f,
        alAbrirFichero = alAbrirFichero,
        modifier = Modifier.padding(horizontal = Espacio.l, vertical = Espacio.m)
    )
}

@Composable
internal fun FilaRecurso(
    recurso: Recurso,
    nuevo: Boolean,
    descarga: DescargaUi?,
    alPulsar: () -> Unit,
    contexto: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = alPulsar)
            .padding(horizontal = Espacio.l, vertical = Espacio.m)
            // Los subapartados van sangrados, como en Moodle, pero sin comerse el ancho.
            .padding(start = (recurso.sangria * 12).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoTonal(iconoDe(recurso), if (recurso.disponible) tonoDe(recurso) else Tono.NEUTRO, tamano = 36.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = Espacio.m)) {
            Text(
                text = recurso.nombre,
                style = MaterialTheme.typography.bodyMedium,
                color = if (recurso.disponible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    descarga?.estado == EstadoDescarga.DESCARGANDO -> "Descargando…"
                    descarga?.estado == EstadoDescarga.ERROR -> "No se pudo descargar. Toca para reintentar."
                    else -> listOfNotNull(contexto, datosDe(recurso)).joinToString(" · ")
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (descarga?.estado == EstadoDescarga.ERROR) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            descarga?.estado == EstadoDescarga.DESCARGANDO ->
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            nuevo -> EtiquetaEstado("Nuevo", Tono.INFO, conPunto = false)
            recurso.hecho == true -> Icon(
                Icons.Default.CheckCircle,
                contentDescription = "Hecho",
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun datosDe(recurso: Recurso): String {
    if (!recurso.disponible) return recurso.motivo.ifBlank { "Todavía no está disponible" }
    val fichero = recurso.ficheros.singleOrNull()
    return when (recurso.tipo) {
        TipoRecurso.ARCHIVO -> listOfNotNull(
            fichero?.let { extensionDe(it.nombre) }?.takeIf { it.isNotBlank() } ?: "Archivo",
            tamanoLegible(recurso.tamano)
        ).joinToString(" · ")

        TipoRecurso.CARPETA -> listOfNotNull(
            if (recurso.ficheros.size == 1) "Carpeta · 1 fichero" else "Carpeta · ${recurso.ficheros.size} ficheros",
            tamanoLegible(recurso.tamano)
        ).joinToString(" · ")

        TipoRecurso.ENLACE ->
            listOfNotNull("Enlace", recurso.enlace?.toHttpUrlOrNull()?.host?.removePrefix("www.")).joinToString(" · ")

        else -> recurso.tipo.etiqueta
    }
}

private fun iconoDe(recurso: Recurso): ImageVector {
    if (!recurso.disponible) return Icons.Default.Lock
    return when (recurso.tipo) {
        TipoRecurso.ARCHIVO -> recurso.ficheros.firstOrNull().let { iconoDeFichero(it?.nombre.orEmpty(), it?.tipo.orEmpty()) }
        TipoRecurso.CARPETA -> Icons.Default.Folder
        TipoRecurso.ENLACE ->
            if (esVideo(recurso.enlace)) Icons.Default.PlayCircle else Icons.Default.Language
        TipoRecurso.PAGINA, TipoRecurso.LIBRO -> Icons.AutoMirrored.Filled.MenuBook
        TipoRecurso.TAREA -> Icons.AutoMirrored.Filled.Assignment
        TipoRecurso.CUESTIONARIO -> Icons.Default.Quiz
        TipoRecurso.FORO -> Icons.Default.Forum
        TipoRecurso.VIDEOCONFERENCIA -> Icons.Default.Videocam
        TipoRecurso.ENCUESTA -> Icons.Default.HowToVote
        TipoRecurso.COMPARTIDO -> Icons.Default.Groups
        TipoRecurso.INTERACTIVO, TipoRecurso.TEXTO, TipoRecurso.OTRO -> Icons.Default.Extension
    }
}

private fun esVideo(enlace: String?): Boolean =
    enlace?.toHttpUrlOrNull()?.host?.let { sitio -> listOf("youtu", "vimeo", "twitch").any { it in sitio } } == true

/** Lo que hay que hacer destaca sobre lo que hay que leer. */
private fun tonoDe(recurso: Recurso): Tono = when (recurso.tipo) {
    TipoRecurso.TAREA, TipoRecurso.CUESTIONARIO -> Tono.AVISO
    TipoRecurso.ARCHIVO, TipoRecurso.CARPETA, TipoRecurso.PAGINA, TipoRecurso.LIBRO -> Tono.INFO
    else -> Tono.NEUTRO
}

// ---------------------------------------------------------------------- hojas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HojaAnuncio(
    anuncio: Anuncio,
    descargas: Map<String, DescargaUi>,
    acciones: AccionesFichero,
    alAbrirEnMoodle: () -> Unit,
    alCerrar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) { AnuncioContenido(anuncio, descargas, acciones, alAbrirEnMoodle) }
}

@Composable
fun AnuncioContenido(
    anuncio: Anuncio,
    descargas: Map<String, DescargaUi> = emptyMap(),
    acciones: AccionesFichero = AccionesFichero(),
    alAbrirEnMoodle: () -> Unit = {}
) {
    CuerpoHoja(
        titulo = anuncio.titulo,
        contexto = anuncio.curso,
        detalle = listOf(anuncio.autor, formatearFecha(anuncio.fecha)).filter { it.isNotBlank() }.joinToString(" · ")
    ) {
        if (anuncio.mensaje.isNotBlank()) TextoHtml(anuncio.mensaje, alAbrirFichero = acciones.abrirEnlazado)
        Ficheros(anuncio.adjuntos, descargas, acciones)
        BotonMoodle(if (anuncio.respuestas > 0) "Ver respuestas en Moodle (${anuncio.respuestas})" else "Abrir en Moodle", alAbrirEnMoodle)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HojaRecurso(
    recurso: Recurso,
    descargas: Map<String, DescargaUi>,
    acciones: AccionesFichero,
    alAbrirEnMoodle: () -> Unit,
    alCerrar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        CuerpoHoja(titulo = recurso.nombre, contexto = recurso.tipo.etiqueta, detalle = tamanoLegible(recurso.tamano).orEmpty()) {
            if (!recurso.disponible) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Espacio.m)) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = recurso.motivo.ifBlank { "El profesorado todavía no lo ha abierto." },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Espacio.s)
                    )
                }
            }
            if (recurso.descripcion.isNotBlank()) TextoHtml(recurso.descripcion, alAbrirFichero = acciones.abrirEnlazado)
            Ficheros(recurso.ficheros.map { it.comoAdjunto() }, descargas, acciones)
            if (recurso.url != null) BotonMoodle("Abrir en Moodle", alAbrirEnMoodle)
        }
    }
}

@Composable
private fun CuerpoHoja(titulo: String, contexto: String, detalle: String, contenido: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Espacio.xl)
            .padding(bottom = Espacio.xxl)
    ) {
        Text(contexto, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Espacio.xs))
        if (detalle.isNotBlank()) {
            Text(
                text = detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Espacio.xs)
            )
        }
        Spacer(Modifier.height(Espacio.l))
        contenido()
    }
}

@Composable
private fun Ficheros(adjuntos: List<Adjunto>, descargas: Map<String, DescargaUi>, acciones: AccionesFichero) {
    if (adjuntos.isEmpty()) return
    TituloSeccion("Ficheros", extra = adjuntos.size.toString(), fondo = MaterialTheme.colorScheme.surface)
    Column(verticalArrangement = Arrangement.spacedBy(Espacio.s)) {
        adjuntos.forEach { adjunto ->
            FilaFichero(
                adjunto = adjunto,
                descarga = descargas[adjunto.url] ?: DescargaUi(),
                alDescargar = { acciones.descargar(adjunto) },
                alAbrir = { acciones.abrir(adjunto, it) },
                alCompartir = { acciones.compartir(adjunto, it) }
            )
        }
    }
}

@Composable
private fun BotonMoodle(texto: String, alPulsar: () -> Unit) {
    Box(modifier = Modifier.padding(top = Espacio.xl)) {
        Button(onClick = alPulsar, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(texto, modifier = Modifier.padding(start = Espacio.s))
        }
    }
}
