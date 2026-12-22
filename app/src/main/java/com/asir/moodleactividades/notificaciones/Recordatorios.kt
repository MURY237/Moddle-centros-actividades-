package com.asir.moodleactividades.notificaciones

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.asir.moodleactividades.MainActivity
import com.asir.moodleactividades.R
import com.asir.moodleactividades.data.AjustesAvisos
import com.asir.moodleactividades.data.Aviso
import com.asir.moodleactividades.data.HistorialAvisos
import com.asir.moodleactividades.data.TipoAviso
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.ClaseAviso
import com.asir.moodleactividades.domain.Examen
import com.asir.moodleactividades.domain.Grupo
import com.asir.moodleactividades.domain.LugarMovimiento
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.NovedadesGrupo
import com.asir.moodleactividades.domain.TextosMovimiento
import com.asir.moodleactividades.domain.TipoMovimiento
import com.asir.moodleactividades.ui.textoRelativo

object Recordatorios {

    const val CANAL_ENTREGAS = "entregas"
    const val CANAL_NOVEDADES = "novedades"

    /**
     * Desde la 2.11 una nota suena y asoma por arriba, como un mensaje. La importancia de un
     * canal no se puede subir una vez creado, así que es un canal nuevo y el antiguo se borra.
     */
    const val CANAL_NOTAS = "notas_publicadas"
    const val CANAL_ANUNCIOS = "anuncios"
    const val CANAL_MATERIAL = "material"
    const val CANAL_MOVIMIENTOS = "movimientos"
    const val CANAL_GRUPOS = "grupos"
    private const val CANAL_NOTAS_ANTIGUO = "notas"

    fun crearCanales(contexto: Context) {
        val gestor = NotificationManagerCompat.from(contexto)
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_ENTREGAS,
                "Entregas próximas",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisos de las tareas cuyo plazo está a punto de terminar" }
        )
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_NOVEDADES,
                "Actividades nuevas",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisos cuando un profesor publica una actividad" }
        )
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_NOTAS,
                "Notas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notas nuevas, corregidas o publicadas y comentarios del profesor" }
        )
        runCatching { gestor.deleteNotificationChannel(CANAL_NOTAS_ANTIGUO) }
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_ANUNCIOS,
                "Anuncios del profesorado",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Lo que se publica en el foro de avisos de cada asignatura" }
        )
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_MATERIAL,
                "Apuntes y materiales",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Materiales nuevos o actualizados en tus asignaturas" }
        )
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_MOVIMIENTOS,
                "Otros movimientos de Moodle",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Plazos cambiados, entregas que vuelven a estar pendientes y actividades retiradas" }
        )
        // Un mensaje se quiere ver al momento: este canal suena y asoma por arriba.
        gestor.createNotificationChannel(
            NotificationChannel(
                CANAL_GRUPOS,
                "Grupos: chat y exámenes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Mensajes y exámenes nuevos de tus grupos" }
        )
    }

    fun puedeNotificar(contexto: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ActivityCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun avisarDeEntrega(contexto: Context, actividad: Actividad) {
        notificar(
            contexto = contexto,
            canal = CANAL_ENTREGAS,
            tipo = TipoAviso.ENTREGA,
            id = actividad.id.hashCode(),
            titulo = actividad.nombre,
            texto = "${actividad.curso} · ${textoRelativo(actividad.fechaLimite)}",
            url = actividad.url,
            clave = actividad.clave
        )
    }

    /**
     * Lo que ha cambiado en Moodle, según lo que el alumno quiera que le suene. Una
     * notificación por movimiento, que cuenta de un vistazo qué ha pasado («Nota nueva:
     * 8,50 / 10», si aprueba, el comentario del profesor) y que al tocarla abre su ficha. Si
     * llegan varias de golpe van juntas y suenan una sola vez; ya no hay tope de cinco.
     */
    fun avisarDeMovimientos(contexto: Context, movimientos: List<Movimiento>, ajustes: AjustesAvisos) {
        if (movimientos.isEmpty() || !puedeNotificar(contexto)) return
        movimientos
            .mapNotNull { movimiento -> canalDe(movimiento.tipo.aviso, ajustes)?.let { it to movimiento } }
            .groupBy({ it.first }, { it.second })
            .forEach { (canal, suyos) -> avisarEnGrupo(contexto, canal, suyos) }
    }

    private fun canalDe(clase: ClaseAviso, ajustes: AjustesAvisos): String? = when (clase) {
        ClaseAviso.NOTAS -> CANAL_NOTAS.takeIf { ajustes.avisarNotas }
        ClaseAviso.ANUNCIOS -> CANAL_ANUNCIOS.takeIf { ajustes.avisarAnuncios }
        ClaseAviso.MATERIAL -> CANAL_MATERIAL.takeIf { ajustes.avisarMaterial }
        ClaseAviso.NOVEDADES -> CANAL_NOVEDADES.takeIf { ajustes.avisarNuevas }
        ClaseAviso.OTROS -> CANAL_MOVIMIENTOS.takeIf { ajustes.avisarCambios }
        ClaseAviso.NINGUNO -> null
    }

    private fun avisarEnGrupo(contexto: Context, canal: String, movimientos: List<Movimiento>) {
        val grupo = "$PREFIJO_GRUPO.$canal"
        val varios = movimientos.size > 1
        val prioridad = if (canal == CANAL_NOTAS || canal == CANAL_ANUNCIOS) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        movimientos.forEach { movimiento ->
            val id = idDe(movimiento)
            val texto = TextosMovimiento.subtitulo(movimiento)
            val largo = (listOf(texto) + TextosMovimiento.detalle(movimiento))
                .filter { it.isNotBlank() }
                .joinToString("\n")
            val aviso = NotificationCompat.Builder(contexto, canal)
                .setContentTitle(TextosMovimiento.titulo(movimiento))
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(largo))
                .setWhen(movimiento.momento * 1000)
                .setShowWhen(true)
                .setPriority(prioridad)
                .setGroup(grupo)
                .setContentIntent(abrir(contexto, seccionDe(movimiento), id, movimiento.claveDestino))
            // Varias a la vez: suena el resumen, no cada una.
            if (varios) aviso.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            mostrar(contexto, aviso, canal, id)
        }
        if (!varios) return

        val titulo = resumenDe(canal, movimientos)
        val estilo = NotificationCompat.InboxStyle().setBigContentTitle(titulo)
        movimientos.take(MAX_LINEAS_RESUMEN).forEach { estilo.addLine(lineaDe(it)) }
        if (movimientos.size > MAX_LINEAS_RESUMEN) estilo.setSummaryText("y ${movimientos.size - MAX_LINEAS_RESUMEN} más")
        mostrar(
            contexto,
            NotificationCompat.Builder(contexto, canal)
                .setContentTitle(titulo)
                .setContentText(movimientos.map { it.curso }.filter { it.isNotBlank() }.distinct().take(3).joinToString(", "))
                .setStyle(estilo)
                .setPriority(prioridad)
                .setGroup(grupo)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                .setContentIntent(abrir(contexto, "AVISOS", "resumen|$canal".hashCode())),
            canal,
            ID_RESUMEN
        )
    }

    /**
     * Estable entre comprobaciones: un cambio posterior de la misma nota sustituye a la
     * notificación anterior en vez de sumarse. De una actividad, uno por tipo: que cambie el
     * plazo y que se reabra la entrega son dos cosas distintas.
     */
    private fun idDe(movimiento: Movimiento): Int = when {
        movimiento.enNotas && movimiento.claveNota != null -> "nota|${movimiento.claveNota}"
        movimiento.idAnuncio > 0 -> "anuncio|${movimiento.idAnuncio}"
        // Un material no tiene clave: lo distinguen la asignatura y el nombre.
        movimiento.lugar == LugarMovimiento.ASIGNATURAS ->
            "${movimiento.tipo.name}|${movimiento.idCurso}|${movimiento.nombre}"

        else -> "${movimiento.tipo.name}|${movimiento.claveActividad ?: movimiento.curso}"
    }.hashCode()

    /** A la pestaña de lo que cuenta; lo retirado ya no está en Tareas y se ve en Movimientos. */
    private fun seccionDe(movimiento: Movimiento): String = when {
        movimiento.tipo == TipoMovimiento.ACTIVIDAD_RETIRADA -> "AVISOS"
        else -> when (movimiento.lugar) {
            LugarMovimiento.NOTAS -> "NOTAS"
            LugarMovimiento.TAREAS -> "ACTIVIDADES"
            LugarMovimiento.ASIGNATURAS -> "ASIGNATURAS"
        }
    }

    private fun resumenDe(canal: String, movimientos: List<Movimiento>): String = when (canal) {
        CANAL_NOTAS -> "${movimientos.size} novedades en tus notas"
        CANAL_ANUNCIOS -> "${movimientos.size} anuncios del profesorado"
        CANAL_MATERIAL -> "${movimientos.sumOf { it.cantidad }} novedades en tus apuntes"
        CANAL_NOVEDADES -> "${movimientos.sumOf { it.cantidad }} actividades nuevas"
        else -> "${movimientos.size} cambios en Moodle"
    }

    private fun lineaDe(movimiento: Movimiento): String =
        TextosMovimiento.titulo(movimiento) + " · " + if (movimiento.enNotas) movimiento.nombre else movimiento.curso

    /** Sin esto, los avisos dejaban de llegar y el alumno no sabía por qué. */
    fun avisarDeSesionCaducada(contexto: Context) {
        if (!puedeNotificar(contexto)) return
        val texto = "Moodle ha cerrado tu sesión. Entra otra vez para seguir recibiendo avisos de notas y tareas."
        mostrar(
            contexto,
            NotificationCompat.Builder(contexto, CANAL_MOVIMIENTOS)
                .setContentTitle("Vuelve a iniciar sesión")
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir(contexto, "ACTIVIDADES", ID_SESION)),
            CANAL_MOVIMIENTOS,
            ID_SESION
        )
    }

    fun quitarAvisoDeSesion(contexto: Context) {
        runCatching { NotificationManagerCompat.from(contexto).cancel(CANAL_MOVIMIENTOS, ID_SESION) }
    }

    /**
     * Una notificación por grupo con lo que ha llegado desde que se abrió por última vez
     * («Apodo: texto»); cada aviso nuevo la sustituye con todo junto.
     */
    fun avisarDeMensajes(contexto: Context, grupo: Grupo, pendientes: List<String>) {
        if (pendientes.isEmpty() || !puedeNotificar(contexto)) return
        val lineas = pendientes.takeLast(MAX_LINEAS_CHAT)
        val texto = if (pendientes.size == 1) lineas.first() else "${pendientes.size} mensajes nuevos"
        val estilo = NotificationCompat.InboxStyle().setBigContentTitle(grupo.nombre)
        lineas.forEach { estilo.addLine(it) }
        if (pendientes.size > lineas.size) estilo.setSummaryText("y ${pendientes.size - lineas.size} más")
        mostrar(
            contexto,
            NotificationCompat.Builder(contexto, CANAL_GRUPOS)
                .setContentTitle(grupo.nombre)
                .setContentText(texto)
                .setStyle(estilo)
                .setNumber(pendientes.size)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(abrir(contexto, "GRUPOS", CODIGO_GRUPOS)),
            CANAL_GRUPOS,
            grupo.id.hashCode()
        )
    }

    fun avisarDeExamen(contexto: Context, grupo: Grupo, examen: Examen) {
        if (!puedeNotificar(contexto)) return
        val texto = NovedadesGrupo.cuando(examen) + " · " + grupo.nombre
        mostrar(
            contexto,
            NotificationCompat.Builder(contexto, CANAL_GRUPOS)
                .setContentTitle("Examen: ${examen.asignatura}")
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(abrir(contexto, "GRUPOS", CODIGO_GRUPOS)),
            CANAL_GRUPOS,
            ("examen-" + examen.id).hashCode()
        )
    }

    private fun mostrar(contexto: Context, aviso: NotificationCompat.Builder, canal: String, id: Int) {
        aviso.setSmallIcon(R.drawable.ic_aviso)
            .setColor(COLOR_MARCA)
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(contexto).notify(canal, id, aviso.build()) }
    }

    /**
     * Tocar el aviso lleva a la pestaña de lo que cuenta y, con [clave], a su ficha. El
     * [codigo] distingue un PendingIntent de otro: Android no mira los extras para eso, y con
     * el mismo código la última notificación cambiaría la ficha que abren las demás.
     */
    internal fun abrir(contexto: Context, seccion: String, codigo: Int, clave: String? = null): PendingIntent =
        PendingIntent.getActivity(
            contexto,
            codigo,
            Intent(contexto, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_SECCION, seccion)
                .apply { if (clave != null) putExtra(MainActivity.EXTRA_CLAVE, clave) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun notificar(
        contexto: Context,
        canal: String,
        tipo: TipoAviso,
        id: Int,
        titulo: String,
        texto: String,
        url: String? = null,
        /** La ficha que abre al tocarlo. */
        clave: String? = null
    ) {
        // El historial se guarda aunque Android tenga las notificaciones bloqueadas: dentro de
        // la app el aviso sigue teniendo sentido.
        HistorialAvisos(contexto).anadir(
            Aviso(
                momento = System.currentTimeMillis() / 1000,
                tipo = tipo,
                titulo = titulo,
                texto = texto,
                url = url
            )
        )

        if (!puedeNotificar(contexto)) return

        // Tocar el aviso lleva a donde está lo que cuenta: una nota a Notas, una entrega a
        // Tareas. Sin ficha, un PendingIntent por tipo basta; con ficha, uno por aviso.
        val abrirApp = abrir(
            contexto,
            if (tipo == TipoAviso.NOTA) "NOTAS" else "ACTIVIDADES",
            if (clave != null) id else tipo.ordinal,
            clave
        )

        val aviso = NotificationCompat.Builder(contexto, canal)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(abrirApp)

        // La etiqueta es el canal: así el número de una tarea no puede pisar el de una nota.
        mostrar(contexto, aviso, canal, id)
    }

    private const val MAX_LINEAS_CHAT = 5
    private const val MAX_LINEAS_RESUMEN = 6
    private const val PREFIJO_GRUPO = "com.asir.moodleactividades"

    /** Lejos de los ordinales de [TipoAviso], que también son códigos de PendingIntent. */
    private const val CODIGO_GRUPOS = 100

    /** El resumen de cada grupo; la etiqueta es el canal, así que no choca entre canales. */
    private const val ID_RESUMEN = 0
    private val ID_SESION = "sesion".hashCode()

    /** El azul de la app, para el icono pequeño de la barra de estado. */
    private val COLOR_MARCA = 0xFF1F5FD1.toInt()
}
