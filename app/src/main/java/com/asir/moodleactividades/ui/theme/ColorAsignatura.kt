package com.asir.moodleactividades.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Un color por asignatura, el mismo en todas las pantallas. No hay verdes, rojos ni ámbar
 * puros: esos dicen si algo está entregado, suspenso o a punto de vencer.
 */
private val PaletaClara = listOf(
    ColoresTono(Color(0xFF2457C5), Color(0xFFE4EBFB)),
    ColoresTono(Color(0xFF0B7285), Color(0xFFDDF1F5)),
    ColoresTono(Color(0xFF8A3FA8), Color(0xFFF4E6F9)),
    ColoresTono(Color(0xFFB03A74), Color(0xFFFBE5EF)),
    ColoresTono(Color(0xFF4B4FCB), Color(0xFFE8E9FC)),
    ColoresTono(Color(0xFF7D5A3C), Color(0xFFF4EBE3)),
    ColoresTono(Color(0xFF3E6B57), Color(0xFFE3EFE9)),
    ColoresTono(Color(0xFF51607A), Color(0xFFE9EDF3))
)

private val PaletaOscura = listOf(
    ColoresTono(Color(0xFFA9C2FF), Color(0xFF1C2B52)),
    ColoresTono(Color(0xFF7DD3E3), Color(0xFF0E3540)),
    ColoresTono(Color(0xFFE0B0F2), Color(0xFF3A2145)),
    ColoresTono(Color(0xFFF7A8CB), Color(0xFF472033)),
    ColoresTono(Color(0xFFBEC1FF), Color(0xFF282A57)),
    ColoresTono(Color(0xFFDDBB9C), Color(0xFF3B2C20)),
    ColoresTono(Color(0xFFA5D3BD), Color(0xFF1F352B)),
    ColoresTono(Color(0xFFBAC6DA), Color(0xFF2A3342))
)

/** Qué color le toca a cada asignatura por su orden: así no se repite hasta la novena. */
val LocalColoresAsignatura = staticCompositionLocalOf<Map<String, Int>> { emptyMap() }

fun repartoDeColores(asignaturas: List<String>): Map<String, Int> =
    asignaturas.filter { it.isNotBlank() }.distinct().sorted().withIndex().associate { (indice, nombre) -> nombre to indice }

@Composable
fun colorDeAsignatura(nombre: String): ColoresTono {
    val paleta = if (LocalTemaOscuro.current) PaletaOscura else PaletaClara
    // Una que no está en el reparto (de otro curso, de una copia antigua) toma el de su nombre.
    val indice = LocalColoresAsignatura.current[nombre] ?: (nombre.hashCode() and 0x7fffffff)
    return paleta[indice % paleta.size]
}
