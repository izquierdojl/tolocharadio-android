package com.izquierdojl.tolocharadio.data.repo

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.izquierdojl.tolocharadio.di.ApplicationScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Pone a salvo un episodio en cuanto termina de descargarse, aunque la app
 * esté cerrada (spec 0064, research D10).
 */
class DownloadCompleteReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun downloads(): DownloadsRepo

        @ApplicationScope
        fun scope(): CoroutineScope
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val dmId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, NO_TRANSFER)
        val dependencies =
            EntryPointAccessors.fromApplication(context.applicationContext, Dependencies::class.java)
        val pending = goAsync()
        dependencies.scope().launch {
            try {
                dependencies.downloads().onTransferFinished(dmId)
            } finally {
                pending.finish()
            }
        }
    }
}
