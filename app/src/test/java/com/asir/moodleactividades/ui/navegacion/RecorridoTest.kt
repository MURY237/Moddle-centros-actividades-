package com.asir.moodleactividades.ui.navegacion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorridoTest {

    @Test
    fun `se vuelve por donde se ha ido`() {
        val recorrido = Recorrido().ir(Seccion.AVISOS).ir(Seccion.AJUSTES)

        assertEquals(Seccion.AJUSTES, recorrido.actual)
        assertEquals("la barra sigue marcando de dónde se salió", Seccion.INICIO, recorrido.pestana)
        assertEquals(Seccion.AVISOS, recorrido.atras().actual)
        assertEquals(Seccion.INICIO, recorrido.atras().atras().actual)
        assertFalse(recorrido.atras().atras().puedeVolver)
    }

    @Test
    fun `de una asignatura a sus tareas y vuelta`() {
        val recorrido = Recorrido().enPestana(Seccion.ASIGNATURAS).ir(Seccion.ACTIVIDADES)

        assertEquals(Seccion.ACTIVIDADES, recorrido.pestana)
        assertEquals(Seccion.ASIGNATURAS, recorrido.atras().actual)
    }

    @Test
    fun `desde otra seccion atras lleva a Inicio antes de salir`() {
        val recorrido = Recorrido().enPestana(Seccion.NOTAS)

        assertTrue(recorrido.puedeVolver)
        assertEquals(Recorrido(), recorrido.atras())
        assertEquals("en Inicio no hay adónde volver", Recorrido(), Recorrido().atras())
    }

    @Test
    fun `ir a donde ya se ha estado no alarga el camino`() {
        val recorrido = Recorrido().ir(Seccion.ACTIVIDADES).ir(Seccion.GRUPOS).ir(Seccion.ACTIVIDADES)

        assertEquals(listOf(Seccion.INICIO, Seccion.ACTIVIDADES), recorrido.pila)
    }

    @Test
    fun `los ajustes no se abren desde una notificacion`() {
        assertFalse(Seccion.AJUSTES in Seccion.DESDE_AVISOS)
        assertTrue(Seccion.GRUPOS in Seccion.DESDE_AVISOS)
        assertEquals(5, Seccion.PESTANAS.size)
    }
}
