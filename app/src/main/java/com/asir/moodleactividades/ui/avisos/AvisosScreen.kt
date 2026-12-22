package com.asir.moodleactividades.ui.avisos

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PublishedWithChanges
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.asir.moodleactividades.data.Aviso
import com.asir.moodleactividades.data.TipoAviso
import com.asir.moodleactividades.domain.Contenidos
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.TextosMovimiento
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.ChipFiltro
import com.asir.moodleactividades.ui.componentes.EntreFiltros
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.IconoTonal
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.esEnlaceWeb
import com.asir.moodleactividades.ui.haceCuanto
import com.asir.moodleactividades.ui.theme.Tono

data class AccionesAvisos(
    val vaciar: () -> Unit = {},
    val abrirAjustes: () -> Unit = {},
    val abrirEnlace: (String) -> Unit = {},
    val cambiarVista: (VistaAvisos) -> Unit = {},
    val cambiarFiltro: (FiltroMovimientos) -> Unit = {},
    /** Lleva a la ficha de la nota o de la actividad del movimiento. */
    val abrirMovimiento: (Movimiento) -> Unit = {},
    val volver: () -> Unit = {}
)

@Composable
fun AvisosScreen(
    viewModel: AvisosViewModel,
    alAbrirAjustes: () -> Unit,
    alAbrirMovimiento: (Movimiento) -> Unit,
    alVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    AvisosContenido(
        estado = estado,
        acciones = AccionesAvisos(
            vaciar = viewModel::vaciar,
            abrirAjustes = alAbrirAjustes,
            abrirEnlace = { enlace ->
                if (esEnlaceWeb(enlace)) {
                    runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, enlace.toUri())) }
                }
            },
            cambiarVista = viewModel::cambiarVista,
            cambiarFiltro = viewModel::cambiarFiltro,
            abrirMovimiento = alAbrirMovimiento,
            volver = alVolver
        ),
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvisosContenido(
    estado: AvisosUiState,
    acciones: AccionesAvisos,
    modifier: Modifier = Modifier,
    ahora: Long = System.currentTimeMillis() / 1000
) {
    var confirmarVaciado by rememberSaveable { mutableStateOf(false) }
    val enMovimientos = estado.vista == VistaAvisos.MOVIMIENTOS
    val cantidad = if (enMovimientos) estado.movimientos.size else estado.avisos.size

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(
            titulo = "Avisos",
            subtitulo = if (enMovimientos) {
                when (cantidad) {
                    0 -> "Lo que cambia en Moodle"
                    1 -> "1 movimiento"
                    else -> "$cantidad movimientos"
                }
            } else {
                when (cantidad) {
                    0 -> "Ninguna notificación guardada"
                    1 -> "1 notificación guardada"
                    else -> "$cantidad notificaciones guardadas"
                }
            },
            alVolver = acciones.volver
        ) {
            if (cantidad > 0) {
                IconButton(onClick = { confirmarVaciado = true }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Vaciar la lista")
                }
            }
            // Qué se avisa y qué no se decide al lado de los propios avisos.
            IconButton(onClick = acciones.abrirAjustes) {
                Icon(Icons.Default.Settings, contentDescription = "Ajustes")
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Espacio.lateral)
                .padding(bottom = Espacio.s)
        ) {
            VistaAvisos.entries.forEachIndexed { indice, vista ->
                // La otra lista enseña cuánto tiene sin ver; la que se mira ya está vista.
                val pendientes = when (vista) {
                    VistaAvisos.MOVIMIENTOS -> estado.movimientosSinLeer
                    VistaAvisos.AVISOS -> estado.sinLeer
                }
                SegmentedButton(
                    selected = estado.vista == vista,
                    onClick = { acciones.cambiarVista(vista) },
                    shape = SegmentedButtonDefaults.itemShape(indice, VistaAvisos.entries.size),
                    label = {
                        Text(
                            text = if (pendientes > 0 && estado.vista != vista) {
                                "${vista.etiqueta} · $pendientes"
                            } else {
                                vista.etiqueta
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        if (enMovimientos) {
            ListaMovimientos(estado, acciones, ahora)
        } else {
            ListaAvisos(estado, acciones, ahora)
        }
    }

    if (confirmarVaciado) {
        AlertDialog(
            onDismissRequest = { confirmarVaciado = false },
            icon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
            title = { Text(if (enMovimientos) "¿Vaciar los movimientos?" else "¿Vaciar el historial?") },
            text = {
                Text(
                    if (enMovimientos) {
                        "Se borrarán los $cantidad movimientos apuntados; tus notas y tareas no " +
                            "cambian. No se puede deshacer."
                    } else {
                        "Se borrarán las $cantidad notificaciones guardadas. No se puede deshacer."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarVaciado = false
                    acciones.vaciar()
                }) { Text("Vaciar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarVaciado = false }) { Text("Cancelar") }
            }
        )
    }
}

// ---------------------------------------------------------------------- movimientos

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ListaMovimientos(estado: AvisosUiState, acciones: AccionesAvisos, ahora: Long) {
    if (estado.movimientos.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.SwapHoriz,
            titulo = "Sin movimientos todavía",
            detalle = "Cada vez que la app consulta Moodle, también en segundo plano, apunta aquí " +
                "lo que ha cambiado desde la vez anterior: notas nuevas o corregidas, comentarios, " +
                "anuncios, apuntes nuevos, actividades, plazos que se mueven y entregas.",
            modifier = Modifier.padding(top = Espacio.xxl)
        )
        return
    }

    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Espacio.lateral),
        horizontalArrangement = EntreFiltros
    ) {
        FiltroMovimientos.entries.forEach { filtro ->
            ChipFiltro(filtro.etiqueta, elegido = estado.filtro == filtro, alPulsar = { acciones.cambiarFiltro(filtro) })
        }
    }

    val visibles = estado.movimientosVisibles
    if (visibles.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.SwapHoriz,
            titulo = "Nada de este tipo",
            detalle = "No hay movimientos de «${estado.filtro.etiqueta.lowercase()}». " +
                "Elige «Todos» para ver el resto.",
            modifier = Modifier.padding(top = Espacio.xl)
        )
        return
    }

    val grupos = remember(visibles, ahora) { agruparPorDia(visibles, ahora) { it.momento } }
    LazyColumn(
        contentPadding = PaddingValues(bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        grupos.forEach { (dia, movimientos) ->
            stickyHeader(key = "mov-dia-" + dia.name) {
                TituloSeccion(
                    texto = dia.etiqueta,
                    extra = movimientos.size.toString(),
                    modifier = Modifier.padding(horizontal = Espacio.lateral)
                )
            }
            items(movimientos, key = { "mov-" + it.id.ifBlank { it.firma + it.momento } }) { movimiento ->
                val alPulsar: (() -> Unit)? = when {
                    movimiento.tieneFicha -> ({ acciones.abrirMovimiento(movimiento) })
                    else -> movimiento.url?.let { enlace -> { acciones.abrirEnlace(enlace) } }
                }
                TarjetaMovimiento(
                    movimiento = movimiento,
                    ahora = ahora,
                    nuevo = movimiento.momento > estado.nuevosDesde,
                    modifier = Modifier.padding(horizontal = Espacio.lateral),
                    alPulsar = alPulsar
                )
            }
        }
    }
}

/** Lleva a su ficha, o al menos a su pestaña, dentro de la app. */
private val Movimiento.tieneFicha: Boolean
    get() = claveDestino != null || enNotas || (tipo == TipoMovimiento.ACTIVIDAD_NUEVA && cantidad > 1)

/** Un movimiento en dos líneas, para el resumen de Inicio. */
@Composable
fun FilaMovimiento(movimiento: Movimiento, ahora: Long, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = Espacio.l, vertical = Espacio.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoTonal(iconoDe(movimiento.tipo), tonoDe(movimiento), tamano = 40.dp)
        Column(modifier = Modifier.weight(1f).padding(start = Espacio.m)) {
            Text(
                text = TextosMovimiento.titulo(movimiento),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                // Con el nombre entero de la asignatura no cabía cuándo ha sido.
                text = listOfNotNull(
                    Contenidos.siglas(movimiento.curso),
                    movimiento.nombre.takeIf { movimiento.enNotas && movimiento.cantidad == 1 } ?: movimiento.contexto,
                    haceCuanto(movimiento.momento, ahora).lowercase()
                ).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TarjetaMovimiento(
    movimiento: Movimiento,
    ahora: Long,
    nuevo: Boolean,
    alPulsar: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val tono = tonoDe(movimiento)
    val detalle = remember(movimiento) { TextosMovimiento.detalle(movimiento) }

    Tarjeta(modifier = modifier, alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row {
            IconoTonal(iconoDe(movimiento.tipo), tono)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Espacio.m)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = TextosMovimiento.titulo(movimiento),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (nuevo) FontWeight.Bold else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (alPulsar != null) {
                        Icon(
                            imageVector = if (movimiento.tieneFicha) {
                                Icons.AutoMirrored.Filled.KeyboardArrowRight
                            } else {
                                Icons.AutoMirrored.Filled.OpenInNew
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .padding(start = Espacio.xs)
                                .size(16.dp)
                        )
                    }
                }
                Text(
                    text = TextosMovimiento.subtitulo(movimiento),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (detalle.isNotEmpty()) {
                    Text(
                        text = detalle.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Espacio.xs)
                    )
                }
                Row(
                    modifier = Modifier.padding(top = Espacio.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Espacio.s)
                ) {
                    EtiquetaEstado(movimiento.tipo.etiqueta, tono)
                    if (nuevo) EtiquetaEstado("Nuevo", Tono.INFO, conPunto = false)
                    Text(
                        text = haceCuanto(movimiento.momento, ahora),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun iconoDe(tipo: TipoMovimiento): ImageVector = when (tipo) {
    TipoMovimiento.NOTA_NUEVA,
    TipoMovimiento.NOTA_CAMBIADA,
    TipoMovimiento.NOTA_PUBLICADA -> Icons.Default.Grade

    TipoMovimiento.COMENTARIO -> Icons.Default.Forum
    TipoMovimiento.NOTA_OCULTADA -> Icons.Default.VisibilityOff
    TipoMovimiento.NOTA_RETIRADA -> Icons.Default.ErrorOutline
    TipoMovimiento.TOTAL_CAMBIADO -> Icons.Default.TableChart
    TipoMovimiento.ANUNCIO -> Icons.Default.Campaign
    TipoMovimiento.MATERIAL_NUEVO -> Icons.AutoMirrored.Filled.NoteAdd
    TipoMovimiento.MATERIAL_ACTUALIZADO -> Icons.Default.PublishedWithChanges
    TipoMovimiento.ACTIVIDAD_NUEVA -> Icons.Default.NewReleases
    TipoMovimiento.ACTIVIDAD_RETIRADA -> Icons.Default.Delete
    TipoMovimiento.PLAZO_CAMBIADO -> Icons.Default.Event
    TipoMovimiento.ENTREGA_REGISTRADA -> Icons.Default.TaskAlt
    TipoMovimiento.ENTREGA_REABIERTA -> Icons.Default.Refresh
}

/** Una nota se pinta como en Notas: verde si aprueba, rojo si no y morado si sigue oculta. */
private fun tonoDe(movimiento: Movimiento): Tono = when (movimiento.tipo) {
    TipoMovimiento.NOTA_NUEVA,
    TipoMovimiento.NOTA_CAMBIADA,
    TipoMovimiento.NOTA_PUBLICADA -> when {
        movimiento.oculta -> Tono.OCULTA
        movimiento.aprobada == true -> Tono.EXITO
        movimiento.aprobada == false -> Tono.PELIGRO
        else -> Tono.INFO
    }

    TipoMovimiento.COMENTARIO,
    TipoMovimiento.ANUNCIO,
    TipoMovimiento.MATERIAL_NUEVO,
    TipoMovimiento.MATERIAL_ACTUALIZADO,
    TipoMovimiento.ACTIVIDAD_NUEVA -> Tono.INFO

    TipoMovimiento.NOTA_OCULTADA -> Tono.OCULTA
    TipoMovimiento.NOTA_RETIRADA,
    TipoMovimiento.TOTAL_CAMBIADO,
    TipoMovimiento.ACTIVIDAD_RETIRADA -> Tono.NEUTRO

    TipoMovimiento.PLAZO_CAMBIADO, TipoMovimiento.ENTREGA_REABIERTA -> Tono.AVISO
    TipoMovimiento.ENTREGA_REGISTRADA -> Tono.EXITO
}

// ---------------------------------------------------------------------- avisos

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListaAvisos(estado: AvisosUiState, acciones: AccionesAvisos, ahora: Long) {
    if (estado.avisos.isEmpty()) {
        EstadoVacio(
            icono = Icons.Default.NotificationsNone,
            titulo = "Sin avisos todavía",
            detalle = "Aquí se guardan las notificaciones de entregas cercanas, faltas y NetAcad. " +
                "Las notas y las actividades nuevas están en Movimientos.",
            modifier = Modifier.padding(top = Espacio.xxl)
        )
        return
    }

    val grupos = remember(estado.avisos, ahora) { agruparPorDia(estado.avisos, ahora) }
    LazyColumn(
        contentPadding = PaddingValues(bottom = Espacio.xl),
        verticalArrangement = Arrangement.spacedBy(Espacio.s)
    ) {
        grupos.forEach { (dia, avisos) ->
            stickyHeader(key = "dia-" + dia.name) {
                TituloSeccion(
                    texto = dia.etiqueta,
                    extra = avisos.size.toString(),
                    modifier = Modifier.padding(horizontal = Espacio.lateral)
                )
            }
            // La clave tiene que ser única de verdad: con la hora y el título, cinco faltas
            // de la misma asignatura anotadas en el mismo segundo repetían clave y la lista
            // se llevaba por delante la pantalla entera.
            items(avisos, key = { it.id }) { aviso ->
                TarjetaAviso(
                    aviso = aviso,
                    ahora = ahora,
                    modifier = Modifier.padding(horizontal = Espacio.lateral)
                ) { aviso.url?.let(acciones.abrirEnlace) }
            }
        }
    }
}

@Composable
private fun TarjetaAviso(aviso: Aviso, ahora: Long, modifier: Modifier = Modifier, alPulsar: () -> Unit) {
    val tono = tonoDe(aviso.tipo)

    Tarjeta(
        modifier = modifier,
        alPulsar = if (aviso.url != null) alPulsar else null,
        relleno = PaddingValues(Espacio.m)
    ) {
        Row {
            IconoTonal(iconoDe(aviso.tipo), tono)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Espacio.m)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = aviso.titulo,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (aviso.url != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .padding(start = Espacio.xs)
                                .size(14.dp)
                        )
                    }
                }
                Text(
                    text = aviso.texto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.padding(top = Espacio.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Espacio.s)
                ) {
                    EtiquetaEstado(aviso.tipo.etiqueta, tono)
                    Text(
                        text = haceCuanto(aviso.momento, ahora),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun iconoDe(tipo: TipoAviso): ImageVector = when (tipo) {
    TipoAviso.ENTREGA -> Icons.Default.NotificationsActive
    TipoAviso.NUEVA -> Icons.Default.NewReleases
    TipoAviso.NOTA -> Icons.Default.Grade
    TipoAviso.FALTA -> Icons.Default.EventBusy
}

private fun tonoDe(tipo: TipoAviso): Tono = when (tipo) {
    TipoAviso.ENTREGA -> Tono.AVISO
    TipoAviso.NUEVA -> Tono.INFO
    TipoAviso.NOTA -> Tono.EXITO
    TipoAviso.FALTA -> Tono.PELIGRO
}
