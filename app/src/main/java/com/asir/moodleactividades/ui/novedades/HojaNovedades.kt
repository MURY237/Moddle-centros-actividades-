package com.asir.moodleactividades.ui.novedades

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.FilaAjuste

/** Una vez, al llegar a la 3.0 desde una versión anterior: dónde está ahora cada cosa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaNovedades(alPonerWidget: (() -> Unit)?, alCerrar: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) { NovedadesContenido(alPonerWidget, alCerrar) }
}

/** [alPonerWidget] es null si el lanzador del móvil no deja ponerlo desde la app. */
@Composable
fun NovedadesContenido(alPonerWidget: (() -> Unit)?, alCerrar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = Espacio.xl)
    ) {
        Text(
            text = "Novedades de la 3.0",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Espacio.l)
        )
        Text(
            text = "La app se ha reorganizado. Dónde está cada cosa:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Espacio.l).padding(top = Espacio.xs, bottom = Espacio.s)
        )
        FilaAjuste(
            titulo = "Inicio",
            detalle = "Lo siguiente que toca entregar, tus próximos 7 días, lo que ha cambiado y las últimas notas.",
            icono = Icons.Default.Home
        )
        FilaAjuste(
            titulo = "Asignaturas",
            detalle = "Los apuntes y enlaces de cada tema, los anuncios del profesorado y un buscador. También sin conexión.",
            icono = Icons.Default.School
        )
        FilaAjuste(
            titulo = "Calendario",
            detalle = "Arriba, en Tareas. Con las entregas y los exámenes de tus grupos.",
            icono = Icons.Default.CalendarMonth
        )
        FilaAjuste(
            titulo = "Notas",
            detalle = "Cómo vas en cada asignatura y qué necesitas para aprobar.",
            icono = Icons.Default.Grade
        )
        FilaAjuste(
            titulo = "Más",
            detalle = "Aquí están ahora Faltas, Horario, Grupos, NetAcad, Avisos y Ajustes.",
            icono = Icons.Default.GridView
        )
        FilaAjuste(
            titulo = "Widget",
            detalle = "Tus próximas entregas en la pantalla de inicio del móvil.",
            icono = Icons.Default.Widgets,
            final = alPonerWidget?.let { poner -> { TextButton(onClick = poner) { Text("Ponerlo") } } }
        )
        Button(
            onClick = alCerrar,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Espacio.l).padding(top = Espacio.m)
        ) { Text("Entendido") }
    }
}
