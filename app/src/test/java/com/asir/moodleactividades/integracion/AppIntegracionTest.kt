package com.asir.moodleactividades.integracion

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.asir.moodleactividades.AppActividades
import com.asir.moodleactividades.MainActivity
import com.asir.moodleactividades.data.ActividadesRepository
import com.asir.moodleactividades.data.AjustesNotas
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.CacheActividades
import com.asir.moodleactividades.data.CacheCalificaciones
import com.asir.moodleactividades.data.RegistroMovimientos
import com.asir.moodleactividades.data.Sesion
import com.asir.moodleactividades.data.SesionStore
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.domain.de
import com.asir.moodleactividades.notificaciones.AvisadorMovimientos
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.security.MessageDigest
import java.util.Base64

/**
 * La app entera contra un Moodle de mentira: se abre, carga, se navega por ella y se comprueba
 * lo que enseña y lo que avisa. Como las capturas, solo se ejecuta con `-Pcapturas=true`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AppIntegracionTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val ahora = System.currentTimeMillis() / 1000
    private val app: AppActividades = ApplicationProvider.getApplicationContext()
    private lateinit var moodle: MoodleDeMentira

    @Before
    fun entrar() {
        Assume.assumeTrue(System.getProperty("capturas") == "true")
        moodle = MoodleDeMentira(ahora)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        // En el móvil lo arranca androidx.startup; aquí no pasa.
        if (!WorkManager.isInitialized()) WorkManager.initialize(app, Configuration.Builder().build())
        SesionStore(app).guardar(Sesion(moodle.url, "token", "lucia", "LUCÍA FERNÁNDEZ GARCÍA", "IES de Prueba", idUsuario = 5))
    }

    @After
    fun parar() {
        if (::moodle.isInitialized) moodle.parar()
    }

    // ---------------------------------------------------------------------- datos

    @Test
    fun `las tareas llegan con su estado, su plazo de verdad y en pocas peticiones`() = runBlocking {
        val actividades = app.dependencias.repositorio.cargarActividades().associateBy { it.nombre }

        val vlan = actividades.getValue("Práctica 3: VLAN")
        assertEquals(EstadoActividad.PENDIENTE, vlan.estado)
        assertEquals("el plazo es el de la prórroga", ahora + 5 * 86_400, vlan.fechaLimite)
        assertEquals(104L, vlan.cmid)
        val acl = actividades.getValue("Práctica 4: ACL")
        assertEquals(EstadoActividad.NO_ENTREGADA, acl.estado)
        assertEquals("aún se admite con retraso", ahora + 4 * 86_400, acl.cierre)
        val consultas = actividades.getValue("Consultas GROUP BY")
        assertEquals("8,50", consultas.nota)
        assertEquals("Gestión de Bases de Datos & SQL", consultas.curso)
        assertEquals(1800L, actividades.getValue("Cuestionario de repaso").duracion)
        assertTrue("agrupadas: ${moodle.peticiones}", moodle.peticiones.size < moodle.pedidas.size)

        val entrega = app.dependencias.repositorio.detalleDeEntrega(303)
        assertEquals("consultas.sql", entrega.ficheros.single().nombre)
        assertTrue("subconsultas" in entrega.comentario)
    }

    @Test
    fun `lo que cambia en una asignatura se apunta y se avisa una sola vez`() = runBlocking {
        val contenidos = app.dependencias.contenidos
        contenidos.cargar(ahora - 3600)
        val primera = contenidos.guardado()
        assertEquals(3, primera.asignaturas.size)
        assertEquals("la terminada no se lee", setOf(11L, 12L), primera.contenidos.keys)
        assertTrue("la primera lectura no trae novedades", RegistroMovimientos(app).leer().isEmpty())

        moodle.materialNuevo = true
        moodle.anuncioNuevo = true
        contenidos.cargar(ahora)
        contenidos.cargar(ahora + 60)

        val movimientos = RegistroMovimientos(app).leer()
        assertEquals(setOf(TipoMovimiento.MATERIAL_NUEVO, TipoMovimiento.ANUNCIO), movimientos.map { it.tipo }.toSet())
        assertEquals(2, movimientos.size)
        val canales = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .allNotifications.map { it.channelId }.toSet()
        assertTrue("avisos en $canales", canales.containsAll(setOf("anuncios", "material")))
        assertEquals(ahora, AlmacenContenidos(app).contenido(11)!!.recursos.first { it.id == 106L }.novedad)
    }

    @Test
    fun `si el centro no agrupa peticiones sale todo igual`() = runBlocking {
        moodle.sinLotes = true
        app.dependencias.contenidos.cargar(ahora)

        assertEquals(setOf(11L, 12L), app.dependencias.contenidos.guardado().contenidos.keys)
        assertEquals("Bienvenida", app.dependencias.contenidos.guardado().anuncios!!.anuncios.single().titulo)
    }

    @Test
    fun `lo que llega despues de cerrar sesion no se guarda`() = runBlocking {
        val dependencias = app.dependencias
        moodle.alPedir = { if (it == "mod_quiz_get_quizzes_by_courses") dependencias.cerrarSesion() }
        assertTrue(runCatching { dependencias.repositorio.cargarActividades() }.isFailure)
        assertNull(dependencias.repositorio.instantaneaGuardada())

        entrar()
        moodle.alPedir = { if (it == "core_course_get_contents") dependencias.cerrarSesion() }
        assertTrue(runCatching { dependencias.contenidos.cargar(ahora) }.isFailure)
        assertTrue(dependencias.contenidos.guardado().contenidos.isEmpty())
    }

    @Test
    fun `al caducar la sesion se conserva lo guardado, pero solo para el mismo alumno`() = runBlocking {
        val dependencias = app.dependencias
        dependencias.repositorio.cargarActividades()
        dependencias.contenidos.cargar(ahora)

        dependencias.sesionCaducada()
        entrarPorElNavegador("token2")
        assertNotNull("es la misma alumna", dependencias.repositorio.instantaneaGuardada())

        dependencias.sesionCaducada()
        moodle.idAlumno = 6
        entrarPorElNavegador("token3")
        assertNull("es otra persona", dependencias.repositorio.instantaneaGuardada())
        assertTrue(dependencias.contenidos.guardado().asignaturas.isEmpty())
        assertEquals(6L, SesionStore(app).leer()!!.idUsuario)
    }

    /** Las copias tal como las dejaba la 2.11: sin los campos nuevos y con el «&amp;» de Moodle. */
    @Test
    fun `al llegar desde la 2_11 solo se avisa de lo que ha cambiado de verdad`() = runBlocking {
        val dia = 86_400L
        val redes = "Planificación y Administración de Redes"
        val bases = "Gestión de Bases de Datos &amp; SQL"
        val tarea = { id: Int, cmid: Int, nombre: String, curso: String, plazo: Long, mas: String ->
            """{"id":$id,"nombre":"$nombre","curso":"$curso","tipo":"TAREA","fechaLimite":$plazo,
                "url":"${moodle.url}mod/assign/view.php?id=$cmid","notaMaxima":10.0,$mas}"""
        }
        val nota = { nombre: String, curso: String, valor: String, tipo: String, url: String ->
            """{"curso":"$curso","nombre":"$nombre","nota":"$valor","porcentaje":"","notaMaxima":10.0,"esTotalDelCurso":false,"tipo":"$tipo"$url}"""
        }
        preferencias("cache_actividades", "instantanea", """
            {"actividades":[
                ${tarea(301, 104, "Práctica 3: VLAN", redes, ahora + 3 * dia, """"estado":"PENDIENTE","calificada":false""")},
                ${tarea(302, 105, "Práctica 4: ACL", redes, ahora - dia, """"estado":"NO_ENTREGADA","calificada":false""")},
                ${tarea(303, 205, "Consultas GROUP BY", bases, ahora - 10 * dia, """"estado":"ENTREGADA","calificada":true,"nota":"8,50"""")},
                {"id":401,"nombre":"Cuestionario de repaso","curso":"$redes","tipo":"CUESTIONARIO","fechaLimite":${ahora + 6 * 3600},
                 "estado":"PENDIENTE","calificada":false,"url":"${moodle.url}mod/quiz/view.php?id=107","notaMaxima":10.0}],
             "momento":${ahora - 3600},"asignaturas":["$redes","$bases"],"cuestionarios":true}""")
        preferencias("cache_calificaciones", "instantanea", """
            {"cursos":[
                {"curso":"$redes","total":null,"delLibro":true,"calificaciones":[
                    ${nota("Práctica 4: ACL", redes, "", "TAREA", ""","url":"${moodle.url}mod/assign/view.php?id=105"""")}]},
                {"curso":"$bases","total":null,"delLibro":true,"calificaciones":[${nota("Examen oral", bases, "4,00", "OTRA", "")}]}],
             "momento":${ahora - 3600},"formato":1}""")
        preferencias("ajustes_notas", "ajustes", """{"$bases|Examen oral":{"aprobada":true}}""")
        val dependencias = app.dependencias
        assertEquals(4, dependencias.repositorio.instantaneaGuardada()!!.actividades.size)
        assertEquals(2, dependencias.repositorio.notasGuardadas()!!.cursos.size)

        dependencias.repositorio.cargarActividades(ahora)
        val notas = dependencias.repositorio.cargarCalificaciones()
        dependencias.contenidos.cargar(ahora)
        assertEquals(emptyList<Movimiento>(), RegistroMovimientos(app).leer())
        val oral = notas.flatMap { it.calificaciones }.single { it.nombre == "Examen oral" }
        assertEquals("lo corregido a mano sigue", true, AjustesNotas(app).leer().de(oral)?.aprobada)

        moodle.notaDeAcl = "7,00"
        // Otro repositorio, como el del trabajo de fondo: el de la pantalla acaba de leer el libro.
        ActividadesRepository(SesionStore(app), CacheActividades(app), CacheCalificaciones(app), AvisadorMovimientos(app))
            .cargarCalificaciones()
        val nuevos = RegistroMovimientos(app).leer()
        assertEquals("$nuevos", listOf("7,00"), nuevos.map { it.notaDespues })
    }

    private fun preferencias(fichero: String, clave: String, json: String) {
        app.getSharedPreferences(fichero, Context.MODE_PRIVATE).edit().putString(clave, json).commit()
    }

    /** La vuelta del acceso con iDEA: el token, firmado como lo firma Moodle. */
    private suspend fun entrarPorElNavegador(token: String) {
        SesionStore(app).guardarSsoPendiente(moodle.url, "123")
        val firma = MessageDigest.getInstance("MD5").digest((moodle.url + "123").toByteArray()).joinToString("") { "%02x".format(it) }
        val carga = Base64.getEncoder().encodeToString("$firma:::$token".toByteArray())
        app.dependencias.repositorio.completarSso("moodlemobile://token=$carga")
    }

    // ---------------------------------------------------------------------- pantallas

    private fun esperar(texto: String) = try {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(texto, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (e: ComposeTimeoutException) {
        foto("fallo")
        throw AssertionError("No sale «$texto». En pantalla: " + textosEnPantalla(), e)
    }

    private fun textosEnPantalla() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.joinToString(" | ") { it.text }

    private fun pestana(nombre: String) {
        compose.onNode(hasText(nombre) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.waitForIdle()
    }

    private fun foto(nombre: String) = captureScreenRoboImage("build/capturas/integracion-$nombre.png")

    @Test
    fun `se recorre la app entera sin que nada se caiga`() {
        moodle.conSubseccion = true
        // Una lectura de ayer, para que lo de hoy salga como nuevo.
        runBlocking { app.dependencias.contenidos.cargar(ahora - 86_400) }
        moodle.materialNuevo = true
        moodle.anuncioNuevo = true
        ActivityScenario.launch(MainActivity::class.java).use {
            esperar("Lucía")
            esperar("Cuestionario de repaso")
            esperar("Fuera de plazo")
            foto("1-inicio")

            pestana("Tareas")
            esperar("Práctica 4: ACL")
            compose.onNodeWithText("Práctica 3: VLAN").performClick()
            esperar("Entregar en Moodle")
            foto("2-ficha")
            compose.onNodeWithText("Marcar como entregada").performScrollTo().performClick()
            esperar("Quitar marca")
            atras(it)

            pestana("Asignaturas")
            esperar("Tablón de anuncios")
            foto("3-asignaturas")
            compose.onNodeWithText("Planificación y Administración de Redes").performClick()
            esperar("UD3. VLAN")
            esperar("Apuntes de ACL")
            esperar("VLAN privadas")
            foto("4-asignatura")
            compose.onNodeWithText("Examen de la UD3").performClick()
            esperar("Disponible desde enero")
            atras(it)
            atras(it)
            esperar("Tus asignaturas")

            pestana("Notas")
            esperar("Examen oral")
            compose.onAllNodesWithText("Gestión de Bases de Datos & SQL").onFirst().performScrollTo().performClick()
            esperar("Total en Moodle")
            foto("5-notas")
            compose.onNodeWithText("Para terminar con un").performScrollTo()
            compose.onNodeWithText("9").performClick()
            esperar("No llega")
            atras(it)

            pestana("Más")
            compose.onNodeWithText("Ajustes").performClick()
            esperar("Colores del móvil")
            compose.onNodeWithText("Oscuro").performClick()
            compose.waitForIdle()
            foto("6-ajustes-oscuro")
            atras(it)
            esperar("Cerrar sesión")
            compose.onNodeWithText("Avisos y movimientos").performClick()
            esperar("Movimientos")
            foto("7-avisos")
        }
    }

    @Test
    fun `tocar el aviso de un anuncio lo abre`() {
        moodle.anuncioNuevo = true
        val intent = Intent(app, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SECCION, "ASIGNATURAS")
            .putExtra(MainActivity.EXTRA_CLAVE, "11/501")
        ActivityScenario.launch<MainActivity>(intent).use {
            esperar("Abrir en Moodle")
            compose.onAllNodesWithText("Cambio de fecha del examen").onFirst()
            foto("8-anuncio")
        }
    }

    @Test
    fun `de dos notas que se llaman igual se abre la que dice el aviso`() {
        moodle.notasRepetidas = true
        val intent = Intent(app, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SECCION, "NOTAS")
            .putExtra(MainActivity.EXTRA_CLAVE, "${moodle.url}mod/quiz/view.php?id=299")
        ActivityScenario.launch<MainActivity>(intent).use {
            esperar("Según Moodle es sobre 7")
            foto("9-nota")
            atras(it)
            pestana("Inicio")
            esperar("Últimas notas")
            compose.onNodeWithText("Últimas notas", ignoreCase = true).performScrollTo()
            foto("10-inicio-notas")
        }
    }

    @Test
    fun `al actualizar desde una version anterior se cuentan las novedades una vez`() {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).apply {
            firstInstallTime = 1_000
            lastUpdateTime = 2_000
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            esperar("Novedades de la 3.0")
            foto("11-novedades")
            compose.onNodeWithText("Entendido").performScrollTo().performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Novedades de la 3.0").fetchSemanticsNodes().isEmpty() }
        }
        assertFalse(app.dependencias.novedades.pendientes())
    }

    @Test
    fun `el informe del Moodle no dice nombres`() = runBlocking {
        val informe = com.asir.moodleactividades.data.InformadorMoodle(SesionStore(app)).generar("3.0")

        assertTrue(informe, "Asignatura 1: 2 temas, 4 elementos" in informe)
        assertTrue(informe, "Libro 2: 3 filas" in informe)
        listOf("Luc", "Marta", "VLAN", "Redes", "8,50", "127.0.0.1").forEach { assertTrue("«$it» en:\n$informe", it !in informe) }
    }

    private fun atras(escenario: ActivityScenario<MainActivity>) {
        // Con una hoja abierta, el «atrás» es de su propia ventana.
        val hoja = compose.onAllNodes(hasContentDescription("Drag handle") or hasContentDescription("Controlador de arrastre"))
        if (hoja.fetchSemanticsNodes().isNotEmpty()) {
            androidx.test.espresso.Espresso.pressBack()
        } else {
            escenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        compose.waitForIdle()
    }
}
