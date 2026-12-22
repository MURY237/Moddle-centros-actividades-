package com.asir.moodleactividades.data

import com.asir.moodleactividades.data.net.CursoDto
import com.asir.moodleactividades.data.net.DebatesDto
import com.asir.moodleactividades.data.net.ForoDto
import com.asir.moodleactividades.data.net.Llamada
import com.asir.moodleactividades.data.net.MoodleClient
import com.asir.moodleactividades.data.net.MoodleException
import com.asir.moodleactividades.data.net.TemaDto
import com.asir.moodleactividades.data.net.comoTemas
import com.asir.moodleactividades.data.net.decodificar
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.ContenidoCurso
import com.asir.moodleactividades.domain.CopiaAnuncios
import com.asir.moodleactividades.domain.DetectorContenidos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ContenidosGuardados(
    val asignaturas: List<Asignatura> = emptyList(),
    val contenidos: Map<Long, ContenidoCurso> = emptyMap(),
    val anuncios: CopiaAnuncios? = null,
    val vistos: Map<Long, Long> = emptyMap(),
    /** Cuándo se leyeron; null si nunca. */
    val momento: Long? = null
)

/** Los temas, materiales y anuncios de cada asignatura, tal como están en Moodle. */
class RepositorioContenidos(
    private val sesionStore: SesionStore,
    private val almacen: AlmacenContenidos,
    private val oyente: OyenteContenidos? = null
) {

    /** Una carga cada vez: la pantalla y el trabajo de fondo compararían con la misma copia. */
    private val cerrojo = Mutex()

    suspend fun guardado(): ContenidosGuardados = withContext(Dispatchers.IO) {
        val copia = almacen.asignaturas() ?: return@withContext ContenidosGuardados()
        ContenidosGuardados(
            asignaturas = copia.asignaturas,
            contenidos = almacen.contenidos(copia.asignaturas.map { it.id }),
            anuncios = almacen.anuncios(),
            vistos = almacen.vistos(),
            momento = copia.momento
        )
    }

    suspend fun marcarVista(idCurso: Long, momento: Long) = withContext(Dispatchers.IO) {
        almacen.marcarVista(idCurso, momento)
    }

    /**
     * Todo: las asignaturas, lo que hay dentro y los anuncios. Falla solo si no se puede leer
     * ni la lista de asignaturas; de una que no responde se conserva lo último que se leyó.
     */
    suspend fun cargar(ahora: Long = System.currentTimeMillis() / 1000) = cerrojo.withLock {
        val (cliente, sesion) = conectar()
        val asignaturas = leerAsignaturas(cliente, sesion, ahora)
        withContext(Dispatchers.IO) {
            comprobarQueSigue(sesion)
            almacen.guardar(CopiaAsignaturas(asignaturas, ahora))
        }
        leerContenidos(cliente, sesion, asignaturas.filterNot { it.archivada }, ahora)
        runCatching { leerAnuncios(cliente, sesion, asignaturas, ahora) }
        almacen.avisarCambio()
    }

    /** Solo una, al abrirla: es una petición y se ve lo último sin esperar por las demás. */
    suspend fun cargarAsignatura(asignatura: Asignatura, ahora: Long = System.currentTimeMillis() / 1000) =
        cerrojo.withLock {
            val (cliente, sesion) = conectar()
            leerContenidos(cliente, sesion, listOf(asignatura), ahora).firstOrNull()?.getOrThrow()
            almacen.avisarCambio()
        }

    /** Solo los anuncios: dos o tres peticiones, para mirarlos a menudo en segundo plano. */
    suspend fun cargarAnuncios(ahora: Long = System.currentTimeMillis() / 1000) = cerrojo.withLock {
        val (cliente, sesion) = conectar()
        val asignaturas = withContext(Dispatchers.IO) { almacen.asignaturas() }?.asignaturas
            ?: leerAsignaturas(cliente, sesion, ahora)
        leerAnuncios(cliente, sesion, asignaturas, ahora)
        almacen.avisarCambio()
    }

    private fun conectar(): Pair<MoodleClient, Sesion> {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        return MoodleClient(sesion.urlSitio, sesion.token) to sesion
    }

    /** Lo que Moodle ha contestado a una sesión que ya se ha cerrado no se guarda. */
    private fun comprobarQueSigue(sesion: Sesion) {
        if (!sesionStore.sigueAbierta(sesion)) throw MoodleException(null, "La sesión se ha cerrado.")
    }

    private suspend fun leerAsignaturas(cliente: MoodleClient, sesion: Sesion, ahora: Long): List<Asignatura> =
        cliente.decodificar<List<CursoDto>>(
            cliente.invocar(Llamada.de("core_enrol_get_users_courses", "userid" to idDelAlumno(cliente, sesion, sesionStore)))
        ).map { it.comoAsignatura(ahora) }
            .filter { it.nombre.isNotBlank() }
            .sortedWith(compareByDescending<Asignatura> { it.favorita }.thenBy { it.archivada }.thenBy { it.nombre.lowercase() })

    private suspend fun leerContenidos(
        cliente: MoodleClient,
        sesion: Sesion,
        asignaturas: List<Asignatura>,
        ahora: Long
    ): List<Result<ContenidoCurso>> {
        val leidos = asignaturas.zip(
            cliente.invocarVarias(
                asignaturas.map { Llamada.de("core_course_get_contents", "courseid" to it.id) },
                porLote = CURSOS_POR_LOTE
            )
        ).map { (asignatura, crudo) ->
            crudo.mapCatching { texto ->
                ContenidoCurso(
                    idCurso = asignatura.id,
                    curso = asignatura.nombre,
                    temas = cliente.decodificar<List<TemaDto>>(texto).comoTemas(),
                    momento = ahora
                )
            }
        }
        withContext(Dispatchers.IO) {
            comprobarQueSigue(sesion)
            // Un curso sin un solo tema es una respuesta en blanco: no se cambia por lo que hay.
            val utiles = leidos.mapNotNull { it.getOrNull() }.filter { it.temas.isNotEmpty() }
            val antes = almacen.contenidos(utiles.map { it.idCurso })
            oyente?.let { runCatching { it.contenidos(antes, utiles, ahora) } }
            utiles.forEach { almacen.guardar(DetectorContenidos.conNovedades(antes[it.idCurso], it)) }
            // Lo que había en la primera lectura no es nuevo: se da por visto.
            val vistos = almacen.vistos()
            utiles.filter { it.idCurso !in vistos }.forEach { almacen.marcarVista(it.idCurso, ahora) }
        }
        return leidos
    }

    private suspend fun leerAnuncios(cliente: MoodleClient, sesion: Sesion, asignaturas: List<Asignatura>, ahora: Long) {
        val nombres = asignaturas.filterNot { it.archivada }.associate { it.id to it.nombre }
        val foros = cliente.decodificar<List<ForoDto>>(cliente.invocar("mod_forum_get_forums_by_courses"))
            .filter { it.type == FORO_DE_AVISOS && it.course in nombres }

        val leidos = foros.zip(
            cliente.invocarVarias(
                foros.map {
                    Llamada.de("mod_forum_get_forum_discussions", "forumid" to it.id, "page" to 0, "perpage" to ANUNCIOS_POR_FORO)
                }
            )
        ).mapNotNull { (foro, crudo) ->
            crudo.mapCatching { cliente.decodificar<DebatesDto>(it).discussions }.getOrNull()?.let { foro to it }
        }
        // Todos han fallado: no se sabe nada nuevo, y lo guardado se queda como está.
        if (foros.isNotEmpty() && leidos.isEmpty()) return

        val ahoraLeidos = CopiaAnuncios(
            anuncios = leidos.flatMap { (foro, debates) ->
                debates.map { it.comoAnuncio(foro, nombres.getValue(foro.course), cliente.urlSitio) }
            },
            foros = leidos.mapTo(mutableSetOf()) { (foro, _) -> foro.id },
            momento = ahora
        )
        withContext(Dispatchers.IO) {
            comprobarQueSigue(sesion)
            val antes = almacen.anuncios()
            oyente?.let { runCatching { it.anuncios(antes, ahoraLeidos) } }
            almacen.guardar(DetectorContenidos.copiaDeAnuncios(antes, ahoraLeidos, foros.mapTo(mutableSetOf()) { it.id }))
        }
    }

    private companion object {
        const val FORO_DE_AVISOS = "news"
        const val ANUNCIOS_POR_FORO = 20

        /** El contenido de un curso es la respuesta más larga de todas. */
        const val CURSOS_POR_LOTE = 3
    }
}
