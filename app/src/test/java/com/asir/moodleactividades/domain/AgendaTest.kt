package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AgendaTest {

    private val zona: ZoneId = ZoneId.of("Europe/Madrid")
    private val hoy = LocalDate.of(2026, 12, 22)
    private val ahora = hoy.atTime(10, 0).atZone(zona).toEpochSecond()
    private val hora = 3600L
    private val dia = 24 * hora

    private fun entrega(nombre: String, limite: Long?, estado: EstadoActividad = EstadoActividad.PENDIENTE, cierre: Long? = null) =
        Actividad(
            id = nombre.hashCode().toLong(), nombre = nombre, curso = "Redes", tipo = TipoActividad.TAREA,
            fechaLimite = limite, estado = estado, calificada = false, url = null, cierre = cierre
        )

    private fun examen(id: Long, fecha: LocalDate, horaDelExamen: String? = null) =
        ExamenDeGrupo(Examen(id = id, autor = "ana", asignatura = "Redes", fecha = fecha.toString(), hora = horaDelExamen), "2º ASIR")

    @Test
    fun `cada dia junta sus entregas y sus examenes`() {
        // Las 23:59 de España son las 22:59 en UTC: el día tiene que ser el de aquí.
        val aMedianoche = hoy.plusDays(1).atTime(23, 59).atZone(zona).toEpochSecond()
        val porDia = Agenda.porDia(
            listOf(entrega("b", aMedianoche), entrega("a", aMedianoche - hora), entrega("sin fecha", null)),
            listOf(examen(1, hoy.plusDays(1)), examen(2, hoy.plusDays(1), "09:15:00"), examen(3, hoy.plusDays(4))),
            zona
        )

        assertEquals(setOf(hoy.plusDays(1), hoy.plusDays(4)), porDia.keys)
        val manana = porDia.getValue(hoy.plusDays(1))
        assertEquals(listOf("a", "b"), manana.entregas.map { it.nombre })
        assertEquals("los que no tienen hora, al final", listOf(2L, 1L), manana.examenes.map { it.examen.id })
    }

    @Test
    fun `la semana empieza hoy y trae tambien los dias vacios`() {
        val semana = Agenda.semana(Agenda.porDia(listOf(entrega("x", ahora + 2 * dia)), zona = zona), hoy)

        assertEquals(7, semana.size)
        assertEquals(hoy, semana.first().dia)
        assertEquals(listOf(true, true, false, true, true, true, true), semana.map { it.vacio })
    }

    @Test
    fun `lo siguiente es lo que vence antes y sigue en plazo`() {
        val lista = listOf(
            entrega("vencida", ahora - dia, EstadoActividad.NO_ENTREGADA),
            entrega("luego", ahora + 3 * dia),
            entrega("antes", ahora + hora),
            entrega("hecha", ahora + 2 * hora, EstadoActividad.ENTREGADA),
            entrega("sin fecha", null)
        )
        assertEquals(listOf("antes", "luego"), Agenda.proximas(lista, ahora).map { it.nombre })
    }

    @Test
    fun `entregas y examenes van juntos por fecha`() {
        val citas = Agenda.citas(
            listOf(entrega("tarea", hoy.plusDays(2).atTime(12, 0).atZone(zona).toEpochSecond())),
            listOf(
                examen(1, hoy.plusDays(2), "09:15:00"),
                examen(2, hoy.plusDays(2)),
                examen(3, hoy, "08:00:00"),
                examen(4, hoy)
            ),
            ahora,
            zona
        )

        val orden = citas.map { if (it is Cita.Prueba) "examen ${it.examen.examen.id}" else (it as Cita.Entrega).actividad.nombre }
        assertEquals("el de hoy a las 8 ya ha pasado; el que no tiene hora, aún no", listOf("examen 4", "examen 1", "tarea", "examen 2"), orden)
        assertEquals(listOf(false, true, false), citas.filterIsInstance<Cita.Prueba>().map { it.conHora })
    }

    @Test
    fun `con retraso solo lo que el profesor aun admite`() {
        val lista = listOf(
            entrega("admitida", ahora - dia, EstadoActividad.NO_ENTREGADA, cierre = ahora + dia),
            entrega("cerrada", ahora - dia, EstadoActividad.NO_ENTREGADA, cierre = ahora - hora),
            entrega("en plazo", ahora + dia, cierre = ahora + 3 * dia)
        )
        assertEquals(listOf("admitida"), Agenda.conRetraso(lista, ahora).map { it.nombre })
    }

    @Test
    fun `cuanto mas cerca, mas fino se cuenta`() {
        fun texto(segundos: Long) = Agenda.cuantoQueda(ahora + segundos, ahora)

        assertEquals("Vence ahora mismo", texto(30))
        assertEquals("Vence ahora mismo", texto(-500))
        assertEquals("Queda 1 min", texto(60))
        assertEquals("Quedan 35 min", texto(35 * 60))
        assertEquals("Queda 1 h", texto(hora))
        assertEquals("Quedan 5 h 20 min", texto(5 * hora + 20 * 60))
        assertEquals("Quedan 14 h", texto(14 * hora + 20 * 60))
        assertEquals("Queda 1 día y 5 h", texto(dia + 5 * hora))
        assertEquals("Quedan 2 días", texto(2 * dia))
        assertEquals("Quedan 9 días", texto(9 * dia + 5 * hora))
    }

    @Test
    fun `saluda por el nombre de pila se escriba como se escriba`() {
        assertEquals("Lucía", Agenda.nombreDePila("LUCÍA FERNÁNDEZ GARCÍA"))
        assertEquals("Ángel", Agenda.nombreDePila("ángel ruiz"))
        assertEquals("Marta", Agenda.nombreDePila("Pérez López, Marta"))
        assertEquals("", Agenda.nombreDePila(""))
    }

    @Test
    fun `a cada hora su saludo`() {
        assertEquals("Buenos días", Agenda.saludo(8))
        assertEquals("Buenas tardes", Agenda.saludo(14))
        assertEquals("Buenas noches", Agenda.saludo(22))
        assertEquals("Buenas noches", Agenda.saludo(2))
        assertTrue((0..23).all { Agenda.saludo(it).startsWith("Buen") })
    }
}
