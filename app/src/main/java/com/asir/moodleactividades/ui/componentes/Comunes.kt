package com.asir.moodleactividades.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Contenidos

/** Un filtro de una fila. El elegido va en el color de la app: en gris apenas se distinguía. */
@Composable
fun ChipFiltro(texto: String, elegido: Boolean, alPulsar: () -> Unit, modifier: Modifier = Modifier, icono: (@Composable () -> Unit)? = null) {
    FilterChip(
        selected = elegido,
        onClick = alPulsar,
        label = { Text(texto) },
        trailingIcon = icono,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = elegido,
            borderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    )
}

/**
 * El desplegable que filtra por asignatura (en NetAcad, por curso), dentro de la fila de
 * filtros. Elegida una, enseña sus siglas: el nombre entero no cabría.
 */
@Composable
fun ChipAsignatura(
    asignaturas: List<String>,
    seleccionada: String?,
    alElegir: (String?) -> Unit,
    rotulo: String = "Asignatura",
    todas: String = "Todas las asignaturas"
) {
    var desplegado by remember { mutableStateOf(false) }

    Box {
        ChipFiltro(
            texto = seleccionada?.let { Contenidos.siglas(it) } ?: rotulo,
            elegido = seleccionada != null,
            alPulsar = { desplegado = true },
            icono = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.semantics { contentDescription = "$rotulo: " + (seleccionada ?: todas) }
        )
        DropdownMenu(expanded = desplegado, onDismissRequest = { desplegado = false }) {
            DropdownMenuItem(
                text = { Text(todas) },
                onClick = {
                    alElegir(null)
                    desplegado = false
                }
            )
            asignaturas.forEach { asignatura ->
                DropdownMenuItem(
                    text = { Text(asignatura) },
                    leadingIcon = { SiglasAsignatura(asignatura, tamano = 32.dp) },
                    onClick = {
                        alElegir(asignatura)
                        desplegado = false
                    }
                )
            }
        }
    }
}

/** Lo que se enseña cuando no hay nada: icono, qué pasa y, si hace falta, qué hacer. */
@Composable
fun EstadoVacio(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    detalle: String,
    modifier: Modifier = Modifier,
    accion: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        accion?.invoke()
    }
}
