package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.SettingsRepository
import com.example.data.UserSettings
import com.example.data.WifiRepository
import com.example.data.WifiSampleEntity
import com.example.data.WifiSessionEntity
import com.example.engine.ExportManager
import com.example.engine.HeightMapBuilder
import com.example.engine.MappingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

sealed class Screen {
    data class Welcome(val isPreview: Boolean = false) : Screen()
    data object Home : Screen()
    data object Mapping : Screen()
    data object History : Screen()
    data class SessionDetail(val sessionId: Long) : Screen()
    data object Settings : Screen()
}

class WifiViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = WifiRepository(db.wifiDao())
    private val settingsRepo = SettingsRepository(application)
    val exportManager = ExportManager(application)
    val mappingEngine = MappingEngine(application)

    val sessions: StateFlow<List<WifiSessionEntity>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userSettings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _currentScreen = MutableStateFlow<Screen>(Screen.Home)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _isInitialRouteReady = MutableStateFlow(false)
    val isInitialRouteReady: StateFlow<Boolean> = _isInitialRouteReady.asStateFlow()

    private val _isMappingActive = MutableStateFlow(false)
    val isMappingActive: StateFlow<Boolean> = _isMappingActive.asStateFlow()

    private val _selectedSessionSamples = MutableStateFlow<List<WifiSampleEntity>>(emptyList())
    val selectedSessionSamples: StateFlow<List<WifiSampleEntity>> = _selectedSessionSamples.asStateFlow()

    private val _activeSessionDuration = MutableStateFlow(0L)
    val activeSessionDuration: StateFlow<Long> = _activeSessionDuration.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var mappingStartTime = 0L
    private var mappingJob: Job? = null
    private var partialDraftSessionId: Long? = null
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // Sync height setting to mapping engine
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                mappingEngine.updateUserHeight(settings.userHeightMeters)
            }
        }

        // Poll live Wi-Fi RSSI once per second for Home screen
        viewModelScope.launch {
            while (true) {
                if (!_isMappingActive.value) {
                    mappingEngine.pollLiveWifiStatus()
                }
                delay(1000L)
            }
        }

        // Show Welcome screen only on first launch
        viewModelScope.launch {
            val seen = withContext(Dispatchers.IO) { settingsRepo.isWelcomeSeen() }
            if (!seen) {
                _currentScreen.value = Screen.Welcome(isPreview = false)
            }
            _isInitialRouteReady.value = true
        }

        // Seed realistic demo runs once on very first launch
        viewModelScope.launch(Dispatchers.IO) {
            seedDemoSessionsIfNeeded()
        }
    }

    private suspend fun seedDemoSessionsIfNeeded() {
        if (settingsRepo.isDemoSeeded()) return
        val existing = repository.getAllSessionsOnce()
        if (existing.isNotEmpty()) {
            settingsRepo.markDemoSeeded()
            return
        }

        val now = System.currentTimeMillis()

        // Demo 1: Living Room & Hallway Loop (strong near router at (0,0), fading down hallway)
        val demo1Start = now - 2 * 3600_000L
        val demo1Samples = mutableListOf<WifiSampleEntity>()
        val numPts1 = 56
        for (i in 0 until numPts1) {
            val t = i.toFloat() / numPts1 * (2f * PI.toFloat())
            val x = 3.2f * cos(t) + 1.1f * sin(2f * t)
            val y = 2.6f * sin(t)
            val distFromRouter = sqrt((x - 0.5f) * (x - 0.5f) + (y - 0.2f) * (y - 0.2f))
            // Strongest (-48 dBm) near router, decaying toward -86 dBm at far end
            val rssi = (-48 - (distFromRouter * 8.5f).toInt() + ((i % 3) - 1) * 2).coerceIn(-92, -46)
            demo1Samples.add(
                WifiSampleEntity(
                    sessionId = 0L,
                    timestamp = demo1Start + i * 1000L,
                    x = x,
                    y = y,
                    rssi = rssi,
                    score = HeightMapBuilder.normalizeRssi(rssi),
                    ssid = "HomeFiber_5GHz",
                    bssid = "A4:2B:8C:1F:90:E2"
                )
            )
        }
        insertDemoWithAssets(
            title = "Living Room Loop",
            startTime = demo1Start,
            ssid = "HomeFiber_5GHz",
            bssid = "A4:2B:8C:1F:90:E2",
            pathLength = 26.4f,
            samples = demo1Samples
        )

        // Demo 2: Studio Office Sweep (dual hotspot peaks with dead zone corner)
        val demo2Start = now - 26 * 3600_000L
        val demo2Samples = mutableListOf<WifiSampleEntity>()
        val numPts2 = 48
        for (i in 0 until numPts2) {
            val row = i / 8
            val col = if (row % 2 == 0) i % 8 else 7 - (i % 8)
            val x = (col - 3.5f) * 0.9f
            val y = (row - 2.5f) * 0.9f
            val d1 = sqrt((x + 1.5f) * (x + 1.5f) + (y + 1.0f) * (y + 1.0f))
            val d2 = sqrt((x - 2.0f) * (x - 2.0f) + (y - 1.4f) * (y - 1.4f))
            val nearest = minOf(d1, d2)
            val rssi = (-50 - (nearest * 11f).toInt()).coerceIn(-90, -49)
            demo2Samples.add(
                WifiSampleEntity(
                    sessionId = 0L,
                    timestamp = demo2Start + i * 1000L,
                    x = x,
                    y = y,
                    rssi = rssi,
                    score = HeightMapBuilder.normalizeRssi(rssi),
                    ssid = "Studio_Mesh_Pro",
                    bssid = "D8:47:32:9A:44:10"
                )
            )
        }
        insertDemoWithAssets(
            title = "Studio Office Grid",
            startTime = demo2Start,
            ssid = "Studio_Mesh_Pro",
            bssid = "D8:47:32:9A:44:10",
            pathLength = 38.2f,
            samples = demo2Samples
        )

        settingsRepo.markDemoSeeded()
    }

    private suspend fun insertDemoWithAssets(
        title: String,
        startTime: Long,
        ssid: String,
        bssid: String,
        pathLength: Float,
        samples: List<WifiSampleEntity>
    ) {
        val session = WifiSessionEntity(
            title = title,
            startTime = startTime,
            durationMs = samples.size * 1000L,
            ssid = ssid,
            bssid = bssid,
            sampleCount = samples.size,
            minRssi = samples.minOf { it.rssi },
            maxRssi = samples.maxOf { it.rssi },
            avgRssi = samples.map { it.rssi }.average().toFloat(),
            pathLength = pathLength,
            pdfPath = "",
            thumbnailPath = "",
            isDemo = true
        )
        val id = repository.insertSessionWithSamples(session, samples)
        val saved = repository.getSession(id) ?: return
        val thumbPath = exportManager.renderThumbnail(id, samples)
        val pdfFile = exportManager.exportPdf(saved, samples)
        repository.updateSession(
            saved.copy(
                thumbnailPath = thumbPath,
                pdfPath = pdfFile?.absolutePath ?: ""
            )
        )
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
        viewModelScope.launch {
            delay(2800L)
            if (_toastMessage.value == msg) {
                _toastMessage.value = null
            }
        }
    }

    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
    }

    fun completeWelcome() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepo.markWelcomeSeen() }
            _currentScreen.value = Screen.Home
        }
    }

    fun openWelcomePreview() {
        _currentScreen.value = Screen.Welcome(isPreview = true)
    }

    fun navigateBack() {
        when (val screen = _currentScreen.value) {
            is Screen.Welcome -> if (screen.isPreview) _currentScreen.value = Screen.Settings
            is Screen.SessionDetail -> _currentScreen.value = Screen.History
            is Screen.Mapping -> stopMapping()
            is Screen.History, is Screen.Settings -> _currentScreen.value = Screen.Home
            is Screen.Home -> Unit
        }
    }

    fun setTheme(dark: Boolean) {
        viewModelScope.launch { settingsRepo.setDarkTheme(dark) }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch { settingsRepo.setLanguage(lang) }
    }

    fun setUserHeight(height: Float) {
        viewModelScope.launch { settingsRepo.setUserHeight(height) }
    }

    fun setAccentColor(color: String) {
        viewModelScope.launch { settingsRepo.setAccentColor(color) }
    }

    fun startMapping() {
        mappingEngine.resetSession()
        mappingEngine.start()
        mappingStartTime = System.currentTimeMillis()
        partialDraftSessionId = null
        _activeSessionDuration.value = 0L
        _isMappingActive.value = true
        navigateTo(Screen.Mapping)

        mappingJob?.cancel()
        mappingJob = viewModelScope.launch {
            while (_isMappingActive.value) {
                mappingEngine.sampleWifi()
                _activeSessionDuration.value = System.currentTimeMillis() - mappingStartTime
                delay(1000L)
            }
        }
    }

    fun stopMapping() {
        if (!_isMappingActive.value) {
            navigateTo(Screen.Home)
            return
        }
        _isMappingActive.value = false
        mappingJob?.cancel()
        mappingEngine.stop()

        val recordedSamples = mappingEngine.samples.value
        val recordedSsid = mappingEngine.currentSsid.value.ifBlank { "Wi-Fi" }
        val recordedBssid = mappingEngine.currentBssid.value
        val recordedPathLength = mappingEngine.pathLength.value
        val duration = (System.currentTimeMillis() - mappingStartTime).coerceAtLeast(1000L)

        val draftIdToReplace = partialDraftSessionId
        partialDraftSessionId = null

        viewModelScope.launch {
            if (recordedSamples.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    if (draftIdToReplace != null) {
                        val oldDraft = repository.getSession(draftIdToReplace)
                        if (oldDraft != null) {
                            if (oldDraft.pdfPath.isNotBlank()) runCatching { File(oldDraft.pdfPath).delete() }
                            if (oldDraft.thumbnailPath.isNotBlank()) runCatching { File(oldDraft.thumbnailPath).delete() }
                        }
                        repository.deleteSessionCompletely(draftIdToReplace)
                    }
                    persistRecordedSession(
                        recordedSamples = recordedSamples,
                        recordedSsid = recordedSsid,
                        recordedBssid = recordedBssid,
                        recordedPathLength = recordedPathLength,
                        duration = duration,
                        isPartial = false
                    )
                }
                navigateTo(Screen.History)
            } else {
                navigateTo(Screen.Home)
            }
        }
    }

    /**
     * Saves a partial run snapshot if the user backgrounds or closes the app mid-run.
     */
    fun savePartialRunIfActive() {
        if (!_isMappingActive.value) return
        val recordedSamples = mappingEngine.samples.value
        if (recordedSamples.isEmpty()) return

        val recordedSsid = mappingEngine.currentSsid.value.ifBlank { "Wi-Fi" }
        val recordedBssid = mappingEngine.currentBssid.value
        val recordedPathLength = mappingEngine.pathLength.value
        val duration = (System.currentTimeMillis() - mappingStartTime).coerceAtLeast(1000L)
        val previousDraftId = partialDraftSessionId

        persistenceScope.launch {
            if (previousDraftId != null) {
                val oldDraft = repository.getSession(previousDraftId)
                if (oldDraft != null) {
                    if (oldDraft.pdfPath.isNotBlank()) runCatching { File(oldDraft.pdfPath).delete() }
                    if (oldDraft.thumbnailPath.isNotBlank()) runCatching { File(oldDraft.thumbnailPath).delete() }
                }
                repository.deleteSessionCompletely(previousDraftId)
            }
            partialDraftSessionId = persistRecordedSession(
                recordedSamples = recordedSamples,
                recordedSsid = recordedSsid,
                recordedBssid = recordedBssid,
                recordedPathLength = recordedPathLength,
                duration = duration,
                isPartial = true
            )
        }
    }

    private suspend fun persistRecordedSession(
        recordedSamples: List<com.example.engine.WifiSampleData>,
        recordedSsid: String,
        recordedBssid: String,
        recordedPathLength: Float,
        duration: Long,
        isPartial: Boolean
    ): Long {
        val sampleEntities = recordedSamples.map {
            WifiSampleEntity(
                sessionId = 0L,
                timestamp = it.timestamp,
                x = it.x,
                y = it.y,
                rssi = it.rssi,
                score = it.score,
                ssid = it.ssid,
                bssid = it.bssid
            )
        }
        val title = if (isPartial) "$recordedSsid Survey (Partial)" else "$recordedSsid Survey"
        val tempSession = WifiSessionEntity(
            title = title,
            startTime = mappingStartTime,
            durationMs = duration,
            ssid = recordedSsid,
            bssid = recordedBssid,
            sampleCount = sampleEntities.size,
            minRssi = sampleEntities.minOf { it.rssi },
            maxRssi = sampleEntities.maxOf { it.rssi },
            avgRssi = sampleEntities.map { it.rssi }.average().toFloat(),
            pathLength = recordedPathLength,
            pdfPath = "",
            thumbnailPath = "",
            isDemo = false
        )
        val sessionId = repository.insertSessionWithSamples(tempSession, sampleEntities)
        val inserted = repository.getSession(sessionId)
        if (inserted != null) {
            val thumbPath = exportManager.renderThumbnail(sessionId, sampleEntities)
            val pdfFile = exportManager.exportPdf(inserted, sampleEntities)
            repository.updateSession(
                inserted.copy(
                    thumbnailPath = thumbPath,
                    pdfPath = pdfFile?.absolutePath ?: ""
                )
            )
        }
        return sessionId
    }

    fun loadSessionDetails(sessionId: Long) {
        viewModelScope.launch {
            val samples = withContext(Dispatchers.IO) { repository.getSamples(sessionId) }
            _selectedSessionSamples.value = samples
            navigateTo(Screen.SessionDetail(sessionId))
        }
    }

    fun exportSessionFormat(
        session: WifiSessionEntity,
        format: String,
        savedPrefix: String,
        failedMsg: String
    ) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val samples = repository.getSamples(session.id)
                when (format) {
                    "PDF" -> exportManager.exportPdf(session, samples)
                    "PNG" -> exportManager.exportPng(session, samples)
                    "JPG" -> exportManager.exportJpg(session, samples)
                    "SVG" -> exportManager.exportSvg(session, samples)
                    "CSV" -> exportManager.exportCsv(session, samples)
                    else -> null
                }
            }
            if (file != null) {
                showToast("$savedPrefix${file.name}")
            } else {
                showToast(failedMsg)
            }
        }
    }

    fun deleteSession(session: WifiSessionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            // Delete stored PDF and thumbnail files from app storage
            if (session.pdfPath.isNotBlank()) {
                runCatching { File(session.pdfPath).delete() }
            }
            if (session.thumbnailPath.isNotBlank()) {
                runCatching { File(session.thumbnailPath).delete() }
            }
            repository.deleteSessionCompletely(session.id)
        }
    }

    fun deleteAllSessions() {
        viewModelScope.launch(Dispatchers.IO) {
            val all = repository.getAllSessionsOnce()
            all.forEach { session ->
                if (session.pdfPath.isNotBlank()) runCatching { File(session.pdfPath).delete() }
                if (session.thumbnailPath.isNotBlank()) runCatching { File(session.thumbnailPath).delete() }
            }
            repository.deleteAllSessionsCompletely()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (_isMappingActive.value) {
            savePartialRunIfActive()
            mappingEngine.stop()
        }
    }
}
