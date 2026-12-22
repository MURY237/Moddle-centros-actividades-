package com.asir.moodleactividades.data

import com.asir.moodleactividades.data.net.AssignmentsDto
import com.asir.moodleactividades.data.net.CuestionarioDto
import com.asir.moodleactividades.data.net.CuestionariosDto
import com.asir.moodleactividades.data.net.CursoMatriculadoDto
import com.asir.moodleactividades.data.net.IntentosCuestionarioDto
import com.asir.moodleactividades.data.net.MejorNotaCuestionarioDto
import com.asir.moodleactividades.data.net.EstadoEntregaDto
import com.asir.moodleactividades.data.net.EventosCalendarioDto
import com.asir.moodleactividades.data.net.FeedbackDto
import com.asir.moodleactividades.data.net.ItemNotaDto
import com.asir.moodleactividades.data.net.Llamada
import com.asir.moodleactividades.data.net.MoodleClient
import com.asir.moodleactividades.data.net.MoodleException
import com.asir.moodleactividades.data.net.NotasCursoDto
import com.asir.moodleactividades.data.net.NotasTareasDto
import com.asir.moodleactividades.data.net.ResultadoSso
import com.asir.moodleactividades.data.net.SiteInfoDto
import com.asir.moodleactividades.data.net.SsoLogin
import com.asir.moodleactividades.data.net.UrlsMoodle
import com.asir.moodleactividades.data.net.comoDetalle
import com.asir.moodleactividades.data.net.comoIntentos
import com.asir.moodleactividades.data.net.decodificar
import com.asir.moodleactividades.data.net.entregaVigente
import com.asir.moodleactividades.data.net.limpiarHtml
import com.asir.moodleactividades.data.net.notaVisible
import com.asir.moodleactividades.data.net.parrafos
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.Clasificador
import com.asir.moodleactividades.domain.DetalleEntrega
import com.asir.moodleactividades.domain.DetectorMovimientos
import com.asir.moodleactividades.domain.DiagnosticoCuestionarios
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.EntradaLibro
import com.asir.moodleactividades.domain.IntentoCuestionario
import com.asir.moodleactividades.domain.LibroCurso
import com.asir.moodleactividades.domain.NotaOculta
import com.asir.moodleactividades.domain.NotasDeActividades
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.PlazoTarea
import com.asir.moodleactividades.domain.SondeoAsistencia
import com.asir.moodleactividades.domain.TipoActividad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.Locale

class ActividadesRepository(
    private val sesionStore: SesionStore,
    private val cache: CacheActividades,
    private val cacheNotas: CacheCalificaciones,
    /** Quien apunta y avisa de lo que cambia; null en lo que no lo necesita. */
    private val oyente: OyenteMovimientos? = null,
    /** Ha entrado otra persona sin que la anterior cerrase sesión: hay que borrar lo suyo. */
    private val alCambiarDeAlumno: () -> Unit = {}
) {

    fun sesionGuardada(): Sesion? = sesionStore.leer()

    /**
     * Los archivos de Moodle se sirven por `pluginfile.php`, que exige el token en la propia
     * URL. Se añade solo al descargar para no dejarlo escrito en la caché.
     */
    fun urlDescargable(adjunto: Adjunto): String? {
        val sesion = sesionStore.leer() ?: return null
        return UrlsMoodle.conToken(adjunto.url, sesion.urlSitio, sesion.token)
    }

    fun ultimaUrl(): String = sesionStore.ultimaUrl()

    fun instantaneaGuardada(): Instantanea? = cache.leer()

    fun notasGuardadas(): InstantaneaNotas? = cacheNotas.leer()

    /**
     * Pregunta al centro qué funciones abre a la app móvil y se queda con las de asistencia.
     * En Moodle Centros las faltas suelen estar en Séneca, que no publica API, así que esto
     * sirve para saber si hay una vía por Moodle en lugar de darlo por hecho.
     */
    suspend fun sondearAsistencia(): SondeoAsistencia {
        val sesion = sesionStore.leer()
            ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        val cliente = MoodleClient(sesion.urlSitio, sesion.token)
        val info: SiteInfoDto = cliente.decodificar(cliente.invocar("core_webservice_get_site_info"))

        val nombres = info.functions.map { it.name }.filter { it.isNotBlank() }
        return SondeoAsistencia(
            sitio = info.sitename.ifBlank { sesion.nombreSitio },
            version = info.release,
            totalFunciones = nombres.size,
            funcionesAsistencia = nombres.filter { SondeoAsistencia.esDeAsistencia(it) }.sorted()
        )
    }

    fun cerrarSesion() {
        sesionStore.borrar()
        cache.borrar()
        cacheNotas.borrar()
    }

    /**
     * El token ha dejado de valer: se olvida para no volver a arrancar con él, pero se
     * conservan las copias de tareas y notas, que siguen siendo del mismo alumno.
     */
    fun caducarSesion() = sesionStore.borrar()

    suspend fun iniciarSesion(url: String, usuario: String, contrasena: String): Sesion {
        val sitio = MoodleClient.normalizarUrl(url)
        val token = MoodleClient(sitio).pedirToken(usuario, contrasena)
        return completarSesion(sitio, token)
    }

    suspend fun iniciarSesionConToken(url: String, token: String): Sesion {
        val sitio = MoodleClient.normalizarUrl(url)
        return completarSesion(sitio, token.trim())
    }

    suspend fun prepararSso(url: String): String = withContext(Dispatchers.IO) {
        val sitio = MoodleClient.normalizarUrl(url)
        val passport = SsoLogin.generarPassport()
        val destino = SsoLogin.urlDeLanzamiento(sitio, passport)

        if (SsoLogin.servicioMovilApagado(MoodleClient.descargarTexto(destino))) {
            throw MoodleException(
                "mobileservicesnotenabled",
                "Este portal tiene desactivado el acceso desde aplicaciones móviles, así que " +
                    "ninguna app puede consultarlo, tampoco la oficial de Moodle. Pídeselo al " +
                    "coordinador TIC del centro o entra con un token si tu perfil te deja " +
                    "generarlo."
            )
        }

        sesionStore.guardarSsoPendiente(sitio, passport)
        destino
    }

    suspend fun completarSso(enlace: String): Sesion {
        val (sitio, passport) = sesionStore.ssoPendiente()
            ?: throw MoodleException(null, "No hay ningún acceso en curso. Vuelve a intentarlo.")

        return when (val resultado = SsoLogin.extraerToken(enlace, sitio, passport)) {
            is ResultadoSso.Ok -> completarSesion(sitio, resultado.token)
                .also { sesionStore.limpiarSsoPendiente() }

            is ResultadoSso.Error -> throw MoodleException(null, resultado.mensaje)
        }
    }

    private suspend fun completarSesion(sitio: String, token: String): Sesion {
        val cliente = MoodleClient(sitio, token)
        val info: SiteInfoDto = cliente.decodificar(cliente.invocar("core_webservice_get_site_info"))
        // Al caducar una sesión se conservan sus copias, para no perderlas al volver a entrar.
        // Si quien entra es otro, vería notas que no son suyas y todo le saldría como nuevo.
        val anterior = sesionStore.ultimoAlumno()
        if (anterior != null && anterior != SesionStore.alumnoDe(sitio, info.userid)) {
            withContext(Dispatchers.IO) { alCambiarDeAlumno() }
        }
        val sesion = Sesion(
            urlSitio = sitio,
            token = token,
            usuario = info.usuario,
            nombreCompleto = info.fullname.ifBlank { info.usuario },
            nombreSitio = info.sitename,
            idUsuario = info.userid
        )
        sesionStore.guardar(sesion)
        return sesion
    }

    suspend fun cargarActividades(ahora: Long = System.currentTimeMillis() / 1000): List<Actividad> {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        val cliente = MoodleClient(sesion.urlSitio, sesion.token)

        // El id de una tarea puede coincidir con el de un evento del calendario, así que la
        // clave lleva el tipo: sin él, un evento pisaba la tarea y le borraba estado y nota.
        val anterior = cache.leer()
        val previas = anterior?.actividades?.associateBy { it.clave }.orEmpty()
        val idUsuario = idUsuario(cliente, sesion)

        // Que falle la matrícula no debe tumbar la carga entera de actividades.
        val matricula = runCatching { misCursos(cliente, sesion) }.getOrDefault(emptyList())
        val nombresDeCurso = matricula.associate { it.id to it.nombreLegible }

        // El libro de calificaciones de cada asignatura, leído una vez para tareas y
        // cuestionarios: dice qué notas enseña Moodle al alumno y cuáles tiene ocultas.
        val libros = librosDeCalificaciones(cliente, matricula.map { it.id })

        val tareas = cargarTareas(cliente, ahora, previas, idUsuario, libros)
        // null si el centro no deja leer los cuestionarios: entonces quedan los del calendario.
        // Hasta la 2.7 eran eventos del calendario, con otro id: no sirven como carga anterior.
        val previasCuestionarios = if (anterior?.cuestionarios == true) previas else emptyMap()
        val cuestionarios = cargarCuestionarios(cliente, ahora, previasCuestionarios, nombresDeCurso, libros)
        val actividades = tareas + cuestionarios.orEmpty() +
            cargarEventosNoTarea(cliente, ahora, conCuestionarios = cuestionarios == null)

        // La matrícula manda sobre lo deducido de las actividades: si el centro no responde
        // a esta consulta se conserva la lista anterior en vez de perder las asignaturas.
        val asignaturas = nombresDeCurso.values
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { anterior?.asignaturas.orEmpty() }

        comprobarQueSigue(sesion)
        // Lo que ha cambiado se mira antes de sobrescribir la copia: comparar después ya no
        // encontraría nada. Que falle no puede impedir guardar la carga.
        oyente?.let { avisar ->
            val nueva = Instantanea(actividades, ahora, asignaturas, cuestionarios = cuestionarios != null)
            withContext(Dispatchers.IO) { runCatching { avisar.actividades(anterior, nueva) } }
        }
        cache.guardar(actividades, ahora, asignaturas, cuestionarios = cuestionarios != null)
        return actividades
    }

    /**
     * Los exámenes tipo test de Moodle (cuestionarios). Antes solo llegaban por el calendario,
     * que enseña lo que queda por hacer: en cuanto se terminaba uno, desaparecía de la app,
     * y con él su nota. Ahora se leen todos, hechos o no, con su nota y sobre cuánto es.
     *
     * Cada uno cuesta una consulta (dos si está terminado, para la nota), así que los cerrados
     * hace semanas se toman de la carga anterior en vez de volver a preguntar.
     */
    private suspend fun cargarCuestionarios(
        cliente: MoodleClient,
        ahora: Long,
        previas: Map<String, Actividad>,
        nombresDeCurso: Map<Long, String>,
        libros: Map<Long, LibroCurso?>
    ): List<Actividad>? = runCatching {
        val dto: CuestionariosDto = cliente.decodificar(cliente.invocar("mod_quiz_get_quizzes_by_courses"))
        val aConsultar = dto.quizzes
            .filter { cuestionario ->
                when {
                    previas[claveDe(TipoActividad.CUESTIONARIO, cuestionario.id)] == null -> true
                    // Sin cierre se puede hacer (o repetir) en cualquier momento.
                    cuestionario.timeclose <= 0 -> true
                    // Cerrado hace semanas ya no cambia: ni intentos ni, salvo revisión, nota.
                    else -> cuestionario.timeclose >= ahora - MARGEN_RECALIFICACION
                }
            }
            .sortedBy { distanciaAlPlazo(it.timeclose, ahora) }
            .take(MAX_CONSULTAS_CUESTIONARIO)
            .map { it.id }
        val resumenes = consultarCuestionarios(cliente, aConsultar)

        dto.quizzes.map { cuestionario ->
            val previa = previas[claveDe(TipoActividad.CUESTIONARIO, cuestionario.id)]
            val resumen = resumenes[cuestionario.id]
            val limite = cuestionario.timeclose.takeIf { it > 0 }
            // Si no se pudo leer la nota, lo último que se supo: perderla por un fallo
            // pasajero hacía que al recuperarla pareciera nueva.
            val nota = if (resumen != null && resumen.notaLeida) resumen.nota else previa?.nota

            Actividad(
                id = cuestionario.id,
                nombre = limpiarHtml(cuestionario.name),
                curso = nombresDeCurso[cuestionario.course] ?: previa?.curso.orEmpty(),
                tipo = TipoActividad.CUESTIONARIO,
                fechaLimite = limite,
                // Sin respuesta, lo último que se supo; sin nada, lo que dice la fecha.
                estado = when {
                    resumen != null -> Clasificador.estadoCuestionario(resumen.estados, limite, ahora)
                    previa != null -> previa.estado
                    else -> Clasificador.estado(null, limite, ahora)
                },
                calificada = nota != null,
                url = "${cliente.urlSitio}mod/quiz/view.php?id=${cuestionario.coursemodule}",
                nota = nota,
                descripcion = cuestionario.intro,
                notaMaxima = cuestionario.grade.takeIf { it > 0 },
                notaOculta = libros[cuestionario.course].let { libro ->
                    NotaOculta.es(
                        nota, libro, libro?.de("quiz", cuestionario.id),
                        calificable = cuestionario.grade > 0
                    )
                },
                cmid = cuestionario.coursemodule,
                idCurso = cuestionario.course,
                apertura = cuestionario.timeopen.takeIf { it > 0 },
                duracion = cuestionario.timelimit,
                intentos = cuestionario.attempts
            )
        }
    }.getOrNull()

    /** [notaLeida] es false si Moodle no contestó a la pregunta por la nota. */
    private data class ResumenCuestionario(val estados: List<String>, val nota: String?, val notaLeida: Boolean)

    /**
     * Los intentos de cada cuestionario y, de los terminados, la nota. El que no contesta no
     * sale en el resultado: entonces se conserva lo que se sabía de él.
     */
    private suspend fun consultarCuestionarios(
        cliente: MoodleClient,
        ids: List<Long>
    ): Map<Long, ResumenCuestionario> {
        val estados = ids.zip(
            cliente.invocarVarias(ids.map { Llamada.de("mod_quiz_get_user_attempts", "quizid" to it, "status" to "all") })
        ).mapNotNull { (id, crudo) ->
            crudo.mapCatching { cliente.decodificar<IntentosCuestionarioDto>(it).attempts.map { intento -> intento.state } }
                .getOrNull()?.let { id to it }
        }

        // La nota solo existe con un intento terminado; si Moodle la oculta, no hay nota.
        val terminados = estados.filter { (_, suyos) -> suyos.any { it.equals("finished", ignoreCase = true) } }.map { it.first }
        val notas = terminados.zip(
            cliente.invocarVarias(terminados.map { Llamada.de("mod_quiz_get_user_best_grade", "quizid" to it) })
        ).associate { (id, crudo) ->
            id to crudo.mapCatching { texto ->
                val mejor: MejorNotaCuestionarioDto = cliente.decodificar(texto)
                mejor.grade?.takeIf { mejor.hasgrade }?.let { formatearNota(it.toString()) }
            }
        }
        return estados.associate { (id, suyos) ->
            val nota = notas[id]
            id to ResumenCuestionario(suyos, nota?.getOrNull(), notaLeida = nota == null || nota.isSuccess)
        }
    }

    private suspend fun cargarTareas(
        cliente: MoodleClient,
        ahora: Long,
        previas: Map<String, Actividad>,
        idUsuario: Long,
        libros: Map<Long, LibroCurso?>
    ): List<Actividad> = coroutineScope {
        val respuesta: AssignmentsDto = cliente.decodificar(cliente.invocar("mod_assign_get_assignments"))

        val idsTareas = respuesta.courses.flatMap { curso -> curso.assignments.map { it.id } }

        val notasDeLotes = async { notasDeTareas(cliente, idsTareas, idUsuario) }
        // El libro de cada curso ya viene leído; solo se pide el de un curso que no estaba en
        // la matrícula (si la matrícula falló, todos).
        val librosDeTareas = async {
            libros + librosDeCalificaciones(cliente, respuesta.courses.map { it.id }.filter { it !in libros })
        }

        val pares = respuesta.courses.flatMap { curso ->
            curso.assignments.map { tarea -> curso to tarea }
        }
        val porLotes = notasDeLotes.await()
        val porCurso = librosDeTareas.await()
        val notasPorTarea = pares.mapNotNull { (curso, tarea) ->
            (porLotes[tarea.id] ?: porCurso[curso.id]?.de("assign", tarea.id)?.nota)?.let { tarea.id to it }
        }.toMap()

        // La consulta individual es la única que da la nota cuando el centro no abre su libro
        // de calificaciones, así que se reserva para las tareas que aún no la tienen,
        // empezando por las de plazo más cercano a hoy.
        val aConsultar = pares
            .filterNot { (_, tarea) -> notasPorTarea.containsKey(tarea.id) }
            .sortedBy { (_, tarea) -> distanciaAlPlazo(tarea.duedate, ahora) }
            .take(MAX_CONSULTAS_ESTADO)
            .map { (_, tarea) -> tarea.id }
        val entregas = consultarEntregas(cliente, aConsultar)

        pares.map { (curso, tarea) ->
            val estadoEntrega = entregas[tarea.id]
            val nota = notasPorTarea[tarea.id]
            val previa = previas[claveDe(TipoActividad.TAREA, tarea.id)]
            // La prórroga es de cada alumno y manda sobre el plazo de la tarea. Si esta vez
            // no se ha podido leer, vale la última: perderla parecería un plazo adelantado.
            val prorroga = if (estadoEntrega != null) estadoEntrega.prorroga else previa?.prorroga
            val limite = PlazoTarea.efectivo(tarea.duedate, prorroga)
            val notaConocida = nota ?: estadoEntrega?.nota ?: previa?.nota
            val libro = porCurso[curso.id]

            Actividad(
                id = tarea.id,
                nombre = limpiarHtml(tarea.name),
                curso = curso.nombreLegible,
                tipo = TipoActividad.TAREA,
                fechaLimite = limite,
                // Sin respuesta del centro no se puede afirmar que falte la entrega: una
                // tarea con nota está entregada, y si no, se conserva lo último que se supo.
                estado = when {
                    estadoEntrega != null -> Clasificador.estado(estadoEntrega.estado, limite, ahora)
                    nota != null -> EstadoActividad.ENTREGADA
                    previa != null -> previa.estado
                    else -> EstadoActividad.PENDIENTE
                },
                calificada = estadoEntrega?.calificada ?: (nota != null),
                url = "${cliente.urlSitio}mod/assign/view.php?id=${tarea.cmid}",
                nota = notaConocida,
                notaMaxima = tarea.grade.takeIf { it > 0 },
                // grade 0 es «sin calificación»: esa tarea no está en el libro y no es que se oculte.
                notaOculta = NotaOculta.es(
                    notaConocida, libro, libro?.de("assign", tarea.id),
                    calificable = tarea.grade != 0.0
                ),
                descripcion = tarea.intro,
                adjuntos = (tarea.introattachments + tarea.introfiles)
                    .filter { it.filename.isNotBlank() && it.fileurl.isNotBlank() }
                    .distinctBy { it.fileurl }
                    .map {
                        Adjunto(
                            nombre = it.filename,
                            url = it.fileurl,
                            tamano = it.filesize,
                            tipo = it.mimetype
                        )
                    },
                cmid = tarea.cmid,
                idCurso = curso.id,
                apertura = tarea.allowsubmissionsfromdate.takeIf { it > 0 },
                // El corte anterior al plazo no es un margen: con prórroga, Moodle lo ignora.
                cierre = tarea.cutoffdate.takeIf { it > 0 && it > (limite ?: 0) },
                prorroga = prorroga
            )
        }
    }

    /** Sin fecha límite va al final: no hay urgencia que justifique gastar una consulta. */
    private fun distanciaAlPlazo(plazo: Long, ahora: Long): Long =
        if (plazo <= 0) Long.MAX_VALUE else kotlin.math.abs(plazo - ahora)

    private fun claveDe(tipo: TipoActividad, id: Long) = "${tipo.name}-$id"

    /**
     * Guarda cada consulta correcta: sin esa copia no habría forma de distinguir una nota
     * recién publicada de una que ya estaba ahí.
     */
    suspend fun cargarCalificaciones(): List<NotasDeCurso> {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        val cursos = consultarCalificaciones(sesion)
        if (cursos.isEmpty()) return cursos

        comprobarQueSigue(sesion)
        val anterior = cacheNotas.leer()
        val momento = System.currentTimeMillis() / 1000
        // Como con las actividades: lo nuevo se mira antes de sobrescribir la copia.
        oyente?.let { avisar ->
            withContext(Dispatchers.IO) { runCatching { avisar.notas(anterior, cursos, momento) } }
        }
        cacheNotas.guardar(DetectorMovimientos.copiaAGuardar(anterior?.cursos, cursos), momento)
        return cursos
    }

    /** Lo que Moodle ha contestado a una sesión que ya se ha cerrado no se guarda. */
    private fun comprobarQueSigue(sesion: Sesion) {
        if (!sesionStore.sigueAbierta(sesion)) throw MoodleException(null, "La sesión se ha cerrado.")
    }

    /** Las asignaturas en las que está matriculado, que no siempre tienen actividades. */
    private suspend fun misCursos(
        cliente: MoodleClient,
        sesion: Sesion
    ): List<CursoMatriculadoDto> = cliente.decodificar(
        cliente.invocar(
            "core_enrol_get_users_courses",
            mapOf("userid" to idUsuario(cliente, sesion).toString())
        )
    )

    private suspend fun consultarCalificaciones(sesion: Sesion): List<NotasDeCurso> = coroutineScope {
        val cliente = MoodleClient(sesion.urlSitio, sesion.token)

        val cursos = misCursos(cliente, sesion)

        val libros = leerLibros(cliente, cursos.map { it.id })
        val resultados = cursos.map { curso ->
            libros.getValue(curso.id).mapCatching { dto ->
                notasDelCurso(dto, cliente.urlSitio, curso.nombreLegible)
            }
        }

        // El filtro decide si el libro de calificaciones ha respondido; las asignaturas sin
        // nada se añaden después, para que una recién creada no desaparezca de la lista.
        val leidos = resultados.mapNotNull { it.getOrNull() }
        val obtenidos = leidos.filter { it.calificaciones.isNotEmpty() || it.total != null }

        if (obtenidos.isNotEmpty()) {
            val conNotas = obtenidos.mapTo(mutableSetOf()) { it.curso }
            // Una asignatura cuyo libro respondió vacío lo sigue diciendo: su primera nota
            // será nueva de verdad.
            val leidasVacias = leidos.filter { it.curso !in conNotas }.associateBy { it.curso }
            val vacias = cursos
                .map { it.nombreLegible }
                .filter { it.isNotBlank() && it !in conNotas }
                .map { leidasVacias[it] ?: NotasDeCurso(curso = it, total = null, calificaciones = emptyList()) }

            // Las notas que el libro no enseña (ocultas o aún sin publicar) pero que la app
            // conoce por la propia tarea o cuestionario: salen, marcadas como ocultas.
            return@coroutineScope completarConActividades(obtenidos + vacias)
        }

        // Si el centro no deja leer su libro de calificaciones, al menos se enseña lo que ya
        // se sabe por las propias tareas antes de darse por vencido.
        val respaldo = notasDesdeActividades()
        if (respaldo.isNotEmpty()) return@coroutineScope respaldo

        // Y si tampoco hay nada, el motivo real, no un «no tienes notas» que es mentira.
        resultados.firstNotNullOfOrNull { it.exceptionOrNull() }?.let { throw it }
        if (cursos.isEmpty()) {
            throw MoodleException(null, "Moodle no ha devuelto ninguna asignatura para tu usuario.")
        }
        emptyList()
    }

    /**
     * Cada vez que se guarda una carga de actividades, en Tareas o en segundo plano. Notas
     * lo usa para enseñar los exámenes recién leídos sin volver a preguntar a Moodle.
     */
    val actividadesGuardadas: Flow<Int> get() = CacheActividades.guardadas.drop(1)

    /** Las notas que ya se tienen, con las tareas y exámenes de la última carga de Tareas. */
    fun completarConActividades(cursos: List<NotasDeCurso>): List<NotasDeCurso> =
        NotasDeActividades.completar(cursos, cache.leer()?.actividades.orEmpty())
            .sortedByDescending { it.fechaMasReciente }

    /**
     * Para cuando un examen tipo test no aparece: qué contesta Moodle, cuestionario a
     * cuestionario. Se revisan los más cercanos a hoy, que son los que se echan en falta.
     */
    suspend fun diagnosticarCuestionarios(
        version: String,
        ahora: Long = System.currentTimeMillis() / 1000
    ): DiagnosticoCuestionarios = coroutineScope {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        val cliente = MoodleClient(sesion.urlSitio, sesion.token)
        val guardada = cache.leer()

        val funciones = runCatching {
            val info: SiteInfoDto = cliente.decodificar(cliente.invocar("core_webservice_get_site_info"))
            val disponibles = info.functions.mapTo(mutableSetOf()) { it.name }
            if (disponibles.isEmpty()) null else DiagnosticoCuestionarios.FUNCIONES.associateWith { it in disponibles }
        }.getOrNull()
        val nombresDeCurso = runCatching { misCursos(cliente, sesion) }.getOrDefault(emptyList())
            .associate { it.id to it.nombreLegible }
        // Sin libro no se puede saber qué nota está oculta: conviene ver si el centro lo abre.
        val libros = librosDeCalificaciones(cliente, nombresDeCurso.keys.toList())
        val ocultas = guardada?.actividades.orEmpty()
            .filter { it.notaOculta }
            .map { "${it.curso} · ${it.nombre}" + (it.nota?.let { nota -> " ($nota)" } ?: " (sin nota)") }
        val lista = runCatching {
            cliente.decodificar<CuestionariosDto>(cliente.invocar("mod_quiz_get_quizzes_by_courses"))
        }
        val cuestionarios = lista.getOrNull()?.quizzes.orEmpty()

        val limitador = Semaphore(MAX_PETICIONES_SIMULTANEAS)
        val revisados = cuestionarios
            .sortedBy { distanciaAlPlazo(it.timeclose, ahora) }
            .take(MAX_DIAGNOSTICO_CUESTIONARIOS)
            .map { cuestionario ->
                async {
                    limitador.withPermit { filaDeDiagnostico(cliente, cuestionario, nombresDeCurso) }
                }
            }.awaitAll()

        DiagnosticoCuestionarios(
            version = version,
            funciones = funciones,
            ultimaCarga = guardada?.momento,
            cargaConApi = guardada?.cuestionarios == true,
            enLaLista = guardada?.actividades.orEmpty().count { it.tipo == TipoActividad.CUESTIONARIO },
            errorLista = lista.exceptionOrNull()?.let(::describirFallo),
            total = cuestionarios.size,
            revisados = revisados,
            ahora = ahora,
            librosLeidos = libros.values.count { it != null },
            asignaturas = libros.size,
            ocultas = ocultas
        )
    }

    private suspend fun filaDeDiagnostico(
        cliente: MoodleClient,
        cuestionario: CuestionarioDto,
        nombresDeCurso: Map<Long, String>
    ): DiagnosticoCuestionarios.Fila {
        val intentos = runCatching {
            cliente.decodificar<IntentosCuestionarioDto>(
                cliente.invocar(
                    "mod_quiz_get_user_attempts",
                    mapOf("quizid" to cuestionario.id.toString(), "status" to "all")
                )
            ).attempts.map { it.state }
        }
        val terminado = intentos.getOrNull().orEmpty().any { it.equals("finished", ignoreCase = true) }
        val mejor = if (terminado) {
            runCatching {
                cliente.decodificar<MejorNotaCuestionarioDto>(
                    cliente.invocar(
                        "mod_quiz_get_user_best_grade",
                        mapOf("quizid" to cuestionario.id.toString())
                    )
                )
            }
        } else {
            null
        }
        val nota = mejor?.getOrNull()?.takeIf { it.hasgrade }?.grade?.let { formatearNota(it.toString()) }

        return DiagnosticoCuestionarios.Fila(
            nombre = limpiarHtml(cuestionario.name),
            curso = nombresDeCurso[cuestionario.course] ?: "curso ${cuestionario.course}",
            cierre = cuestionario.timeclose.takeIf { it > 0 },
            intentos = intentos.getOrNull(),
            nota = nota,
            notaMaxima = cuestionario.grade.takeIf { it > 0 },
            notaOculta = mejor?.isSuccess == true && nota == null,
            error = (intentos.exceptionOrNull() ?: mejor?.exceptionOrNull())?.let(::describirFallo)
        )
    }

    /** El código de Moodle y su mensaje, o el tipo de fallo si ni siquiera hubo respuesta. */
    private fun describirFallo(fallo: Throwable): String {
        val texto = when (fallo) {
            is MoodleException -> listOfNotNull(fallo.codigo, fallo.message).joinToString(": ")
            else -> listOfNotNull(fallo::class.simpleName, fallo.message).joinToString(": ")
        }
        return texto.take(240)
    }

    private fun notasDesdeActividades(): List<NotasDeCurso> =
        cache.leer()?.actividades.orEmpty()
            .filter { it.curso.isNotBlank() }
            .groupBy { it.curso }
            .map { (curso, actividades) ->
                NotasDeCurso(
                    curso = curso,
                    total = null,
                    calificaciones = actividades
                        .map(NotasDeActividades::comoCalificacion)
                        .ordenadasPorRecientes()
                )
            }
            .sortedByDescending { it.fechaMasReciente }

    /** Lo último evaluado es lo que interesa: sin fecha conocida, al final. */
    private fun List<Calificacion>.ordenadasPorRecientes(): List<Calificacion> =
        sortedWith(compareByDescending<Calificacion> { it.fecha ?: Long.MIN_VALUE }.thenBy { it.nombre })

    /**
     * Las sesiones abiertas antes de que se guardara el identificador lo tienen a cero, y sin
     * él Moodle devuelve una lista de cursos vacía en lugar de un error.
     */
    private suspend fun idUsuario(cliente: MoodleClient, sesion: Sesion): Long = idDelAlumno(cliente, sesion, sesionStore)

    private fun notasDelCurso(dto: NotasCursoDto, urlSitio: String, nombreCurso: String): NotasDeCurso {
        val items = dto.usergrades.flatMap { it.gradeitems }
        // Todo lo evaluable del curso, con nota o sin ella: una tarea aún sin calificar
        // también es algo que el alumno necesita ver.
        val calificaciones = items
            .filter { it.itemtype in TIPOS_EVALUABLES }
            .map { it.aCalificacion(nombreCurso, urlSitio) }
            .ordenadasPorRecientes()
        val total = items
            .firstOrNull { it.itemtype == "course" && notaVisible(it.gradeformatted).esNotaReal() }
            ?.aCalificacion(nombreCurso, urlSitio)

        // Un libro que responde trae al menos el total del curso: uno vacío no ha dicho nada.
        return NotasDeCurso(
            curso = nombreCurso,
            total = total,
            calificaciones = calificaciones,
            delLibro = items.isNotEmpty()
        )
    }

    private fun ItemNotaDto.aCalificacion(nombreCurso: String, urlSitio: String) = Calificacion(
        curso = nombreCurso,
        nombre = limpiarHtml(itemname.orEmpty()).ifBlank { "Total del curso" },
        nota = notaVisible(gradeformatted).takeIf { it.esNotaReal() }.orEmpty(),
        porcentaje = limpiarHtml(percentageformatted).takeIf { it.esNotaReal() }.orEmpty(),
        notaMaxima = grademax,
        esTotalDelCurso = itemtype == "course",
        tipo = Clasificador.tipoDesdeModulo(itemmodule),
        fecha = (gradedategraded ?: gradedatesubmitted)?.takeIf { it > 0 },
        url = cmid?.takeIf { it > 0 && !itemmodule.isNullOrBlank() }
            ?.let { "${urlSitio}mod/$itemmodule/view.php?id=$it" },
        oculta = gradeishidden || gradehiddenbydate,
        comentario = parrafos(feedback)
    )

    /**
     * Notas de varias tareas en una sola petición. Es la vía que funciona en centros que no
     * abren el libro de calificaciones a los servicios web.
     */
    private suspend fun notasDeTareas(
        cliente: MoodleClient,
        ids: List<Long>,
        idUsuario: Long
    ): Map<Long, String> =
        cliente.invocarVarias(
            ids.chunked(TAMANO_LOTE_NOTAS).map { Llamada.de("mod_assign_get_grades", "assignmentids" to it) },
            porLote = LIBROS_POR_LOTE
        ).flatMap { crudo ->
            crudo.mapCatching { cliente.decodificar<NotasTareasDto>(it).assignments }.getOrDefault(emptyList())
        }.mapNotNull { tarea ->
            // Moodle suele devolver solo la nota propia; si el id no cuadra pero viene una
            // sola, es la del alumno igualmente.
            val propia = tarea.grades.firstOrNull { it.userid == idUsuario } ?: tarea.grades.singleOrNull()
            propia?.grade
                ?.let { formatearNota(it) }
                ?.let { tarea.assignmentid to it }
        }.toMap()

    /** Moodle entrega la nota como «100.00000», y «-1» cuando aún no hay ninguna. */
    private fun formatearNota(bruta: String): String? {
        val valor = bruta.trim().toDoubleOrNull() ?: return null
        if (valor < 0) return null
        return if (valor % 1.0 == 0.0) {
            valor.toLong().toString()
        } else {
            String.format(Locale.forLanguageTag("es-ES"), "%.2f", valor)
        }
    }

    /** Los libros recién leídos, por curso, cuándo y con qué sesión: ver [leerLibros]. */
    private val cerrojoLibros = Mutex()
    private var librosRecientes: Map<Long, NotasCursoDto> = emptyMap()
    private var momentoLibros = 0L
    private var tokenLibros: String? = null

    /**
     * El libro de calificaciones de cada curso, tal como lo da Moodle. Al abrir la app, Tareas
     * y Notas lo piden a la vez: la segunda espera a la primera y aprovecha lo que ha leído,
     * en vez de pedir otra vez lo mismo. Pasados unos segundos se vuelve a preguntar.
     */
    private suspend fun leerLibros(cliente: MoodleClient, idsCurso: List<Long>): Map<Long, Result<NotasCursoDto>> =
        cerrojoLibros.withLock {
            val ids = idsCurso.distinct()
            // Los de otra sesión son las notas de otra persona, aunque la asignatura sea la misma.
            val token = sesionStore.leer()?.token
            val sirven = token == tokenLibros && System.currentTimeMillis() - momentoLibros < VIDA_LIBROS_MS
            val vigentes = if (sirven) librosRecientes else emptyMap()
            val faltan = ids.filter { it !in vigentes }
            val leidos = faltan.zip(
                cliente.invocarVarias(
                    faltan.map { Llamada.de("gradereport_user_get_grade_items", "courseid" to it) },
                    porLote = LIBROS_POR_LOTE
                )
            ).associate { (id, crudo) -> id to crudo.mapCatching { cliente.decodificar<NotasCursoDto>(it) } }
            if (faltan.isNotEmpty()) {
                librosRecientes = vigentes + leidos.mapNotNull { (id, libro) -> libro.getOrNull()?.let { id to it } }
                momentoLibros = System.currentTimeMillis()
                tokenLibros = token
            }
            ids.associateWith { id -> vigentes[id]?.let { Result.success(it) } ?: leidos.getValue(id) }
        }

    /**
     * Qué enseña al alumno el libro de cada curso, actividad a actividad: la nota, si la hay, y
     * si el profesor la tiene oculta. null si el centro no lo deja leer o no responde: sin
     * libro no se puede saber qué está oculto.
     */
    private suspend fun librosDeCalificaciones(
        cliente: MoodleClient,
        idsCurso: List<Long>
    ): Map<Long, LibroCurso?> = leerLibros(cliente, idsCurso).mapValues { (_, libro) ->
        libro.getOrNull()?.let(::entradasDelLibro)
    }

    private fun entradasDelLibro(dto: NotasCursoDto): LibroCurso? {
        val items = dto.usergrades.flatMap { it.gradeitems }
        // Un libro que responde trae al menos el total del curso. Uno vacío no ha dicho
        // nada: tomarlo por bueno daría por ocultas todas las notas del curso.
        if (items.isEmpty()) return null
        return LibroCurso(
            items
                .filter { !it.itemmodule.isNullOrBlank() && it.iteminstance > 0 }
                .associate { item ->
                    LibroCurso.clave(item.itemmodule.orEmpty(), item.iteminstance) to EntradaLibro(
                        nota = notaVisible(item.gradeformatted).takeIf { it.esNotaReal() },
                        oculta = item.gradeishidden || item.gradehiddenbydate
                    )
                }
        )
    }

    private fun String.esNotaReal(): Boolean =
        isNotBlank() && this != "-" && !equals("Error", ignoreCase = true)

    /** Cómo va la entrega de cada tarea. La que no contesta ni a la segunda no sale. */
    private suspend fun consultarEntregas(cliente: MoodleClient, ids: List<Long>): Map<Long, EntregaResumen> {
        val leidas = mutableMapOf<Long, EntregaResumen>()
        repeat(INTENTOS_POR_TAREA) { intento ->
            val faltan = ids.filter { it !in leidas }
            if (faltan.isEmpty()) return@repeat
            if (intento > 0) delay(ESPERA_ENTRE_INTENTOS_MS)
            val respuestas = cliente.invocarVarias(
                faltan.map { Llamada.de("mod_assign_get_submission_status", "assignid" to it) }
            )
            faltan.zip(respuestas).forEach { (id, crudo) ->
                crudo.mapCatching { resumirEntrega(cliente.decodificar(it)) }.getOrNull()?.let { leidas[id] = it }
            }
        }
        return leidas
    }

    /**
     * Qué se ha entregado en una tarea y qué ha devuelto el profesor. Se pide al abrir su
     * ficha: así sale también de las ya calificadas, que en la carga general no se consultan.
     */
    suspend fun detalleDeEntrega(idTarea: Long): DetalleEntrega {
        val cliente = clienteActual()
        val dto: EstadoEntregaDto =
            cliente.decodificar(cliente.invocar(Llamada.de("mod_assign_get_submission_status", "assignid" to idTarea)))
        return dto.comoDetalle()
    }

    /** Cuándo se hizo cada intento de un cuestionario. También al abrir su ficha. */
    suspend fun intentosDe(idCuestionario: Long): List<IntentoCuestionario> {
        val cliente = clienteActual()
        val dto: IntentosCuestionarioDto = cliente.decodificar(
            cliente.invocar(Llamada.de("mod_quiz_get_user_attempts", "quizid" to idCuestionario, "status" to "all"))
        )
        return dto.comoIntentos()
    }

    private fun clienteActual(): MoodleClient {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        return MoodleClient(sesion.urlSitio, sesion.token)
    }

    private fun resumirEntrega(dto: EstadoEntregaDto): EntregaResumen {
        val intento = dto.lastattempt
        val entrega = intento?.entregaVigente()
        return EntregaResumen(
            estado = entrega?.status,
            calificada = intento?.graded == true || entrega?.gradingstatus == "graded",
            nota = dto.feedback?.notaLegible(),
            prorroga = intento?.extensionduedate?.takeIf { it > 0 }
        )
    }

    /**
     * Lo que no es tarea, sacado del calendario. [conCuestionarios] es false cuando los
     * cuestionarios ya se han leído por su API: si no, saldrían dos veces.
     */
    private suspend fun cargarEventosNoTarea(
        cliente: MoodleClient,
        ahora: Long,
        conCuestionarios: Boolean
    ): List<Actividad> = runCatching {
        val dto: EventosCalendarioDto = cliente.decodificar(
            cliente.invocar(
                "core_calendar_get_action_events_by_timesort",
                mapOf(
                    "timesortfrom" to (ahora - VENTANA_PASADA).toString(),
                    "timesortto" to (ahora + VENTANA_FUTURA).toString(),
                    "limitnum" to "50"
                )
            )
        )
        dto.events
            .filter { it.modulename != "assign" }
            .filter { conCuestionarios || it.modulename != "quiz" }
            .map { evento ->
                val limite = evento.timesort.takeIf { it > 0 }
                Actividad(
                    id = evento.id,
                    nombre = limpiarHtml(evento.name),
                    curso = limpiarHtml(evento.course?.fullname.orEmpty()),
                    tipo = Clasificador.tipoDesdeModulo(evento.modulename),
                    fechaLimite = limite,
                    estado = if (limite != null && limite < ahora) {
                        EstadoActividad.NO_ENTREGADA
                    } else {
                        EstadoActividad.PENDIENTE
                    },
                    calificada = false,
                    url = evento.url.ifBlank { null }
                )
            }
    }.getOrDefault(emptyList())

    private data class EntregaResumen(
        val estado: String?,
        val calificada: Boolean,
        val nota: String? = null,
        val prorroga: Long? = null
    )

    private fun FeedbackDto.notaLegible(): String? =
        notaVisible(gradefordisplay.ifBlank { grade?.grade.orEmpty() })
            .takeIf { it.esNotaReal() }

    private companion object {
        val TIPOS_EVALUABLES = setOf("mod", "manual")
        const val MAX_PETICIONES_SIMULTANEAS = 3
        const val TAMANO_LOTE_NOTAS = 25
        const val MAX_CONSULTAS_ESTADO = 180
        const val MAX_CONSULTAS_CUESTIONARIO = 120
        const val MAX_DIAGNOSTICO_CUESTIONARIOS = 25

        /** Un cuestionario cerrado hace menos de esto aún puede cambiar de nota (revisiones). */
        const val MARGEN_RECALIFICACION = 60L * 60 * 24 * 21
        const val INTENTOS_POR_TAREA = 2

        /** Un libro trae todas las notas del curso: en lotes de diez, la respuesta tardaría. */
        const val LIBROS_POR_LOTE = 4
        const val VIDA_LIBROS_MS = 20_000L
        const val ESPERA_ENTRE_INTENTOS_MS = 900L
        const val VENTANA_PASADA = 60L * 60 * 24 * 60
        const val VENTANA_FUTURA = 60L * 60 * 24 * 180
    }
}
