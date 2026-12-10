package org.trecho.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.trecho.app.data.TrechoRepository
import org.trecho.app.service.TrechoNotifications
import org.trecho.app.ui.components.SceneDebugOverride

class TrechoApplication : Application() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    lateinit var repository: TrechoRepository
        private set

    val sceneDebugOverride = MutableStateFlow(SceneDebugOverride())

    override fun onCreate() {
        super.onCreate()
        TrechoNotifications.ensureChannels(this)
        repository = TrechoRepository(this)
    }
}
