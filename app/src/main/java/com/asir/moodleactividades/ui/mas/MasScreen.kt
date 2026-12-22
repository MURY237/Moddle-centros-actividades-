package com.asir.moodleactividades.ui.mas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.FilaAjuste
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.theme.Tono

data class MasUiState(
    val nombre: String = "",
    val centro: String = "",
    val version: String = "",
    val sinLeer: Int = 0,
    val sitio: String = ""
)

data class AccionesMas(
    val verAvisos: () -> Unit = {},
    val verFaltas: () -> Unit = {},
    val verHorario: () -> Unit = {},
    val verGrupos: () -> Unit = {},
    val verNetacad: () -> Unit = {},
    val verAjustes: () -> Unit = {},
    val abrirMoodle: () -> Unit = {},
    val cerrarSesion: () -> Unit = {}
)

/** Todo lo que no cabe en la barra de abajo, con su nombre entero y para qué sirve. */
@Composable
fun MasContenido(estado: MasUiState, acciones: AccionesMas, modifier: Modifier = Modifier) {
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        CabeceraPantalla(titulo = "Más")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Espacio.lateral)
                .padding(bottom = Espacio.xl)
        ) {
            Perfil(estado)

            TituloSeccion("Tu clase")
            Tarjeta(relleno = PaddingValues(0.dp)) {
                FilaAjuste(
                    titulo = "Avisos y movimientos",
                    detalle = "Todo lo que ha cambiado en Moodle y las notificaciones recibidas",
                    icono = Icons.Default.Notifications,
                    alPulsar = acciones.verAvisos,
                    final = if (estado.sinLeer > 0) {
                        { EtiquetaEstado("${estado.sinLeer} sin leer", Tono.INFO, conPunto = false) }
                    } else {
                        null
                    }
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Horario y autobús",
                    detalle = "Tu horario de clase y cuánto falta para el próximo autobús",
                    icono = Icons.Default.CalendarMonth,
                    alPulsar = acciones.verHorario
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Faltas de asistencia",
                    detalle = "Las de tu sesión de Séneca",
                    icono = Icons.Default.EventBusy,
                    alPulsar = acciones.verFaltas
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Grupos",
                    detalle = "Chat y exámenes con tus compañeros",
                    icono = Icons.Default.Groups,
                    alPulsar = acciones.verGrupos
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Cisco NetAcad",
                    detalle = "Exámenes y prácticas de tus cursos de Cisco",
                    icono = Icons.Default.Hub,
                    alPulsar = acciones.verNetacad
                )
            }

            TituloSeccion("Aplicación")
            Tarjeta(relleno = PaddingValues(0.dp)) {
                FilaAjuste(
                    titulo = "Ajustes",
                    detalle = "Notificaciones, aspecto y acerca de",
                    icono = Icons.Default.Settings,
                    tono = Tono.NEUTRO,
                    alPulsar = acciones.verAjustes
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Abrir Moodle en el navegador",
                    detalle = estado.sitio,
                    icono = Icons.Default.Public,
                    tono = Tono.NEUTRO,
                    alPulsar = acciones.abrirMoodle,
                    final = {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                DivisorFila()
                FilaAjuste(
                    titulo = "Cerrar sesión",
                    icono = Icons.AutoMirrored.Filled.Logout,
                    tono = Tono.PELIGRO,
                    alPulsar = { confirmarSalida = true },
                    final = {}
                )
            }

            Text(
                text = "Actividades Moodle ${estado.version}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Espacio.l).align(Alignment.CenterHorizontally)
            )
        }
    }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    "Se borran de este móvil tus tareas, notas, materiales, adjuntos descargados y " +
                        "el historial de avisos. Séneca, NetAcad y los grupos siguen conectados: se " +
                        "desconectan desde su pantalla."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSalida = false
                    acciones.cerrarSesion()
                }) { Text("Cerrar sesión", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun Perfil(estado: MasUiState) {
    if (estado.nombre.isBlank() && estado.centro.isBlank()) return
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = iniciales(estado.nombre),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.fillMaxWidth().padding(start = Espacio.l)) {
                Text(
                    text = estado.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = estado.centro,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun iniciales(nombre: String): String =
    nombre.split(' ', ',').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()
