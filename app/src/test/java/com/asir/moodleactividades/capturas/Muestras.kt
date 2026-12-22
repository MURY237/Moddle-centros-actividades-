package com.asir.moodleactividades.capturas

import com.asir.moodleactividades.data.Aviso
import com.asir.moodleactividades.data.TipoAviso
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Anuncio
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.Calificacion
import com.asir.moodleactividades.domain.ContenidoCurso
import com.asir.moodleactividades.domain.DetalleEntrega
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.Examen
import com.asir.moodleactividades.domain.ExamenDeGrupo
import com.asir.moodleactividades.domain.Falta
import com.asir.moodleactividades.domain.FicheroCurso
import com.asir.moodleactividades.domain.FiltroEstado
import com.asir.moodleactividades.domain.Grupo
import com.asir.moodleactividades.domain.HorariosBus
import com.asir.moodleactividades.domain.LineaBus
import com.asir.moodleactividades.domain.ListaTareas
import com.asir.moodleactividades.domain.Mensaje
import com.asir.moodleactividades.domain.Miembro
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.Recurso
import com.asir.moodleactividades.domain.ResumenFaltas
import com.asir.moodleactividades.domain.Tema
import com.asir.moodleactividades.domain.TipoActividad
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.domain.TipoRecurso
import com.asir.moodleactividades.domain.TrabajoNetacad
import com.asir.moodleactividades.ui.actividades.ActividadesUiState
import com.asir.moodleactividades.ui.actividades.EntregaUi
import com.asir.moodleactividades.ui.actualizacion.ActualizacionUiState
import com.asir.moodleactividades.ui.asignaturas.AsignaturasUiState
import com.asir.moodleactividades.ui.avisos.AvisosUiState
import com.asir.moodleactividades.ui.avisos.VistaAvisos
import com.asir.moodleactividades.ui.bus.BusUiState
import com.asir.moodleactividades.ui.bus.LineaConSalida
import com.asir.moodleactividades.ui.faltas.FaltasUiState
import com.asir.moodleactividades.ui.grupos.GruposUiState
import com.asir.moodleactividades.ui.grupos.PestanaGrupo
import com.asir.moodleactividades.ui.inicio.InicioUiState
import com.asir.moodleactividades.ui.netacad.NetacadUiState
import com.asir.moodleactividades.ui.notas.NotasUiState

/**
 * Datos inventados, con fechas relativas a hoy para que los grupos por plazo salgan llenos.
 * Como en toda la app, los momentos van en segundos desde 1970.
 */
object Muestras {

    const val HORA = 3_600L
    const val DIA = 24 * HORA

    val ahora: Long = System.currentTimeMillis() / 1000

    val actividades: List<Actividad> = listOf(
        Actividad(
            id = 1, nombre = "Práctica 4: ACL extendidas en Packet Tracer",
            curso = "Planificación y Administración de Redes", tipo = TipoActividad.TAREA,
            fechaLimite = ahora - 2 * DIA, estado = EstadoActividad.NO_ENTREGADA,
            calificada = false, url = null, cierre = ahora + 4 * DIA
        ),
        Actividad(
            id = 2, nombre = "Cuestionario tema 5: RAID y LVM",
            curso = "Administración de Sistemas Operativos", tipo = TipoActividad.CUESTIONARIO,
            fechaLimite = ahora + 5 * HORA, estado = EstadoActividad.PENDIENTE,
            calificada = false, url = null
        ),
        Actividad(
            id = 3, nombre = "Práctica 3: VLAN y enrutamiento entre VLAN",
            curso = "Planificación y Administración de Redes", tipo = TipoActividad.TAREA,
            fechaLimite = ahora + 3 * DIA, estado = EstadoActividad.PENDIENTE,
            calificada = false, url = null,
            descripcion = "<p>Configura la topología del enunciado en <b>Packet Tracer</b>:</p>" +
                "<ul><li>Tres VLAN (10, 20 y 99 de gestión).</li>" +
                "<li>Router-on-a-stick con subinterfaces 802.1Q.</li>" +
                "<li>DHCP en el router para las VLAN de usuarios.</li></ul>" +
                "<p>Entrega el fichero <i>.pkt</i> y una memoria en PDF.</p>",
            adjuntos = listOf(
                Adjunto("enunciado-practica3.pdf", "https://moodle.ejemplo.es/a.pdf", 482_311, "application/pdf"),
                Adjunto("topologia-base.pkt", "https://moodle.ejemplo.es/b.pkt", 91_204, "")
            )
        ),
        Actividad(
            id = 4, nombre = "Foro: dudas sobre Active Directory",
            curso = "Implantación de Sistemas Operativos", tipo = TipoActividad.FORO,
            fechaLimite = ahora + 6 * DIA, estado = EstadoActividad.ENTREGADA,
            calificada = false, url = null
        ),
        Actividad(
            id = 5, nombre = "Consultas con GROUP BY y subconsultas",
            curso = "Gestión de Bases de Datos", tipo = TipoActividad.TAREA,
            fechaLimite = ahora + 12 * DIA, estado = EstadoActividad.ENTREGADA,
            calificada = true, url = null, nota = "8,50", notaMaxima = 10.0
        ),
        Actividad(
            id = 6, nombre = "Script de copias de seguridad en Bash",
            curso = "Administración de Sistemas Operativos", tipo = TipoActividad.TAREA,
            fechaLimite = ahora + 20 * DIA, estado = EstadoActividad.PENDIENTE,
            calificada = false, url = null
        ),
        Actividad(
            id = 7, nombre = "Memoria del proyecto integrado",
            curso = "Implantación de Sistemas Operativos", tipo = TipoActividad.TAREA,
            fechaLimite = ahora + 3 * DIA + 2 * HORA, estado = EstadoActividad.PENDIENTE,
            calificada = false, url = null, prorroga = ahora + 3 * DIA + 2 * HORA
        ),
        Actividad(
            id = 8, nombre = "Examen de SQL del primer trimestre",
            curso = "Gestión de Bases de Datos", tipo = TipoActividad.CUESTIONARIO,
            fechaLimite = ahora - 25 * DIA, estado = EstadoActividad.NO_ENTREGADA,
            calificada = false, url = null
        ),
        Actividad(
            id = 9, nombre = "Práctica 2: STP y EtherChannel",
            curso = "Planificación y Administración de Redes", tipo = TipoActividad.TAREA,
            fechaLimite = ahora - 30 * DIA, estado = EstadoActividad.ENTREGADA,
            calificada = true, url = "https://moodle.ejemplo.es", nota = "6,75", notaMaxima = 10.0,
            descripcion = "<p>Monta la topología de tres switches y comprueba qué puerto bloquea STP.</p>"
        )
    )

    private fun tareasCon(filtro: FiltroEstado) = ActividadesUiState(
        nombreUsuario = "Lucía Fernández García",
        nombreSitio = "IES de Ejemplo · Moodle Centros",
        todas = actividades,
        filtroEstado = filtro,
        apartados = ListaTareas.apartados(actividades, filtro, ahora),
        cuentas = ListaTareas.contar(actividades, ahora),
        asignaturas = actividades.map { it.curso }.distinct().sorted(),
        momentoDatos = ahora - 5 * 60
    )

    val tareas = tareasCon(FiltroEstado.PENDIENTES)
    val tareasTodas = tareasCon(FiltroEstado.TODAS)

    val entregaCorregida = EntregaUi(
        detalle = DetalleEntrega(
            momento = ahora - 31 * DIA,
            intento = 2,
            ficheros = listOf(
                Adjunto("practica2-stp.pkt", "https://moodle.ejemplo.es/e1.pkt", 120_400),
                Adjunto("memoria-stp.pdf", "https://moodle.ejemplo.es/e2.pdf", 1_830_000, "application/pdf")
            ),
            corregida = ahora - 26 * DIA,
            comentario = "<p>Buen trabajo. Falta justificar por qué <b>SW2</b> es el puente raíz.</p>",
            devueltos = listOf(Adjunto("memoria-stp-corregida.pdf", "https://moodle.ejemplo.es/d1.pdf", 1_910_000, "application/pdf"))
        )
    )

    private fun nota(curso: String, nombre: String, nota: String, tipo: TipoActividad = TipoActividad.TAREA,
                     maxima: Double = 10.0, dias: Int = 10, url: String? = "https://moodle.ejemplo.es") =
        Calificacion(curso, nombre, nota, porcentaje = "", notaMaxima = maxima, esTotalDelCurso = false,
            tipo = tipo, fecha = ahora - dias * DIA, url = url)

    private val redes = "Planificación y Administración de Redes"
    private val sistemas = "Administración de Sistemas Operativos"
    private val bases = "Gestión de Bases de Datos"

    val cursos: List<NotasDeCurso> = listOf(
        NotasDeCurso(
            redes,
            total = nota(redes, "Total del curso", "7,35").copy(esTotalDelCurso = true),
            calificaciones = listOf(
                nota(redes, "Práctica 1: subnetting VLSM", "8,50", dias = 30),
                nota(redes, "Práctica 2: STP y EtherChannel", "6,75", dias = 18),
                nota(redes, "Cuestionario OSPF", "4,20", TipoActividad.CUESTIONARIO, dias = 6),
                nota(redes, "Repaso de ACL", "1,80", TipoActividad.CUESTIONARIO, maxima = 2.0, dias = 3)
                    .copy(comentario = "Bien planteadas las ACL extendidas.\nRevisa el orden de las reglas: la última nunca llega a aplicarse."),
                // Oculta en Moodle: una que la app conoce (en morado con su nota) y otra que no.
                nota(redes, "Examen práctico de switching", "6,40", dias = 1).copy(oculta = true),
                nota(redes, "Práctica 4: DHCP y NAT", "", dias = 1).copy(oculta = true),
                nota(redes, "Práctica 3: VLAN y enrutamiento entre VLAN", "", url = null)
            )
        ),
        NotasDeCurso(
            sistemas,
            total = null,
            calificaciones = listOf(
                nota(sistemas, "Cuestionario tema 5: RAID y LVM", "92,00", TipoActividad.CUESTIONARIO, maxima = 100.0),
                nota(sistemas, "Script de copias de seguridad en Bash", "Apto"),
                nota(sistemas, "Práctica de cuotas de disco", "1,50", maxima = 0.0, dias = 2)
            )
        ),
        NotasDeCurso(bases, total = null, calificaciones = emptyList())
    )

    val notas = NotasUiState(
        todos = cursos,
        cursos = cursos,
        asignaturas = cursos.map { it.curso }
    )

    val notasDeRedes = notas.copy(asignatura = redes, cursos = cursos.take(1))

    val avisos = AvisosUiState(
        vista = VistaAvisos.AVISOS,
        movimientosSinLeer = 3,
        avisos = listOf(
            Aviso(ahora - 20 * 60, TipoAviso.NOTA, "Nueva nota: Cuestionario OSPF",
                "Planificación y Administración de Redes · 4,20", "https://moodle.ejemplo.es", id = "1"),
            Aviso(ahora - 3 * HORA, TipoAviso.ENTREGA, "Vence mañana: Práctica 3",
                "VLAN y enrutamiento entre VLAN. Aún no la has entregado.", "https://moodle.ejemplo.es", id = "2"),
            Aviso(ahora - DIA, TipoAviso.FALTA, "Falta en Implantación de Sistemas Operativos",
                "Injustificada · 1.ª hora", id = "3"),
            Aviso(ahora - 3 * DIA, TipoAviso.NUEVA, "Nueva actividad: Script de copias en Bash",
                "Administración de Sistemas Operativos · entrega en 20 días", "https://moodle.ejemplo.es", id = "4"),
            Aviso(ahora - 12 * DIA, TipoAviso.NOTA, "Nueva nota: Práctica 1",
                "Planificación y Administración de Redes · 8,50", id = "5")
        )
    )

    val movimientos = AvisosUiState(
        sinLeer = 1,
        nuevosDesde = ahora - HORA,
        movimientos = listOf(
            Movimiento(
                momento = ahora - 15 * 60, tipo = TipoMovimiento.NOTA_NUEVA, curso = redes,
                nombre = "Cuestionario OSPF", tipoActividad = TipoActividad.CUESTIONARIO,
                notaDespues = "8,50", notaMaxima = 10.0, aprobada = true,
                comentario = "Muy bien las áreas; repasa el coste de los enlaces.",
                totalAntes = "6,20", totalDespues = "6,80", claveNota = "$redes|Cuestionario OSPF", id = "m1"
            ),
            Movimiento(
                momento = ahora - 2 * HORA, tipo = TipoMovimiento.ANUNCIO, curso = redes,
                nombre = "Cambio de fecha del examen de la UD4", contexto = "Marta Ruiz",
                comentario = "Buenos días:\nEl examen pasa al jueves 14 de enero a tercera hora.",
                idCurso = CURSO_REDES, idAnuncio = 501, id = "m7"
            ),
            Movimiento(
                momento = ahora - 2 * HORA - 60, tipo = TipoMovimiento.MATERIAL_ACTUALIZADO, curso = redes,
                nombre = "Apuntes de ACL extendidas (versión 2)", contexto = "UD4. STP, EtherChannel y ACL",
                idCurso = CURSO_REDES, id = "m8"
            ),
            Movimiento(
                momento = ahora - 3 * HORA, tipo = TipoMovimiento.PLAZO_CAMBIADO, curso = sistemas,
                nombre = "Script de copias en Bash", tipoActividad = TipoActividad.TAREA,
                fechaAntes = ahora + 2 * DIA, fechaDespues = ahora + 5 * DIA, claveActividad = "TAREA-12", id = "m2"
            ),
            Movimiento(
                momento = ahora - DIA, tipo = TipoMovimiento.NOTA_CAMBIADA, curso = bases,
                nombre = "Examen de SQL: subconsultas", tipoActividad = TipoActividad.TAREA,
                notaAntes = "4,50", notaDespues = "5,25", notaMaxima = 10.0, aprobada = true,
                claveNota = "$bases|Examen de SQL: subconsultas", id = "m3"
            ),
            Movimiento(
                momento = ahora - DIA - 2 * HORA, tipo = TipoMovimiento.ACTIVIDAD_NUEVA,
                curso = "Implantación de Sistemas Operativos", nombre = "Práctica 4: Active Directory",
                tipoActividad = TipoActividad.TAREA, fechaDespues = ahora + 10 * DIA,
                claveActividad = "TAREA-40", url = "https://moodle.ejemplo.es", id = "m4"
            ),
            Movimiento(
                momento = ahora - 3 * DIA, tipo = TipoMovimiento.NOTA_NUEVA, curso = bases,
                nombre = "Práctica 2: GROUP BY", tipoActividad = TipoActividad.TAREA,
                notaDespues = "3,75", notaMaxima = 10.0, oculta = true, aprobada = false,
                claveNota = "$bases|Práctica 2: GROUP BY", id = "m5"
            ),
            Movimiento(
                momento = ahora - 4 * DIA, tipo = TipoMovimiento.ENTREGA_REGISTRADA, curso = redes,
                nombre = "Práctica 3: VLAN", tipoActividad = TipoActividad.TAREA,
                claveActividad = "TAREA-7", id = "m6"
            )
        )
    )

    private const val CURSO_REDES = 11L
    private const val CURSO_SISTEMAS = 12L

    private val anuncios = listOf(
        Anuncio(
            id = 501, idCurso = CURSO_REDES, curso = redes, titulo = "Cambio de fecha del examen de la UD4",
            autor = "Marta Ruiz", fecha = ahora - 2 * HORA, respuestas = 3, url = "https://moodle.ejemplo.es",
            mensaje = "<p>Buenos días:</p><p>El examen pasa al <b>jueves 14 de enero</b> a tercera hora. Entran " +
                "STP, EtherChannel y ACL. Os dejo un guion con lo que hay que repasar.</p>",
            adjuntos = listOf(Adjunto("guion-ud4.pdf", "https://moodle.ejemplo.es/g.pdf", 88_000, "application/pdf"))
        ),
        Anuncio(
            id = 502, idCurso = CURSO_SISTEMAS, curso = sistemas, titulo = "Traed instalada la ISO de Debian 12",
            autor = "Javier Molina", fecha = ahora - 2 * DIA, url = "https://moodle.ejemplo.es",
            mensaje = "<p>Para la práctica de cuotas y LVM hace falta la máquina virtual ya creada.</p>"
        )
    )

    private fun fichero(nombre: String, tamano: Long, tipo: String = "") =
        FicheroCurso(nombre, "https://moodle.ejemplo.es/$nombre", tamano, tipo, ahora - 4 * DIA)

    private val contenidoRedes = ContenidoCurso(
        idCurso = CURSO_REDES, curso = redes, momento = ahora - 10 * 60,
        temas = listOf(
            Tema(
                1, 0, "General",
                recursos = listOf(
                    Recurso(100, "Avisos y noticias", TipoRecurso.FORO),
                    Recurso(101, "Guía docente", TipoRecurso.ARCHIVO, ficheros = listOf(fichero("guia.pdf", 310_000, "application/pdf")), hecho = true)
                )
            ),
            Tema(
                2, 1, "UD3. Conmutación: VLAN y enlaces troncales",
                resumen = "<p>Segmentar la red en capa 2 y encaminar entre VLAN.</p>",
                recursos = listOf(
                    Recurso(102, "Apuntes de VLAN y trunking", TipoRecurso.ARCHIVO, ficheros = listOf(fichero("vlan.pdf", 2_400_000, "application/pdf")), hecho = true),
                    Recurso(103, "Topologías de Packet Tracer", TipoRecurso.CARPETA, ficheros = listOf(fichero("a.pkt", 91_000), fichero("b.pkt", 120_000), fichero("c.pkt", 80_000))),
                    Recurso(104, "Práctica 3: VLAN y enrutamiento entre VLAN", TipoRecurso.TAREA, hecho = false),
                    Recurso(105, "Vídeo: router-on-a-stick", TipoRecurso.ENLACE, enlace = "https://www.youtube.com/watch?v=x", sangria = 1)
                )
            ),
            Tema(
                3, 2, "UD4. STP, EtherChannel y ACL",
                recursos = listOf(
                    Recurso(106, "Apuntes de ACL extendidas (versión 2)", TipoRecurso.ARCHIVO, ficheros = listOf(fichero("acl-v2.pdf", 1_100_000, "application/pdf")), novedad = ahora - HORA),
                    Recurso(107, "Cuestionario de repaso", TipoRecurso.CUESTIONARIO, hecho = false),
                    Recurso(108, "Examen de la UD4", TipoRecurso.CUESTIONARIO, disponible = false, motivo = "Disponible desde el 14 de enero, 10:15")
                )
            ),
            Tema(4, 3, "UD5. Encaminamiento dinámico")
        )
    )

    private val asignaturasDeEjemplo = listOf(
        Asignatura(CURSO_SISTEMAS, sistemas, progreso = 62.0),
        Asignatura(14, "Fundamentos de Hardware"),
        Asignatura(13, bases, progreso = 80.0),
        Asignatura(15, "Implantación de Sistemas Operativos", progreso = 35.0),
        Asignatura(CURSO_REDES, redes, progreso = 48.0),
        Asignatura(9, "Formación y Orientación Laboral 2025/26", archivada = true)
    )

    val asignaturas = AsignaturasUiState(
        asignaturas = asignaturasDeEjemplo,
        contenidos = mapOf(CURSO_REDES to contenidoRedes),
        anuncios = anuncios,
        vistos = mapOf(CURSO_REDES to ahora - DIA, CURSO_SISTEMAS to ahora - DIA),
        momento = ahora - 10 * 60
    )

    val asignaturaAbierta = asignaturas.copy(abierta = CURSO_REDES)

    val anuncio: Anuncio = anuncios.first()

    val examenes: List<ExamenDeGrupo> = listOf(
        ExamenDeGrupo(
            Examen(1, autor = "leo", asignatura = "Redes", fecha = fecha(2), hora = "09:15:00", notas = "Temas 3 y 4"),
            "2º ASIR mañana"
        ),
        ExamenDeGrupo(Examen(2, autor = "yo", asignatura = "Bases de Datos", fecha = fecha(9)), "2º ASIR mañana")
    )

    private val faltasDeEjemplo = listOf(
        Falta("22/09/2026", "1.ª hora", "Implantación de Sistemas Operativos", "Injustificada"),
        Falta("15/09/2026", "4.ª hora", "Implantación de Sistemas Operativos", "Justificada"),
        Falta("18/09/2026", "2.ª hora", "Planificación y Administración de Redes", "Justificada"),
        Falta("26/09/2026", "5.ª hora", "Gestión de Bases de Datos", "Injustificada"),
        Falta("25/09/2026", "6.ª hora", "Gestión de Bases de Datos", "Injustificada")
    )

    val faltas = FaltasUiState(
        faltas = faltasDeEjemplo,
        porAsignatura = ResumenFaltas.porAsignatura(faltasDeEjemplo),
        momento = ahora - 2 * HORA,
        leidoAlgunaVez = true,
        usuarioGuardado = "alumno.asir"
    )

    val netacad = NetacadUiState(
        trabajos = listOf(
            TrabajoNetacad("1", "Checkpoint Exam: Ethernet Concepts", "CCNA 1: Introduction to Networks",
                ahora - 3 * DIA, EstadoActividad.NO_ENTREGADA),
            TrabajoNetacad("2", "Packet Tracer - Configure Initial Switch Settings", "CCNA 1: Introduction to Networks",
                ahora + 2 * DIA, EstadoActividad.PENDIENTE, url = "https://www.netacad.com/"),
            TrabajoNetacad("3", "Modules 11 - 13: IP Addressing Exam", "CCNA 1: Introduction to Networks",
                ahora + 9 * DIA, EstadoActividad.PENDIENTE, url = "https://www.netacad.com/"),
            TrabajoNetacad("4", "Modules 1 - 3: Basic Network Connectivity Exam", "CCNA 1: Introduction to Networks",
                ahora - 20 * DIA, EstadoActividad.ENTREGADA, nota = "92%"),
            TrabajoNetacad("5", "Modules 1 - 4: Switching Concepts Exam", "CCNA 2: Switching, Routing",
                ahora + 25 * DIA, EstadoActividad.PENDIENTE)
        ),
        momento = ahora - 40 * 60,
        paginas = 2,
        ahora = ahora
    )

    private fun iso(segundos: Long): String =
        java.time.Instant.ofEpochSecond(segundos).atOffset(java.time.ZoneOffset.UTC).toString()

    private fun fecha(dias: Long): String = java.time.LocalDate.now().plusDays(dias).toString()

    private val clase = Grupo("g1", "2º ASIR mañana", "7K3QX9MA", creador = "yo")

    val gruposLista = GruposUiState(
        configurado = true,
        cargadoAlgunaVez = true,
        yo = "yo",
        grupos = listOf(
            clase,
            Grupo("g2", "Proyecto final", "Q2W8ZT4N", creador = "otra"),
            Grupo("g3", "Delegados de ciclo", "H6P0RD1C", creador = "otra")
        )
    )

    val grupoChat = gruposLista.copy(
        abierto = clase,
        pestana = PestanaGrupo.CHAT,
        miembros = listOf(Miembro(usuario = "yo", apodo = "Mury"), Miembro(usuario = "ana", apodo = "Ana"),
            Miembro(usuario = "leo", apodo = "Leo")),
        mensajesCargados = true,
        mensajes = listOf(
            Mensaje(1, autor = "ana", texto = "¿Alguien tiene la práctica de VLAN hecha?", enviado = iso(ahora - DIA - 3 * HORA)),
            Mensaje(2, autor = "yo", texto = "Casi, me falta el router-on-a-stick", enviado = iso(ahora - DIA - 2 * HORA)),
            Mensaje(3, autor = "leo", texto = "El examen de redes es el jueves, lo he puesto en el calendario",
                enviado = iso(ahora - 40 * 60)),
            Mensaje(4, autor = "yo", texto = "Perfecto, gracias", enviado = iso(ahora - 30 * 60))
        )
    )

    val grupoExamenes = grupoChat.copy(
        pestana = PestanaGrupo.EXAMENES,
        examenesCargados = true,
        examenes = listOf(
            Examen(1, autor = "leo", asignatura = "Planificación y Administración de Redes", fecha = fecha(2),
                hora = "09:15:00", notas = "Temas 3 y 4: VLAN, STP y enrutamiento"),
            Examen(2, autor = "yo", asignatura = "Gestión de Bases de Datos", fecha = fecha(9), notas = "SQL: GROUP BY y subconsultas"),
            Examen(3, autor = "ana", asignatura = "Implantación de Sistemas Operativos", fecha = fecha(16), hora = "11:45:00")
        )
    )

    /** Un lunes a las 7:40, con la ida que sale en diez minutos y la vuelta por la tarde. */
    val bus: BusUiState = run {
        val lunes = 1
        val minuto = 7 * 60 + 40
        val lineas = listOf(
            LineaBus(1, "Pueblo → Instituto", listOf(6 * 60 + 50, 7 * 60 + 20, 7 * 60 + 50, 8 * 60 + 20, 9 * 60 + 15)),
            LineaBus(2, "Instituto → Pueblo", listOf(14 * 60 + 35, 15 * 60 + 10, 17 * 60 + 45, 20 * 60 + 30)),
            LineaBus(3, "Búho del sábado", listOf(23 * 60 + 30), dias = setOf(6))
        )
        BusUiState(
            lineas = lineas.map {
                LineaConSalida(it, HorariosBus.proxima(it, lunes, minuto), HorariosBus.salidasDeHoy(it, lunes))
            },
            minutoAhora = minuto,
            diaHoy = lunes
        )
    }

    /** Lo mismo que compone la app a partir de las demás pantallas. */
    val inicio: InicioUiState = InicioUiState.componer(
        tareas = tareas,
        notas = notas,
        avisos = movimientos,
        bus = bus,
        examenes = examenes,
        actualizacion = ActualizacionUiState(),
        ahora = ahora
    )

    val nombresDeAsignaturas: List<String> = asignaturasDeEjemplo.filterNot { it.archivada }.map { it.nombre }
}
