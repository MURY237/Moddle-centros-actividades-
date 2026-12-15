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
import com.asir.moodleactividades.data.CacheActividades
import com.asir.moodleactividades.data.CacheCalificaciones
import com.asir.moodleactividades.data.PreferenciasAvisos
import com.asir.moodleactividades.data.SesionStore
import java.util.concurrent.TimeUnit

/**
 * Mira solo el libro de calificaciones: una consulta por asignatura, frente a las cientos
 * de la comprobación completa. Por eso puede ir cada hora y una nota se sabe enseguida, sin
 * esperar a las 6 horas de la completa.
 */
class NotasWorker(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val contexto = applicationContext
        val sesionStore = SesionStore(contexto)
        if (sesionStore.leer() == null) return Result.success()
        if (!PreferenciasAvisos(contexto).leer().avisarNotas) return Result.success()

        val repositorio = ActividadesRepository(
            sesionStore,
            CacheActividades(contexto),
            CacheCalificaciones(contexto),
            AvisadorMovimientos(contexto)
        )
        // Si falla, la siguiente vuelta lo intenta de nuevo: reintentar antes no adelanta nada.
        runCatching { repositorio.cargarCalificaciones() }
        return Result.success()
    }

    companion object {
        private const val TRABAJO = "comprobar-notas"

        /** Android no deja repetir un trabajo más a menudo que cada 15 minutos. */
        private const val MINIMO_MINUTOS = 15L

        fun programar(contexto: Context, ajustes: AjustesAvisos, reprogramar: Boolean) {
            if (!ajustes.avisarNotas || ajustes.minutosNotas <= 0) {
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
