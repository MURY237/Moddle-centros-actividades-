package com.asir.moodleactividades.data

import android.content.Context
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.ContenidoCurso
import com.asir.moodleactividades.domain.CopiaAnuncios
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class CopiaAsignaturas(val asignaturas: List<Asignatura>, val momento: Long)

/** Lo que ha cambiado en las asignaturas, para quien lo apunte y lo avise. */
interface OyenteContenidos {
    fun contenidos(antes: Map<Long, ContenidoCurso>, ahora: List<ContenidoCurso>, momento: Long)
    fun anuncios(antes: CopiaAnuncios?, ahora: CopiaAnuncios)
}

/**
 * Las asignaturas con sus temas, materiales y anuncios, guardadas en ficheros propios de la
 * app: un curso entero son cientos de KB, demasiado para las preferencias. Con ello se pueden
 * consultar sin conexión y saber qué hay de nuevo.
 */
class AlmacenContenidos(contexto: Context) {

    private val carpeta = File(contexto.applicationContext.filesDir, "contenidos")

    fun asignaturas(): CopiaAsignaturas? = leer("asignaturas")

    fun contenido(idCurso: Long): ContenidoCurso? = leer("curso-$idCurso")

    fun contenidos(ids: List<Long>): Map<Long, ContenidoCurso> =
        ids.mapNotNull { id -> contenido(id)?.let { id to it } }.toMap()

    fun anuncios(): CopiaAnuncios? = leer("anuncios")

    fun guardar(copia: CopiaAsignaturas) {
        escribir("asignaturas", json.encodeToString(copia))
        // De un curso del que ya no es alumno no hace falta guardar nada.
        val vigentes = copia.asignaturas.mapTo(mutableSetOf()) { "curso-${it.id}.json" }
        carpeta.listFiles().orEmpty()
            .filter { it.name.startsWith("curso-") && it.name !in vigentes }
            .forEach { it.delete() }
    }

    fun guardar(contenido: ContenidoCurso) = escribir("curso-${contenido.idCurso}", json.encodeToString(contenido))

    fun guardar(copia: CopiaAnuncios) = escribir("anuncios", json.encodeToString(copia))

    /** Hasta cuándo ha visto el alumno cada asignatura: lo posterior sale como nuevo. */
    fun vistos(): Map<Long, Long> = leer<Map<Long, Long>>("vistos").orEmpty()

    fun marcarVista(idCurso: Long, momento: Long) = escribir("vistos", json.encodeToString(vistos() + (idCurso to momento)))

    fun avisarCambio() = _cambios.update { it + 1 }

    fun borrar() {
        runCatching { carpeta.deleteRecursively() }
        avisarCambio()
    }

    private inline fun <reified T> leer(nombre: String): T? = runCatching {
        val fichero = File(carpeta, "$nombre.json")
        if (fichero.exists()) json.decodeFromString<T>(fichero.readText()) else null
    }.getOrNull()

    /** A un fichero aparte y luego se renombra: si la app muere a mitad, queda el anterior. */
    private fun escribir(nombre: String, texto: String) {
        runCatching {
            carpeta.mkdirs()
            val nuevo = File(carpeta, "$nombre.nuevo")
            nuevo.writeText(texto)
            nuevo.renameTo(File(carpeta, "$nombre.json"))
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val _cambios = MutableStateFlow(0)

        /** Cada vez que se guarda una lectura, también desde el trabajo de fondo. */
        val cambios: StateFlow<Int> = _cambios.asStateFlow()
    }
}
