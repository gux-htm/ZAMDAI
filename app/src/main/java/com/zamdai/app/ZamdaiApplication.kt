package com.zamdai.app

import android.app.Application
import com.zamdai.app.data.local.ZamdaiDatabase
import com.zamdai.app.data.preferences.AppPreferences
import com.zamdai.app.data.repository.ZamdaiRepository
import com.zamdai.app.data.security.SecurityVault
import com.zamdai.app.engine.DocumentExtractor
import com.zamdai.app.engine.InferenceRouter
import com.zamdai.app.engine.LocalLiteRtEngine
import com.zamdai.app.engine.ModelDownloadManager
import com.zamdai.app.engine.RemoteApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: ZamdaiDatabase = ZamdaiDatabase.getInstance(application)
    val preferences: AppPreferences = AppPreferences(application)
    val securityVault: SecurityVault = SecurityVault(application)
    val repository: ZamdaiRepository = ZamdaiRepository(
        context = application,
        db = database,
        preferences = preferences,
        securityVault = securityVault,
    )
    val localEngine: LocalLiteRtEngine = LocalLiteRtEngine(application)
    val remoteApiClient: RemoteApiClient = RemoteApiClient()
    val downloadManager: ModelDownloadManager = ModelDownloadManager(application, repository)
    val documentExtractor: DocumentExtractor = DocumentExtractor(application)
    val inferenceRouter: InferenceRouter = InferenceRouter(
        repository = repository,
        localEngine = localEngine,
        remoteClient = remoteApiClient,
    )
}

class ZamdaiApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureSeededCatalog()
        }
    }
}
