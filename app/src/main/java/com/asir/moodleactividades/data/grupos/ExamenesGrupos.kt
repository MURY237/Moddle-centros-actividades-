package com.asir.moodleactividades.data.grupos

import android.content.Context
import com.asir.moodleactividades.domain.Examen
import com.asir.moodleactividades.domain.ExamenDeGrupo
import com.asir.moodleactividades.domain.Grupo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * La copia de los exámenes de cada grupo. Los grupos viven en su pantalla, pero un examen
 * tiene que salir también en Inicio, en el calendario de tareas y en el widget, con o sin
 * conexión.
 */
class AlmacenExamenes(contexto: Context) {

    private val prefs = contexto.applicationContext.getSharedPreferences("examenes_grupos", Context.MODE_PRIVATE)

    fun leer(): List<ExamenDeGrupo> = prefs.all.keys
        .filter { it.startsWith(GRUPO) }
        .mapNotNull { clave -> prefs.getString(clave, null) }
        .mapNotNull { texto -> runCatching { json.decodeFromString(Copia.serializer(), texto) }.getOrNull() }
        .flatMap { copia -> copia.examenes.map { ExamenDeGrupo(it, copia.nombre) } }

    fun guardar(grupo: Grupo, examenes: List<Examen>) {
        val texto = json.encodeToString(Copia.serializer(), Copia(grupo.nombre, examenes))
        if (prefs.getString(GRUPO + grupo.id, null) == texto) return
        prefs.edit().putString(GRUPO + grupo.id, texto).apply()
        cambio()
    }

    /** Los de un grupo del que se ha salido ya no pintan nada. */
    fun conservarSolo(grupos: Collection<String>) {
        val sobran = prefs.all.keys.filter { it.startsWith(GRUPO) && it.removePrefix(GRUPO) !in grupos }
        if (sobran.isEmpty()) return
        prefs.edit().apply { sobran.forEach(::remove) }.apply()
        cambio()
    }

    var momento: Long
        get() = prefs.getLong(MOMENTO, 0)
        set(valor) = prefs.edit().putLong(MOMENTO, valor).apply()

    private fun cambio() = _cambios.update { it + 1 }

    @Serializable
    private data class Copia(val nombre: String, val examenes: List<Examen>)

    companion object {
        private const val GRUPO = "g-"
        private const val MOMENTO = "momento"
        private val json = Json { ignoreUnknownKeys = true }

        private val _cambios = MutableStateFlow(0)

        /** Sube con cada cambio: quien los enseña vuelve a leerlos. */
        val cambios: StateFlow<Int> = _cambios.asStateFlow()
    }
}

/** Los exámenes de todos los grupos del móvil, y no solo los del que está abierto. */
class RepositorioExamenes(
    private val grupos: RepositorioGrupos?,
    private val almacen: AlmacenExamenes,
    /** Preguntar sin identidad crearía una: quien no usa los grupos no debe aparecer en ellos. */
    private val hayIdentidad: () -> Boolean
) {
    fun guardados(): List<ExamenDeGrupo> = almacen.leer()

    /** Como mucho una vez cada [FRESCURA] segundos. Sin conexión se queda lo guardado. */
    suspend fun actualizarSiConviene(ahora: Long = System.currentTimeMillis() / 1000) {
        val repo = grupos ?: return
        if (ahora - almacen.momento < FRESCURA || !hayIdentidad()) return
        try {
            val mios = repo.misGrupos()
            mios.forEach { grupo -> almacen.guardar(grupo, repo.examenes(grupo.id)) }
            almacen.conservarSolo(mios.map { it.id })
            almacen.momento = ahora
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // La pantalla de Grupos ya cuenta qué falla; aquí se sigue con la copia.
        }
    }

    private companion object {
        const val FRESCURA = 10 * 60L
    }
}
