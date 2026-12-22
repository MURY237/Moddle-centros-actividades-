package com.asir.moodleactividades.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asir.moodleactividades.data.grupos.AlmacenExamenes
import com.asir.moodleactividades.data.grupos.RepositorioExamenes
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Agenda
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.Cita
import com.asir.moodleactividades.domain.Clasificador
import com.asir.moodleactividades.domain.DiaAgenda
import com.asir.moodleactividades.domain.EstadisticasNotas
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.ExamenDeGrupo
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.domain.Veredicto
import com.asir.moodleactividades.ui.actividades.ActividadesUiState
import com.asir.moodleactividades.ui.actualizacion.ActualizacionUiState
import com.asir.moodleactividades.ui.avisos.AvisosUiState
import com.asir.moodleactividades.ui.bus.BusUiState
import com.asir.moodleactividades.ui.bus.LineaConSalida
import com.asir.moodleactividades.ui.notas.NotasUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class NotaReciente(val calificacion: Calificacion, val veredicto: Veredicto)

data class InicioUiState(
    val nombre: String = "",
    val cargando: Boolean = false,
    /** Ya hay algo que enseñar, aunque sea de la última vez. */
    val hayDatos: Boolean = false,
    /** Por qué lo que se ve no es de ahora; null si lo es. */
    val error: String? = null,
    val momento: Long? = null,
    /** Lo que queda por entregar y está en plazo, lo más próximo primero. */
    val proximas: List<Actividad> = emptyList(),
    /** Lo mismo con los exámenes de los grupos en su sitio. */
    val citas: List<Cita> = emptyList(),
    /** Fuera de plazo, pero el profesor aún las admite. */
    val conRetraso: List<Actividad> = emptyList(),
    /** Sin entregar y ya sin remedio. */
    val perdidas: Int = 0,
    val porDia: Map<LocalDate, DiaAgenda> = emptyMap(),
    val movimientos: List<Movimiento> = emptyList(),
    val sinLeer: Int = 0,
    val notas: List<NotaReciente> = emptyList(),
    val bus: LineaConSalida? = null,
    val minutoAhora: Int = 0,
    val actualizacion: ActualizacionUiState = ActualizacionUiState()
) {
    companion object {
        private const val MAX_NOTAS = 8
        private const val MAX_MOVIMIENTOS = 4

        /** Lo de hace más de una semana ya no es novedad, y está en Avisos. */
        private const val VIDA_MOVIMIENTO = 7 * 24 * 3600L

        /** Inicio no pregunta nada a Moodle: resume lo que ya tienen las demás pantallas. */
        fun componer(
            tareas: ActividadesUiState,
            notas: NotasUiState,
            avisos: AvisosUiState,
            bus: BusUiState,
            examenes: List<ExamenDeGrupo>,
            actualizacion: ActualizacionUiState,
            ahora: Long,
            zona: ZoneId = ZoneId.systemDefault()
        ): InicioUiState {
            val actividades = Clasificador.aplicarMarcas(tareas.todas, tareas.marcadas)
            val conRetraso = Agenda.conRetraso(actividades, ahora)
            val recientes = EstadisticasNotas.ultimas(notas.todos, MAX_NOTAS)
            val enLaTira = recientes.flatMapTo(mutableSetOf()) { listOf(it.identidad, it.clave) }
            return InicioUiState(
                nombre = Agenda.nombreDePila(tareas.nombreUsuario),
                cargando = tareas.cargando,
                hayDatos = tareas.todas.isNotEmpty() || tareas.momentoDatos != null,
                error = tareas.error,
                momento = tareas.momentoDatos,
                proximas = Agenda.proximas(actividades, ahora),
                citas = Agenda.citas(actividades, examenes, ahora, zona),
                conRetraso = conRetraso,
                perdidas = actividades.count { it.estado == EstadoActividad.NO_ENTREGADA } - conRetraso.size,
                porDia = Agenda.porDia(actividades, examenes, zona),
                movimientos = avisos.movimientos
                    .filter { it.momento > ahora - VIDA_MOVIMIENTO }
                    // La nota nueva ya está en la tira de notas, justo debajo.
                    .filterNot { it.tipo == TipoMovimiento.NOTA_NUEVA && it.claveNota in enLaTira }
                    .take(MAX_MOVIMIENTOS),
                sinLeer = avisos.totalSinLeer,
                notas = recientes.map { NotaReciente(it, notas.veredicto(it)) },
                bus = bus.siguiente,
                minutoAhora = bus.minutoAhora,
                actualizacion = actualizacion
            )
        }
    }
}

/** Lo único que Inicio trae por su cuenta: los exámenes apuntados en los grupos. */
class InicioViewModel(private val repositorio: RepositorioExamenes) : ViewModel() {

    private val _examenes = MutableStateFlow<List<ExamenDeGrupo>>(emptyList())
    val examenes: StateFlow<List<ExamenDeGrupo>> = _examenes.asStateFlow()

    init {
        viewModelScope.launch {
            // El primer valor llega al suscribirse: sirve también de primera lectura.
            AlmacenExamenes.cambios.collect {
                _examenes.value = withContext(Dispatchers.IO) { repositorio.guardados() }
            }
        }
        refrescarSiConviene()
    }

    fun refrescarSiConviene() {
        viewModelScope.launch { repositorio.actualizarSiConviene() }
    }
}
