package com.asir.moodleactividades.ui.actividades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asir.moodleactividades.data.ActividadesRepository
import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.DescargaAdjuntos
import com.asir.moodleactividades.data.EntregasManuales
import com.asir.moodleactividades.data.net.MoodleException
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.ApartadoTareas
import com.asir.moodleactividades.domain.Clasificador
import com.asir.moodleactividades.domain.DetalleEntrega
import com.asir.moodleactividades.domain.FiltroEstado
import com.asir.moodleactividades.domain.IntentoCuestionario
import com.asir.moodleactividades.domain.ListaTareas
import com.asir.moodleactividades.domain.TipoActividad
import com.asir.moodleactividades.ui.componentes.DescargaUi
import com.asir.moodleactividades.ui.componentes.EstadoDescarga
import com.asir.moodleactividades.ui.mensajeDeError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class VistaTareas { LISTA, CALENDARIO }

/** Lo que se pide a Moodle al abrir una ficha; [cargando] mientras llega. */
data class EntregaUi(
    val cargando: Boolean = false,
    val detalle: DetalleEntrega? = null,
    val intentos: List<IntentoCuestionario> = emptyList()
)

data class ActividadesUiState(
    val cargando: Boolean = false,
    val nombreUsuario: String = "",
    val nombreSitio: String = "",
    val todas: List<Actividad> = emptyList(),
    /** La lista tal como se pinta, con el filtro y la asignatura elegidos. */
    val apartados: List<ApartadoTareas> = emptyList(),
    /** Cuántas hay de cada en la asignatura elegida. */
    val cuentas: Map<FiltroEstado, Int> = emptyMap(),
    val asignaturas: List<String> = emptyList(),
    /** Lo que dice la matrícula, que incluye asignaturas que aún no tienen ni una actividad. */
    val matriculadas: List<String> = emptyList(),
    val asignatura: String? = null,
    val filtroEstado: FiltroEstado = FiltroEstado.PENDIENTES,
    val vista: VistaTareas = VistaTareas.LISTA,
    val error: String? = null,
    val sesionCaducada: Boolean = false,
    val datosDeCache: Boolean = false,
    val momentoDatos: Long? = null,
    val detalle: Actividad? = null,
    val descargas: Map<String, DescargaUi> = emptyMap(),
    /** Claves de lo que el alumno ha marcado como entregado. */
    val marcadas: Set<String> = emptySet(),
    /** Qué se entregó en cada tarea cuya ficha se ha abierto. */
    val entregas: Map<String, EntregaUi> = emptyMap()
) {
    /** La actividad tal como se enseña: con la marca del alumno, si la tiene. */
    fun conMarca(actividad: Actividad): Actividad =
        Clasificador.aplicarMarcas(listOf(actividad), marcadas).first()

    /** Las de la asignatura elegida, hechas o no: es lo que enseña el calendario. */
    val deLaAsignatura: List<Actividad>
        get() = Clasificador.aplicarMarcas(todas, marcadas).filter { asignatura == null || it.curso == asignatura }

    /** Hay algo que enseñar, pero es una copia guardada y la última consulta al centro falló. */
    val mostrandoDatosAntiguos: Boolean
        get() = datosDeCache && error != null && todas.isNotEmpty()
}

class ActividadesViewModel(
    private val repositorio: ActividadesRepository,
    private val conectividad: Conectividad,
    private val descargas: DescargaAdjuntos,
    private val entregasManuales: EntregasManuales
) : ViewModel() {

    private val _estado = MutableStateFlow(ActividadesUiState(marcadas = entregasManuales.leer()))
    val estado: StateFlow<ActividadesUiState> = _estado.asStateFlow()

    /** La ficha que pidió una notificación antes de que hubiera actividades con las que abrirla. */
    private var clavePendiente: String? = null

    init {
        repositorio.sesionGuardada()?.let { sesion ->
            _estado.update {
                it.copy(nombreUsuario = sesion.nombreCompleto, nombreSitio = sesion.nombreSitio)
            }
        }
        repositorio.instantaneaGuardada()?.let { guardada ->
            _estado.update {
                recalcular(
                    it.copy(
                        todas = guardada.actividades,
                        matriculadas = guardada.asignaturas,
                        datosDeCache = true,
                        momentoDatos = guardada.momento
                    )
                )
            }
        }
        refrescar()
    }

    fun cambiarFiltro(filtro: FiltroEstado) =
        _estado.update { recalcular(it.copy(filtroEstado = filtro)) }

    fun cambiarVista(vista: VistaTareas) = _estado.update { it.copy(vista = vista) }

    /** Lo que piden los enlaces de otras pantallas: una asignatura, un filtro o el calendario. */
    fun mostrar(filtro: FiltroEstado, asignatura: String? = null, vista: VistaTareas = VistaTareas.LISTA) =
        _estado.update { recalcular(it.copy(filtroEstado = filtro, asignatura = asignatura, vista = vista)) }

    fun cambiarAsignatura(asignatura: String?) =
        _estado.update { recalcular(it.copy(asignatura = asignatura)) }

    fun abrirDetalle(actividad: Actividad) {
        // El estado de cada adjunto se recalcula al abrir: si la caché conserva el archivo de
        // otra vez, la ficha ya sale con el botón de abrir en lugar del de descargar.
        // Una descarga en marcha se respeta: al cerrar y volver a abrir la ficha se veía otra
        // vez «Descargar», y un segundo toque bajaba el mismo archivo a la vez.
        val enCurso = _estado.value.descargas.filterValues { it.estado == EstadoDescarga.DESCARGANDO }
        val estados = actividad.adjuntos.associate { adjunto ->
            enCurso[adjunto.url]?.let { return@associate adjunto.url to it }
            val guardado = descargas.yaDescargado(adjunto)
            adjunto.url to DescargaUi(
                estado = if (guardado != null) EstadoDescarga.LISTA else EstadoDescarga.PENDIENTE,
                archivo = guardado
            )
        }
        // Se guarda la original, sin la marca: quitarla tiene que poder devolver su estado real.
        val original = _estado.value.todas.firstOrNull { it.clave == actividad.clave } ?: actividad
        _estado.update { it.copy(detalle = original, descargas = it.descargas + estados + enCurso) }
        leerEntrega(original)
    }

    /**
     * Qué se entregó y qué ha devuelto el profesor. Lo leído antes sigue a la vista mientras
     * llega lo de ahora, y si Moodle no contesta la ficha sale sin ese apartado y ya está.
     */
    private fun leerEntrega(actividad: Actividad) {
        if (actividad.tipo != TipoActividad.TAREA && actividad.tipo != TipoActividad.CUESTIONARIO) return
        val previa = _estado.value.entregas[actividad.clave]
        if (previa?.cargando == true) return
        cambiarEntrega(actividad, (previa ?: EntregaUi()).copy(cargando = true))
        viewModelScope.launch {
            val leida = runCatching {
                if (actividad.tipo == TipoActividad.TAREA) {
                    EntregaUi(detalle = repositorio.detalleDeEntrega(actividad.id))
                } else {
                    EntregaUi(intentos = repositorio.intentosDe(actividad.id))
                }
            }.getOrNull()
            leida?.detalle?.let { entrega -> prepararDescargas(entrega.ficheros + entrega.devueltos) }
            cambiarEntrega(actividad, leida ?: (previa ?: EntregaUi()).copy(cargando = false))
        }
    }

    private fun cambiarEntrega(actividad: Actividad, entrega: EntregaUi) =
        _estado.update { it.copy(entregas = it.entregas + (actividad.clave to entrega)) }

    /** Lo que ya está en el móvil sale con el botón de abrir y no con el de descargar. */
    private fun prepararDescargas(adjuntos: List<Adjunto>) {
        val estados = adjuntos.mapNotNull { adjunto ->
            if (_estado.value.descargas[adjunto.url]?.estado == EstadoDescarga.DESCARGANDO) return@mapNotNull null
            descargas.yaDescargado(adjunto)?.let { adjunto.url to DescargaUi(EstadoDescarga.LISTA, it) }
        }
        _estado.update { it.copy(descargas = it.descargas + estados) }
    }

    fun cerrarDetalle() = _estado.update { it.copy(detalle = null) }

    /**
     * Abre la ficha de una actividad por su clave: lo que piden una notificación o un
     * movimiento. Si las actividades aún no han llegado, se abre en cuanto lleguen.
     */
    fun abrirPorClave(clave: String) {
        val actividad = _estado.value.todas.firstOrNull { it.clave == clave }
        clavePendiente = if (actividad == null) clave else null
        actividad?.let(::abrirDetalle)
    }

    private fun abrirPendiente() {
        val clave = clavePendiente ?: return
        clavePendiente = null
        _estado.value.todas.firstOrNull { it.clave == clave }?.let(::abrirDetalle)
    }

    /** Dar por entregada una actividad sin nada que subir, o quitarle esa marca. */
    fun marcarEntregada(actividad: Actividad, entregada: Boolean) {
        val marcadas = entregasManuales.cambiar(actividad.clave, entregada)
        _estado.update { recalcular(it.copy(marcadas = marcadas)) }
    }

    fun descargar(adjunto: Adjunto) {
        if (_estado.value.descargas[adjunto.url]?.estado == EstadoDescarga.DESCARGANDO) return
        cambiarDescarga(adjunto, DescargaUi(EstadoDescarga.DESCARGANDO))
        viewModelScope.launch {
            val archivo = runCatching { descargas.descargar(adjunto) }.getOrNull()
            cambiarDescarga(
                adjunto,
                if (archivo == null) {
                    DescargaUi(EstadoDescarga.ERROR)
                } else {
                    DescargaUi(EstadoDescarga.LISTA, archivo)
                }
            )
        }
    }

    /** Un fichero enlazado dentro de un texto: se baja y se entrega para abrirlo. */
    fun abrirFichero(adjunto: Adjunto, alTenerlo: (File?) -> Unit) {
        viewModelScope.launch { alTenerlo(runCatching { descargas.descargar(adjunto) }.getOrNull()) }
    }

    fun intentAbrir(adjunto: Adjunto, archivo: File) = descargas.intentAbrir(archivo, adjunto.tipo)

    fun intentCompartir(adjunto: Adjunto, archivo: File) =
        descargas.intentCompartir(archivo, adjunto.tipo)

    private fun cambiarDescarga(adjunto: Adjunto, descarga: DescargaUi) =
        _estado.update { it.copy(descargas = it.descargas + (adjunto.url to descarga)) }

    /**
     * Al volver a la app se refresca, pero no en cada vistazo: los cortafuegos de centro
     * cortan por exceso de peticiones seguidas y la lista se quedaría vacía.
     */
    fun refrescarSiConviene() {
        val momento = _estado.value.momentoDatos
        val reciente = momento != null &&
            System.currentTimeMillis() / 1000 - momento < FRESCURA_SEGUNDOS
        if (_estado.value.cargando || reciente) return
        refrescar()
    }

    fun refrescar() {
        if (_estado.value.cargando) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            runCatching { repositorio.cargarActividades() }.fold(
                onSuccess = { lista ->
                    // La matrícula se guarda junto a las actividades en la misma carga.
                    val matriculadas = repositorio.instantaneaGuardada()?.asignaturas.orEmpty()
                    _estado.update { previo ->
                        recalcular(
                            previo.copy(
                                cargando = false,
                                todas = lista,
                                matriculadas = matriculadas,
                                // La ficha abierta se queda con los datos de la carga anterior
                                // si no se vuelve a buscar en la lista recién traída.
                                detalle = previo.detalle?.let { abierta ->
                                    lista.firstOrNull {
                                        it.id == abierta.id && it.tipo == abierta.tipo
                                    } ?: abierta
                                },
                                error = null,
                                datosDeCache = false,
                                momentoDatos = System.currentTimeMillis() / 1000
                            )
                        )
                    }
                    abrirPendiente()
                },
                onFailure = { fallo ->
                    val caducada = fallo is MoodleException && fallo.esTokenInvalido
                    // El token ya no vale, pero las copias siguen siendo de este alumno.
                    if (caducada) repositorio.caducarSesion()
                    _estado.update {
                        it.copy(
                            cargando = false,
                            error = mensajeDeError(fallo, conectividad, "tus actividades"),
                            sesionCaducada = caducada,
                            // Lo que sigue en pantalla es de la carga anterior: sin marcarlo,
                            // un fallo tras una carga correcta no se avisaba por ningún lado.
                            datosDeCache = it.todas.isNotEmpty()
                        )
                    }
                }
            )
        }
    }

    private fun recalcular(estado: ActividadesUiState): ActividadesUiState {
        val ahora = System.currentTimeMillis() / 1000
        // Se unen las dos fuentes: una asignatura recién creada está en la matrícula pero
        // todavía no en ninguna actividad, y aun así tiene que poder elegirse.
        val asignaturas = (estado.todas.map { it.curso } + estado.matriculadas)
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val asignatura = estado.asignatura?.takeIf { it in asignaturas }

        val puesta = estado.copy(asignaturas = asignaturas, asignatura = asignatura)
        val actividades = puesta.deLaAsignatura
        return puesta.copy(
            apartados = ListaTareas.apartados(actividades, estado.filtroEstado, ahora),
            cuentas = ListaTareas.contar(actividades, ahora)
        )
    }

    private companion object {
        const val FRESCURA_SEGUNDOS = 60L
    }
}
