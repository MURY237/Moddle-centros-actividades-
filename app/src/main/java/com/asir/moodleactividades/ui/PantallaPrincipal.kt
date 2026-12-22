package com.asir.moodleactividades.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asir.moodleactividades.BuildConfig
import com.asir.moodleactividades.Dependencias
import com.asir.moodleactividades.domain.Clasificador
import com.asir.moodleactividades.domain.ClaveAsignatura
import com.asir.moodleactividades.domain.FiltroEstado
import com.asir.moodleactividades.domain.ListaTareas
import com.asir.moodleactividades.domain.LugarMovimiento
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.fabrica
import com.asir.moodleactividades.notificaciones.Empuje
import com.asir.moodleactividades.notificaciones.Recordatorios
import com.asir.moodleactividades.notificaciones.RecordatoriosWorker
import com.asir.moodleactividades.ui.acercade.AcercaDeScreen
import com.asir.moodleactividades.ui.actividades.ActividadesScreen
import com.asir.moodleactividades.ui.actividades.ActividadesUiState
import com.asir.moodleactividades.ui.actividades.ActividadesViewModel
import com.asir.moodleactividades.ui.actividades.FichaActividad
import com.asir.moodleactividades.ui.actividades.VistaTareas
import com.asir.moodleactividades.ui.actualizacion.ActualizacionViewModel
import com.asir.moodleactividades.ui.ajustes.AjustesViewModel
import com.asir.moodleactividades.ui.ajustes.InformeViewModel
import com.asir.moodleactividades.ui.asignaturas.AsignaturasScreen
import com.asir.moodleactividades.ui.asignaturas.AsignaturasViewModel
import com.asir.moodleactividades.ui.asignaturas.ResumenAsignatura
import com.asir.moodleactividades.ui.asistencia.AsistenciaViewModel
import com.asir.moodleactividades.ui.avisos.AvisosScreen
import com.asir.moodleactividades.ui.avisos.AvisosViewModel
import com.asir.moodleactividades.ui.bus.BusViewModel
import com.asir.moodleactividades.ui.componentes.DialogoTexto
import com.asir.moodleactividades.ui.faltas.FaltasScreen
import com.asir.moodleactividades.ui.faltas.FaltasViewModel
import com.asir.moodleactividades.ui.grupos.GruposScreen
import com.asir.moodleactividades.ui.grupos.GruposViewModel
import com.asir.moodleactividades.ui.horario.HorarioScreen
import com.asir.moodleactividades.ui.horario.HorarioViewModel
import com.asir.moodleactividades.ui.horario.VistaHorario
import com.asir.moodleactividades.ui.inicio.AccionesInicio
import com.asir.moodleactividades.ui.inicio.InicioContenido
import com.asir.moodleactividades.ui.inicio.InicioUiState
import com.asir.moodleactividades.ui.inicio.InicioViewModel
import com.asir.moodleactividades.ui.mas.AccionesMas
import com.asir.moodleactividades.ui.mas.MasContenido
import com.asir.moodleactividades.ui.mas.MasUiState
import com.asir.moodleactividades.ui.navegacion.BarraNavegacion
import com.asir.moodleactividades.ui.navegacion.Destino
import com.asir.moodleactividades.ui.navegacion.Recorrido
import com.asir.moodleactividades.ui.navegacion.Seccion
import com.asir.moodleactividades.ui.netacad.NetacadScreen
import com.asir.moodleactividades.ui.netacad.NetacadViewModel
import com.asir.moodleactividades.ui.notas.FichaNota
import com.asir.moodleactividades.ui.notas.NotasScreen
import com.asir.moodleactividades.ui.notas.NotasUiState
import com.asir.moodleactividades.ui.notas.NotasViewModel
import com.asir.moodleactividades.ui.novedades.HojaNovedades
import com.asir.moodleactividades.ui.theme.LocalColoresAsignatura
import com.asir.moodleactividades.ui.theme.repartoDeColores
import com.asir.moodleactividades.widget.WidgetEntregas
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La app con sesión: la barra inferior y la pantalla que toque. [generacion] cambia con cada
 * entrada y salida, y con ella los ViewModel de la cuenta de Moodle: si se reutilizasen,
 * arrastrarían el estado de la sesión anterior.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaPrincipal(
    dependencias: Dependencias,
    generacion: Int,
    alCerrarSesion: () -> Unit,
    alCaducarSesion: () -> Unit,
    destinoPedido: Destino? = null,
    alConsumirDestino: () -> Unit = {}
) {
    val contexto = LocalContext.current
    val ambito = rememberCoroutineScope()

    // Guardable: al girar el móvil se seguía en la pantalla, pero se volvía a la primera.
    var recorrido by rememberSaveable(stateSaver = Recorrido.Guardado) { mutableStateOf(Recorrido()) }
    val seccion = recorrido.actual
    val ir: (Seccion) -> Unit = { recorrido = recorrido.ir(it) }
    val volver: () -> Unit = { recorrido = recorrido.atras() }
    var vistaHorario by rememberSaveable { mutableStateOf(VistaHorario.CLASES) }
    var contarNovedades by rememberSaveable { mutableStateOf(dependencias.novedades.pendientes()) }
    val ponerWidget: (() -> Unit)? = remember {
        if (WidgetEntregas.sePuedePedir(contexto)) ({ WidgetEntregas.pedir(contexto) }) else null
    }

    val actividades: ActividadesViewModel = viewModel(key = "actividades-$generacion", factory = fabrica(dependencias::actividades))
    val notas: NotasViewModel = viewModel(key = "notas-$generacion", factory = fabrica(dependencias::notas))
    val asignaturas: AsignaturasViewModel = viewModel(key = "asignaturas-$generacion", factory = fabrica(dependencias::asignaturas))
    val asistencia: AsistenciaViewModel = viewModel(key = "asistencia-$generacion", factory = fabrica(dependencias::asistencia))
    val actualizacion: ActualizacionViewModel = viewModel()
    val ajustes: AjustesViewModel = viewModel(factory = fabrica(dependencias::ajustes))
    val faltas: FaltasViewModel = viewModel(factory = fabrica(dependencias::faltas))
    val netacad: NetacadViewModel = viewModel(factory = fabrica(dependencias::netacad))
    val grupos: GruposViewModel = viewModel(factory = fabrica(dependencias::grupos))
    val avisos: AvisosViewModel = viewModel(factory = fabrica(dependencias::avisos))
    val inicio: InicioViewModel = viewModel(factory = fabrica(dependencias::inicio))
    val bus: BusViewModel = viewModel(factory = fabrica(dependencias::bus))
    val informe: InformeViewModel = viewModel(key = "informe-$generacion", factory = fabrica(dependencias::informe))

    val estadoActividades by actividades.estado.collectAsStateWithLifecycle()
    val estadoNotas by notas.estado.collectAsStateWithLifecycle()
    val estadoAsignaturas by asignaturas.estado.collectAsStateWithLifecycle()
    val estadoActualizacion by actualizacion.estado.collectAsStateWithLifecycle()
    val estadoAjustes by ajustes.estado.collectAsStateWithLifecycle()
    val estadoAsistencia by asistencia.estado.collectAsStateWithLifecycle()
    val estadoAvisos by avisos.estado.collectAsStateWithLifecycle()
    val estadoBus by bus.estado.collectAsStateWithLifecycle()
    val estadoInforme by informe.estado.collectAsStateWithLifecycle()
    val estadoAspecto by dependencias.aspecto.estado.collectAsStateWithLifecycle()
    val examenes by inicio.examenes.collectAsStateWithLifecycle()

    // Las listas de las pestañas viven aquí para poder volver arriba al tocar la pestaña otra vez.
    val listaInicio = rememberLazyListState()
    val listaTareas = rememberLazyListState()
    val listaNotas = rememberLazyListState()

    /** A una pantalla y, si se sabe, a la ficha de la nota, la tarea o la asignatura. */
    val irA: (Destino) -> Unit = { destino ->
        ir(destino.seccion)
        destino.clave?.let { clave ->
            when (destino.seccion) {
                Seccion.NOTAS -> notas.abrirPorClave(clave)
                Seccion.ACTIVIDADES -> actividades.abrirPorClave(clave)
                Seccion.ASIGNATURAS -> ClaveAsignatura.leer(clave)?.let(asignaturas::abrir)
                else -> Unit
            }
        }
    }

    // Las fichas de notas y tareas se abren encima de donde se esté: solo se cambia de
    // pantalla cuando no hay ficha o cuando lo que se abre es una pantalla entera.
    val abrirMovimiento: (Movimiento) -> Unit = { movimiento ->
        val destino = destinoDe(movimiento)
        val clave = destino.clave
        when {
            clave != null && destino.seccion == Seccion.NOTAS -> notas.abrirPorClave(clave)
            clave != null && destino.seccion == Seccion.ACTIVIDADES -> actividades.abrirPorClave(clave)
            else -> irA(destino)
        }
    }

    // Tocar una notificación lleva a lo que cuenta, también con la app ya abierta.
    LaunchedEffect(destinoPedido) {
        destinoPedido?.let {
            irA(it)
            alConsumirDestino()
        }
    }

    // Antes que las pantallas: lo que registre una de ellas (cerrar la asignatura abierta, un
    // documento a pantalla completa) tiene preferencia sobre salir de la pantalla.
    BackHandler(enabled = recorrido.puedeVolver, onBack = volver)

    LaunchedEffect(seccion) {
        if (seccion == Seccion.AVISOS) avisos.marcarLeidos() else avisos.olvidarNuevos()
    }

    LaunchedEffect(estadoActividades.sesionCaducada) {
        if (estadoActividades.sesionCaducada) alCaducarSesion()
    }

    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) RecordatoriosWorker.programar(contexto)
    }

    // Una vez por sesión y no en cada pestaña: dentro de una pestaña se repetía en cada cambio
    // de sección, volviendo a pedir el permiso.
    LaunchedEffect(Unit) {
        if (Recordatorios.puedeNotificar(contexto)) {
            RecordatoriosWorker.programar(contexto)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // Los avisos al instante de los grupos, si la app lleva Firebase.
        runCatching { Empuje.registrar(contexto, dependencias) }
    }

    // Volver a la app es el momento en que se quiere ver lo último, así que ahí se refresca
    // todo. Cada pantalla decide si le toca: si acaba de cargar, no repite la consulta.
    val ciclo = LocalLifecycleOwner.current.lifecycle
    // Se vuelve a mirar al volver: el permiso se concede o se quita desde los ajustes de Android.
    var puedeNotificar by remember { mutableStateOf(Recordatorios.puedeNotificar(contexto)) }
    DisposableEffect(ciclo) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                val ahora = Recordatorios.puedeNotificar(contexto)
                // Recién concedido desde los ajustes: hasta ahora no había nada programado.
                if (ahora && !puedeNotificar) RecordatoriosWorker.programar(contexto)
                puedeNotificar = ahora
                actividades.refrescarSiConviene()
                notas.refrescarSiConviene()
                asignaturas.refrescarSiConviene()
                inicio.refrescarSiConviene()
                faltas.actualizarSiConviene()
                // El navegador que lee NetAcad vive en su pantalla: fuera de ella no hay quien lo haga.
                if (seccion == Seccion.NETACAD) netacad.actualizarSiConviene()
                avisos.recargar()
                actualizacion.comprobar()
            }
        }
        ciclo.addObserver(observador)
        onDispose { ciclo.removeObserver(observador) }
    }

    // Lo que falta para una entrega o para el autobús cambia solo: con la pantalla delante se
    // rehace la cuenta cada minuto.
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(seccion) {
        while (true) {
            ahora = System.currentTimeMillis() / 1000
            bus.recalcular()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    val colores = remember(estadoAsignaturas.asignaturas, estadoActividades.asignaturas) {
        repartoDeColores(
            estadoAsignaturas.asignaturas.filterNot { it.archivada }.map { it.nombre }
                .ifEmpty { estadoActividades.asignaturas }
        )
    }

    CompositionLocalProvider(LocalColoresAsignatura provides colores) {
        Scaffold(
            // La cabecera de cada pantalla pinta bajo la barra de estado y aplica su propio inset.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                BarraNavegacion(
                    actual = recorrido.pestana,
                    globos = mapOf(
                        Seccion.INICIO to estadoAvisos.totalSinLeer,
                        Seccion.ASIGNATURAS to estadoAsignaturas.sinVer
                    )
                ) { elegida ->
                    // Tocar la pestaña en la que ya se está la deja como al principio.
                    if (elegida == seccion) {
                        ambito.launch {
                            when (elegida) {
                                Seccion.INICIO -> listaInicio.animateScrollToItem(0)
                                Seccion.ACTIVIDADES -> listaTareas.animateScrollToItem(0)
                                Seccion.NOTAS -> listaNotas.animateScrollToItem(0)
                                Seccion.ASIGNATURAS -> asignaturas.cerrar()
                                else -> Unit
                            }
                        }
                    }
                    recorrido = recorrido.enPestana(elegida)
                }
            }
        ) { relleno ->
            val modificador = Modifier.padding(relleno)
            // Cada pantalla recuerda por dónde iba al cambiar a otra y volver.
            rememberSaveableStateHolder().SaveableStateProvider(seccion.name) {
                when (seccion) {
                    Seccion.INICIO -> InicioContenido(
                        estado = remember(
                            estadoActividades, estadoNotas, estadoAvisos, estadoBus, examenes, estadoActualizacion, ahora
                        ) {
                            InicioUiState.componer(
                                tareas = estadoActividades,
                                notas = estadoNotas,
                                avisos = estadoAvisos,
                                bus = estadoBus,
                                examenes = examenes,
                                actualizacion = estadoActualizacion,
                                ahora = ahora
                            )
                        },
                        acciones = AccionesInicio(
                            refrescar = {
                                actividades.refrescar()
                                notas.refrescar()
                                asignaturas.refrescar()
                            },
                            buscar = {
                                asignaturas.empezarBusqueda()
                                ir(Seccion.ASIGNATURAS)
                            },
                            verAvisos = { ir(Seccion.AVISOS) },
                            verTareas = {
                                actividades.mostrar(FiltroEstado.PENDIENTES)
                                ir(Seccion.ACTIVIDADES)
                            },
                            verPerdidas = {
                                actividades.mostrar(FiltroEstado.NO_ENTREGADAS)
                                ir(Seccion.ACTIVIDADES)
                            },
                            verCalendario = {
                                actividades.mostrar(FiltroEstado.PENDIENTES, vista = VistaTareas.CALENDARIO)
                                ir(Seccion.ACTIVIDADES)
                            },
                            verNotas = { ir(Seccion.NOTAS) },
                            verBus = {
                                vistaHorario = VistaHorario.BUS
                                ir(Seccion.HORARIO)
                            },
                            verGrupos = { ir(Seccion.GRUPOS) },
                            verFaltas = { ir(Seccion.FALTAS) },
                            verHorario = {
                                vistaHorario = VistaHorario.CLASES
                                ir(Seccion.HORARIO)
                            },
                            verNetacad = { ir(Seccion.NETACAD) },
                            abrirActividad = actividades::abrirDetalle,
                            abrirNota = notas::abrirDetalle,
                            abrirMovimiento = abrirMovimiento,
                            instalarActualizacion = { actualizacion.instalar(contexto) },
                            descartarActualizacion = actualizacion::descartar
                        ),
                        lista = listaInicio,
                        ahora = ahora,
                        modifier = modificador
                    )

                    Seccion.ACTIVIDADES -> ActividadesScreen(
                        viewModel = actividades,
                        examenes = examenes,
                        alVerGrupos = { ir(Seccion.GRUPOS) },
                        lista = listaTareas,
                        modifier = modificador
                    )

                    Seccion.ASIGNATURAS -> AsignaturasScreen(
                        viewModel = asignaturas,
                        resumenes = remember(estadoActividades.todas, estadoActividades.marcadas, estadoNotas.todos, ahora) {
                            resumenes(estadoActividades, estadoNotas, ahora)
                        },
                        alAbrirActividad = { recurso ->
                            val actividad = estadoActividades.todas.firstOrNull { it.cmid == recurso.id && recurso.id > 0 }
                            actividad?.let(actividades::abrirDetalle)
                            actividad != null
                        },
                        alVerTareas = {
                            actividades.mostrar(FiltroEstado.PENDIENTES, asignatura = it.nombre)
                            ir(Seccion.ACTIVIDADES)
                        },
                        alVerNotas = {
                            notas.cambiarAsignatura(it.nombre)
                            ir(Seccion.NOTAS)
                        },
                        modifier = modificador
                    )

                    Seccion.NOTAS -> NotasScreen(
                        viewModel = notas,
                        alVolver = volver.takeIf { recorrido.anterior == Seccion.ASIGNATURAS },
                        lista = listaNotas,
                        modifier = modificador
                    )

                    Seccion.MAS -> MasContenido(
                        estado = MasUiState(
                            nombre = estadoActividades.nombreUsuario,
                            centro = estadoActividades.nombreSitio,
                            version = BuildConfig.VERSION_NAME,
                            sinLeer = estadoAvisos.totalSinLeer,
                            sitio = remember(generacion) { dependencias.repositorio.ultimaUrl() }
                        ),
                        acciones = AccionesMas(
                            verAvisos = { ir(Seccion.AVISOS) },
                            verFaltas = { ir(Seccion.FALTAS) },
                            verHorario = { ir(Seccion.HORARIO) },
                            verGrupos = { ir(Seccion.GRUPOS) },
                            verNetacad = { ir(Seccion.NETACAD) },
                            verAjustes = { ir(Seccion.AJUSTES) },
                            abrirMoodle = {
                                val sitio = dependencias.repositorio.ultimaUrl()
                                if (esEnlaceWeb(sitio)) {
                                    runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, sitio.toUri())) }
                                }
                            },
                            cerrarSesion = alCerrarSesion
                        ),
                        modifier = modificador
                    )

                    Seccion.NETACAD -> NetacadScreen(
                        viewModel = netacad,
                        sesion = dependencias.sesionNetacad,
                        alVolver = volver,
                        modifier = modificador
                    )

                    Seccion.FALTAS -> FaltasScreen(
                        viewModel = faltas,
                        sesion = dependencias.sesionSeneca,
                        alVolver = volver,
                        modifier = modificador
                    )

                    Seccion.AVISOS -> AvisosScreen(
                        viewModel = avisos,
                        alAbrirAjustes = { ir(Seccion.AJUSTES) },
                        alAbrirMovimiento = abrirMovimiento,
                        alVolver = volver,
                        modifier = modificador
                    )

                    // consumeWindowInsets: la barra inferior ya ocupa su sitio, y sin esto el teclado
                    // del chat dejaría un hueco de su altura entre el cuadro de texto y el teclado.
                    Seccion.GRUPOS -> GruposScreen(
                        viewModel = grupos,
                        alVolver = volver,
                        modifier = modificador.consumeWindowInsets(relleno)
                    )

                    Seccion.HORARIO -> HorarioScreen(
                        viewModel = viewModel<HorarioViewModel>(factory = fabrica(dependencias::horario)),
                        busViewModel = bus,
                        documentoBus = viewModel<HorarioViewModel>(key = "documento-bus", factory = fabrica(dependencias::documentoBus)),
                        vista = vistaHorario,
                        alCambiarVista = { vistaHorario = it },
                        alVolver = volver,
                        modifier = modificador
                    )

                    Seccion.AJUSTES -> AcercaDeScreen(
                        alVolver = volver,
                        ajustes = estadoAjustes,
                        puedeNotificar = puedeNotificar,
                        alCambiarAjustes = { ajustes.cambiar(it, contexto) },
                        aspecto = estadoAspecto,
                        alCambiarAspecto = dependencias.aspecto::cambiar,
                        alPonerWidget = ponerWidget,
                        asistencia = estadoAsistencia,
                        alComprobarAsistencia = asistencia::comprobar,
                        alVerFaltasSeneca = { ir(Seccion.FALTAS) },
                        generandoInforme = estadoInforme.generando,
                        alGenerarInforme = informe::generar,
                        modifier = modificador
                    )
                }
            }
        }

        FichaActividad(actividades)
        FichaNota(notas)
        estadoInforme.texto?.let { DialogoTexto("Informe de tu Moodle", it, informe::cerrar) }
        // Si se ha entrado por una notificación, primero lo que se ha venido a ver.
        val hayFicha = estadoActividades.detalle != null || estadoNotas.detalle != null || estadoAsignaturas.anuncio != null
        if (contarNovedades && !hayFicha) {
            HojaNovedades(alPonerWidget = ponerWidget) {
                dependencias.novedades.marcar()
                contarNovedades = false
            }
        }
    }
}

/** Una nota lleva a Notas, un anuncio a su asignatura y lo demás a Tareas, si sigue existiendo. */
private fun destinoDe(movimiento: Movimiento): Destino = when {
    movimiento.tipo == TipoMovimiento.ACTIVIDAD_RETIRADA -> Destino(Seccion.AVISOS)
    else -> Destino(
        when (movimiento.lugar) {
            LugarMovimiento.NOTAS -> Seccion.NOTAS
            LugarMovimiento.TAREAS -> Seccion.ACTIVIDADES
            LugarMovimiento.ASIGNATURAS -> Seccion.ASIGNATURAS
        },
        movimiento.claveDestino
    )
}

/** Lo que Tareas y Notas saben de cada asignatura, para enseñarlo en su tarjeta. */
internal fun resumenes(tareas: ActividadesUiState, notas: NotasUiState, ahora: Long): Map<String, ResumenAsignatura> {
    val pendientes = Clasificador.aplicarMarcas(tareas.todas, tareas.marcadas)
        .filter { ListaTareas.porHacer(it, ahora) }
        .groupingBy { it.curso }
        .eachCount()
    val totales = notas.todos.associate { it.curso to it.total?.nota?.takeIf { nota -> nota.isNotBlank() } }
    return (pendientes.keys + totales.keys).associateWith { ResumenAsignatura(pendientes[it] ?: 0, totales[it]) }
}
