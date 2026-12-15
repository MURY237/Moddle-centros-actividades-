package com.asir.moodleactividades.data

import android.content.Context
import android.content.SharedPreferences
import com.asir.moodleactividades.domain.LimpiezaMovimientos
import com.asir.moodleactividades.domain.Movimiento
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs

/**
 * El apartado de Movimientos: todo lo que la app ha visto cambiar en Moodle, haya avisado o
 * no. Queda en el móvil, como el historial de avisos.
 */
class RegistroMovimientos(contexto: Context) {

    private val prefs = contexto.applicationContext
        .getSharedPreferences("movimientos", Context.MODE_PRIVATE)

    init {
        limpiarRepetidosUnaVez()
    }

    /**
     * Apunta los movimientos y devuelve los que de verdad eran nuevos. La carga de la pantalla
     * y la de fondo pueden coincidir y detectar lo mismo: lo repetido no se apunta otra vez,
     * y así tampoco se avisa dos veces. La ventana es amplia a propósito: si algún día un
     * fallo hiciera detectar lo mismo en cada comprobación, avisaría una vez y no cada hora.
     */
    fun anadir(movimientos: List<Movimiento>): List<Movimiento> {
        if (movimientos.isEmpty()) return emptyList()
        synchronized(CERROJO) {
            val actuales = leer()
            val nuevos = movimientos
                .distinctBy { it.firma }
                .filterNot { movimiento ->
                    actuales.any {
                        it.firma == movimiento.firma && abs(movimiento.momento - it.momento) < VENTANA_REPETICION
                    }
                }
                .mapIndexed { posicion, movimiento ->
                    movimiento.copy(id = "${movimiento.momento}-$posicion-${movimiento.firma.hashCode().toUInt().toString(16)}")
                }
            if (nuevos.isNotEmpty()) guardar(nuevos + actuales)
            return nuevos
        }
    }

    fun leer(): List<Movimiento> {
        val guardado = prefs.getString(LISTA, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Movimiento>>(guardado) }.getOrDefault(emptyList())
    }

    fun sinLeer(): Int {
        val corte = leidosHasta()
        return leer().count { it.momento > corte }
    }

    /** Lo apuntado después de esto aún no se ha visto. */
    fun leidosHasta(): Long = prefs.getLong(LEIDOS_HASTA, 0)

    fun marcarLeidos() {
        prefs.edit().putLong(LEIDOS_HASTA, System.currentTimeMillis() / 1000).apply()
    }

    fun borrar() = prefs.edit().remove(LISTA).apply()

    /** Para que la lista abierta en pantalla se entere de lo que apunta el trabajo de fondo. */
    fun escuchar(alCambiar: () -> Unit): SharedPreferences.OnSharedPreferenceChangeListener {
        val oyente = SharedPreferences.OnSharedPreferenceChangeListener { _, clave ->
            if (clave == LISTA) alCambiar()
        }
        prefs.registerOnSharedPreferenceChangeListener(oyente)
        return oyente
    }

    fun dejarDeEscuchar(oyente: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(oyente)
    }

    /** Quita lo que la 2.11 apuntó repetido cada hora. Solo hace falta una vez. */
    private fun limpiarRepetidosUnaVez() {
        if (prefs.getBoolean(LIMPIO_2_11_1, false)) return
        synchronized(CERROJO) {
            val actuales = leer()
            val limpios = LimpiezaMovimientos.sinRepetidos(actuales)
            val editor = prefs.edit().putBoolean(LIMPIO_2_11_1, true)
            if (limpios.size != actuales.size) {
                runCatching { json.encodeToString(limpios) }.getOrNull()?.let { editor.putString(LISTA, it) }
            }
            editor.apply()
        }
    }

    private fun guardar(movimientos: List<Movimiento>) {
        // Sin tope, el registro crecería sin fin dentro de las preferencias.
        val recortado = movimientos.sortedByDescending { it.momento }.take(MAXIMO)
        val serializado = runCatching { json.encodeToString(recortado) }.getOrNull() ?: return
        prefs.edit().putString(LISTA, serializado).apply()
    }

    private companion object {
        const val LISTA = "lista"
        const val LEIDOS_HASTA = "leidos_hasta"
        const val MAXIMO = 250
        const val VENTANA_REPETICION = 12 * 3600L
        const val LIMPIO_2_11_1 = "limpio_2_11_1"
        val json = Json { ignoreUnknownKeys = true }

        /** El trabajo de fondo y la pantalla escriben desde hilos distintos del mismo proceso. */
        val CERROJO = Any()
    }
}
