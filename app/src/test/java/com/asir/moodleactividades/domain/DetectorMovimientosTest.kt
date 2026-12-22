package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorMovimientosTest {

    private val ahora = 1_760_000_000L

    // ------------------------------------------------------------------ notas

    private fun nota(curso: String, nombre: String, nota: String, total: Boolean = false) =
        Calificacion(curso, nombre, nota, "", 10.0, total, TipoActividad.TAREA)

    private fun curso(nombre: String, vararg notas: Calificacion, delLibro: Boolean = true, total: Calificacion? = null) =
        NotasDeCurso(nombre, total, notas.toList(), delLibro)

    private fun deNotas(antes: List<NotasDeCurso>?, despues: List<NotasDeCurso>, legado: Boolean = false) =
        DetectorMovimientos.deNotas(antes, despues, ahora, legado)

    private fun tipos(movimientos: List<Movimiento>) = movimientos.map { it.tipo }

    @Test
    fun `una tarea sin nota que pasa a tenerla es nota nueva`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))

        val movimientos = deNotas(antes, despues)

        assertEquals(listOf(TipoMovimiento.NOTA_NUEVA), tipos(movimientos))
        assertEquals("8,00", movimientos.single().notaDespues)
        assertEquals(true, movimientos.single().aprobada)
        assertEquals("Redes|Práctica 1", movimientos.single().claveNota)
    }

    @Test
    fun `una nota que no cambia no es movimiento`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, antes))
    }

    @Test
    fun `la misma nota escrita de otra forma no es un cambio`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,5")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,50")))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, despues))
    }

    @Test
    fun `sin copia anterior no hay movimientos`() {
        val despues = listOf(curso("Redes", nota("Redes", "Examen", "9,00")))

        assertEquals(emptyList<Movimiento>(), deNotas(null, despues))
    }

    @Test
    fun `una asignatura recién matriculada no avisa de todas sus notas`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))
        val despues = antes + curso("Bases de datos", nota("Bases de datos", "Examen", "6,00"))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, despues))
    }

    @Test
    fun `un examen que aparece ya calificado en el libro es nota nueva`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00"), nota("Redes", "Examen escrito", "6,25")))

        val movimientos = deNotas(antes, despues)

        assertEquals(listOf(TipoMovimiento.NOTA_NUEVA), tipos(movimientos))
        assertEquals("Examen escrito", movimientos.single().nombre)
    }

    @Test
    fun `lo que aparece cuando antes no respondió el libro no es nuevo`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00"), delLibro = false))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00"), nota("Redes", "Examen", "6,00")))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, despues))
    }

    @Test
    fun `una asignatura del libro y otra deducida no se comparan`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", ""), delLibro = false))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, despues))
    }

    @Test
    fun `el total del curso no es un movimiento suelto si cambia con una nota`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", ""), total = nota("Redes", "Total", "5,00", true)))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "9,00"), total = nota("Redes", "Total", "7,00", true)))

        val movimientos = deNotas(antes, despues)

        assertEquals(listOf(TipoMovimiento.NOTA_NUEVA), tipos(movimientos))
        assertEquals("5,00", movimientos.single().totalAntes)
        assertEquals("7,00", movimientos.single().totalDespues)
    }

    @Test
    fun `el total que cambia solo se apunta aparte`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00"), total = nota("Redes", "Total", "5,00", true)))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00"), total = nota("Redes", "Total", "6,00", true)))

        val movimientos = deNotas(antes, despues)

        assertEquals(listOf(TipoMovimiento.TOTAL_CAMBIADO), tipos(movimientos))
        assertEquals(ClaseAviso.NINGUNO, movimientos.single().tipo.aviso)
    }

    @Test
    fun `una nota corregida es nota cambiada con el antes y el después`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "4,00")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "7,50")))

        val movimiento = deNotas(antes, despues).single()

        assertEquals(TipoMovimiento.NOTA_CAMBIADA, movimiento.tipo)
        assertEquals("4,00", movimiento.notaAntes)
        assertEquals("7,50", movimiento.notaDespues)
        assertEquals("Nota cambiada: 4,00 → 7,50 / 10", TextosMovimiento.titulo(movimiento))
    }

    @Test
    fun `dos asignaturas con una actividad del mismo nombre no se confunden`() {
        val antes = listOf(
            curso("Redes", nota("Redes", "Examen", "")),
            curso("Bases de datos", nota("Bases de datos", "Examen", ""))
        )
        val despues = listOf(
            curso("Redes", nota("Redes", "Examen", "")),
            curso("Bases de datos", nota("Bases de datos", "Examen", "6,00"))
        )

        assertEquals(listOf("Bases de datos"), deNotas(antes, despues).map { it.curso })
    }

    @Test
    fun `una nota oculta que se publica es nota publicada aunque sea la misma`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00").copy(oculta = true)))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))

        val movimiento = deNotas(antes, despues).single()

        assertEquals(TipoMovimiento.NOTA_PUBLICADA, movimiento.tipo)
        assertNull(movimiento.notaAntes)
    }

    @Test
    fun `una nota que sigue oculta y no cambia no es movimiento`() {
        val oculta = nota("Redes", "Práctica 1", "8,00").copy(oculta = true)

        assertEquals(emptyList<Movimiento>(), deNotas(listOf(curso("Redes", oculta)), listOf(curso("Redes", oculta))))
    }

    @Test
    fun `una nota oculta que se llega a conocer avisa como oculta`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "").copy(oculta = true)))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "6,00").copy(oculta = true)))

        val movimiento = deNotas(antes, despues).single()

        assertEquals(TipoMovimiento.NOTA_NUEVA, movimiento.tipo)
        assertTrue(movimiento.oculta)
        assertEquals("Nota oculta: 6,00 / 10", TextosMovimiento.titulo(movimiento))
    }

    @Test
    fun `una nota oculta que se deja de conocer no es nota retirada`() {
        val antes = listOf(curso("Redes", nota("Redes", "Cuestionario 1", "7,00").copy(oculta = true)))
        val despues = listOf(curso("Redes", nota("Redes", "Cuestionario 1", "").copy(oculta = true)))

        assertEquals(emptyList<Movimiento>(), deNotas(antes, despues))
    }

    @Test
    fun `una nota visible que desaparece es nota retirada y una que se oculta, ocultada`() {
        val antes = listOf(curso("Redes", nota("Redes", "A", "7,00"), nota("Redes", "B", "5,00")))
        val despues = listOf(curso("Redes", nota("Redes", "A", ""), nota("Redes", "B", "").copy(oculta = true)))

        assertEquals(
            listOf(TipoMovimiento.NOTA_RETIRADA, TipoMovimiento.NOTA_OCULTADA),
            tipos(deNotas(antes, despues))
        )
    }

    @Test
    fun `un comentario nuevo sin cambio de nota es movimiento de comentario`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00").copy(comentario = "Bien, revisa el apartado 3")))

        val movimiento = deNotas(antes, despues).single()

        assertEquals(TipoMovimiento.COMENTARIO, movimiento.tipo)
        assertEquals("Bien, revisa el apartado 3", movimiento.comentario)
    }

    @Test
    fun `la nota nueva lleva el comentario y no hay otro movimiento por él`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "3,00").copy(comentario = "Falta la memoria")))

        val movimientos = deNotas(antes, despues)

        assertEquals(listOf(TipoMovimiento.NOTA_NUEVA), tipos(movimientos))
        assertEquals("Falta la memoria", movimientos.single().comentario)
        assertEquals(false, movimientos.single().aprobada)
    }

    @Test
    fun `con una copia antigua no se toman los comentarios por nuevos ni se mira el origen`() {
        val antes = listOf(
            curso("Redes", nota("Redes", "Práctica 1", "8,00"), nota("Redes", "Práctica 2", "4,00"), delLibro = false)
        )
        val despues = listOf(
            curso(
                "Redes",
                nota("Redes", "Práctica 1", "8,00").copy(comentario = "Bien"),
                nota("Redes", "Práctica 2", "6,00"),
                nota("Redes", "Examen", "5,00")
            )
        )

        val movimientos = deNotas(antes, despues, legado = true)

        assertEquals(listOf(TipoMovimiento.NOTA_CAMBIADA), tipos(movimientos))
        assertEquals("Práctica 2", movimientos.single().nombre)
    }

    @Test
    fun `el veredicto tiene en cuenta lo corregido por el alumno`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "1,80")))

        val sinAjuste = DetectorMovimientos.deNotas(antes, despues, ahora).single()
        val conAjuste = DetectorMovimientos.deNotas(antes, despues, ahora) {
            Aprobado.evaluar(it, AjusteNota(notaMaxima = 2.0)).aprobada
        }.single()

        assertEquals(false, sinAjuste.aprobada)
        assertEquals(true, conAjuste.aprobada)
    }

    @Test
    fun `la copia guardada conserva la asignatura leída del libro si esta vez no respondió`() {
        val delLibro = curso("Redes", nota("Redes", "Práctica 1", "8,00"))
        val deducida = curso("Redes", delLibro = false)
        val otra = curso("Bases de datos", nota("Bases de datos", "Examen", "6,00"))

        val guardada = DetectorMovimientos.copiaAGuardar(listOf(delLibro, otra), listOf(deducida, otra))

        assertEquals(listOf(delLibro, otra), guardada)
    }

    @Test
    fun `dos calificaciones con el mismo nombre y distinto enlace no se cruzan`() {
        // La tarea para subir el examen, sin nota, y la nota del examen: se llaman igual.
        val tarea = nota("BD", "Examen UD2", "").copy(url = "https://moodle/mod/assign/view.php?id=1")
        val examen = nota("BD", "Examen UD2", "6").copy(
            tipo = TipoActividad.CUESTIONARIO,
            url = "https://moodle/mod/quiz/view.php?id=2"
        )
        val unOrden = listOf(curso("BD", tarea, examen))
        val otroOrden = listOf(curso("BD", examen, tarea))

        assertEquals(emptyList<Movimiento>(), deNotas(unOrden, unOrden))
        assertEquals(emptyList<Movimiento>(), deNotas(otroOrden, otroOrden))
        assertEquals(emptyList<Movimiento>(), deNotas(unOrden, otroOrden))
    }

    @Test
    fun `dos calificaciones iguales sin enlace no dan una nota retirada en cada comprobación`() {
        val sinNota = nota("BD", "Examen UD2", "")
        val conNota = nota("BD", "Examen UD2", "6")

        assertEquals(emptyList<Movimiento>(), deNotas(listOf(curso("BD", sinNota, conNota)), listOf(curso("BD", sinNota, conNota))))
        assertEquals(emptyList<Movimiento>(), deNotas(listOf(curso("BD", conNota, sinNota)), listOf(curso("BD", conNota, sinNota))))
        assertEquals(emptyList<Movimiento>(), deNotas(listOf(curso("BD", sinNota, conNota)), listOf(curso("BD", conNota, sinNota))))
    }

    @Test
    fun `entre dos que se llaman igual se ve cuál ha cambiado`() {
        val sinNota = nota("BD", "Examen UD2", "")
        val conNota = nota("BD", "Examen UD2", "6")

        val cambiada = deNotas(
            listOf(curso("BD", sinNota, conNota)),
            listOf(curso("BD", sinNota, conNota.copy(nota = "7")))
        ).single()
        val nueva = deNotas(
            listOf(curso("BD", sinNota, conNota)),
            listOf(curso("BD", sinNota.copy(nota = "5"), conNota))
        ).single()

        assertEquals(TipoMovimiento.NOTA_CAMBIADA, cambiada.tipo)
        assertEquals("6", cambiada.notaAntes)
        assertEquals("7", cambiada.notaDespues)
        assertEquals(TipoMovimiento.NOTA_NUEVA, nueva.tipo)
        assertEquals("5", nueva.notaDespues)
    }

    @Test
    fun `con dos que se llaman igual el movimiento lleva a la suya`() {
        val tarea = nota("BD", "Examen UD2", "").copy(url = "https://moodle/mod/assign/view.php?id=1")
        val examen = nota("BD", "Examen UD2", "").copy(url = "https://moodle/mod/quiz/view.php?id=2")

        val movimiento = deNotas(
            listOf(curso("BD", tarea, examen)),
            listOf(curso("BD", tarea, examen.copy(nota = "7")))
        ).single()

        assertEquals("https://moodle/mod/quiz/view.php?id=2", movimiento.claveDestino)
    }

    @Test
    fun `la limpieza quita del registro los movimientos repetidos idénticos`() {
        val retirada = Movimiento(
            momento = 1, tipo = TipoMovimiento.NOTA_RETIRADA, curso = "BD", nombre = "Examen UD2", notaAntes = "6"
        )
        val otra = Movimiento(
            momento = 2, tipo = TipoMovimiento.NOTA_NUEVA, curso = "BD", nombre = "Práctica", notaDespues = "8"
        )
        val registro = listOf(retirada.copy(momento = 5), otra, retirada.copy(momento = 4), retirada.copy(momento = 3))

        assertEquals(listOf(otra), LimpiezaMovimientos.sinRepetidos(registro))
        assertEquals(listOf(otra), LimpiezaMovimientos.sinRepetidos(listOf(otra)))
    }

    // ------------------------------------------------------------------ actividades

    private fun actividad(
        id: Long,
        nombre: String = "Tarea $id",
        curso: String = "Redes",
        tipo: TipoActividad = TipoActividad.TAREA,
        fecha: Long? = ahora + 86_400,
        estado: EstadoActividad = EstadoActividad.PENDIENTE,
        nota: String? = null
    ) = Actividad(
        id = id,
        nombre = nombre,
        curso = curso,
        tipo = tipo,
        fechaLimite = fecha,
        estado = estado,
        calificada = nota != null,
        url = "https://moodle/mod/assign/view.php?id=$id",
        nota = nota
    )

    private fun deActividades(
        antes: List<Actividad>?,
        despues: List<Actividad>,
        cuestionariosAntes: Boolean = true,
        cuestionariosAhora: Boolean = true
    ) = DetectorMovimientos.deActividades(antes, despues, cuestionariosAntes, cuestionariosAhora, ahora)

    @Test
    fun `una actividad que no estaba es actividad nueva`() {
        val antes = listOf(actividad(1))
        val despues = listOf(actividad(1), actividad(2, nombre = "Práctica VLAN"))

        val movimiento = deActividades(antes, despues).single()

        assertEquals(TipoMovimiento.ACTIVIDAD_NUEVA, movimiento.tipo)
        assertEquals("TAREA-2", movimiento.claveActividad)
        assertEquals("Nueva tarea: Práctica VLAN", TextosMovimiento.titulo(movimiento))
    }

    @Test
    fun `sin copia anterior o con una vacía no hay actividades nuevas`() {
        val despues = listOf(actividad(1), actividad(2))

        assertEquals(emptyList<Movimiento>(), deActividades(null, despues))
        assertEquals(emptyList<Movimiento>(), deActividades(emptyList(), despues))
    }

    @Test
    fun `muchas actividades nuevas de una asignatura se cuentan en un solo movimiento`() {
        val antes = listOf(actividad(1))
        val nuevas = (2L..7L).map { actividad(it) }

        val movimiento = deActividades(antes, antes + nuevas).single()

        assertEquals(6, movimiento.cantidad)
        assertEquals("6 actividades nuevas", TextosMovimiento.titulo(movimiento))
        assertNull(movimiento.claveDestino)
    }

    @Test
    fun `los cuestionarios no son nuevos el día que se empiezan a leer por su API`() {
        val delCalendario = actividad(900, tipo = TipoActividad.CUESTIONARIO)
        val antes = listOf(actividad(1), delCalendario)
        val despues = listOf(actividad(1), actividad(5, tipo = TipoActividad.CUESTIONARIO))

        assertEquals(emptyList<Movimiento>(), deActividades(antes, despues, cuestionariosAntes = false, cuestionariosAhora = true))
    }

    @Test
    fun `un cuestionario nuevo leído las dos veces por la API sí es nuevo`() {
        val antes = listOf(actividad(1))
        val despues = listOf(actividad(1), actividad(5, nombre = "Test tema 3", tipo = TipoActividad.CUESTIONARIO))

        assertEquals("Nuevo cuestionario: Test tema 3", TextosMovimiento.titulo(deActividades(antes, despues).single()))
    }

    @Test
    fun `una tarea que desaparece es actividad retirada, un evento del calendario no`() {
        val antes = listOf(actividad(1), actividad(2), actividad(3, tipo = TipoActividad.FORO))
        val despues = listOf(actividad(1))

        val movimiento = deActividades(antes, despues).single()

        assertEquals(TipoMovimiento.ACTIVIDAD_RETIRADA, movimiento.tipo)
        assertEquals("Tarea 2", movimiento.nombre)
        assertNull(movimiento.claveDestino)
    }

    @Test
    fun `un plazo que se mueve es plazo cambiado con las dos fechas`() {
        val antes = listOf(actividad(1, fecha = ahora + 86_400))
        val despues = listOf(actividad(1, fecha = ahora + 3 * 86_400))

        val movimiento = deActividades(antes, despues).single()

        assertEquals(TipoMovimiento.PLAZO_CAMBIADO, movimiento.tipo)
        assertEquals(ahora + 86_400, movimiento.fechaAntes)
        assertEquals(ahora + 3 * 86_400, movimiento.fechaDespues)
        assertEquals("Plazo ampliado: Tarea 1", TextosMovimiento.titulo(movimiento))
    }

    @Test
    fun `una prórroga que la versión anterior no leía no es un plazo ampliado ahora`() {
        val deLa211 = actividad(1, fecha = ahora + 86_400)
        val conProrroga = deLa211.copy(cmid = 40, fechaLimite = ahora + 5 * 86_400, prorroga = ahora + 5 * 86_400)

        assertEquals(emptyList<Movimiento>(), deActividades(listOf(deLa211), listOf(conProrroga)))
        // Desde entonces ya se sabe cuándo la ha dado.
        assertEquals(
            listOf(TipoMovimiento.PLAZO_CAMBIADO),
            tipos(deActividades(listOf(deLa211.copy(cmid = 40)), listOf(conProrroga)))
        )
    }

    @Test
    fun `una tarea sin nota que pasa a entregada es entrega registrada y al reabrirla vuelve a estar pendiente`() {
        val pendiente = actividad(1)
        val entregada = actividad(1, estado = EstadoActividad.ENTREGADA)

        assertEquals(listOf(TipoMovimiento.ENTREGA_REGISTRADA), tipos(deActividades(listOf(pendiente), listOf(entregada))))
        assertEquals(listOf(TipoMovimiento.ENTREGA_REABIERTA), tipos(deActividades(listOf(entregada), listOf(pendiente))))
    }

    @Test
    fun `el estado de una tarea con nota no cuenta como entrega`() {
        val conNota = actividad(1, estado = EstadoActividad.ENTREGADA, nota = "7")
        val sinEstado = actividad(1, estado = EstadoActividad.NO_ENTREGADA, nota = "7")

        assertEquals(emptyList<Movimiento>(), deActividades(listOf(conNota), listOf(sinEstado)))
    }

    @Test
    fun `que venza el plazo no es un movimiento`() {
        val pendiente = actividad(1, estado = EstadoActividad.PENDIENTE)
        val vencida = actividad(1, estado = EstadoActividad.NO_ENTREGADA)

        assertEquals(emptyList<Movimiento>(), deActividades(listOf(pendiente), listOf(vencida)))
    }

    @Test
    fun `cada movimiento sabe qué aviso le toca`() {
        assertEquals(ClaseAviso.NOTAS, TipoMovimiento.NOTA_NUEVA.aviso)
        assertEquals(ClaseAviso.NOVEDADES, TipoMovimiento.ACTIVIDAD_NUEVA.aviso)
        assertEquals(ClaseAviso.OTROS, TipoMovimiento.PLAZO_CAMBIADO.aviso)
        assertEquals(ClaseAviso.NINGUNO, TipoMovimiento.ENTREGA_REGISTRADA.aviso)
    }

    @Test
    fun `la firma no depende del momento`() {
        val antes = listOf(curso("Redes", nota("Redes", "Práctica 1", "")))
        val despues = listOf(curso("Redes", nota("Redes", "Práctica 1", "8,00")))

        val una = DetectorMovimientos.deNotas(antes, despues, ahora).single()
        val otra = DetectorMovimientos.deNotas(antes, despues, ahora + 30).single()

        assertEquals(una.firma, otra.firma)
    }
}
