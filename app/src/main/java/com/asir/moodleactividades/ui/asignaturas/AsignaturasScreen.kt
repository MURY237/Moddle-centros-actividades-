package com.asir.moodleactividades.ui.asignaturas

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.asir.moodleactividades.data.net.parrafos
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Anuncio
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.Hallazgo
import com.asir.moodleactividades.domain.Recurso
import com.asir.moodleactividades.domain.TipoRecurso
import com.asir.moodleactividades.ui.componentes.AvisoSinActualizar
import com.asir.moodleactividades.ui.componentes.BarraProgreso
import com.asir.moodleactividades.ui.componentes.BotonActualizar
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.Cargando
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.IconoTonal
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.esEnlaceWeb
import com.asir.moodleactividades.ui.haceCuanto
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.colorDeAsignatura
import java.io.File

/** Lo que otras pestañas saben de una asignatura, para enseñarlo en su tarjeta. */
data class ResumenAsignatura(val pendientes: Int = 0, val total: String? = null)

data class AccionesAsignaturas(
    val refrescar: () -> Unit = {},
    val buscar: (String) -> Unit = {},
    val buscadorEnfocado: () -> Unit = {},
    val abrir: (Asignatura) -> Unit = {},
    val cerrar: () -> Unit = {},
    val cambiarVista: (VistaAsignatura) -> Unit = {},
    val desplegar: (Long, Boolean) -> Unit = { _, _ -> },
    val abrirRecurso: (Recurso) -> Unit = {},
    /** Un fichero enlazado en el texto de un tema: se baja y se abre. */
    val abrirEnlazado: (Adjunto) -> Unit = {},
    val abrirAnuncio: (Anuncio) -> Unit = {},
    val verTareas: (Asignatura) -> Unit = {},
    val verNotas: (Asignatura) -> Unit = {}
)

@Composable
fun AsignaturasScreen(
    viewModel: AsignaturasViewModel,
    resumenes: Map<String, ResumenAsignatura>,
    /** Abre la ficha de la tarea o el cuestionario; false si no se conoce. */
    alAbrirActividad: (Recurso) -> Boolean,
    alVerTareas: (Asignatura) -> Unit,
    alVerNotas: (Asignatura) -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    val abrirIntent: (Intent) -> Unit = { intento ->
        if (runCatching { contexto.startActivity(intento) }.isFailure) {
            Toast.makeText(contexto, "No hay ninguna aplicación que pueda abrir esto.", Toast.LENGTH_LONG).show()
        }
    }
    val abrirWeb: (String?) -> Unit = { enlace ->
        if (esEnlaceWeb(enlace)) abrirIntent(Intent(Intent.ACTION_VIEW, enlace!!.trim().toUri()))
    }
    val bajarYAbrir: (Adjunto) -> Unit = { adjunto ->
        viewModel.descargar(adjunto) { archivo -> abrirIntent(viewModel.intentAbrir(adjunto, archivo)) }
    }

    BackHandler(enabled = estado.abierta != null) { viewModel.cerrar() }
    BackHandler(enabled = estado.abierta == null && estado.consulta.isNotEmpty()) { viewModel.buscar("") }

    val abrirRecurso: (Recurso) -> Unit = { recurso ->
        val unico = recurso.ficheros.singleOrNull()?.comoAdjunto()
        when {
            !recurso.disponible -> viewModel.abrirRecurso(recurso)
            // Un documento suelto se abre directamente: es lo que se quiere al tocarlo.
            recurso.tipo == TipoRecurso.ARCHIVO && unico != null -> bajarYAbrir(unico)
            recurso.tipo == TipoRecurso.ENLACE && recurso.enlace != null -> abrirWeb(recurso.enlace)
            recurso.tipo == TipoRecurso.TAREA || recurso.tipo == TipoRecurso.CUESTIONARIO ->
                if (!alAbrirActividad(recurso)) abrirWeb(recurso.url)
            recurso.ficheros.isNotEmpty() || recurso.descripcion.isNotBlank() -> viewModel.abrirRecurso(recurso)
            else -> abrirWeb(recurso.url)
        }
    }

    AsignaturasContenido(
        estado = estado,
        resumenes = resumenes,
        acciones = AccionesAsignaturas(
            refrescar = viewModel::refrescar,
            buscar = viewModel::buscar,
            buscadorEnfocado = viewModel::buscadorEnfocado,
            abrir = viewModel::abrir,
            cerrar = viewModel::cerrar,
            cambiarVista = viewModel::cambiarVista,
            desplegar = viewModel::desplegar,
            abrirRecurso = abrirRecurso,
            abrirEnlazado = bajarYAbrir,
            abrirAnuncio = viewModel::abrirAnuncio,
            verTareas = alVerTareas,
            verNotas = alVerNotas
        ),
        modifier = modifier
    )

    val accionesFichero = AccionesFichero(
        descargar = { viewModel.descargar(it) },
        abrir = { adjunto, archivo -> abrirIntent(viewModel.intentAbrir(adjunto, archivo)) },
        compartir = { adjunto, archivo -> abrirIntent(viewModel.intentCompartir(adjunto, archivo)) },
        abrirEnlazado = bajarYAbrir
    )
    estado.anuncio?.let { anuncio ->
        HojaAnuncio(anuncio, estado.descargas, accionesFichero, { abrirWeb(anuncio.url) }, viewModel::cerrarAnuncio)
    }
    estado.recurso?.let { recurso ->
        HojaRecurso(recurso, estado.descargas, accionesFichero, { abrirWeb(recurso.url) }, viewModel::cerrarRecurso)
    }
}

data class AccionesFichero(
    val descargar: (Adjunto) -> Unit = {},
    val abrir: (Adjunto, File) -> Unit = { _, _ -> },
    val compartir: (Adjunto, File) -> Unit = { _, _ -> },
    /** Uno enlazado dentro de un texto: se baja y se abre. */
    val abrirEnlazado: (Adjunto) -> Unit = {}
)

@Composable
fun AsignaturasContenido(
    estado: AsignaturasUiState,
    resumenes: Map<String, ResumenAsignatura>,
    acciones: AccionesAsignaturas,
    modifier: Modifier = Modifier,
    ahora: Long = System.currentTimeMillis() / 1000
) {
    val abierta = estado.asignaturaAbierta
    if (abierta != null) {
        AsignaturaAbierta(estado, abierta, resumenes[abierta.nombre] ?: ResumenAsignatura(), acciones, modifier, ahora)
    } else {
        ListaAsignaturas(estado, resumenes, acciones, modifier, ahora)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListaAsignaturas(
    estado: AsignaturasUiState,
    resumenes: Map<String, ResumenAsignatura>,
    acciones: AccionesAsignaturas,
    modifier: Modifier,
    ahora: Long
) {
    val activas = estado.asignaturas.filterNot { it.archivada }
    val archivadas = estado.asignaturas.filter { it.archivada }
    var verArchivadas by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(
            titulo = "Asignaturas",
            subtitulo = estado.momento?.let { "Actualizado: " + haceCuanto(it, ahora).lowercase() } ?: "Apuntes, enlaces y anuncios"
        ) { BotonActualizar(estado.cargando, acciones.refrescar) }

        if (estado.asignaturas.isNotEmpty()) {
            Buscador(estado.consulta, estado.enfocarBuscador, acciones.buscadorEnfocado, acciones.buscar)
        }

        PullToRefreshBox(isRefreshing = estado.cargando && estado.asignaturas.isNotEmpty(), onRefresh = acciones.refrescar) {
            when {
                estado.asignaturas.isEmpty() && estado.cargando -> Cargando(Modifier.fillMaxWidth().padding(top = Espacio.xxl))
                estado.asignaturas.isEmpty() -> EstadoVacio(
                    icono = if (estado.error != null) Icons.Default.CloudOff else Icons.Default.School,
                    titulo = if (estado.error != null) "No se han podido leer" else "Sin asignaturas",
                    detalle = estado.error ?: "Moodle no dice que estés en ninguna todavía."
                )
                estado.consulta.isNotBlank() -> Resultados(estado, acciones)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, bottom = Espacio.xl),
                    verticalArrangement = Arrangement.spacedBy(Espacio.s)
                ) {
                    estado.error?.let { item(key = "error") { AvisoSinActualizar(it, acciones.refrescar) } }

                    val recientes = estado.anuncios.filter { anuncio -> activas.any { it.id == anuncio.idCurso } }.take(3)
                    if (recientes.isNotEmpty()) {
                        item(key = "tablon") { TituloSeccion("Tablón de anuncios") }
                        item(key = "anuncios") {
                            Tarjeta(relleno = PaddingValues(0.dp)) {
                                recientes.forEachIndexed { indice, anuncio ->
                                    if (indice > 0) DivisorFila()
                                    FilaAnuncio(anuncio, estado.esNuevo(anuncio), ahora, conAsignatura = true) {
                                        acciones.abrirAnuncio(anuncio)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "titulo") { TituloSeccion("Tus asignaturas", extra = activas.size.toString()) }
                    items(activas, key = { it.id }) { asignatura ->
                        TarjetaAsignatura(asignatura, estado, resumenes[asignatura.nombre]) { acciones.abrir(asignatura) }
                    }
                    if (archivadas.isNotEmpty()) {
                        item(key = "archivadas") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { verArchivadas = !verArchivadas }
                                    .padding(vertical = Espacio.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Terminadas u ocultas (${archivadas.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    if (verArchivadas) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (verArchivadas) "Esconder" else "Mostrar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (verArchivadas) {
                            items(archivadas, key = { it.id }) { asignatura ->
                                TarjetaAsignatura(asignatura, estado, resumenes[asignatura.nombre]) { acciones.abrir(asignatura) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Buscador(consulta: String, enfocar: Boolean, alEnfocar: () -> Unit, alBuscar: (String) -> Unit) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(enfocar) {
        if (enfocar) {
            runCatching { foco.requestFocus() }
            alEnfocar()
        }
    }
    OutlinedTextField(
        value = consulta,
        onValueChange = alBuscar,
        placeholder = { Text("Buscar apuntes, temas, tareas…") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (consulta.isEmpty()) null else {
            { IconButton(onClick = { alBuscar("") }) { Icon(Icons.Default.Close, contentDescription = "Borrar la búsqueda") } }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Espacio.lateral)
            .padding(bottom = Espacio.s)
            .focusRequester(foco)
    )
}

@Composable
private fun TarjetaAsignatura(
    asignatura: Asignatura,
    estado: AsignaturasUiState,
    resumen: ResumenAsignatura?,
    alPulsar: () -> Unit
) {
    val nuevos = estado.nuevosDe(asignatura.id).size + estado.anunciosDe(asignatura.id).count(estado::esNuevo)
    Tarjeta(alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SiglasAsignatura(asignatura.nombre)
            Column(modifier = Modifier.weight(1f).padding(horizontal = Espacio.m)) {
                Text(asignatura.nombre, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val datos = listOfNotNull(
                    when (val cuantas = resumen?.pendientes ?: 0) {
                        0 -> null
                        1 -> "1 pendiente"
                        else -> "$cuantas pendientes"
                    },
                    resumen?.total?.let { "Total $it" },
                    asignatura.progreso?.let { "${it.toInt()} % hecho" }
                ).ifEmpty {
                    listOfNotNull(estado.contenidos[asignatura.id]?.materiales?.size?.takeIf { it > 0 }?.let { "$it materiales" })
                }
                if (datos.isNotEmpty()) {
                    Text(
                        text = datos.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                asignatura.progreso?.let { progreso ->
                    BarraProgreso(
                        progreso = (progreso / 100).toFloat(),
                        color = colorDeAsignatura(asignatura.nombre).contenido,
                        modifier = Modifier.padding(top = Espacio.s)
                    )
                }
            }
            if (nuevos > 0) EtiquetaEstado(if (nuevos == 1) "1 nuevo" else "$nuevos nuevos", Tono.INFO, conPunto = false)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
internal fun FilaAnuncio(anuncio: Anuncio, nuevo: Boolean, ahora: Long, conAsignatura: Boolean, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = alPulsar)
            .padding(Espacio.m)
    ) {
        if (conAsignatura) {
            SiglasAsignatura(anuncio.curso)
        } else {
            IconoTonal(Icons.Default.Campaign, if (nuevo) Tono.INFO else Tono.NEUTRO)
        }
        Column(modifier = Modifier.weight(1f).padding(start = Espacio.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = anuncio.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (nuevo) EtiquetaEstado("Nuevo", Tono.INFO, conPunto = false, modifier = Modifier.padding(start = Espacio.s))
            }
            Text(
                text = listOf(anuncio.autor, haceCuanto(anuncio.fecha, ahora)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val texto = parrafos(anuncio.mensaje, 220).replace('\n', ' ')
            if (texto.isNotBlank()) {
                Text(
                    text = texto,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Espacio.xs)
                )
            }
        }
    }
}

@Composable
private fun Resultados(estado: AsignaturasUiState, acciones: AccionesAsignaturas) {
    if (estado.hallazgos.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.SearchOff,
            titulo = "Nada con «${estado.consulta.trim()}»",
            detalle = "Se busca en los nombres de asignaturas, temas, materiales y ficheros."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Espacio.lateral, end = Espacio.lateral, bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        estado.hallazgos.groupBy { it.asignatura }.forEach { (asignatura, suyos) ->
            item(key = "t-${asignatura.id}") { TituloSeccion(asignatura.nombre, extra = suyos.size.toString()) }
            item(key = "r-${asignatura.id}") {
                Tarjeta(relleno = PaddingValues(0.dp)) {
                    suyos.forEachIndexed { indice, hallazgo ->
                        if (indice > 0) DivisorFila()
                        FilaHallazgo(hallazgo, estado, acciones)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaHallazgo(hallazgo: Hallazgo, estado: AsignaturasUiState, acciones: AccionesAsignaturas) {
    val recurso = hallazgo.recurso
    if (recurso == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { acciones.abrir(hallazgo.asignatura) }
                .padding(Espacio.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SiglasAsignatura(hallazgo.asignatura.nombre)
            Text("Abrir la asignatura", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = Espacio.m))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    } else {
        FilaRecurso(
            recurso = recurso,
            nuevo = false,
            descarga = recurso.ficheros.singleOrNull()?.let { estado.descargas[it.url] },
            contexto = hallazgo.tema?.nombre,
            alPulsar = { acciones.abrirRecurso(recurso) }
        )
    }
}
