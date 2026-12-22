package com.asir.moodleactividades.capturas

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.asir.moodleactividades.R
import com.asir.moodleactividades.data.AjustesAvisos
import com.asir.moodleactividades.data.Aspecto
import com.asir.moodleactividades.data.net.Actualizacion
import com.asir.moodleactividades.domain.Agenda
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.FiltroNotas
import com.asir.moodleactividades.domain.SondeoAsistencia
import com.asir.moodleactividades.ui.acercade.AcercaDeScreen
import com.asir.moodleactividades.ui.actividades.AccionesTareas
import com.asir.moodleactividades.ui.actividades.ActividadesUiState
import com.asir.moodleactividades.ui.actividades.DetalleActividadContenido
import com.asir.moodleactividades.ui.actividades.TareasContenido
import com.asir.moodleactividades.ui.actividades.VistaTareas
import com.asir.moodleactividades.ui.actualizacion.ActualizacionUiState
import com.asir.moodleactividades.ui.asignaturas.AccionesAsignaturas
import com.asir.moodleactividades.ui.asignaturas.AnuncioContenido
import com.asir.moodleactividades.ui.asignaturas.AsignaturasContenido
import com.asir.moodleactividades.ui.asignaturas.ResumenAsignatura
import com.asir.moodleactividades.ui.asignaturas.VistaAsignatura
import com.asir.moodleactividades.ui.asistencia.AsistenciaUiState
import com.asir.moodleactividades.ui.avisos.AccionesAvisos
import com.asir.moodleactividades.ui.avisos.AvisosContenido
import com.asir.moodleactividades.ui.bus.AccionesBus
import com.asir.moodleactividades.ui.bus.BusContenido
import com.asir.moodleactividades.ui.componentes.Aviso
import com.asir.moodleactividades.ui.componentes.BarraProgreso
import com.asir.moodleactividades.ui.componentes.CabeceraPantalla
import com.asir.moodleactividades.ui.componentes.DescargaUi
import com.asir.moodleactividades.ui.componentes.Espacio
import com.asir.moodleactividades.ui.componentes.EstadoDescarga
import com.asir.moodleactividades.ui.componentes.EstadoVacio
import com.asir.moodleactividades.ui.componentes.EtiquetaEstado
import com.asir.moodleactividades.ui.componentes.FranjaResumen
import com.asir.moodleactividades.ui.componentes.IconoTonal
import com.asir.moodleactividades.ui.componentes.Metrica
import com.asir.moodleactividades.ui.componentes.SiglasAsignatura
import com.asir.moodleactividades.ui.componentes.Tarjeta
import com.asir.moodleactividades.ui.componentes.TituloSeccion
import com.asir.moodleactividades.ui.faltas.AccionesFaltas
import com.asir.moodleactividades.ui.faltas.FaltasContenido
import com.asir.moodleactividades.ui.faltas.FaltasUiState
import com.asir.moodleactividades.ui.grupos.AccionesGrupos
import com.asir.moodleactividades.ui.grupos.GruposContenido
import com.asir.moodleactividades.ui.horario.AccionesHorario
import com.asir.moodleactividades.ui.horario.HorarioContenido
import com.asir.moodleactividades.ui.horario.HorarioUiState
import com.asir.moodleactividades.ui.horario.VistaHorario
import com.asir.moodleactividades.ui.inicio.AccionesInicio
import com.asir.moodleactividades.ui.inicio.InicioContenido
import com.asir.moodleactividades.ui.inicio.InicioUiState
import com.asir.moodleactividades.ui.login.AccionesLogin
import com.asir.moodleactividades.ui.login.LoginContenido
import com.asir.moodleactividades.ui.login.LoginUiState
import com.asir.moodleactividades.ui.mas.AccionesMas
import com.asir.moodleactividades.ui.mas.MasContenido
import com.asir.moodleactividades.ui.mas.MasUiState
import com.asir.moodleactividades.ui.navegacion.BarraNavegacion
import com.asir.moodleactividades.ui.navegacion.Seccion
import com.asir.moodleactividades.ui.netacad.AccionesNetacad
import com.asir.moodleactividades.ui.netacad.NetacadContenido
import com.asir.moodleactividades.ui.netacad.NetacadUiState
import com.asir.moodleactividades.ui.notas.AccionesNotas
import com.asir.moodleactividades.ui.notas.DetalleNotaContenido
import com.asir.moodleactividades.ui.notas.NotasContenido
import com.asir.moodleactividades.ui.novedades.NovedadesContenido
import com.asir.moodleactividades.ui.theme.LocalColoresAsignatura
import com.asir.moodleactividades.ui.theme.MoodleActividadesTheme
import com.asir.moodleactividades.ui.theme.Tono
import com.asir.moodleactividades.ui.theme.repartoDeColores
import com.asir.moodleactividades.widget.WidgetEntregas
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Pinta pantallas y componentes a PNG sin emulador, con Robolectric. No comprueba nada: sirve
 * para ver el diseño en CI, que es el único sitio donde se compila la app. Solo se ejecuta
 * con `-Pcapturas=true`; en la batería normal se salta.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CapturasTest {

    @Before
    fun soloSiSePiden() {
        Assume.assumeTrue(System.getProperty("capturas") == "true")
    }

    @Test fun catalogo() = capturar("00-catalogo") { Catalogo() }

    @Test fun catalogoOscuro() = capturar("00-catalogo-oscuro", oscuro = true) { Catalogo() }

    @Test fun inicio() = capturar("01-inicio", alto = 1700) { Inicio() }

    @Test fun inicioOscuro() = capturar("01-inicio-oscuro", oscuro = true, alto = 1700) { Inicio() }

    @Test fun inicioLetraGrande() = capturar("02-inicio-letra-grande", alto = 2100, letra = 1.5f) { Inicio() }

    @Test fun inicioSinNada() = capturar("03-inicio-al-dia") {
        InicioContenido(
            InicioUiState(nombre = "Lucía", hayDatos = true, momento = Muestras.ahora),
            AccionesInicio(), ahora = Muestras.ahora
        )
    }

    @Test fun inicioSinConexion() = capturar("03-inicio-sin-conexion", alto = 1300) {
        InicioContenido(
            Muestras.inicio.copy(
                error = "Tu móvil no tiene conexión a internet.",
                momento = Muestras.ahora - 3 * Muestras.HORA,
                actualizacion = ActualizacionUiState(disponible = Actualizacion("3.1", "", ""))
            ),
            AccionesInicio(), ahora = Muestras.ahora
        )
    }

    @Test fun mas() = capturar("04-mas", alto = 1050) { Mas() }

    @Test fun masOscuro() = capturar("04-mas-oscuro", oscuro = true, alto = 1050) { Mas() }

    @Test fun barra() = capturar("05-barra-letra-grande", alto = 420, letra = 1.5f) {
        Column {
            BarraNavegacion(Seccion.INICIO, mapOf(Seccion.INICIO to 7, Seccion.ASIGNATURAS to 120)) {}
            BarraNavegacion(Seccion.ASIGNATURAS, emptyMap()) {}
        }
    }

    @Test fun tareas() = capturar("10-tareas", alto = 1250) { Tareas() }

    @Test fun tareasOscuro() = capturar("10-tareas-oscuro", oscuro = true, alto = 1250) { Tareas() }

    @Test fun tareasTodas() = capturar("10-tareas-todas", alto = 1700) {
        TareasContenido(Muestras.tareasTodas, AccionesTareas(), ahora = Muestras.ahora)
    }

    @Test fun tareasCalendario() = capturar("11-tareas-calendario", alto = 1300) { TareasEnCalendario() }

    @Test fun tareasCalendarioOscuro() = capturar("11-tareas-calendario-oscuro", oscuro = true, alto = 1300) { TareasEnCalendario() }

    @Test fun tareasError() = capturar("12-tareas-error") {
        TareasContenido(ActividadesUiState(error = "El servidor de Moodle no responde."), AccionesTareas())
    }

    @Test fun asignaturas() = capturar("06-asignaturas", alto = 1250) { Asignaturas() }

    @Test fun asignaturasOscuro() = capturar("06-asignaturas-oscuro", oscuro = true, alto = 1250) { Asignaturas() }

    @Test fun asignaturaAbierta() = capturar("07-asignatura", alto = 1250) {
        AsignaturasContenido(
            Muestras.asignaturaAbierta.copy(desplegados = mapOf(2L to true)),
            Muestras.nombresDeAsignaturas.associateWith { ResumenAsignatura(2, "7,35") },
            AccionesAsignaturas(), ahora = Muestras.ahora
        )
    }

    @Test fun asignaturaAnuncios() = capturar("08-asignatura-anuncios") {
        AsignaturasContenido(
            Muestras.asignaturaAbierta.copy(vista = VistaAsignatura.ANUNCIOS), emptyMap(), AccionesAsignaturas(), ahora = Muestras.ahora
        )
    }

    @Test fun anuncio() = capturar("09-anuncio") {
        Surface(color = MaterialTheme.colorScheme.surface) { AnuncioContenido(Muestras.anuncio) }
    }

    @Test fun detalleCorregida() = capturar("13-detalle-corregida", alto = 1300) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleActividadContenido(
                actividad = Muestras.actividades.first { it.id == 9L },
                descargas = emptyMap(),
                entrega = Muestras.entregaCorregida
            )
        }
    }

    @Test fun detalle() = capturar("13-detalle") {
        // La ficha va en una hoja inferior, que es de color superficie y no de fondo.
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleActividadContenido(
                actividad = Muestras.actividades.first { it.adjuntos.isNotEmpty() },
                descargas = mapOf(
                    "https://moodle.ejemplo.es/a.pdf" to DescargaUi(EstadoDescarga.LISTA, File("enunciado.pdf"))
                )
            )
        }
    }

    @Test fun detalleMarcada() = capturar("14-detalle-marcada") {
        // Un examen pasado sin nada que subir, dado por entregado a mano.
        val examen = Muestras.actividades.first { it.estado == EstadoActividad.NO_ENTREGADA }
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleActividadContenido(
                actividad = examen.copy(estado = EstadoActividad.ENTREGADA, marcadaEntregada = true),
                descargas = emptyMap()
            )
        }
    }

    @Test fun detallePorMarcar() = capturar("14-detalle-por-marcar") {
        val examen = Muestras.actividades.first { it.estado == EstadoActividad.NO_ENTREGADA }
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleActividadContenido(actividad = examen, descargas = emptyMap())
        }
    }

    @Test fun notas() = capturar("20-notas", alto = 1250) { NotasContenido(Muestras.notas, AccionesNotas()) }

    @Test fun notasOscuro() = capturar("20-notas-oscuro", oscuro = true, alto = 1250) {
        NotasContenido(Muestras.notas, AccionesNotas())
    }

    @Test fun notasAsignatura() = capturar("23-notas-asignatura", alto = 1700) {
        NotasContenido(Muestras.notasDeRedes, AccionesNotas())
    }

    @Test fun notasAsignaturaOscuro() = capturar("23-notas-asignatura-oscuro", oscuro = true, alto = 1700) {
        NotasContenido(Muestras.notasDeRedes, AccionesNotas())
    }

    @Test fun notasPorFiltro() = capturar("24-notas-con-nota", alto = 1250) {
        NotasContenido(Muestras.notas.copy(filtro = FiltroNotas.CALIFICADAS), AccionesNotas())
    }

    @Test fun notaDetalle() = capturar("21-nota-detalle") {
        val calificacion = Muestras.cursos.flatMap { it.calificaciones }.first { it.nombre == "Repaso de ACL" }
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleNotaContenido(calificacion, null, Aprobado.evaluar(calificacion), alAbrirEnMoodle = {})
        }
    }

    @Test fun notaDetalleSupuesta() = capturar("22-nota-detalle-supuesta") {
        // Moodle no dice sobre cuánto es: se supone sobre 10 y se ofrece corregirlo.
        val calificacion = Muestras.cursos.flatMap { it.calificaciones }.first { it.nombre.startsWith("Práctica de cuotas") }
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleNotaContenido(calificacion, null, Aprobado.evaluar(calificacion), alAbrirEnMoodle = {})
        }
    }

    @Test fun avisos() = capturar("30-avisos") {
        AvisosContenido(Muestras.avisos, AccionesAvisos(), ahora = Muestras.ahora)
    }

    @Test fun avisosOscuro() = capturar("30-avisos-oscuro", oscuro = true) {
        AvisosContenido(Muestras.avisos, AccionesAvisos(), ahora = Muestras.ahora)
    }

    @Test fun movimientos() = capturar("31-movimientos", alto = 1400) {
        AvisosContenido(Muestras.movimientos, AccionesAvisos(), ahora = Muestras.ahora)
    }

    @Test fun movimientosOscuro() = capturar("31-movimientos-oscuro", oscuro = true, alto = 1400) {
        AvisosContenido(Muestras.movimientos, AccionesAvisos(), ahora = Muestras.ahora)
    }

    @Test fun faltas() = capturar("25-faltas", alto = 1100) { FaltasContenido(Muestras.faltas, AccionesFaltas()) }

    @Test fun faltasOscuro() = capturar("25-faltas-oscuro", oscuro = true, alto = 1100) {
        FaltasContenido(Muestras.faltas.copy(necesitaAcceso = true), AccionesFaltas())
    }

    @Test fun faltasVacio() = capturar("26-faltas-vacio") { FaltasContenido(FaltasUiState(), AccionesFaltas()) }

    @Test fun netacad() = capturar("15-netacad") { NetacadContenido(Muestras.netacad, AccionesNetacad()) }

    @Test fun netacadOscuro() = capturar("15-netacad-oscuro", oscuro = true) {
        NetacadContenido(Muestras.netacad.copy(necesitaAcceso = true), AccionesNetacad())
    }

    @Test fun netacadVacio() = capturar("16-netacad-vacio") { NetacadContenido(NetacadUiState(), AccionesNetacad()) }

    @Test fun grupos() = capturar("70-grupos") { GruposContenido(Muestras.gruposLista, AccionesGrupos()) }

    @Test fun grupoChat() = capturar("71-grupo-chat") { GruposContenido(Muestras.grupoChat, AccionesGrupos()) }

    @Test fun grupoChatOscuro() = capturar("71-grupo-chat-oscuro", oscuro = true) {
        GruposContenido(Muestras.grupoChat, AccionesGrupos())
    }

    @Test fun grupoExamenes() = capturar("72-grupo-examenes", alto = 1200) {
        GruposContenido(Muestras.grupoExamenes, AccionesGrupos())
    }

    @Test fun login() = capturar("60-login", alto = 1000) {
        LoginContenido(LoginUiState(url = "https://educacionadistancia.juntadeandalucia.es/centros/micentro"), AccionesLogin())
    }

    @Test fun loginOscuro() = capturar("60-login-oscuro", oscuro = true, alto = 1000) {
        LoginContenido(
            LoginUiState(url = "moodle.ejemplo.es", error = "No se ha podido contactar con ese servidor."),
            AccionesLogin()
        )
    }

    @Test fun horarioVacio() =capturar("50-horario-vacio") {
        HorarioContenido(HorarioUiState(), VistaHorario.CLASES, {}, AccionesHorario()) {}
    }

    @Test fun bus() = capturar("51-bus", alto = 1100) {
        HorarioContenido(HorarioUiState(), VistaHorario.BUS, {}, AccionesHorario()) {
            BusContenido(Muestras.bus, HorarioUiState(), AccionesBus())
        }
    }

    @Test fun busOscuro() = capturar("51-bus-oscuro", oscuro = true, alto = 1100) {
        HorarioContenido(HorarioUiState(), VistaHorario.BUS, {}, AccionesHorario()) {
            BusContenido(Muestras.bus, HorarioUiState(), AccionesBus())
        }
    }

    @Test fun siglas() = capturar("00-siglas", alto = 420, letra = 1.5f) {
        Column(modifier = Modifier.padding(Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.m)) {
            listOf(48, 44, 40, 32).forEach { tamano ->
                Row(horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
                    listOf(
                        "Administración de Sistemas Gestores de Bases de Datos", "Lenguajes de Marcas y Sistemas de Gestión de Información",
                        "Gestión de Bases de Datos", "Fundamentos de Hardware", "Inglés"
                    ).forEach { SiglasAsignatura(it, tamano = tamano.dp) }
                }
            }
        }
    }

    @Test fun widget() = capturar("80-widget", alto = 640) { Widgets() }

    @Test fun widgetOscuro() {
        RuntimeEnvironment.setQualifiers("+night")
        capturar("80-widget-oscuro", oscuro = true, alto = 640) { Widgets() }
    }

    @Test fun novedades() = capturar("41-novedades", alto = 760) { Novedades() }

    @Test fun novedadesLetraGrande() = capturar("41-novedades-letra-grande", alto = 1100, letra = 1.5f) { Novedades() }

    @Test fun ajustes() = capturar("40-ajustes", alto = 2300) { Ajustes() }

    @Test fun ajustesOscuro() = capturar("40-ajustes-oscuro", oscuro = true, alto = 2300) { Ajustes() }

    @Test fun detalleOscuro() = capturar("13-detalle-oscuro", oscuro = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            DetalleActividadContenido(
                actividad = Muestras.actividades.first { it.adjuntos.isNotEmpty() },
                descargas = emptyMap()
            )
        }
    }
}

/**
 * Pinta [contenido] con el tema de la app en `build/capturas/<nombre>.png`. Con [alto] la
 * pantalla se alarga para que quepa entera una que se desplaza; con [letra], como la ve quien
 * tiene puesta la letra grande del sistema.
 */
fun capturar(nombre: String, oscuro: Boolean = false, alto: Int? = null, letra: Float? = null, contenido: @Composable () -> Unit) {
    if (alto != null) RuntimeEnvironment.setQualifiers("+h${alto}dp")
    if (letra != null) RuntimeEnvironment.setFontScale(letra)
    captureRoboImage("build/capturas/$nombre.png") {
        MoodleActividadesTheme(oscuro = oscuro) {
            CompositionLocalProvider(LocalColoresAsignatura provides repartoDeColores(Muestras.nombresDeAsignaturas)) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    contenido()
                }
            }
        }
    }
}

@Composable
private fun Inicio() = InicioContenido(Muestras.inicio, AccionesInicio(), ahora = Muestras.ahora)

@Composable
private fun Mas() = MasContenido(
    MasUiState("Lucía Fernández García", "IES de Ejemplo · Moodle Centros", "3.0", sinLeer = 4, sitio = "https://moodle.ejemplo.es/"),
    AccionesMas()
)

@Composable
private fun Tareas() = TareasContenido(Muestras.tareas, AccionesTareas(), examenes = Muestras.examenes, ahora = Muestras.ahora)

@Composable
private fun TareasEnCalendario() = TareasContenido(
    Muestras.tareas.copy(vista = VistaTareas.CALENDARIO), AccionesTareas(), examenes = Muestras.examenes, ahora = Muestras.ahora
)

@Composable
private fun Asignaturas() = AsignaturasContenido(
    Muestras.asignaturas,
    mapOf(
        "Planificación y Administración de Redes" to ResumenAsignatura(2, "7,35"),
        "Administración de Sistemas Operativos" to ResumenAsignatura(1, null),
        "Gestión de Bases de Datos" to ResumenAsignatura(0, "6,10")
    ),
    AccionesAsignaturas(), ahora = Muestras.ahora
)

/** El widget con datos, sin nada y tal como sale en la lista de widgets del móvil. */
@Composable
private fun Widgets() {
    val citas = Agenda.citas(Muestras.actividades, Muestras.examenes, Muestras.ahora)
    val reparto = repartoDeColores(Muestras.nombresDeAsignaturas)
    Column(modifier = Modifier.padding(Espacio.l), verticalArrangement = Arrangement.spacedBy(Espacio.l)) {
        AndroidView(
            factory = { WidgetEntregas.vista(it, citas, reparto, filas = 4, ahora = Muestras.ahora).apply(it, FrameLayout(it)) },
            modifier = Modifier.fillMaxWidth().height(244.dp)
        )
        AndroidView(
            factory = { WidgetEntregas.vista(it, emptyList(), reparto, filas = 2, ahora = Muestras.ahora).apply(it, FrameLayout(it)) },
            modifier = Modifier.width(220.dp).height(90.dp)
        )
        AndroidView(
            factory = { LayoutInflater.from(it).inflate(R.layout.widget_muestra, FrameLayout(it), false) },
            modifier = Modifier.width(280.dp).height(140.dp)
        )
    }
}

@Composable
private fun Novedades() = Surface(color = MaterialTheme.colorScheme.surface) { NovedadesContenido(alPonerWidget = {}, alCerrar = {}) }

@Composable
private fun Ajustes() {
    AcercaDeScreen(
        ajustes = AjustesAvisos(),
        puedeNotificar = false,
        alCambiarAjustes = {},
        aspecto = Aspecto(),
        alCambiarAspecto = {},
        alPonerWidget = {},
        asistencia = AsistenciaUiState(
            sondeo = SondeoAsistencia("moodle.ejemplo.es", "4.1.9", 412, emptyList())
        ),
        alComprobarAsistencia = {},
        alVerFaltasSeneca = {},
        alVolver = {}
    )
}

@Composable
private fun Catalogo() {
    Column {
        CabeceraPantalla(titulo = "Catálogo", subtitulo = "Componentes del rediseño") {
            IconButton(onClick = {}) { Icon(Icons.Default.Refresh, contentDescription = null) }
        }
        Column(
            modifier = Modifier.padding(horizontal = Espacio.lateral),
            verticalArrangement = Arrangement.spacedBy(Espacio.m)
        ) {
            FranjaResumen(
                listOf(
                    Metrica("4", "Pendientes", Tono.AVISO),
                    Metrica("12", "Entregadas", Tono.EXITO),
                    Metrica("1", "Sin entregar", Tono.PELIGRO)
                )
            )
            BarraProgreso(0.7f)
            Row(horizontalArrangement = Arrangement.spacedBy(Espacio.s)) {
                FilterChip(selected = true, onClick = {}, label = { Text("Todas") })
                FilterChip(selected = false, onClick = {}, label = { Text("Pendientes") })
            }
            Aviso(
                texto = "Sin conexión. Lo que ves es de la última consulta.",
                tono = Tono.AVISO,
                accion = "Reintentar",
                alPulsarAccion = {}
            )
            TituloSeccion("Próximos 7 días", extra = "2")
            Tarjeta(alPulsar = {}) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconoTonal(Icons.AutoMirrored.Filled.Assignment, Tono.AVISO)
                    Column(modifier = Modifier.padding(start = Espacio.m).weight(1f)) {
                        Text("Práctica 3: VLAN y enrutamiento", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Planificación y Administración de Redes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.padding(top = Espacio.s),
                            horizontalArrangement = Arrangement.spacedBy(Espacio.s)
                        ) {
                            EtiquetaEstado("Pendiente", Tono.AVISO)
                            EtiquetaEstado("Vence mañana", Tono.NEUTRO, conPunto = false)
                        }
                    }
                }
            }
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconoTonal(Icons.Default.Quiz, Tono.EXITO)
                    Column(modifier = Modifier.padding(start = Espacio.m).weight(1f)) {
                        Text("Cuestionario tema 2", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.padding(top = Espacio.s),
                            horizontalArrangement = Arrangement.spacedBy(Espacio.s)
                        ) {
                            EtiquetaEstado("Entregada", Tono.EXITO)
                            EtiquetaEstado("Nota 8,5", Tono.INFO, conPunto = false)
                        }
                    }
                }
            }
            EstadoVacio(
                icono = Icons.AutoMirrored.Filled.Assignment,
                titulo = "Nada pendiente",
                detalle = "No hay ninguna actividad en tu Moodle ahora mismo."
            )
        }
    }
}
