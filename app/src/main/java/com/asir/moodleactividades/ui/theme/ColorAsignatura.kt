package com.asir.moodleactividades.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Un color por asignatura, el mismo en todas las pantallas. No hay verdes, rojos ni ámbar
 * puros: esos dicen si algo está entregado, suspenso o a punto de vencer.
 *
 * El orden importa: cada color se distingue bien del anterior y del siguiente, también con
 * daltonismo, y las asignaturas seguidas en una lista reciben colores seguidos. Aun así, el
 * color nunca va solo: lo acompañan siempre las siglas o el nombre.
 */
private val PaletaClara = listOf(
    ColoresTono(Color(0xFF0A5FD6), Color(0xFFE4EDFC)), // azul
    ColoresTono(Color(0xFFBE1E63), Color(0xFFFEE6EC)), // rosa
    ColoresTono(Color(0xFF006E78), Color(0xFFDDF1F3)), // turquesa
    ColoresTono(Color(0xFF5145C4), Color(0xFFEAE9FC)), // índigo
    ColoresTono(Color(0xFF8A4B2A), Color(0xFFF7E9E1)), // cobre
    ColoresTono(Color(0xFF7A2C86), Color(0xFFF6E7F8)), // púrpura
    ColoresTono(Color(0xFF646B00), Color(0xFFEDEFDA)), // oliva
    ColoresTono(Color(0xFF8F3F74), Color(0xFFFAE6F1)) // ciruela
)

private val PaletaOscura = listOf(
    ColoresTono(Color(0xFF7FB2FF), Color(0xFF192C48)),
    ColoresTono(Color(0xFFFF8FB4), Color(0xFF432029)),
    ColoresTono(Color(0xFF4CC3CF), Color(0xFF0C3338)),
    ColoresTono(Color(0xFFABA4FF), Color(0xFF29264C)),
    ColoresTono(Color(0xFFE2A37F), Color(0xFF3D2719)),
    ColoresTono(Color(0xFFE39BF0), Color(0xFF382238)),
    ColoresTono(Color(0xFFC4CB62), Color(0xFF2C2E0E)),
    ColoresTono(Color(0xFFE59ACB), Color(0xFF3D2133))
)

/** Qué color le toca a cada asignatura por su orden: así no se repite hasta la novena. */
val LocalColoresAsignatura = staticCompositionLocalOf<Map<String, Int>> { emptyMap() }

fun repartoDeColores(asignaturas: List<String>): Map<String, Int> =
    asignaturas.filter { it.isNotBlank() }.distinct().sorted().withIndex().associate { (indice, nombre) -> nombre to indice }

@Composable
fun colorDeAsignatura(nombre: String): ColoresTono =
    colorDeAsignatura(nombre, LocalColoresAsignatura.current, LocalTemaOscuro.current)

/** Fuera de la interfaz (el widget) no hay tema al que preguntar: se le dice. */
fun colorDeAsignatura(nombre: String, reparto: Map<String, Int>, oscuro: Boolean): ColoresTono {
    val paleta = if (oscuro) PaletaOscura else PaletaClara
    // Una que no está en el reparto (de otro curso, de una copia antigua) toma el de su nombre.
    val indice = reparto[nombre] ?: (nombre.hashCode() and 0x7fffffff)
    return paleta[indice % paleta.size]
}
