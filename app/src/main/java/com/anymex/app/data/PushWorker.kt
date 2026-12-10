package com.anymex.app.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.anymex.app.AnymeXApp
import com.anymex.app.data.auth.NotLoggedInException
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Pushes locally edited entries to MAL whenever there's a connection; retries with backoff. */
class PushWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AnymeXApp
        return try {
            app.library.pushPending()
            Result.success()
        } catch (_: NotLoggedInException) {
            Result.failure() // edits stay pending; pushed again after the next login/sync
        } catch (_: IOException) {
            Result.retry()
        }
    }

    companion object {
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<PushWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("push-edits", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
