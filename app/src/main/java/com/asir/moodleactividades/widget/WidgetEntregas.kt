package com.asir.moodleactividades.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.asir.moodleactividades.R
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.CacheActividades
import com.asir.moodleactividades.data.EntregasManuales
import com.asir.moodleactividades.data.grupos.AlmacenExamenes
import com.asir.moodleactividades.domain.Agenda
import com.asir.moodleactividades.domain.Cita
import com.asir.moodleactividades.domain.Clasificador
import com.asir.moodleactividades.domain.Contenidos
import com.asir.moodleactividades.notificaciones.Recordatorios
import com.asir.moodleactividades.ui.cuando
import com.asir.moodleactividades.ui.cuandoEsElDia
import com.asir.moodleactividades.ui.theme.colorDeAsignatura
import com.asir.moodleactividades.ui.theme.repartoDeColores
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Las próximas entregas y exámenes en la pantalla de inicio del móvil. Sale todo de lo que la
 * app tiene guardado: ni pregunta a Moodle ni necesita conexión.
 */
class WidgetEntregas : AppWidgetProvider() {

    override fun onUpdate(contexto: Context, gestor: AppWidgetManager, ids: IntArray) = aparte { pintar(contexto, gestor, ids) }

    override fun onAppWidgetOptionsChanged(contexto: Context, gestor: AppWidgetManager, id: Int, opciones: Bundle) =
        aparte { pintar(contexto, gestor, intArrayOf(id)) }

    /** Leer lo guardado son décimas de segundo: fuera del hilo de la pantalla. */
    private fun aparte(que: () -> Unit) {
        val pendiente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching(que)
            } finally {
                pendiente.finish()
            }
        }
    }

    companion object {
        private const val ALTO_FILA = 46
        private const val ALTO_CABECERA = 54

        /** Con lo último que se ha guardado. Sin ningún widget puesto no hace nada. */
        fun refrescar(contexto: Context) {
            val gestor = AppWidgetManager.getInstance(contexto) ?: return
            val ids = gestor.getAppWidgetIds(ComponentName(contexto, WidgetEntregas::class.java))
            if (ids.isNotEmpty()) pintar(contexto, gestor, ids)
        }

        /** Hay lanzadores que no dejan ponerlo desde la app: entonces no se ofrece. */
        fun sePuedePedir(contexto: Context): Boolean =
            AppWidgetManager.getInstance(contexto)?.isRequestPinAppWidgetSupported == true

        /** Android enseña el widget y pregunta dónde ponerlo. */
        fun pedir(contexto: Context) {
            runCatching {
                AppWidgetManager.getInstance(contexto)
                    .requestPinAppWidget(ComponentName(contexto, WidgetEntregas::class.java), null, null)
            }
        }

        private fun pintar(contexto: Context, gestor: AppWidgetManager, ids: IntArray) {
            val guardado = CacheActividades(contexto).leer()
            val ahora = System.currentTimeMillis() / 1000
            val citas = guardado?.let {
                Agenda.citas(
                    actividades = Clasificador.aplicarMarcas(it.actividades, EntregasManuales(contexto).leer()),
                    examenes = AlmacenExamenes(contexto).leer(),
                    ahora = ahora
                )
            }
            // El mismo reparto que en la app, para que cada asignatura salga de su color.
            val nombres = AlmacenContenidos(contexto).asignaturas()?.asignaturas.orEmpty()
                .filterNot { it.archivada }.map { it.nombre }
                .ifEmpty { guardado?.asignaturas.orEmpty() }
            val reparto = repartoDeColores(nombres)
            ids.forEach { id ->
                gestor.updateAppWidget(id, vista(contexto, citas, reparto, filasQueCaben(contexto, gestor, id), ahora))
            }
        }

        private fun filasQueCaben(contexto: Context, gestor: AppWidgetManager, id: Int): Int {
            val opciones = gestor.getAppWidgetOptions(id)
            // Android da los dos altos, el de pie y el de lado: en vertical vale el mayor.
            val dePie = contexto.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
            val alto = opciones.getInt(
                if (dePie) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
            )
            return if (alto <= 0) 3 else ((alto - ALTO_CABECERA) / ALTO_FILA).coerceIn(1, 8)
        }

        /** [citas] es null si la app todavía no ha leído nada, o si se ha cerrado la sesión. */
        internal fun vista(
            contexto: Context,
            citas: List<Cita>?,
            reparto: Map<String, Int>,
            filas: Int,
            ahora: Long
        ): RemoteViews = RemoteViews(contexto.packageName, R.layout.widget_entregas).apply {
            removeAllViews(R.id.widget_filas)
            val visibles = citas.orEmpty().take(filas)
            visibles.forEach { addView(R.id.widget_filas, fila(contexto, it, reparto, ahora)) }
            setViewVisibility(R.id.widget_vacio, if (visibles.isEmpty()) View.VISIBLE else View.GONE)
            setTextViewText(
                R.id.widget_vacio,
                contexto.getString(if (citas == null) R.string.widget_sin_datos else R.string.widget_nada)
            )
            val quedan = citas.orEmpty().size - visibles.size
            setTextViewText(R.id.widget_resto, if (quedan > 0) "+$quedan" else "")
            setOnClickPendingIntent(
                R.id.widget_raiz,
                Recordatorios.abrir(contexto, "INICIO", "widget".hashCode())
            )
        }

        private fun fila(contexto: Context, cita: Cita, reparto: Map<String, Int>, ahora: Long): RemoteViews {
            val (titulo, asignatura, texto) = when (cita) {
                is Cita.Entrega -> Triple(cita.actividad.nombre, cita.actividad.curso, cuando(cita.momento, ahora))
                is Cita.Prueba -> Triple(
                    "Examen de " + cita.examen.examen.asignatura,
                    cita.examen.examen.asignatura,
                    if (cita.conHora) cuando(cita.momento, ahora) else cuandoEsElDia(cita.momento, ahora)
                )
            }
            val clave = (cita as? Cita.Entrega)?.actividad?.clave
            return RemoteViews(contexto.packageName, R.layout.widget_fila).apply {
                setTextViewText(R.id.widget_siglas, Contenidos.siglas(asignatura))
                setTextViewText(R.id.widget_nombre, titulo)
                setTextViewText(R.id.widget_cuando, texto)
                colorear(asignatura, reparto, contexto)
                setOnClickPendingIntent(
                    R.id.widget_fila,
                    if (clave != null) {
                        Recordatorios.abrir(contexto, "ACTIVIDADES", "widget|$clave".hashCode(), clave)
                    } else {
                        Recordatorios.abrir(contexto, "GRUPOS", "widget|grupos".hashCode())
                    }
                )
            }
        }

        private fun RemoteViews.colorear(asignatura: String, reparto: Map<String, Int>, contexto: Context) {
            val claro = colorDeAsignatura(asignatura, reparto, oscuro = false)
            val oscuro = colorDeAsignatura(asignatura, reparto, oscuro = true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Los dos a la vez: al pasar el móvil a oscuro cambia sin esperar a la app.
                setColorInt(R.id.widget_ficha, "setColorFilter", claro.contenedor.toArgb(), oscuro.contenedor.toArgb())
                setColorInt(R.id.widget_siglas, "setTextColor", claro.contenido.toArgb(), oscuro.contenido.toArgb())
            } else {
                val deNoche = contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES
                val colores = if (deNoche) oscuro else claro
                setInt(R.id.widget_ficha, "setColorFilter", colores.contenedor.toArgb())
                setTextColor(R.id.widget_siglas, colores.contenido.toArgb())
            }
        }
    }
}
