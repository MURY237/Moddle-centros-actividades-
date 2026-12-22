package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ClasificadorTest {

    private val zona: ZoneId = ZoneId.of("UTC")
    private val ahora = 1_700_000_000L
    private val unDia = 86_400L

    private fun actividad(
        fechaLimite: Long?,
        estado: EstadoActividad
    ) = Actividad(
        id = 1,
        nombre = "Tarea",
        curso = "ASIR",
        tipo = TipoActividad.TAREA,
        fechaLimite = fechaLimite,
        estado = estado,
        calificada = false,
        url = null
    )

    @Test
    fun `una entrega enviada cuenta como entregada aunque el plazo haya vencido`() {
        val estado = Clasificador.estado("submitted", ahora - unDia, ahora)
        assertEquals(EstadoActividad.ENTREGADA, estado)
    }

    @Test
    fun `sin entrega y con plazo vencido es no entregada`() {
        val estado = Clasificador.estado("new", ahora - unDia, ahora)
        assertEquals(EstadoActividad.NO_ENTREGADA, estado)
    }

    @Test
    fun `un borrador sin enviar sigue estando pendiente si queda plazo`() {
        val estado = Clasificador.estado("draft", ahora + unDia, ahora)
        assertEquals(EstadoActividad.PENDIENTE, estado)
    }

    @Test
    fun `sin fecha limite nunca es no entregada`() {
        val estado = Clasificador.estado(null, null, ahora)
        assertEquals(EstadoActividad.PENDIENTE, estado)
    }

    @Test
    fun `los grupos reparten por plazo restante`() {
        assertEquals(GrupoPlazo.SIN_FECHA, Clasificador.grupo(null, ahora, zona))
        assertEquals(GrupoPlazo.VENCIDA, Clasificador.grupo(ahora - unDia, ahora, zona))
        assertEquals(GrupoPlazo.HOY, Clasificador.grupo(ahora + 3600, ahora, zona))
        assertEquals(GrupoPlazo.ESTA_SEMANA, Clasificador.grupo(ahora + 5 * unDia, ahora, zona))
        assertEquals(GrupoPlazo.ESTE_MES, Clasificador.grupo(ahora + 20 * unDia, ahora, zona))
        assertEquals(GrupoPlazo.MAS_ADELANTE, Clasificador.grupo(ahora + 60 * unDia, ahora, zona))
    }

    @Test
    fun `solo avisa de lo que sigue sin entregar y vence dentro de la ventana`() {
        val ventana = 2 * unDia
        val lista = listOf(
            actividad(ahora + unDia, EstadoActividad.PENDIENTE),
            actividad(ahora + unDia, EstadoActividad.ENTREGADA),
            actividad(ahora + 5 * unDia, EstadoActividad.PENDIENTE),
            actividad(ahora - unDia, EstadoActividad.NO_ENTREGADA),
            actividad(null, EstadoActividad.PENDIENTE)
        )

        val avisos = Clasificador.porVencer(lista, ahora, ventana)

        assertEquals(1, avisos.size)
        assertEquals(EstadoActividad.PENDIENTE, avisos.single().estado)
        assertEquals(ahora + unDia, avisos.single().fechaLimite)
    }

    @Test
    fun `un examen pasado marcado a mano cuenta como entregado`() {
        val examen = actividad(ahora - unDia, EstadoActividad.NO_ENTREGADA)
        val marcadas = Clasificador.aplicarMarcas(listOf(examen), setOf(examen.clave))

        assertEquals(EstadoActividad.ENTREGADA, marcadas.single().estado)
        assertTrue(marcadas.single().marcadaEntregada)
    }

    @Test
    fun `lo marcado como entregado no se recuerda`() {
        val proxima = actividad(ahora + 3600, EstadoActividad.PENDIENTE)
        val marcadas = Clasificador.aplicarMarcas(listOf(proxima), setOf(proxima.clave))

        assertTrue(Clasificador.porVencer(marcadas, ahora, unDia).isEmpty())
    }

    @Test
    fun `la marca no confunde una tarea con un evento del mismo id`() {
        val tarea = actividad(ahora - unDia, EstadoActividad.NO_ENTREGADA)
        val evento = tarea.copy(tipo = TipoActividad.CUESTIONARIO)
        val marcadas = Clasificador.aplicarMarcas(listOf(tarea, evento), setOf(evento.clave))

        assertEquals(EstadoActividad.NO_ENTREGADA, marcadas[0].estado)
        assertEquals(EstadoActividad.ENTREGADA, marcadas[1].estado)
    }

    @Test
    fun `lo entregado en Moodle no se marca como manual`() {
        val entregada = actividad(ahora - unDia, EstadoActividad.ENTREGADA)
        val marcadas = Clasificador.aplicarMarcas(listOf(entregada), setOf(entregada.clave))

        assertFalse(marcadas.single().marcadaEntregada)
    }

    @Test
    fun `un cuestionario con un intento terminado esta hecho aunque ya haya cerrado`() {
        val estado = Clasificador.estadoCuestionario(listOf("abandoned", "finished"), ahora - unDia, ahora)

        assertEquals(EstadoActividad.ENTREGADA, estado)
    }

    @Test
    fun `un cuestionario empezado y sin enviar no cuenta como hecho`() {
        assertEquals(
            EstadoActividad.PENDIENTE,
            Clasificador.estadoCuestionario(listOf("inprogress"), ahora + unDia, ahora)
        )
        assertEquals(
            EstadoActividad.NO_ENTREGADA,
            Clasificador.estadoCuestionario(listOf("inprogress"), ahora - unDia, ahora)
        )
    }

    @Test
    fun `un cuestionario sin intentos ni cierre sigue pendiente`() {
        assertEquals(EstadoActividad.PENDIENTE, Clasificador.estadoCuestionario(emptyList(), null, ahora))
    }
}
