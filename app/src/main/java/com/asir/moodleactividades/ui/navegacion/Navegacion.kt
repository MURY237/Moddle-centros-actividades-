package com.asir.moodleactividades.ui.navegacion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Las pantallas de la app. Las que llevan icono son las pestañas de la barra inferior; las
 * demás se abren desde ellas y tienen su botón de volver.
 */
enum class Seccion(val etiqueta: String, val icono: ImageVector? = null) {
    INICIO("Inicio", Icons.Default.Home),
    ACTIVIDADES("Tareas", Icons.AutoMirrored.Filled.Assignment),
    ASIGNATURAS("Asignaturas", Icons.Default.School),
    NOTAS("Notas", Icons.Default.Grade),
    MAS("Más", Icons.Default.GridView),

    AVISOS("Avisos"),
    FALTAS("Faltas"),
    HORARIO("Horario"),
    GRUPOS("Grupos"),
    NETACAD("NetAcad"),
    AJUSTES("Ajustes");

    val esPestana: Boolean get() = icono != null

    companion object {
        val PESTANAS = entries.filter { it.esPestana }

        /**
         * Las que puede abrir una notificación. Cualquier app del móvil puede mandarle un
         * mensaje a esta: los ajustes no se abren desde fuera.
         */
        val DESDE_AVISOS = entries - AJUSTES
    }
}

/**
 * Adónde lleva tocar una notificación o un movimiento: una pantalla y, si se sabe, la ficha
 * que abrir en ella (la clave de una nota, de una actividad o de una asignatura).
 */
data class Destino(val seccion: Seccion, val clave: String? = null)

/**
 * Por dónde ha ido el alumno: una pestaña y, encima, lo que ha abierto desde ella. «Atrás» lo
 * deshace en orden y, desde cualquier otra pestaña, termina en Inicio antes de salir.
 */
data class Recorrido(val pila: List<Seccion> = listOf(Seccion.INICIO)) {

    val actual: Seccion get() = pila.last()

    /** La pestaña que se ve activa en la barra. */
    val pestana: Seccion get() = pila.last { it.esPestana }

    /** Desde dónde se ha llegado; null si se ha entrado por la barra. */
    val anterior: Seccion? get() = pila.getOrNull(pila.size - 2)

    val puedeVolver: Boolean get() = pila.size > 1 || actual != Seccion.INICIO

    /** Desde la barra: se empieza de nuevo en esa pestaña. */
    fun enPestana(seccion: Seccion) = Recorrido(listOf(seccion))

    /** Desde dentro de la app: se apila, para poder volver adonde se estaba. */
    fun ir(seccion: Seccion): Recorrido =
        if (seccion in pila) Recorrido(pila.take(pila.indexOf(seccion) + 1)) else Recorrido(pila + seccion)

    fun atras(): Recorrido = if (pila.size > 1) Recorrido(pila.dropLast(1)) else Recorrido()

    companion object {
        /** Para que al girar el móvil, o al volver tras un rato, se siga donde se estaba. */
        val Guardado = listSaver<Recorrido, String>(
            save = { recorrido -> recorrido.pila.map { it.name } },
            restore = { nombres ->
                val pila = nombres.mapNotNull { nombre -> Seccion.entries.firstOrNull { it.name == nombre } }
                if (pila.firstOrNull()?.esPestana == true) Recorrido(pila) else Recorrido()
            }
        )
    }
}

/** [globos]: cuánto hay sin ver en cada pestaña. */
@Composable
fun BarraNavegacion(actual: Seccion, globos: Map<Seccion, Int>, alElegir: (Seccion) -> Unit) {
    // Los rótulos no crecen con la letra del sistema, como en las barras de Android: con la
    // letra grande, «Asignaturas» se quedaba en «Asign…» y no decía nada.
    val tamano = with(LocalDensity.current) { 11.5.dp.toSp() }

    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        Seccion.PESTANAS.forEach { seccion ->
            val sinVer = globos[seccion] ?: 0
            NavigationBarItem(
                selected = actual == seccion,
                onClick = { alElegir(seccion) },
                icon = {
                    val icono = requireNotNull(seccion.icono)
                    if (sinVer > 0) {
                        BadgedBox(badge = { Badge { Text(if (sinVer > 99) "99+" else sinVer.toString()) } }) {
                            Icon(icono, contentDescription = null)
                        }
                    } else {
                        Icon(icono, contentDescription = null)
                    }
                },
                label = {
                    Text(
                        text = seccion.etiqueta,
                        fontSize = tamano,
                        letterSpacing = 0.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}
