package com.asir.moodleactividades.ui.avisos

import androidx.lifecycle.ViewModel
import com.asir.moodleactividades.data.Aviso
import com.asir.moodleactividades.data.HistorialAvisos
import com.asir.moodleactividades.data.RegistroMovimientos
import com.asir.moodleactividades.domain.CategoriaMovimiento
import com.asir.moodleactividades.domain.Movimiento
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** La pantalla tiene dos listas: lo que cambia en Moodle y las notificaciones guardadas. */
enum class VistaAvisos(val etiqueta: String) {
    MOVIMIENTOS("Movimientos"),
    AVISOS("Avisos")
}

enum class FiltroMovimientos(val etiqueta: String, val categoria: CategoriaMovimiento?) {
    TODOS("Todos", null),
    NOTAS("Notas", CategoriaMovimiento.NOTAS),
    ANUNCIOS("Anuncios", CategoriaMovimiento.ANUNCIOS),
    MATERIAL("Material", CategoriaMovimiento.MATERIAL),
    ACTIVIDADES("Actividades", CategoriaMovimiento.ACTIVIDADES),
    PLAZOS("Plazos", CategoriaMovimiento.PLAZOS),
    ENTREGAS("Entregas", CategoriaMovimiento.ENTREGAS)
}

data class AvisosUiState(
    val avisos: List<Aviso> = emptyList(),
    val sinLeer: Int = 0,
    val movimientos: List<Movimiento> = emptyList(),
    val movimientosSinLeer: Int = 0,
    val vista: VistaAvisos = VistaAvisos.MOVIMIENTOS,
    val filtro: FiltroMovimientos = FiltroMovimientos.TODOS,
    /** Lo apuntado después de esto no se había visto al abrir la lista: se marca como nuevo. */
    val nuevosDesde: Long = Long.MAX_VALUE
) {
    /** Lo que cuenta el número de la campana. */
    val totalSinLeer: Int get() = sinLeer + movimientosSinLeer

    val movimientosVisibles: List<Movimiento>
        get() = movimientos.filter { filtro.categoria == null || it.tipo.categoria == filtro.categoria }
}

class AvisosViewModel(
    private val historial: HistorialAvisos,
    private val registro: RegistroMovimientos
) : ViewModel() {

    private val _estado = MutableStateFlow(AvisosUiState())
    val estado: StateFlow<AvisosUiState> = _estado.asStateFlow()

    // El trabajo en segundo plano escribe mientras la app está abierta: sin escuchar, las
    // listas se quedarían congeladas hasta el siguiente arranque.
    private val oyenteAvisos = historial.escuchar { recargar() }
    private val oyenteMovimientos = registro.escuchar { recargar() }

    init {
        recargar()
    }

    fun recargar() {
        _estado.update {
            it.copy(
                avisos = historial.leer(),
                sinLeer = historial.sinLeer(),
                movimientos = registro.leer(),
                movimientosSinLeer = registro.sinLeer()
            )
        }
    }

    /**
     * Al abrir la pestaña se da por visto lo que se enseña, que es lo que apaga el contador;
     * la otra lista conserva el suyo hasta que se mire.
     */
    fun marcarLeidos() {
        when (_estado.value.vista) {
            VistaAvisos.AVISOS -> {
                historial.marcarLeidos()
                _estado.update { it.copy(sinLeer = 0) }
            }

            VistaAvisos.MOVIMIENTOS -> {
                // Lo que no se había visto se queda marcado como nuevo mientras se mira.
                val corte = registro.leidosHasta()
                registro.marcarLeidos()
                _estado.update { it.copy(movimientosSinLeer = 0, nuevosDesde = minOf(it.nuevosDesde, corte)) }
            }
        }
    }

    /** Al salir de la pestaña, lo nuevo deja de serlo. */
    fun olvidarNuevos() = _estado.update { it.copy(nuevosDesde = Long.MAX_VALUE) }

    /** Cambiar de lista es mirarla: se marca como vista. */
    fun cambiarVista(vista: VistaAvisos) {
        _estado.update { it.copy(vista = vista) }
        marcarLeidos()
    }

    fun cambiarFiltro(filtro: FiltroMovimientos) = _estado.update { it.copy(filtro = filtro) }

    /** Vacía la lista que se está viendo. */
    fun vaciar() {
        when (_estado.value.vista) {
            VistaAvisos.AVISOS -> historial.borrar()
            VistaAvisos.MOVIMIENTOS -> registro.borrar()
        }
        recargar()
    }

    override fun onCleared() {
        historial.dejarDeEscuchar(oyenteAvisos)
        registro.dejarDeEscuchar(oyenteMovimientos)
        super.onCleared()
    }
}
