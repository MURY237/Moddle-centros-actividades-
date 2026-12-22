package com.asir.moodleactividades.ui.ajustes

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.data.Aspecto
import com.asir.moodleactividades.data.TemaApp
import com.asir.moodleactividades.ui.componentes.DivisorFila
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.FilaAjuste
import com.asir.moodleactividades.ui.componentes.FilaInterruptor
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeccionAspecto(
    aspecto: Aspecto,
    alCambiar: (Aspecto) -> Unit,
    /** Null si el lanzador del móvil no deja ponerlo desde la app. */
    alPonerWidget: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        TituloSeccion("Aspecto")
        Tarjeta(relleno = PaddingValues(0.dp)) {
            Column(modifier = Modifier.padding(Espacio.l)) {
                Text(
                    text = "Tema",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Espacio.s)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TemaApp.entries.forEachIndexed { indice, tema ->
                        SegmentedButton(
                            selected = aspecto.tema == tema,
                            onClick = { alCambiar(aspecto.copy(tema = tema)) },
                            shape = SegmentedButtonDefaults.itemShape(indice, TemaApp.entries.size),
                            // Sin la marca: con ella, «Automático» no cabe con la letra grande.
                            icon = {},
                            label = { Text(tema.etiqueta, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                DivisorFila()
                FilaInterruptor(
                    titulo = "Colores del móvil",
                    detalle = "Los de tu fondo de pantalla, en vez del azul de la app.",
                    icono = Icons.Default.Palette,
                    activo = aspecto.coloresDelMovil,
                    alCambiar = { alCambiar(aspecto.copy(coloresDelMovil = it)) }
                )
            }
            if (alPonerWidget != null) {
                DivisorFila()
                FilaAjuste(
                    titulo = "Poner el widget",
                    detalle = "Tus próximas entregas en la pantalla de inicio del móvil.",
                    icono = Icons.Default.Widgets,
                    alPulsar = alPonerWidget
                )
            }
        }
    }
}
