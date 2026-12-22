package com.asir.moodleactividades.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.ui.haceCuanto
import com.asir.moodleactividades.ui.theme.Tono

/** El botón de recargar de las cabeceras; mientras carga, da vueltas en su sitio. */
@Composable
fun BotonActualizar(cargando: Boolean, alPulsar: () -> Unit) {
    if (cargando) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    } else {
        IconButton(onClick = alPulsar) { Icon(Icons.Default.Refresh, contentDescription = "Actualizar") }
    }
}

/** Hay datos en pantalla, pero son de otra vez: por qué, de cuándo y el botón de reintentar. */
@Composable
fun AvisoSinActualizar(
    error: String,
    alReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    momento: Long? = null
) = Aviso(
    titulo = "Sin actualizar",
    texto = error + momento?.let { " Datos de " + haceCuanto(it).lowercase() + "." }.orEmpty(),
    tono = Tono.AVISO,
    accion = "Reintentar",
    alPulsarAccion = alReintentar,
    modifier = modifier
)
