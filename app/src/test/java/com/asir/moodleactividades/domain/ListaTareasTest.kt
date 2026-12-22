package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ListaTareasTest {

    private val zona: ZoneId = ZoneId.of("Europe/Madrid")
    // Martes 22 de diciembre de 2026, 10:00.
    private val ahora = LocalDate.of(2026, 12, 22).atTime(10, 0).atZone(zona).toEpochSecond()
    private val unDia = 86_400L

    private fun actividad(
        nombre: String,
        dias: Long?,
        estado: EstadoActividad = EstadoActividad.PENDIENTE,
        cierre: Long? = null
    ) = Actividad(
        id = nombre.hashCode().toLong(), nombre = nombre, curso = "Redes", tipo = TipoActividad.TAREA,
        fechaLimite = dias?.let { ahora + it * unDia }, estado = estado, calificada = false, url = null, cierre = cierre
    )

    private val lista = listOf(
        actividad("lejana", 60),
        actividad("sin fecha", null),
        actividad("hoy", 0).copy(fechaLimite = ahora + 3600),
        actividad("esta semana", 3),
        actividad("perdida", -40, EstadoActividad.NO_ENTREGADA),
        actividad("con retraso", -2, EstadoActividad.NO_ENTREGADA, cierre = ahora + 5 * unDia),
        actividad("hecha en noviembre", -40, EstadoActividad.ENTREGADA),
        actividad("hecha ayer", -1, EstadoActividad.ENTREGADA),
        actividad("hecha antes de plazo", 5, EstadoActividad.ENTREGADA)
    )

    private fun nombres(filtro: FiltroEstado) =
        ListaTareas.apartados(lista, filtro, ahora, zona).map { it.titulo to it.actividades.map { a -> a.nombre } }

    @Test
    fun `lo pendiente va por lo que falta y lo que se admite con retraso va delante`() {
        assertEquals(
            listOf(
                "Fuera de plazo, pero se admite" to listOf("con retraso"),
                "Hoy" to listOf("hoy"),
                "Próximos 7 días" to listOf("esta semana"),
                "Más adelante" to listOf("lejana"),
                "Sin fecha límite" to listOf("sin fecha")
            ),
            nombres(FiltroEstado.PENDIENTES)
        )
    }

    @Test
    fun `lo entregado va por meses con lo ultimo delante`() {
        assertEquals(
            listOf(
                "Diciembre" to listOf("hecha antes de plazo", "hecha ayer"),
                "Noviembre" to listOf("hecha en noviembre")
            ),
            nombres(FiltroEstado.ENTREGADAS)
        )
    }

    @Test
    fun `sin entregar solo cuenta lo que ya no tiene remedio`() {
        assertEquals(listOf("Noviembre" to listOf("perdida")), nombres(FiltroEstado.NO_ENTREGADAS))
    }

    @Test
    fun `con todas no falta ni se repite ninguna`() {
        val apartados = ListaTareas.apartados(lista, FiltroEstado.TODAS, ahora, zona)
        assertEquals(lista.map { it.nombre }.sorted(), apartados.flatMap { it.actividades }.map { it.nombre }.sorted())
        // Dos apartados con la misma clave tumbarían la lista de la pantalla.
        assertEquals(apartados.size, apartados.map { it.clave }.distinct().size)
        assertEquals("Fuera de plazo, pero se admite", apartados.first().titulo)
    }

    @Test
    fun `cada filtro lleva su numero`() {
        assertEquals(
            mapOf(
                FiltroEstado.PENDIENTES to 5,
                FiltroEstado.NO_ENTREGADAS to 1,
                FiltroEstado.ENTREGADAS to 3,
                FiltroEstado.TODAS to 9
            ),
            ListaTareas.contar(lista, ahora)
        )
    }

    @Test
    fun `pasado el cierre deja de admitirse`() {
        val tarde = actividad("tarde", -3, EstadoActividad.NO_ENTREGADA, cierre = ahora - 60)
        assertFalse(ListaTareas.porHacer(tarde, ahora))
        assertTrue(ListaTareas.encaja(tarde, FiltroEstado.NO_ENTREGADAS, ahora))
    }

    @Test
    fun `el mes de otro curso lleva tambien su numero`() {
        val hoy = LocalDate.of(2027, 1, 8)
        assertEquals("Enero", ListaTareas.nombreDeMes(YearMonth.of(2027, 1), hoy))
        assertEquals("Diciembre de 2026", ListaTareas.nombreDeMes(YearMonth.of(2026, 12), hoy))
    }
}
