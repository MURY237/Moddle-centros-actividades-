package com.asir.moodleactividades.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.ui.theme.Tono
import java.io.File
import java.util.Locale

enum class EstadoDescarga { PENDIENTE, DESCARGANDO, LISTA, ERROR }

data class DescargaUi(
    val estado: EstadoDescarga = EstadoDescarga.PENDIENTE,
    val archivo: File? = null
)

/** Un fichero de Moodle: qué es, cuánto ocupa y el botón que toca según esté o no en el móvil. */
@Composable
fun FilaFichero(
    adjunto: Adjunto,
    descarga: DescargaUi,
    alDescargar: () -> Unit,
    alAbrir: (File) -> Unit,
    alCompartir: (File) -> Unit,
    modifier: Modifier = Modifier
) {
    val archivo = descarga.archivo.takeIf { descarga.estado == EstadoDescarga.LISTA }
    // Tocar la fila hace lo mismo que el botón principal: es un blanco mucho más grande.
    val alPulsar: (() -> Unit)? = when {
        descarga.estado == EstadoDescarga.DESCARGANDO -> null
        archivo != null -> ({ alAbrir(archivo) })
        else -> alDescargar
    }
    Tarjeta(modifier = modifier, alPulsar = alPulsar, relleno = PaddingValues(Espacio.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoTonal(iconoDeFichero(adjunto.nombre, adjunto.tipo), Tono.INFO)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = adjunto.nombre,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        descarga.estado == EstadoDescarga.DESCARGANDO -> "Descargando…"
                        archivo != null -> "Guardado en el móvil"
                        descarga.estado == EstadoDescarga.ERROR -> "No se pudo descargar"
                        else -> tamanoLegible(adjunto.tamano) ?: "Archivo adjunto"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (descarga.estado == EstadoDescarga.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            // Botones de icono: uno con texto le quitaba medio ancho al nombre del archivo.
            when {
                descarga.estado == EstadoDescarga.DESCARGANDO -> Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }

                archivo != null -> {
                    IconButton(onClick = { alCompartir(archivo) }) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir", modifier = Modifier.size(20.dp))
                    }
                    FilledTonalIconButton(onClick = { alAbrir(archivo) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Abrir",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                descarga.estado == EstadoDescarga.ERROR -> FilledTonalIconButton(onClick = alDescargar) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reintentar la descarga", modifier = Modifier.size(20.dp))
                }

                // Pendiente, o lista sin fichero (no debería pasar): se ofrece bajarlo.
                else -> FilledTonalIconButton(onClick = alDescargar) {
                    Icon(Icons.Default.Download, contentDescription = "Descargar", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

fun iconoDeFichero(nombre: String, tipo: String): ImageVector {
    val pista = "$tipo $nombre".lowercase(Locale.ROOT)
    return when {
        "pdf" in pista -> Icons.Default.PictureAsPdf
        "image" in pista || Regex("\\.(png|jpe?g|gif|webp|bmp)$").containsMatchIn(pista) -> Icons.Default.Image
        "sheet" in pista || "excel" in pista || "csv" in pista -> Icons.Default.TableChart
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

/** «PDF», «PKT», «ZIP»: lo que dice de un fichero su extensión; vacío si no tiene. */
fun extensionDe(nombre: String): String =
    nombre.substringAfterLast('.', "").takeIf { it.length in 1..5 }?.uppercase(Locale.ROOT).orEmpty()

/** Moodle da el tamaño en bytes; en pantalla se lee mejor en KB o MB. Null si no lo da. */
fun tamanoLegible(bytes: Long): String? = when {
    bytes <= 0 -> null
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(ESPANOL, "%.0f KB", bytes / 1024.0)
    else -> String.format(ESPANOL, "%.1f MB", bytes / (1024.0 * 1024))
}

private val ESPANOL = Locale.forLanguageTag("es-ES")
