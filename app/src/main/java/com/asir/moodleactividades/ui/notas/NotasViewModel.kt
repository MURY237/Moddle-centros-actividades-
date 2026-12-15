package com.asir.moodleactividades.ui.notas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asir.moodleactividades.BuildConfig
import com.asir.moodleactividades.data.ActividadesRepository
import com.asir.moodleactividades.data.AjustesNotas
import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.net.MoodleException
import com.asir.moodleactividades.domain.AjusteNota
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.FiltroNotas
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.Veredicto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class NotasUiState(
    val cargando: Boolean = false,
    val todos: List<NotasDeCurso> = emptyList(),
    val cursos: List<NotasDeCurso> = emptyList(),
    val asignaturas: List<String> = emptyList(),
    val asignatura: String? = null,
    val filtro: FiltroNotas = FiltroNotas.TODAS,
    val error: String? = null,
    /** Lo que el alumno ha corregido a mano, por clave de calificación. */
    val ajustes: Map<String, AjusteNota> = emptyMap(),
    /** La calificación abierta en la hoja de detalle. */
    val detalle: Calificacion? = null,
    /** Lo que contesta Moodle sobre los exámenes tipo test, cuando el alumno lo pide. */
    val diagnostico: String? = null,
    val diagnosticando: Boolean = false
) {
    /** Hay algo en pantalla, pero es de una carga anterior y la última consulta falló. */
    val mostrandoDatosAntiguos: Boolean get() = error != null && todos.isNotEmpty()

    private val visibles: List<NotasDeCurso>
        get() = todos.filter { asignatura == null || it.curso == asignatura }

    val totalEvaluables: Int get() = visibles.sumOf { it.calificaciones.size }
    val totalCalificadas: Int get() = visibles.sumOf { it.calificadas }

    fun veredicto(calificacion: Calificacion): Veredicto =
        Aprobado.evaluar(calificacion, ajustes[calificacion.clave])
}

class NotasViewModel(
    private val repositorio: ActividadesRepository,
    private val conectividad: Conectividad,
    private val almacenAjustes: AjustesNotas
) : ViewModel() {

    private val _estado = MutableStateFlow(NotasUiState())
    val estado: StateFlow<NotasUiState> = _estado.asStateFlow()

    private var ultimaCarga = 0L

    /** La ficha que pidió una notificación antes de que hubiera notas con las que abrirla. */
    private var clavePendiente: String? = null

    init {
        _estado.update { it.copy(ajustes = almacenAjustes.leer()) }
        // Lo guardado se pinta al instante; si la consulta falla, al menos hay notas en
        // pantalla en vez de un error a secas.
        repositorio.notasGuardadas()?.let { guardadas ->
            _estado.update { aplicarFiltro(it.copy(todos = guardadas.cursos)) }
        }
        refrescar()

        // Esta pantalla se monta a la vez que Tareas: su primera carga leía los exámenes de
        // la carga anterior. Cuando Tareas guarda la suya, se añaden sin preguntar a Moodle.
        viewModelScope.launch {
            repositorio.actividadesGuardadas.collect {
                _estado.update { aplicarFiltro(it.copy(todos = repositorio.completarConActividades(it.todos))) }
                abrirPendiente()
            }
        }
    }

    fun diagnosticarExamenes() {
        if (_estado.value.diagnosticando) return
        _estado.update { it.copy(diagnosticando = true) }
        viewModelScope.launch {
            val texto = runCatching {
                repositorio.diagnosticarCuestionarios(BuildConfig.VERSION_NAME).comoTexto()
            }.getOrElse { "No se pudo comprobar: " + mensajeDeError(it) }
            _estado.update { it.copy(diagnosticando = false, diagnostico = texto) }
        }
    }

    fun cerrarDiagnostico() = _estado.update { it.copy(diagnostico = null) }

    fun cambiarFiltro(filtro: FiltroNotas) = _estado.update { aplicarFiltro(it.copy(filtro = filtro)) }

    fun cambiarAsignatura(asignatura: String?) =
        _estado.update { aplicarFiltro(it.copy(asignatura = asignatura)) }

    fun abrirDetalle(calificacion: Calificacion) = _estado.update { it.copy(detalle = calificacion) }

    /**
     * Abre la ficha de una nota por su clave: lo que piden una notificación o un movimiento.
     * Si las notas aún no han llegado, se abre en cuanto lleguen.
     */
    fun abrirPorClave(clave: String) {
        val calificacion = buscar(clave)
        clavePendiente = if (calificacion == null) clave else null
        calificacion?.let(::abrirDetalle)
    }

    private fun abrirPendiente() {
        val clave = clavePendiente ?: return
        buscar(clave)?.let {
            clavePendiente = null
            abrirDetalle(it)
        }
    }

    private fun buscar(clave: String): Calificacion? =
        _estado.value.todos.firstNotNullOfOrNull { curso ->
            curso.calificaciones.firstOrNull { it.clave == clave } ?: curso.total?.takeIf { it.clave == clave }
        }

    fun cerrarDetalle() = _estado.update { it.copy(detalle = null) }

    fun ajustar(calificacion: Calificacion, ajuste: AjusteNota) {
        val ajustes = almacenAjustes.guardar(calificacion.clave, ajuste)
        _estado.update { it.copy(ajustes = ajustes) }
    }

    private fun aplicarFiltro(estado: NotasUiState): NotasUiState {
        val asignaturas = estado.todos.map { it.curso }.distinct()
        val asignatura = estado.asignatura?.takeIf { it in asignaturas }

        val cursos = estado.todos
            .filter { asignatura == null || it.curso == asignatura }
            .mapNotNull { curso ->
                val visibles = when (estado.filtro) {
                    FiltroNotas.TODAS -> curso.calificaciones
                    FiltroNotas.CALIFICADAS -> curso.calificaciones.filter { it.calificada }
                    FiltroNotas.SIN_CALIFICAR -> curso.calificaciones.filterNot { it.calificada }
                }
                // Se descarta la asignatura cuyas notas no encajan con el filtro, pero no la
                // que no tiene ninguna: esa es una asignatura nueva y debe verse igual.
                when {
                    visibles.isNotEmpty() -> curso.copy(calificaciones = visibles)
                    curso.calificaciones.isEmpty() && estado.filtro == FiltroNotas.TODAS -> curso
                    else -> null
                }
            }

        return estado.copy(cursos = cursos, asignaturas = asignaturas, asignatura = asignatura)
    }

    /** Igual que en actividades: se refresca al volver, pero no en cada vistazo. */
    fun refrescarSiConviene() {
        val reciente = System.currentTimeMillis() / 1000 - ultimaCarga < FRESCURA_SEGUNDOS
        if (_estado.value.cargando || reciente) return
        refrescar()
    }

    fun refrescar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            runCatching { repositorio.cargarCalificaciones() }.fold(
                onSuccess = { lista ->
                    ultimaCarga = System.currentTimeMillis() / 1000
                    _estado.update {
                        aplicarFiltro(
                            it.copy(
                                cargando = false,
                                todos = lista,
                                error = null,
                                // La ficha abierta, con lo que acaba de llegar.
                                detalle = it.detalle?.let { abierta ->
                                    lista.firstNotNullOfOrNull { curso ->
                                        curso.calificaciones.firstOrNull { c -> c.clave == abierta.clave }
                                    } ?: abierta
                                }
                            )
                        )
                    }
                    // Lo que no está ni con las notas recién traídas ya no se va a abrir.
                    abrirPendiente()
                    clavePendiente = null
                },
                onFailure = { fallo ->
                    _estado.update { it.copy(cargando = false, error = mensajeDeError(fallo)) }
                }
            )
        }
    }

    private companion object {
        const val FRESCURA_SEGUNDOS = 60L
    }

    private fun mensajeDeError(fallo: Throwable): String = when {
        fallo is MoodleException && fallo.esTokenInvalido -> "Tu sesión ha caducado. Vuelve a iniciar sesión."
        fallo is MoodleException -> fallo.message ?: "Error de Moodle."
        fallo is HttpException && fallo.code() in 401..403 ->
            "El servidor del centro ha rechazado la petición. Espera unos segundos y reinténtalo."
        fallo is HttpException -> "El servidor del centro respondió con un error (${fallo.code()})."
        fallo is IOException && !conectividad.hayInternet() -> "Tu móvil no tiene conexión a internet."
        fallo is IOException ->
            "El Moodle del centro no responde. Tu conexión a internet funciona; el problema está " +
                "en el servidor del centro."
        else -> "No se pudieron cargar las notas: ${fallo.message ?: fallo::class.simpleName}"
    }
}
