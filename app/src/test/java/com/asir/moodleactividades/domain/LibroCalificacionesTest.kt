package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibroCalificacionesTest {

    private val libro = LibroCurso(
        mapOf(
            LibroCurso.clave("assign", 1) to EntradaLibro(nota = "8,00", oculta = false),
            LibroCurso.clave("assign", 2) to EntradaLibro(nota = null, oculta = true),
            LibroCurso.clave("assign", 3) to EntradaLibro(nota = null, oculta = false)
        )
    )

    @Test
    fun `una nota que el libro ensena no esta oculta`() {
        assertFalse(NotaOculta.es("8", libro, libro.de("assign", 1)))
    }

    @Test
    fun `una nota marcada como oculta en el libro lo esta`() {
        assertTrue(NotaOculta.es("6", libro, libro.de("assign", 2)))
    }

    @Test
    fun `una nota que el libro trae vacia, o ni lista, esta oculta`() {
        assertTrue(NotaOculta.es("6", libro, libro.de("assign", 3)))
        assertTrue(NotaOculta.es("6", libro, libro.de("assign", 99)))
    }

    @Test
    fun `oculta en el libro lo esta aunque no se sepa la nota`() {
        assertTrue(NotaOculta.es(null, libro, libro.de("assign", 2)))
    }

    @Test
    fun `una actividad calificable que el libro ni lista esta oculta, aunque no se sepa la nota`() {
        assertTrue(NotaOculta.es(null, libro, libro.de("assign", 99)))
        // Sin calificación (grade 0) no está en el libro porque no tiene nota, no por ocultarla.
        assertFalse(NotaOculta.es(null, libro, libro.de("assign", 99), calificable = false))
    }

    @Test
    fun `listada sin nota y sin nota conocida no esta oculta, solo sin calificar`() {
        assertFalse(NotaOculta.es(null, libro, libro.de("assign", 3)))
    }

    @Test
    fun `sin libro no se marca nada`() {
        assertFalse(NotaOculta.es("6", null, null))
        assertFalse(NotaOculta.es(null, null, null))
    }

    @Test
    fun `la clave distingue el modulo`() {
        assertEquals(null, libro.de("quiz", 1))
    }
}
