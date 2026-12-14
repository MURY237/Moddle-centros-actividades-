package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NotasDeActividadesTest {

    private val enlace = "https://moodle.example/mod/quiz/view.php?id=439863"

    private val examen = Actividad(
        id = 81,
        nombre = "Examen UD1",
        curso = "Administración de sistemas",
        tipo = TipoActividad.CUESTIONARIO,
        fechaLimite = 1_761_815_700,
        estado = EstadoActividad.ENTREGADA,
        calificada = true,
        url = enlace,
        nota = "6,51",
        notaMaxima = 10.0
    )

    private fun calificacion(nombre: String, nota: String = "", url: String? = null, maxima: Double = 10.0) =
        Calificacion(
            curso = "Administración de sistemas",
            nombre = nombre,
            nota = nota,
            porcentaje = "",
            notaMaxima = maxima,
            esTotalDelCurso = false,
            tipo = TipoActividad.CUESTIONARIO,
            url = url
        )

    private fun curso(vararg calificaciones: Calificacion) =
        NotasDeCurso(curso = "Administración de sistemas", total = null, calificaciones = calificaciones.toList())

    @Test
    fun `el examen que falta en el libro se anade con su nota y sobre cuanto es`() {
        val resultado = NotasDeActividades.completar(listOf(curso(calificacion("Práctica 1", "8"))), listOf(examen))

        val anadida = resultado.single().calificaciones.single { it.nombre == "Examen UD1" }
        assertEquals("6,51", anadida.nota)
        assertEquals(10.0, anadida.notaMaxima, 0.0)
        assertEquals(enlace, anadida.url)
        assertEquals(2, resultado.single().calificaciones.size)
    }

    @Test
    fun `si el libro lo trae sin nota se rellena en vez de duplicarlo`() {
        val resultado = NotasDeActividades.completar(listOf(curso(calificacion("Examen UD1", url = enlace))), listOf(examen))

        assertEquals(listOf("6,51"), resultado.single().calificaciones.map { it.nota })
    }

    @Test
    fun `la nota del libro manda sobre la del cuestionario`() {
        val delLibro = calificacion("Examen UD1", nota = "7", url = enlace)
        val resultado = NotasDeActividades.completar(listOf(curso(delLibro)), listOf(examen))

        assertEquals(listOf(delLibro), resultado.single().calificaciones)
    }

    @Test
    fun `sin enlace en el libro se reconoce por el nombre`() {
        val resultado = NotasDeActividades.completar(listOf(curso(calificacion("Examen UD1"))), listOf(examen))

        assertEquals(listOf("6,51"), resultado.single().calificaciones.map { it.nota })
    }

    @Test
    fun `sin cuestionarios con nota no se toca nada`() {
        val cursos = listOf(curso(calificacion("Práctica 1", "8")))

        assertSame(cursos, NotasDeActividades.completar(cursos, listOf(examen.copy(nota = null))))
        assertSame(cursos[0], NotasDeActividades.completar(cursos, listOf(examen.copy(curso = "Otra")))[0])
    }

    @Test
    fun `una asignatura sin nada en el libro aparece con su examen`() {
        val otra = NotasDeCurso(curso = "Redes", total = null, calificaciones = listOf(calificacion("Práctica 1", "8")))

        val resultado = NotasDeActividades.completar(listOf(otra), listOf(examen))

        assertEquals(listOf("Redes", "Administración de sistemas"), resultado.map { it.curso })
        assertEquals(listOf("6,51"), resultado[1].calificaciones.map { it.nota })
    }

    @Test
    fun `completar dos veces no duplica el examen`() {
        val una = NotasDeActividades.completar(listOf(curso(calificacion("Práctica 1", "8"))), listOf(examen))
        val dos = NotasDeActividades.completar(una, listOf(examen))

        assertEquals(una, dos)
    }

    private val enlaceTarea = "https://moodle.example/mod/assign/view.php?id=500"

    private fun tarea(nota: String?, oculta: Boolean) = Actividad(
        id = 12,
        nombre = "Práctica 3",
        curso = "Administración de sistemas",
        tipo = TipoActividad.TAREA,
        fechaLimite = 1_762_000_000,
        estado = EstadoActividad.ENTREGADA,
        calificada = nota != null,
        url = enlaceTarea,
        nota = nota,
        notaMaxima = 10.0,
        notaOculta = oculta
    )

    private fun deTarea(nota: String = "", oculta: Boolean = false) = Calificacion(
        curso = "Administración de sistemas",
        nombre = "Práctica 3",
        nota = nota,
        porcentaje = "",
        notaMaxima = 10.0,
        esTotalDelCurso = false,
        tipo = TipoActividad.TAREA,
        url = enlaceTarea,
        oculta = oculta
    )

    @Test
    fun `una nota oculta en el libro se rellena con la de la tarea y sigue oculta`() {
        val resultado = NotasDeActividades.completar(listOf(curso(deTarea(oculta = true))), listOf(tarea("7", oculta = true)))

        val calificacion = resultado.single().calificaciones.single()
        assertEquals("7", calificacion.nota)
        assertEquals(true, calificacion.oculta)
    }

    @Test
    fun `si el libro la trae sin nota pero la tarea la tiene, se rellena como oculta`() {
        val resultado = NotasDeActividades.completar(listOf(curso(deTarea())), listOf(tarea("7", oculta = true)))

        assertEquals(true, resultado.single().calificaciones.single().oculta)
    }

    @Test
    fun `publicada en el libro manda la del libro y deja de estar oculta`() {
        val publicada = deTarea(nota = "7,00")
        val resultado = NotasDeActividades.completar(listOf(curso(publicada)), listOf(tarea("7", oculta = false)))

        assertEquals(listOf(publicada), resultado.single().calificaciones)
    }

    @Test
    fun `una tarea oculta que el libro ni lista se anade, una visible no`() {
        val oculta = NotasDeActividades.completar(listOf(curso()), listOf(tarea("7", oculta = true)))
        val visible = NotasDeActividades.completar(listOf(curso()), listOf(tarea("7", oculta = false)))

        assertEquals(listOf(true), oculta.single().calificaciones.map { it.oculta })
        assertEquals(emptyList<Calificacion>(), visible.single().calificaciones)
    }

    @Test
    fun `sin libro la tarea lleva su marca de oculta a la calificacion`() {
        assertEquals(true, NotasDeActividades.comoCalificacion(tarea("7", oculta = true)).oculta)
        assertEquals(false, NotasDeActividades.comoCalificacion(tarea("7", oculta = false)).oculta)
    }

    @Test
    fun `una tarea oculta sin nota conocida sale como oculta y sin nota`() {
        val resultado = NotasDeActividades.completar(listOf(curso()), listOf(tarea(null, oculta = true)))

        val calificacion = resultado.single().calificaciones.single()
        assertEquals("", calificacion.nota)
        assertEquals(true, calificacion.oculta)
    }

    @Test
    fun `una tarea sin nota y no oculta no se anade`() {
        val resultado = NotasDeActividades.completar(listOf(curso()), listOf(tarea(null, oculta = false)))

        assertEquals(emptyList<Calificacion>(), resultado.single().calificaciones)
    }
}
