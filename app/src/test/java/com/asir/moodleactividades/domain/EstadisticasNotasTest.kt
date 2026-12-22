package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EstadisticasNotasTest {

    private fun nota(nombre: String, nota: String, maxima: Double = 10.0, porcentaje: String = "", fecha: Long? = 100, oculta: Boolean = false) =
        Calificacion(
            curso = "Redes", nombre = nombre, nota = nota, porcentaje = porcentaje, notaMaxima = maxima,
            esTotalDelCurso = false, tipo = TipoActividad.TAREA, fecha = fecha, oculta = oculta
        )

    private fun curso(vararg notas: Calificacion) = NotasDeCurso("Redes", null, notas.toList())

    @Test
    fun `cada nota se lleva a diez aunque sea sobre otra cosa`() {
        assertEquals(9.0, EstadisticasNotas.sobreDiez(nota("a", "1,80", maxima = 2.0))!!, 1e-9)
        assertEquals(9.2, EstadisticasNotas.sobreDiez(nota("b", "92,00", maxima = 100.0))!!, 1e-9)
        assertEquals("sin máximo se supone sobre 10", 6.5, EstadisticasNotas.sobreDiez(nota("c", "6,5", maxima = 0.0))!!, 1e-9)
        assertEquals("el porcentaje ya cuenta el mínimo", 7.5, EstadisticasNotas.sobreDiez(nota("d", "3,00", 4.0, "75,00 %"))!!, 1e-9)
        assertNull(EstadisticasNotas.sobreDiez(nota("e", "Apto")))
        assertNull("un 45 sin máximo no se sabe qué es", EstadisticasNotas.sobreDiez(nota("f", "45,00", maxima = 0.0)))
    }

    @Test
    fun `lo que ha corregido el alumno manda sobre Moodle`() {
        val calificacion = nota("a", "1,80", maxima = 0.0, porcentaje = "18,00 %")
        assertEquals(9.0, EstadisticasNotas.sobreDiez(calificacion, AjusteNota(notaMaxima = 2.0))!!, 1e-9)
    }

    @Test
    fun `la media va por fecha, sin palabras ni ocultas`() {
        val datos = EstadisticasNotas.de(
            curso(
                nota("ultima", "4", fecha = 300), nota("primera", "8", fecha = 100), nota("apto", "Apto"),
                nota("oculta", "10", fecha = 400, oculta = true), nota("sin nota", ""), nota("oculta sin nota", "", oculta = true)
            )
        )

        assertEquals(listOf("primera", "ultima", "oculta"), datos.notas.map { it.calificacion.nombre })
        assertEquals(6.0, datos.media!!, 1e-9)
        assertEquals(1, datos.ocultas)
        assertEquals("la oculta sin nota ya está corregida", 1, datos.porCalificar)
        assertEquals("primera", datos.mejor!!.calificacion.nombre)
        assertEquals("ultima", datos.peor!!.calificacion.nombre)
    }

    @Test
    fun `cuanto hace falta en lo que queda`() {
        val datos = EstadisticasNotas.de(curso(nota("a", "4"), nota("b", "4")))

        // 4 y 4: con dos más, hacen falta dos seises para el 5.
        assertEquals(NotaNecesaria.Hace(6.0), EstadisticasNotas.necesaria(datos, 5.0, 2))
        assertEquals(NotaNecesaria.NoLlega(6.0), EstadisticasNotas.necesaria(datos, 7.0, 1))
        assertEquals(NotaNecesaria.SinCuenta, EstadisticasNotas.necesaria(datos, 5.0, 0))
    }

    @Test
    fun `si ya se llega con un cero se dice`() {
        val datos = EstadisticasNotas.de(curso(nota("a", "10"), nota("b", "10"), nota("c", "10")))
        assertEquals(NotaNecesaria.YaLoTienes, EstadisticasNotas.necesaria(datos, 5.0, 1))
    }

    @Test
    fun `sin notas no hay cuenta que hacer`() {
        val datos = EstadisticasNotas.de(curso(nota("a", "")))
        assertNull(datos.media)
        assertEquals(NotaNecesaria.SinCuenta, EstadisticasNotas.necesaria(datos, 5.0, 3))
    }

    @Test
    fun `las ultimas mezclan todas las asignaturas`() {
        val redes = curso(nota("r1", "5", fecha = 10), nota("r2", "6", fecha = 30), nota("sin fecha", "7", fecha = null))
        val bases = NotasDeCurso("Bases", null, listOf(nota("b1", "7", fecha = 20)))
        assertEquals(listOf("r2", "b1"), EstadisticasNotas.ultimas(listOf(redes, bases), 2).map { it.nombre })
    }
}
