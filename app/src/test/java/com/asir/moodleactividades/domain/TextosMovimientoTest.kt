package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TextosMovimientoTest {

    private val zona = ZoneId.of("Europe/Madrid")

    private fun segundos(texto: String) = LocalDateTime.parse(texto).atZone(zona).toEpochSecond()

    private fun movimiento(tipo: TipoMovimiento) = Movimiento(
        momento = 0,
        tipo = tipo,
        curso = "Redes",
        nombre = "Práctica 3",
        tipoActividad = TipoActividad.TAREA
    )

    @Test
    fun `la nota lleva el máximo solo si es una cifra`() {
        assertEquals("8,50 / 10", TextosMovimiento.nota("8,50", 10.0))
        assertEquals("Apto", TextosMovimiento.nota("Apto", 10.0))
        assertEquals("7", TextosMovimiento.nota("7", null))
        assertEquals("1,5 / 2,5", TextosMovimiento.nota("1,5", 2.5))
    }

    @Test
    fun `una nota nueva cuenta qué, dónde, si aprueba, el comentario y el total`() {
        val nota = movimiento(TipoMovimiento.NOTA_NUEVA).copy(
            notaDespues = "8,50",
            notaMaxima = 10.0,
            aprobada = true,
            comentario = "Buen trabajo",
            totalAntes = "6,20",
            totalDespues = "6,80"
        )

        assertEquals("Nota nueva: 8,50 / 10", TextosMovimiento.titulo(nota))
        assertEquals("Práctica 3 · Redes", TextosMovimiento.subtitulo(nota))
        assertEquals(
            listOf("Aprobada", "Comentario: Buen trabajo", "Total del curso: 6,20 → 6,80"),
            TextosMovimiento.detalle(nota, zona)
        )
    }

    @Test
    fun `un plazo cambiado enseña las dos fechas`() {
        val plazo = movimiento(TipoMovimiento.PLAZO_CAMBIADO).copy(
            fechaAntes = segundos("2026-11-03T23:59"),
            fechaDespues = segundos("2026-11-07T23:59")
        )

        assertEquals("Plazo ampliado: Práctica 3", TextosMovimiento.titulo(plazo))
        assertEquals("Redes", TextosMovimiento.subtitulo(plazo))
        val detalle = TextosMovimiento.detalle(plazo, zona)
        assertTrue(detalle[0], detalle[0].startsWith("Antes: ") && detalle[0].contains("3 nov"))
        assertTrue(detalle[1], detalle[1].startsWith("Ahora: ") && detalle[1].contains("7 nov"))
    }

    @Test
    fun `un plazo adelantado o quitado se dice así`() {
        val base = movimiento(TipoMovimiento.PLAZO_CAMBIADO)

        assertEquals("Plazo adelantado: Práctica 3", TextosMovimiento.titulo(base.copy(fechaAntes = 200, fechaDespues = 100)))
        assertEquals("Ya sin plazo: Práctica 3", TextosMovimiento.titulo(base.copy(fechaAntes = 200, fechaDespues = null)))
        assertEquals("Ahora con plazo: Práctica 3", TextosMovimiento.titulo(base.copy(fechaAntes = null, fechaDespues = 200)))
    }

    @Test
    fun `varias actividades juntas enseñan sus nombres y cuántas faltan`() {
        val nombres = (1..7).map { "Tarea $it" }
        val varias = movimiento(TipoMovimiento.ACTIVIDAD_NUEVA).copy(cantidad = 7, incluidas = nombres)

        assertEquals("7 actividades nuevas", TextosMovimiento.titulo(varias))
        assertEquals("Redes", TextosMovimiento.subtitulo(varias))
        assertEquals(nombres.take(5) + "y 2 más", TextosMovimiento.detalle(varias, zona))
    }

    @Test
    fun `un intento terminado se distingue de una entrega`() {
        val intento = movimiento(TipoMovimiento.ENTREGA_REGISTRADA).copy(tipoActividad = TipoActividad.CUESTIONARIO)

        assertEquals("Intento terminado: Práctica 3", TextosMovimiento.titulo(intento))
        assertEquals("Entrega registrada: Práctica 3", TextosMovimiento.titulo(movimiento(TipoMovimiento.ENTREGA_REGISTRADA)))
    }
}
