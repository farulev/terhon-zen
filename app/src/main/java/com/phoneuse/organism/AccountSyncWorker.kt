package com.phoneuse.organism

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class AccountSyncWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result {
        return try{
            if(TerhonAccount.sessionHeader(applicationContext)==null)Result.success()
            else if(AccountSync.automatic(applicationContext))Result.success() else Result.retry()
        }catch(e:CancellationException){throw e}
        catch(_:Exception){Result.retry()}
    }
}
internal object AccountSyncScheduler {
    private val network=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    fun ensure(c:Context){
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("terhon-account-auto-sync",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AccountSyncWorker>(15,TimeUnit.MINUTES).setConstraints(network).build())
    }
    fun kick(c:Context){
        WorkManager.getInstance(c).enqueueUniqueWork("terhon-account-sync-signin",ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AccountSyncWorker>().setConstraints(network).build())
    }
}
