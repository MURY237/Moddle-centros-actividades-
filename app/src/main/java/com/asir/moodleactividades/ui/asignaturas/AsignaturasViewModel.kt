package com.asir.moodleactividades.ui.asignaturas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.ContenidosGuardados
import com.asir.moodleactividades.data.DescargaAdjuntos
import com.asir.moodleactividades.data.RepositorioContenidos
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Anuncio
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.ClaveAsignatura
import com.asir.moodleactividades.domain.ContenidoCurso
import com.asir.moodleactividades.domain.Contenidos
import com.asir.moodleactividades.domain.Hallazgo
import com.asir.moodleactividades.domain.Recurso
import com.asir.moodleactividades.ui.componentes.DescargaUi
import com.asir.moodleactividades.ui.componentes.EstadoDescarga
import com.asir.moodleactividades.ui.mensajeDeError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class VistaAsignatura(val etiqueta: String) { CONTENIDO("Contenido"), ANUNCIOS("Anuncios") }

data class AsignaturasUiState(
    val cargando: Boolean = false,
    val asignaturas: List<Asignatura> = emptyList(),
    val contenidos: Map<Long, ContenidoCurso> = emptyMap(),
    val anuncios: List<Anuncio> = emptyList(),
    /** Hasta cuándo se había visto cada asignatura antes de abrirla ahora. */
    val vistos: Map<Long, Long> = emptyMap(),
    val momento: Long? = null,
    val error: String? = null,
    val consulta: String = "",
    val hallazgos: List<Hallazgo> = emptyList(),
    /** Se ha pedido buscar desde otra pantalla: el teclado tiene que salir solo. */
    val enfocarBuscador: Boolean = false,
    val abierta: Long? = null,
    val vista: VistaAsignatura = VistaAsignatura.CONTENIDO,
    /** Temas que el alumno ha abierto o cerrado; los demás siguen lo que decida la pantalla. */
    val desplegados: Map<Long, Boolean> = emptyMap(),
    val anuncio: Anuncio? = null,
    val recurso: Recurso? = null,
    val descargas: Map<String, DescargaUi> = emptyMap()
) {
    val asignaturaAbierta: Asignatura? get() = asignaturas.firstOrNull { it.id == abierta }

    fun nuevosDe(idCurso: Long): List<Recurso> = Contenidos.nuevos(contenidos[idCurso], vistos[idCurso])

    fun anunciosDe(idCurso: Long): List<Anuncio> = anuncios.filter { it.idCurso == idCurso }

    fun esNuevo(anuncio: Anuncio): Boolean = vistos[anuncio.idCurso]?.let { anuncio.fecha > it } == true

    /** Lo que enseña el globo de la pestaña: materiales y anuncios sin ver. */
    val sinVer: Int
        get() = asignaturas.filterNot { it.archivada }.sumOf { asignatura ->
            nuevosDe(asignatura.id).size + anunciosDe(asignatura.id).count(::esNuevo)
        }
}

class AsignaturasViewModel(
    private val repositorio: RepositorioContenidos,
    private val conectividad: Conectividad,
    private val descargas: DescargaAdjuntos
) : ViewModel() {

    private val _estado = MutableStateFlow(AsignaturasUiState())
    val estado: StateFlow<AsignaturasUiState> = _estado.asStateFlow()

    private var pendiente: ClaveAsignatura? = null

    init {
        viewModelScope.launch {
            pintar(repositorio.guardado())
            refrescarSiConviene()
        }
        // El trabajo de fondo también lee: con la app abierta, su lectura aparece sola.
        viewModelScope.launch {
            AlmacenContenidos.cambios.drop(1).collect { if (!_estado.value.cargando) pintar(repositorio.guardado()) }
        }
    }

    private fun pintar(guardado: ContenidosGuardados) {
        _estado.update { previo ->
            val abierta = previo.abierta
            previo.copy(
                asignaturas = guardado.asignaturas,
                contenidos = guardado.contenidos,
                anuncios = guardado.anuncios?.anuncios.orEmpty(),
                // La que se está mirando conserva su marca: si no, lo nuevo dejaría de serlo a media lectura.
                vistos = guardado.vistos + listOfNotNull(abierta?.let { id -> previo.vistos[id]?.let { id to it } }),
                momento = guardado.momento
            ).conBusqueda()
        }
        pendiente?.let(::abrir)
    }

    /** Son respuestas largas y cambian poco: al volver a la app solo se releen pasado un rato. */
    fun refrescarSiConviene() {
        val momento = _estado.value.momento
        val reciente = momento != null && System.currentTimeMillis() / 1000 - momento < FRESCURA_SEGUNDOS
        if (_estado.value.cargando || reciente) return
        refrescar()
    }

    fun refrescar() {
        if (_estado.value.cargando) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            val resultado = runCatching { repositorio.cargar() }
            _estado.update {
                it.copy(
                    cargando = false,
                    error = resultado.exceptionOrNull()?.let { fallo -> mensajeDeError(fallo, conectividad, "tus asignaturas") }
                )
            }
            pintar(repositorio.guardado())
            // Si sigue sin aparecer, es que ya no está: no debe abrirse sola más tarde.
            if (resultado.isSuccess) pendiente = null
        }
    }

    fun buscar(consulta: String) = _estado.update { it.copy(consulta = consulta).conBusqueda() }

    fun empezarBusqueda() {
        cerrar()
        _estado.update { it.copy(enfocarBuscador = true) }
    }

    fun buscadorEnfocado() = _estado.update { it.copy(enfocarBuscador = false) }

    private fun AsignaturasUiState.conBusqueda() = copy(
        hallazgos = Contenidos.buscar(consulta, asignaturas.filterNot { it.archivada }, contenidos)
    )

    fun abrir(clave: ClaveAsignatura) {
        val asignatura = _estado.value.asignaturas.firstOrNull { it.id == clave.idCurso }
        if (asignatura == null) {
            pendiente = clave
            return
        }
        pendiente = null
        val anuncio = _estado.value.anuncios.firstOrNull { it.id == clave.idAnuncio && clave.idAnuncio > 0 }
        _estado.update {
            it.copy(
                abierta = asignatura.id,
                vista = if (clave.idAnuncio > 0) VistaAsignatura.ANUNCIOS else VistaAsignatura.CONTENIDO,
                anuncio = anuncio,
                desplegados = emptyMap(),
                recurso = null
            )
        }
        viewModelScope.launch {
            repositorio.marcarVista(asignatura.id, System.currentTimeMillis() / 1000)
            val leida = _estado.value.contenidos[asignatura.id]?.momento ?: 0
            if (System.currentTimeMillis() / 1000 - leida > FRESCURA_ASIGNATURA) {
                runCatching { repositorio.cargarAsignatura(asignatura) }
                pintar(repositorio.guardado())
            }
        }
    }

    fun abrir(asignatura: Asignatura) = abrir(ClaveAsignatura(asignatura.id))

    fun cerrar() = _estado.update { previo ->
        val ahora = System.currentTimeMillis() / 1000
        previo.copy(
            abierta = null,
            anuncio = null,
            recurso = null,
            vistos = previo.abierta?.let { previo.vistos + (it to ahora) } ?: previo.vistos
        )
    }

    fun cambiarVista(vista: VistaAsignatura) = _estado.update { it.copy(vista = vista) }

    fun desplegar(idTema: Long, abierto: Boolean) =
        _estado.update { it.copy(desplegados = it.desplegados + (idTema to abierto)) }

    fun abrirAnuncio(anuncio: Anuncio) {
        prepararDescargas(anuncio.adjuntos)
        _estado.update { it.copy(anuncio = anuncio) }
    }

    fun cerrarAnuncio() = _estado.update { it.copy(anuncio = null) }

    fun abrirRecurso(recurso: Recurso) {
        prepararDescargas(recurso.ficheros.map { it.comoAdjunto() })
        _estado.update { it.copy(recurso = recurso) }
    }

    fun cerrarRecurso() = _estado.update { it.copy(recurso = null) }

    /** Lo que ya está en el móvil sale con el botón de abrir y no con el de descargar. */
    private fun prepararDescargas(adjuntos: List<Adjunto>) {
        val estados = adjuntos.mapNotNull { adjunto ->
            if (_estado.value.descargas[adjunto.url]?.estado == EstadoDescarga.DESCARGANDO) return@mapNotNull null
            descargas.yaDescargado(adjunto)?.let { adjunto.url to DescargaUi(EstadoDescarga.LISTA, it) }
        }
        _estado.update { it.copy(descargas = it.descargas + estados) }
    }

    /** Baja un fichero y, si se pide, lo entrega para abrirlo al terminar. */
    fun descargar(adjunto: Adjunto, alTenerlo: (File) -> Unit = {}) {
        if (_estado.value.descargas[adjunto.url]?.estado == EstadoDescarga.DESCARGANDO) return
        cambiarDescarga(adjunto, DescargaUi(EstadoDescarga.DESCARGANDO))
        viewModelScope.launch {
            val archivo = runCatching { descargas.descargar(adjunto) }.getOrNull()
            cambiarDescarga(
                adjunto,
                if (archivo == null) DescargaUi(EstadoDescarga.ERROR) else DescargaUi(EstadoDescarga.LISTA, archivo)
            )
            archivo?.let(alTenerlo)
        }
    }

    private fun cambiarDescarga(adjunto: Adjunto, descarga: DescargaUi) =
        _estado.update { it.copy(descargas = it.descargas + (adjunto.url to descarga)) }

    fun intentAbrir(adjunto: Adjunto, archivo: File) = descargas.intentAbrir(archivo, adjunto.tipo)

    fun intentCompartir(adjunto: Adjunto, archivo: File) = descargas.intentCompartir(archivo, adjunto.tipo)

    private companion object {
        const val FRESCURA_SEGUNDOS = 15 * 60L
        const val FRESCURA_ASIGNATURA = 2 * 60L
    }
}
