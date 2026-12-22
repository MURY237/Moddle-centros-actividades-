package com.asir.moodleactividades

import android.app.Application
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.asir.moodleactividades.data.ActividadesRepository
import com.asir.moodleactividades.data.AjustesNotas
import com.asir.moodleactividades.data.AlmacenBus
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.AlmacenFaltas
import com.asir.moodleactividades.data.AlmacenDiasCompletos
import com.asir.moodleactividades.data.AlmacenHorario
import com.asir.moodleactividades.data.AlmacenNetacad
import com.asir.moodleactividades.data.CacheActividades
import com.asir.moodleactividades.data.CacheCalificaciones
import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.CredencialesCifradas
import com.asir.moodleactividades.data.DescargaAdjuntos
import com.asir.moodleactividades.data.EntregasManuales
import com.asir.moodleactividades.data.HistorialAvisos
import com.asir.moodleactividades.data.InformadorMoodle
import com.asir.moodleactividades.data.NovedadesVistas
import com.asir.moodleactividades.data.PreferenciasAspecto
import com.asir.moodleactividades.data.PreferenciasAvisos
import com.asir.moodleactividades.data.RegistroMovimientos
import com.asir.moodleactividades.data.RepositorioContenidos
import com.asir.moodleactividades.data.SesionNetacad
import com.asir.moodleactividades.data.SesionSeneca
import com.asir.moodleactividades.data.SesionStore
import com.asir.moodleactividades.data.grupos.AlmacenExamenes
import com.asir.moodleactividades.data.grupos.ClienteSupabase
import com.asir.moodleactividades.data.grupos.ConfigSupabase
import com.asir.moodleactividades.data.grupos.GuardaSesionPrefs
import com.asir.moodleactividades.data.grupos.RepositorioExamenes
import com.asir.moodleactividades.data.grupos.RepositorioGrupos
import com.asir.moodleactividades.data.grupos.VistosGrupos
import com.asir.moodleactividades.notificaciones.AvisadorMovimientos
import com.asir.moodleactividades.notificaciones.AvisosEnviados
import com.asir.moodleactividades.notificaciones.Empuje
import com.asir.moodleactividades.notificaciones.Recordatorios
import com.asir.moodleactividades.notificaciones.RecordatoriosWorker
import com.asir.moodleactividades.ui.actividades.ActividadesViewModel
import com.asir.moodleactividades.ui.ajustes.AjustesViewModel
import com.asir.moodleactividades.ui.ajustes.InformeViewModel
import com.asir.moodleactividades.ui.asignaturas.AsignaturasViewModel
import com.asir.moodleactividades.ui.asistencia.AsistenciaViewModel
import com.asir.moodleactividades.ui.avisos.AvisosViewModel
import com.asir.moodleactividades.ui.bus.BusViewModel
import com.asir.moodleactividades.ui.faltas.FaltasViewModel
import com.asir.moodleactividades.ui.grupos.GruposViewModel
import com.asir.moodleactividades.ui.horario.HorarioViewModel
import com.asir.moodleactividades.ui.inicio.InicioViewModel
import com.asir.moodleactividades.ui.login.LoginViewModel
import com.asir.moodleactividades.ui.netacad.NetacadViewModel
import com.asir.moodleactividades.ui.notas.NotasViewModel
import com.asir.moodleactividades.widget.WidgetEntregas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** La aplicación solo existe para guardar las dependencias durante toda su vida. */
class AppActividades : Application() {
    val dependencias: Dependencias by lazy { Dependencias(this) }

    override fun onCreate() {
        super.onCreate()
        // Aquí y no en la pantalla: tras actualizar, el trabajo de fondo puede tener algo que
        // avisar antes de que nadie abra la app, y sin su canal Android descarta el aviso.
        Recordatorios.crearCanales(this)
        Empuje.iniciar(this)
        // Todo lo que cambia lo que hay por hacer pasa por aquí, también desde el trabajo de
        // fondo, que corre en este mismo proceso.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            merge(CacheActividades.guardadas.drop(1), EntregasManuales.cambios.drop(1), AlmacenExamenes.cambios.drop(1))
                .collect { runCatching { WidgetEntregas.refrescar(this@AppActividades) } }
        }
    }
}

/**
 * Todo lo que la app necesita, construido en un solo sitio y una sola vez. Antes cada pantalla
 * montaba sus piezas dentro de MainActivity; ahora las pantallas piden su ViewModel y aquí se
 * decide con qué se construye.
 */
class Dependencias(contexto: Context) {

    private val app = contexto.applicationContext

    /** Cada carga apunta y avisa de lo que ha cambiado, también la que se hace en pantalla. */
    val repositorio by lazy {
        ActividadesRepository(
            SesionStore(app),
            CacheActividades(app),
            CacheCalificaciones(app),
            AvisadorMovimientos(app),
            alCambiarDeAlumno = { cerrarSesion() }
        )
    }
    private val almacenContenidos by lazy { AlmacenContenidos(app) }

    /** Temas, materiales y anuncios de las asignaturas. */
    val contenidos by lazy { RepositorioContenidos(SesionStore(app), almacenContenidos, AvisadorMovimientos(app)) }
    val conectividad by lazy { Conectividad(app) }
    val aspecto by lazy { PreferenciasAspecto(app) }
    val novedades by lazy { NovedadesVistas(app) }
    val historial by lazy { HistorialAvisos(app) }
    val movimientos by lazy { RegistroMovimientos(app) }
    val sesionSeneca by lazy { SesionSeneca(app) }
    val sesionNetacad by lazy { SesionNetacad(app) }

    /** Null si la app se compiló sin servidor de grupos: la pantalla lo explica. */
    val repositorioGrupos: RepositorioGrupos? by lazy {
        val config = ConfigSupabase(
            app.getString(R.string.config_supabase_url),
            app.getString(R.string.config_supabase_clave)
        )
        if (config.configurado) RepositorioGrupos(ClienteSupabase(config, GuardaSesionPrefs(app))) else null
    }

    /** Este móvil ya tiene identidad en los grupos: si no, no está en ninguno. */
    fun hayIdentidadGrupos(): Boolean = GuardaSesionPrefs(app).leer() != null

    private val almacenExamenes by lazy { AlmacenExamenes(app) }

    /** Los exámenes de los grupos, para Inicio, el calendario y el widget. */
    val examenes by lazy { RepositorioExamenes(repositorioGrupos, almacenExamenes, ::hayIdentidadGrupos) }

    // ------------------------------------------------------------------ ViewModels

    fun login() = LoginViewModel(repositorio)
    fun actividades() = ActividadesViewModel(
        repositorio,
        conectividad,
        DescargaAdjuntos(app, repositorio),
        EntregasManuales(app)
    )
    fun notas() = NotasViewModel(repositorio, conectividad, AjustesNotas(app))
    fun asignaturas() = AsignaturasViewModel(contenidos, conectividad, DescargaAdjuntos(app, repositorio))
    fun asistencia() = AsistenciaViewModel(repositorio)
    fun avisos() = AvisosViewModel(historial, movimientos)
    fun ajustes() = AjustesViewModel(PreferenciasAvisos(app))
    fun informe() = InformeViewModel(InformadorMoodle(SesionStore(app)), conectividad)
    fun faltas() = FaltasViewModel(
        AlmacenFaltas(app),
        sesionSeneca,
        historial,
        CredencialesCifradas(app, CredencialesCifradas.SENECA),
        AlmacenDiasCompletos(app)
    )
    fun netacad() = NetacadViewModel(
        AlmacenNetacad(app),
        sesionNetacad,
        historial,
        CredencialesCifradas(app, CredencialesCifradas.NETACAD)
    )
    fun grupos() = GruposViewModel(repositorioGrupos, VistosGrupos(app), almacenExamenes) {
        Empuje.registrar(app, this)
    }
    fun inicio() = InicioViewModel(examenes)
    fun horario() = HorarioViewModel(AlmacenHorario(app))

    /** El papel de la parada va en otro almacén: es un documento distinto del horario de clase. */
    fun documentoBus() = HorarioViewModel(AlmacenHorario(app, "horario_bus"))
    fun bus() = BusViewModel(AlmacenBus(app))

    // ------------------------------------------------------------------ salir

    /**
     * El alumno cierra sesión: se borra todo lo de su cuenta de Moodle —token, copias,
     * adjuntos, lo que haya corregido de sus notas o marcado como entregado— y también el
     * historial de avisos, los movimientos y las notificaciones que haya en la barra, que
     * hablan de sus notas y entregas. Antes quien entrase después las veía.
     *
     * Séneca, NetAcad y los grupos son cuentas aparte y se desconectan desde su pantalla.
     */
    fun cerrarSesion() {
        RecordatoriosWorker.cancelar(app)
        repositorio.cerrarSesion()
        DescargaAdjuntos(app, repositorio).borrarTodo()
        AjustesNotas(app).borrar()
        EntregasManuales(app).borrar()
        historial.borrar()
        movimientos.borrar()
        almacenContenidos.borrar()
        AvisosEnviados(app).borrarTodo()
        runCatching { NotificationManagerCompat.from(app).cancelAll() }
        // El widget también enseñaba sus tareas.
        runCatching { WidgetEntregas.refrescar(app) }
    }

    /**
     * Moodle ha dado el token por caducado: se olvida el token y se paran las comprobaciones
     * de fondo, que sin él solo fallarían. Las copias de tareas y notas se conservan.
     */
    fun sesionCaducada() {
        RecordatoriosWorker.cancelar(app)
        repositorio.caducarSesion()
        // Ya está en la pantalla de acceso: el aviso de que hay que volver a entrar sobra.
        Recordatorios.quitarAvisoDeSesion(app)
    }
}

/** Una fábrica de ViewModel a partir de una función: evita una clase por pantalla. */
fun fabrica(crear: () -> ViewModel) = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = crear() as T
}
