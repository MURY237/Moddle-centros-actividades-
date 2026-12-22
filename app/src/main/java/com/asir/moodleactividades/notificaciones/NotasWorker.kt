package com.asir.moodleactividades.notificaciones

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.asir.moodleactividades.data.ActividadesRepository
import com.asir.moodleactividades.data.AjustesAvisos
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.CacheActividades
import com.asir.moodleactividades.data.CacheCalificaciones
import com.asir.moodleactividades.data.PreferenciasAvisos
import com.asir.moodleactividades.data.RepositorioContenidos
import com.asir.moodleactividades.data.SesionStore
import java.util.concurrent.TimeUnit

/**
 * Mira solo los libros de calificaciones y los foros de avisos: media docena de peticiones.
 * Por eso puede ir cada hora, y una nota o un anuncio se saben enseguida, sin esperar a la
 * comprobación completa. Conserva el nombre con el que se programó en la 2.11.
 */
class NotasWorker(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val contexto = applicationContext
        val sesionStore = SesionStore(contexto)
        if (sesionStore.leer() == null) return Result.success()

        val ajustes = PreferenciasAvisos(contexto).leer()
        val avisador = AvisadorMovimientos(contexto)
        // Si falla, la siguiente vuelta lo intenta de nuevo: reintentar antes no adelanta nada.
        if (ajustes.avisarNotas) {
            val repositorio = ActividadesRepository(
                sesionStore,
                CacheActividades(contexto),
                CacheCalificaciones(contexto),
                avisador
            )
            runCatching { repositorio.cargarCalificaciones() }
                .onFailure { SesionCaducada.avisarSiLoEs(contexto, it) }
        }
        if (ajustes.avisarAnuncios) {
            runCatching { RepositorioContenidos(sesionStore, AlmacenContenidos(contexto), avisador).cargarAnuncios() }
                .onFailure { SesionCaducada.avisarSiLoEs(contexto, it) }
        }
        return Result.success()
    }

    companion object {
        private const val TRABAJO = "comprobar-notas"

        /** Android no deja repetir un trabajo más a menudo que cada 15 minutos. */
        private const val MINIMO_MINUTOS = 15L

        fun programar(contexto: Context, ajustes: AjustesAvisos, reprogramar: Boolean) {
            if (!ajustes.algunoRapido || ajustes.minutosNotas <= 0) {
                cancelar(contexto)
                return
            }
            val minutos = ajustes.minutosNotas.toLong().coerceAtLeast(MINIMO_MINUTOS)
            val peticion = PeriodicWorkRequestBuilder<NotasWorker>(minutos, TimeUnit.MINUTES)
                .setInitialDelay(minutos, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(
                TRABAJO,
                if (reprogramar) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                peticion
            )
        }

        fun cancelar(contexto: Context) {
            WorkManager.getInstance(contexto).cancelUniqueWork(TRABAJO)
        }
    }
}
