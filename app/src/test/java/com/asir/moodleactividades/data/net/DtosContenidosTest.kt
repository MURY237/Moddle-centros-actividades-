package com.asir.moodleactividades.data.net

import com.asir.moodleactividades.domain.TipoRecurso
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Con respuestas como las que da Moodle 4: con sus campos de más, sus nulos y sus rarezas. */
class DtosContenidosTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun temas(texto: String) = json.decodeFromString<List<TemaDto>>(texto).comoTemas()

    @Test
    fun `un tema trae sus recursos con lo que hace falta para abrirlos`() {
        val tema = temas(
            """
            [{"id":71,"name":"UD3. VLAN &amp; trunking","visible":1,"summary":"<p>Capa 2</p>","summaryformat":1,"section":3,
              "hiddenbynumsections":0,"uservisible":true,"modules":[
                {"id":901,"url":"https://m.es/mod/resource/view.php?id=901","name":"Apuntes de VLAN","instance":33,"modname":"resource",
                 "uservisible":true,"visible":1,"indent":1,"completion":1,"completiondata":{"state":1,"timecompleted":170},
                 "contents":[{"type":"file","filename":"vlan.pdf","filepath":"/","filesize":2400000,
                   "fileurl":"https://m.es/webservice/pluginfile.php/55/mod_resource/content/7/vlan.pdf?forcedownload=1",
                   "timecreated":1,"timemodified":1700000000,"sortorder":1,"mimetype":"application/pdf","author":null}]},
                {"id":902,"url":"https://m.es/mod/url/view.php?id=902","name":"Vídeo","modname":"url","completion":0,
                 "contents":[{"type":"url","filename":"Vídeo","filesize":0,"fileurl":"https://youtu.be/x","timemodified":0,"mimetype":null}]},
                {"id":903,"name":"Aviso","modname":"label","description":"<p>Traed el <b>portátil</b></p>","completion":0}
              ]}]
            """
        ).single()

        assertEquals("UD3. VLAN & trunking", tema.nombre)
        assertEquals(3, tema.numero)
        val (apuntes, video, texto) = tema.recursos
        assertEquals(TipoRecurso.ARCHIVO, apuntes.tipo)
        assertEquals("vlan.pdf", apuntes.ficheros.single().nombre)
        assertEquals(1700000000L, apuntes.modificado)
        assertEquals(true, apuntes.hecho)
        assertEquals(1, apuntes.sangria)
        assertEquals("https://youtu.be/x", video.enlace)
        assertTrue("un enlace no es un fichero que bajar", video.ficheros.isEmpty())
        assertNull("sin seguimiento no está ni hecho ni sin hacer", video.hecho)
        assertEquals(TipoRecurso.TEXTO, texto.tipo)
        assertTrue("portátil" in texto.descripcion)
    }

    @Test
    fun `los datos de finalizacion vacios llegan como lista y no rompen el curso`() {
        val recurso = temas(
            """[{"id":1,"name":"T","section":0,"modules":[{"id":9,"name":"Foro","modname":"forum","completion":2,"completiondata":[]}]}]"""
        ).single().recursos.single()

        assertEquals(TipoRecurso.FORO, recurso.tipo)
        assertNull(recurso.hecho)
    }

    @Test
    fun `una subseccion sale dentro de su tema y no suelta al final`() {
        // Moodle 4.5: la subsección es un módulo en su tema y, aparte, una sección con lo suyo.
        val temas = temas(
            """
            [{"id":1,"name":"General","section":0,"component":null,"itemid":null,"modules":[]},
             {"id":2,"name":"UD3","section":1,"component":null,"itemid":null,"modules":[
                {"id":10,"instance":3,"name":"Guion","modname":"resource"},
                {"id":11,"instance":7,"name":"Prácticas","modname":"subsection"},
                {"id":12,"instance":4,"name":"Repaso","modname":"quiz"}]},
             {"id":3,"name":"Prácticas &amp; entregas","summary":"<p>En parejas</p>","section":2,"component":"mod_subsection","itemid":7,"modules":[
                {"id":20,"instance":8,"name":"Práctica 1","modname":"assign"}]},
             {"id":4,"name":"Sin sitio","section":3,"component":"mod_subsection","itemid":99,"modules":[
                {"id":30,"instance":9,"name":"Enlace","modname":"url"}]}]
            """
        )

        assertEquals(listOf("General", "UD3", "Sin sitio"), temas.map { it.nombre })
        val recursos = temas[1].recursos
        assertEquals(listOf(10L, 11L, 20L, 12L), recursos.map { it.id })
        assertEquals(TipoRecurso.TEXTO, recursos[1].tipo)
        assertEquals("<h4>Prácticas &amp; entregas</h4><p>En parejas</p>", recursos[1].descripcion)
        assertEquals("lo de dentro, un paso más adentro", listOf(0, 0, 1, 0), recursos.map { it.sangria })
    }

    @Test
    fun `lo que tiene candado dice por que`() {
        val recurso = temas(
            """
            [{"id":1,"name":"T","section":0,"modules":[{"id":9,"name":"Examen","modname":"quiz","uservisible":false,
              "availabilityinfo":"Disponible desde <strong>14 de enero</strong>"}]}]
            """
        ).single().recursos.single()

        assertFalse(recurso.disponible)
        assertEquals("Disponible desde 14 de enero", recurso.motivo)
        assertNull(recurso.url)
    }

    @Test
    fun `un enlace que no lleva a una web no se guarda`() {
        val recurso = temas(
            """
            [{"id":1,"name":"T","section":0,"modules":[{"id":9,"name":"Raro","modname":"url",
              "contents":[{"type":"url","filename":"x","fileurl":"intent://algo#Intent;end"}]}]}]
            """
        ).single().recursos.single()

        assertNull(recurso.enlace)
    }

    @Test
    fun `una asignatura terminada o escondida va aparte`() {
        val cursos = json.decodeFromString<List<CursoDto>>(
            """
            [{"id":1,"fullname":"Redes &amp; Servicios ","shortname":"PAR","progress":48.5,"enddate":0,"hidden":false,"isfavourite":true},
             {"id":2,"fullname":"FOL","shortname":"FOL","progress":null,"enddate":1000,"hidden":false},
             {"id":3,"fullname":"Tutoría","shortname":"TUT","enddate":0,"hidden":true}]
            """
        ).map { it.comoAsignatura(ahora = 5000) }

        assertEquals("Redes & Servicios", cursos[0].nombre)
        assertEquals(48.5, cursos[0].progreso!!, 0.0)
        assertTrue(cursos[0].favorita)
        assertEquals(listOf(false, true, true), cursos.map { it.archivada })
    }

    @Test
    fun `un anuncio programado cuenta desde que se ve`() {
        val foro = ForoDto(id = 4, course = 7, type = "news", name = "Avisos")
        val debate = json.decodeFromString<DebatesDto>(
            """
            {"discussions":[{"id":88,"name":"Examen","subject":"Examen","message":"<p>El jueves</p><img src='data:image/png;base64,AAAA'>",
              "discussion":31,"userfullname":"Marta Ruiz","created":100,"timemodified":120,"timestart":500,"numreplies":2,"pinned":true,
              "attachments":[{"filename":"guion.pdf","filepath":"/","filesize":10,"fileurl":"https://m.es/f/guion.pdf","timemodified":1,"mimetype":"application/pdf"}]}],
             "warnings":[]}
            """
        ).discussions.single()

        val anuncio = debate.comoAnuncio(foro, "Redes", "https://m.es/")
        assertEquals(31L, anuncio.id)
        assertEquals(500L, anuncio.fecha)
        assertEquals("https://m.es/mod/forum/discuss.php?d=31", anuncio.url)
        assertFalse("las imágenes incrustadas ocupan megas", "base64" in anuncio.mensaje)
        assertEquals("guion.pdf", anuncio.adjuntos.single().nombre)
        assertEquals(4L, anuncio.idForo)
    }

    @Test
    fun `del html se guarda el texto y los enlaces, y no lo que se ejecuta`() {
        val limpio = htmlGuardable(
            "<p>Hola</p><script>alert(1)</script><style>p{}</style><img src=x onerror=alert(1)>" +
                "<iframe width=\"560\" src=\"https://www.youtube.com/embed/x\"></iframe>"
        )

        assertEquals("<p>Hola</p><p><a href=\"https://www.youtube.com/embed/x\">Ver el vídeo o la página incrustada</a></p>", limpio)
        assertEquals("un párrafo vacío no es contenido", "", htmlGuardable("<p>&nbsp;</p>"))
        assertEquals("", htmlGuardable(null))
        assertTrue(htmlGuardable("<p>" + "a".repeat(20_000) + "</p>", maximo = 500).length <= 501)
    }
}
