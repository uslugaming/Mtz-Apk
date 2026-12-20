package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.ThemeEntity
import com.example.data.db.ThemeRepository
import com.example.data.mtz.MtzArchiveEngine
import com.example.data.platform.ThemeManagerBridge
import com.example.data.platform.WallpaperTarget
import com.example.domain.model.ConversionLogEntry
import com.example.domain.model.ConversionOptions
import com.example.domain.model.ConversionResult
import com.example.domain.model.DeviceCompatInfo
import com.example.domain.model.LogSeverity
import com.example.domain.model.MtzComponentType
import com.example.domain.model.MtzInspection
import com.example.domain.model.TargetProfile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StudioTab {
    STUDIO, LIBRARY, GUIDE
}

sealed interface StudioPhase {
    data object Idle : StudioPhase
    data class Loading(val message: String) : StudioPhase
    data class Inspecting(val inspection: MtzInspection) : StudioPhase
    data class Converting(val progress: Float, val stepMessage: String) : StudioPhase
    data class Converted(val result: ConversionResult) : StudioPhase
    data class Error(val message: String) : StudioPhase
}

data class XmlViewerState(
    val title: String,
    val content: String,
    val rawContent: String? = null
)

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.STUDIO,
    val phase: StudioPhase = StudioPhase.Idle,
    val options: ConversionOptions = ConversionOptions(),
    val deviceInfo: DeviceCompatInfo? = null,
    val xmlViewer: XmlViewerState? = null,
    val selectedWallpaperPath: String? = null,
    val pendingExportPath: String? = null,
    val pendingExportFileName: String? = null,
    val libraryQuery: String = "",
    val themeToDelete: ThemeEntity? = null
)

class MtzViewModel(
    application: Application,
    private val repository: ThemeRepository,
    private val archiveEngine: MtzArchiveEngine,
    private val bridge: ThemeManagerBridge
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        StudioUiState(deviceInfo = bridge.inspectDevice())
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val savedThemes: StateFlow<List<ThemeEntity>> = repository.allThemes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun updateLibraryQuery(query: String) {
        _uiState.update { it.copy(libraryQuery = query) }
    }

    fun importMtzUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = StudioTab.STUDIO,
                    phase = StudioPhase.Loading("MTZ arşivi okunuyor…")
                )
            }
            try {
                val displayName = bridge.getDisplayName(uri)
                val cachedFile = archiveEngine.copyUriToCache(uri, displayName)
                val inspection = archiveEngine.inspectArchive(cachedFile, displayName)
                applyInspectionState(inspection)
            } catch (e: IllegalArgumentException) {
                _uiState.update {
                    it.copy(phase = StudioPhase.Error("Seçilen dosya geçerli bir MTZ / ZIP arşivi değil."))
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Error(
                            "Dosya okunurken hata oluştu: ${e.message ?: "Bilinmeyen hata"}"
                        )
                    )
                }
            }
        }
    }

    fun loadSampleMtz() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = StudioTab.STUDIO,
                    phase = StudioPhase.Loading("Örnek eski sürüm MTZ paketi oluşturuluyor…")
                )
            }
            try {
                val sampleFile = archiveEngine.createSampleMtzFile()
                val inspection = archiveEngine.inspectArchive(sampleFile, sampleFile.name)
                applyInspectionState(inspection)
                _messages.tryEmit("Örnek legacy MTZ yüklendi — gerçek XML ve görsel analizi tamamlandı.")
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(phase = StudioPhase.Error("Örnek MTZ oluşturulamadı: ${e.message}"))
                }
            }
        }
    }

    private fun applyInspectionState(inspection: MtzInspection) {
        val defaultProfile = when (inspection.metadata.uiVersion.toIntOrNull()) {
            in 1..13 -> TargetProfile.HYPEROS_2
            14 -> TargetProfile.HYPEROS_1
            else -> TargetProfile.HYPEROS_2
        }
        val allTypes = inspection.components.map { it.type }.toSet()
        _uiState.update {
            it.copy(
                phase = StudioPhase.Inspecting(inspection),
                options = it.options.copy(
                    targetProfile = defaultProfile,
                    customTitle = inspection.metadata.title,
                    customAuthor = inspection.metadata.author,
                    customDesigner = inspection.metadata.designer,
                    customVersion = inspection.metadata.version,
                    selectedComponents = allTypes
                )
            )
        }
    }

    fun updateProfile(profile: TargetProfile) {
        _uiState.update { it.copy(options = it.options.copy(targetProfile = profile)) }
    }

    fun updateTitle(title: String) {
        _uiState.update { it.copy(options = it.options.copy(customTitle = title)) }
    }

    fun updateAuthor(author: String) {
        _uiState.update { it.copy(options = it.options.copy(customAuthor = author)) }
    }

    fun updateDesigner(designer: String) {
        _uiState.update { it.copy(options = it.options.copy(customDesigner = designer)) }
    }

    fun updateVersion(version: String) {
        _uiState.update { it.copy(options = it.options.copy(customVersion = version)) }
    }

    fun toggleOption(transform: (ConversionOptions) -> ConversionOptions) {
        _uiState.update { it.copy(options = transform(it.options)) }
    }

    fun toggleComponent(type: MtzComponentType) {
        _uiState.update { state ->
            val current = state.options.selectedComponents.toMutableSet()
            if (current.contains(type)) {
                if (current.size > 1) {
                    current.remove(type)
                } else {
                    _messages.tryEmit("En az bir tema bileşeni seçili kalmalı.")
                }
            } else {
                current.add(type)
            }
            state.copy(options = state.options.copy(selectedComponents = current))
        }
    }

    fun convertCurrentTheme() {
        val currentPhase = _uiState.value.phase
        if (currentPhase !is StudioPhase.Inspecting) return
        val inspection = currentPhase.inspection
        val options = _uiState.value.options

        viewModelScope.launch {
            _uiState.update {
                it.copy(phase = StudioPhase.Converting(0.05f, "Dönüştürme başlatılıyor…"))
            }
            try {
                val result = archiveEngine.convertTheme(
                    inspection = inspection,
                    options = options,
                    onProgress = { progress, message ->
                        _uiState.update {
                            it.copy(phase = StudioPhase.Converting(progress, message))
                        }
                    }
                )
                val savedId = repository.saveConversionResult(result)
                _uiState.update {
                    it.copy(phase = StudioPhase.Converted(result.copy(savedThemeId = savedId)))
                }
                _messages.tryEmit("Tema dönüştürüldü ve arşive kaydedildi!")
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Error(
                            "Dönüştürme başarısız: ${e.message ?: "Bilinmeyen hata"}"
                        )
                    )
                }
            }
        }
    }

    fun openSavedThemeInStudio(entity: ThemeEntity) {
        val logs = entity.logSummary
            .lineSequence()
            .filter { it.isNotBlank() }
            .map { line ->
                val parts = line.split("|", limit = 3)
                ConversionLogEntry(
                    severity = runCatching { LogSeverity.valueOf(parts.getOrNull(0).orEmpty()) }
                        .getOrDefault(LogSeverity.INFO),
                    title = parts.getOrNull(1).orEmpty(),
                    detail = parts.getOrNull(2).orEmpty()
                )
            }
            .toList()
        val wallpapers = entity.wallpaperPathsCsv
            .split("|")
            .filter { it.isNotBlank() }

        val result = ConversionResult(
            savedThemeId = entity.id,
            title = entity.title,
            author = entity.author,
            profileLabel = entity.profileLabel,
            outputFilePath = entity.outputFilePath,
            outputFileName = entity.outputFileName,
            outputSizeBytes = entity.outputSizeBytes,
            originalSizeBytes = entity.originalSizeBytes,
            generatedXml = entity.generatedXml,
            logs = logs,
            previewFilePath = entity.previewFilePath,
            wallpaperFilePaths = wallpapers,
            fixedIssuesCount = entity.fixedIssuesCount,
            componentsCount = entity.componentsCount
        )
        _uiState.update {
            it.copy(
                activeTab = StudioTab.STUDIO,
                phase = StudioPhase.Converted(result)
            )
        }
    }

    fun resetStudio() {
        _uiState.update {
            it.copy(
                phase = StudioPhase.Idle,
                xmlViewer = null,
                selectedWallpaperPath = null
            )
        }
    }

    fun openXmlViewer(title: String, content: String, rawContent: String? = null) {
        _uiState.update { it.copy(xmlViewer = XmlViewerState(title, content, rawContent)) }
    }

    fun closeXmlViewer() {
        _uiState.update { it.copy(xmlViewer = null) }
    }

    fun copyXmlToClipboard(xml: String) {
        bridge.copyToClipboard("MTZ description.xml", xml)
        _messages.tryEmit("XML panoya kopyalandı.")
    }

    fun openWallpaperSheet(path: String) {
        _uiState.update { it.copy(selectedWallpaperPath = path) }
    }

    fun closeWallpaperSheet() {
        _uiState.update { it.copy(selectedWallpaperPath = null) }
    }

    fun applyWallpaper(path: String, target: WallpaperTarget) {
        viewModelScope.launch {
            val res = bridge.applyWallpaper(path, target)
            if (res.isSuccess) {
                val label = when (target) {
                    WallpaperTarget.HOME -> "ana ekrana"
                    WallpaperTarget.LOCK -> "kilit ekranına"
                    WallpaperTarget.BOTH -> "ana ve kilit ekranına"
                }
                _messages.tryEmit("Duvar kağıdı $label uygulandı!")
                _uiState.update { it.copy(selectedWallpaperPath = null) }
            } else {
                _messages.tryEmit("Duvar kağıdı uygulanamadı: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun openInThemeManager(filePath: String) {
        val result = bridge.openInThemeManager(filePath)
        result.onSuccess { direct ->
            if (direct) {
                _messages.tryEmit("Yerel Tema Yöneticisine aktarıldı.")
            } else {
                _messages.tryEmit("Doğrudan Tema Yöneticisi bulunamadı; paylaşım menüsü açıldı.")
            }
        }.onFailure { err ->
            _messages.tryEmit("Aktarım hatası: ${err.message}")
        }
    }

    fun shareMtz(filePath: String, title: String) {
        bridge.shareMtz(filePath, title).onFailure {
            _messages.tryEmit("Paylaşılamadı: ${it.message}")
        }
    }

    fun openNativeThemeManagerApp() {
        bridge.openNativeThemeManagerApp().onFailure {
            _messages.tryEmit(it.message ?: "Tema Yöneticisi açılamadı.")
        }
    }

    fun prepareExport(filePath: String, fileName: String) {
        _uiState.update {
            it.copy(
                pendingExportPath = filePath,
                pendingExportFileName = fileName
            )
        }
    }

    fun completeExport(destUri: Uri?) {
        val sourcePath = _uiState.value.pendingExportPath
        _uiState.update { it.copy(pendingExportPath = null, pendingExportFileName = null) }
        if (destUri == null || sourcePath == null) return
        viewModelScope.launch {
            bridge.exportToUri(sourcePath, destUri)
                .onSuccess { _messages.tryEmit("MTZ dosyası seçilen konuma kaydedildi.") }
                .onFailure { _messages.tryEmit("Kaydetme başarısız: ${it.message}") }
        }
    }

    fun requestDeleteTheme(theme: ThemeEntity) {
        _uiState.update { it.copy(themeToDelete = theme) }
    }

    fun cancelDeleteTheme() {
        _uiState.update { it.copy(themeToDelete = null) }
    }

    fun confirmDeleteTheme() {
        val target = _uiState.value.themeToDelete ?: return
        _uiState.update { it.copy(themeToDelete = null) }
        viewModelScope.launch {
            repository.deleteTheme(target)
            _messages.tryEmit("\"${target.title}\" arşivden silindi.")
        }
    }

    class Factory(
        private val application: Application,
        private val repository: ThemeRepository,
        private val archiveEngine: MtzArchiveEngine,
        private val bridge: ThemeManagerBridge
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MtzViewModel(application, repository, archiveEngine, bridge) as T
        }
    }
}
