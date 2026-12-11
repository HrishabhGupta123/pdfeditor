package com.propdf.editor.ui.viewer

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.propdf.editor.ProPdfApp
import com.propdf.editor.domain.AcroFormFieldInfo
import com.propdf.editor.domain.AnnotationRecord
import com.propdf.editor.domain.AnnotationRecordCategory
import com.propdf.editor.domain.AnnotationTool
import com.propdf.editor.domain.CompressionPreset
import com.propdf.editor.domain.DetectedHeaderFooter
import com.propdf.editor.domain.HFAlign
import com.propdf.editor.domain.HeaderFooterConfig
import com.propdf.editor.domain.PageNumberFormat
import com.propdf.editor.domain.ParagraphStyle
import com.propdf.editor.domain.PdfGraphicObject
import com.propdf.editor.domain.PdfDetectedTable
import com.propdf.editor.domain.PdfOutlineItem
import com.propdf.editor.domain.PdfAnnotationKind
import com.propdf.editor.domain.PdfSavedAnnotation
import com.propdf.editor.domain.PdfOverlay
import com.propdf.editor.domain.PdfSearchMatch
import com.propdf.editor.domain.PdfTextAlign
import com.propdf.editor.domain.PdfTextBlock
import com.propdf.editor.domain.StampType
import com.propdf.editor.domain.StyledParagraph
import com.propdf.editor.domain.DetectedWatermark
import com.propdf.editor.domain.LinkDraftConfig
import com.propdf.editor.domain.PdfLinkAnnotation
import com.propdf.editor.domain.SensitiveMatch
import com.propdf.editor.domain.WatermarkConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

enum class PdfViewMode {
    CONTINUOUS,
    SINGLE_PAGE,
    READING_MODE
}

data class PdfViewerUiState(
    val filePath: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val isStarred: Boolean = false,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val nightMode: Boolean = false,
    val viewMode: PdfViewMode = PdfViewMode.CONTINUOUS,
    val readingModeText: String = "",
    val isSpeaking: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val statusMessage: String? = null,
    val activeTool: AnnotationTool = AnnotationTool.NONE,
    val activeColorArgb: Int = 0xFFDC2626.toInt(),
    val outline: List<PdfOutlineItem> = emptyList(),
    val searchResults: List<PdfSearchMatch> = emptyList(),
    val formFields: List<AcroFormFieldInfo> = emptyList(),
    val overlays: List<PdfOverlay> = emptyList(),
    val textBlocksByPage: Map<Int, List<PdfTextBlock>> = emptyMap(),
    val selectedBlockId: String? = null,
    val graphicObjectsByPage: Map<Int, List<PdfGraphicObject>> = emptyMap(),
    val selectedObjectId: String? = null,
    val selectedImageOverlayId: String? = null,
    val detectedPageNumberBlocks: Map<Int, PdfTextBlock> = emptyMap(),
    val detectedWatermark: DetectedWatermark = DetectedWatermark(isPresent = false),
    val isDetectingWatermark: Boolean = false,
    val isLoadingLinks: Boolean = false,
    val linksByPage: Map<Int, List<PdfLinkAnnotation>> = emptyMap(),
    val savedAnnotationsByPage: Map<Int, List<PdfSavedAnnotation>> = emptyMap(),
    val isPasswordRequired: Boolean = false,
    val isEncrypted: Boolean = false,
    val passwordError: String? = null,
    val sensitiveMatches: List<SensitiveMatch> = emptyList(),
    val pageBitmaps: Map<Int, Bitmap> = emptyMap(),
    val reloadVersion: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

class PdfViewerViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ProPdfApp).container
    private val pdfEngine = container.pdfEngine
    private val securityEngine = container.securityEngine
    private val converterEngine = container.converterEngine
    private val ocrEngine = container.ocrEngine
    private val fileRepo = container.fileRepository

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    val savedSignatures = fileRepo.observeSignatures()

    private val undoStack = mutableListOf<List<PdfOverlay>>()
    private val redoStack = mutableListOf<List<PdfOverlay>>()
    private val stripBitmapJobs = mutableMapOf<Int, kotlinx.coroutines.Job>()
    private val extractedTextPages = mutableSetOf<Int>()

    private fun mergeExtractedBlocks(
        blocksMap: MutableMap<Int, List<PdfTextBlock>>,
        pageIndex: Int,
        pdfBlocks: List<PdfTextBlock>
    ) {
        val synthetic = blocksMap[pageIndex].orEmpty().filter {
            it.id.startsWith("hf_txt_") || it.id.startsWith("hf_num_") || it.id.startsWith("user_txt_")
        }
        blocksMap[pageIndex] = pdfBlocks + synthetic
        extractedTextPages.add(pageIndex)
    }
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(application) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ttsReady = true
            }
        }
    }

    fun loadDocument(path: String) {
        val file = File(path)
        if (!file.exists()) {
            _uiState.update { it.copy(statusMessage = "File not found") }
            return
        }
        extractedTextPages.clear()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    filePath = path,
                    fileName = file.name,
                    isBusy = true,
                    busyMessage = "Loading...",
                    pageBitmaps = emptyMap()
                )
            }
            val count = pdfEngine.getPageCount(file)
            if (count == 0 && securityEngine.isPdfPasswordProtected(file)) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        isPasswordRequired = true,
                        isEncrypted = true,
                        passwordError = null
                    )
                }
                return@launch
            }
            val encrypted = securityEngine.isPdfEncrypted(file)
            val outline = pdfEngine.extractOutline(file)
            val forms = pdfEngine.getFormFields(file)
            val savedNotes = pdfEngine.extractSavedAnnotations(file)
            val entity = fileRepo.registerPdfFile(file, file.name)
            _uiState.update {
                it.copy(
                    fileSizeBytes = file.length(),
                    isStarred = entity.isStarred,
                    pageCount = count,
                    isEncrypted = encrypted,
                    outline = outline,
                    formFields = forms,
                    overlays = savedNotes,
                    isBusy = false,
                    busyMessage = null
                )
            }
        }
    }

    fun requestPageBitmap(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank() || _uiState.value.pageBitmaps.containsKey(pageIndex)) return
        val pageDeletedAnns = _uiState.value.overlays.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>().filter { it.pageIndex == pageIndex }
        val hasStrippedEdits = isEditingWatermarkPreview || _uiState.value.overlays.any {
            (it.pageIndex == pageIndex && (it is PdfOverlay.ReplaceTextBlock || it is PdfOverlay.MoveGraphicObject || it is PdfOverlay.LinkOverlay || it is PdfOverlay.DeleteNativeAnnotation)) ||
                (it is PdfOverlay.WatermarkOverlay && (it.config.targetPages == null || it.config.targetPages.contains(pageIndex)))
        }
        if (hasStrippedEdits) {
            refreshStrippedPageBitmap(pageIndex)
            return
        }
        viewModelScope.launch {
            val bmp = pdfEngine.renderPage(File(path), pageIndex, 1080) ?: return@launch
            _uiState.update { state ->
                state.copy(pageBitmaps = state.pageBitmaps + (pageIndex to bmp))
            }
        }
    }

    fun setCurrentPage(pageIndex: Int) {
        _uiState.update { it.copy(currentPage = pageIndex) }
        viewModelScope.launch {
            if (_uiState.value.filePath.isNotBlank()) {
                fileRepo.updateReadingProgress(_uiState.value.filePath, pageIndex)
            }
        }
    }

    fun toggleNightMode() {
        _uiState.update { it.copy(nightMode = !it.nightMode) }
    }

    fun setViewMode(mode: PdfViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
        if (mode == PdfViewMode.READING_MODE) {
            refreshReadingModeText(_uiState.value.currentPage)
        }
    }

    fun refreshReadingModeText(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        viewModelScope.launch {
            val text = pdfEngine.extractPageText(File(path), pageIndex)
            _uiState.update {
                it.copy(readingModeText = text.ifBlank { "No selectable text on page ${pageIndex + 1}." })
            }
        }
    }

    fun toggleStar() {
        val state = _uiState.value
        if (state.filePath.isBlank()) return
        viewModelScope.launch {
            fileRepo.toggleStar(state.filePath, state.isStarred)
            _uiState.update { it.copy(isStarred = !it.isStarred) }
        }
    }

    fun compressCurrentPdf(preset: CompressionPreset) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_cmp_${System.currentTimeMillis()}.pdf")
            securityEngine.compressPdf(file, tempOut, preset)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    fileRepo.registerPdfFile(file, file.name)
                    _uiState.update {
                        it.copy(
                            fileSizeBytes = file.length(),
                            pageBitmaps = emptyMap(),
                            reloadVersion = it.reloadVersion + 1,
                            isBusy = false, busyMessage = null,
                            statusMessage = "Compressed (${file.length() / 1024} KB)"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "Compress failed: ${err.message}") }
                }
        }
    }

    fun unlockCurrentPdf(password: String) {
        val file = File(_uiState.value.filePath)
        if (!file.exists() || password.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Unlocking PDF...", passwordError = null) }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_unlock_${System.currentTimeMillis()}.pdf")
            securityEngine.unlockPdf(file, tempOut, password)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val count = pdfEngine.getPageCount(file)
                    val outline = pdfEngine.extractOutline(file)
                    val forms = pdfEngine.getFormFields(file)
                    val savedNotes = pdfEngine.extractSavedAnnotations(file)
                    val entity = fileRepo.registerPdfFile(file, file.name)
                    _uiState.update {
                        it.copy(
                            fileSizeBytes = file.length(),
                            isStarred = entity.isStarred,
                            pageCount = count,
                            outline = outline,
                            formFields = forms,
                            overlays = savedNotes,
                            pageBitmaps = emptyMap(),
                            reloadVersion = it.reloadVersion + 1,
                            isPasswordRequired = false,
                            isEncrypted = false,
                            passwordError = null,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "PDF unlocked"
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyMessage = null,
                            passwordError = "Incorrect password"
                        )
                    }
                }
        }
    }

    fun addBookmark(title: String, pageIndex: Int) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Adding bookmark...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_bm_${System.currentTimeMillis()}.pdf")
            pdfEngine.addBookmark(file, tempOut, title, pageIndex)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val outline = pdfEngine.extractOutline(file)
                    _uiState.update { it.copy(outline = outline, isBusy = false, busyMessage = null, statusMessage = "Bookmark added") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "Bookmark failed: ${err.message}") }
                }
        }
    }

    fun renameBookmark(oldTitle: String, pageIndex: Int, newTitle: String) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_bm_ren_${System.currentTimeMillis()}.pdf")
            pdfEngine.renameBookmark(file, tempOut, oldTitle, pageIndex, newTitle)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val outline = pdfEngine.extractOutline(file)
                    _uiState.update { it.copy(outline = outline, isBusy = false, busyMessage = null, statusMessage = "Bookmark updated") }
                }
                .onFailure { _uiState.update { s -> s.copy(isBusy = false, busyMessage = null) } }
        }
    }

    fun removeBookmark(title: String, pageIndex: Int) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_bm_rm_${System.currentTimeMillis()}.pdf")
            pdfEngine.removeBookmark(file, tempOut, title, pageIndex)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val outline = pdfEngine.extractOutline(file)
                    _uiState.update { it.copy(outline = outline, isBusy = false, busyMessage = null, statusMessage = "Bookmark removed") }
                }
                .onFailure { _uiState.update { s -> s.copy(isBusy = false, busyMessage = null) } }
        }
    }

    fun scanSensitiveInfo() {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Scanning sensitive info...") }
            val matches = pdfEngine.detectSensitiveInfo(file)
            _uiState.update {
                it.copy(
                    sensitiveMatches = matches,
                    isBusy = false,
                    busyMessage = null,
                    statusMessage = if (matches.isEmpty()) "No sensitive info detected" else "${matches.size} sensitive item(s) found"
                )
            }
        }
    }

    fun stageSensitiveRedaction(match: SensitiveMatch) {
        addOverlay(
            PdfOverlay.BoxAnnotation(
                id = "redact_${match.id}_${System.currentTimeMillis()}",
                pageIndex = match.pageIndex,
                type = AnnotationTool.REDACT,
                rect = RectF(match.rect),
                colorArgb = android.graphics.Color.BLACK,
                noteText = match.label
            )
        )
        _uiState.update { s ->
            s.copy(sensitiveMatches = s.sensitiveMatches.filterNot { it.id == match.id })
        }
    }

    fun stageAllSensitiveRedactions() {
        val matches = _uiState.value.sensitiveMatches
        if (matches.isEmpty()) return
        matches.forEach { m ->
            addOverlay(
                PdfOverlay.BoxAnnotation(
                    id = "redact_${m.id}_${System.currentTimeMillis()}",
                    pageIndex = m.pageIndex,
                    type = AnnotationTool.REDACT,
                    rect = RectF(m.rect),
                    colorArgb = android.graphics.Color.BLACK,
                    noteText = m.label
                )
            )
        }
        _uiState.update { it.copy(sensitiveMatches = emptyList()) }
    }

    fun applyPermanentRedactions() {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        val redactions = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.BoxAnnotation>()
            .filter { it.type == AnnotationTool.REDACT }
            .groupBy({ it.pageIndex }, { it.rect })
        if (redactions.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying permanent redactions...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_redact_${System.currentTimeMillis()}.pdf")
            securityEngine.redactPdf(getApplication(), file, tempOut, redactions)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    _uiState.update { s ->
                        s.copy(
                            overlays = s.overlays.filterNot { it is PdfOverlay.BoxAnnotation && it.type == AnnotationTool.REDACT },
                            pageBitmaps = emptyMap(),
                            textBlocksByPage = emptyMap(),
                            reloadVersion = s.reloadVersion + 1,
                            activeTool = AnnotationTool.NONE,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Permanent redaction applied"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "Redaction failed: ${err.message}") }
                }
        }
    }

    fun protectCurrentPdf(password: String) {
        val file = File(_uiState.value.filePath)
        if (!file.exists() || password.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val out = fileRepo.uniqueFile(fileRepo.workspaceDir, "${file.nameWithoutExtension}_protected.pdf")
            securityEngine.protectPdf(file, out, password, password)
                .onSuccess {
                    fileRepo.registerPdfFile(it, it.name)
                    _uiState.update { s ->
                        s.copy(isBusy = false, busyMessage = null, statusMessage = "Saved protected copy: ${it.name}")
                    }
                }
                .onFailure { err ->
                    _uiState.update { s -> s.copy(isBusy = false, busyMessage = null, statusMessage = "Protect failed: ${err.message}") }
                }
        }
    }

    private var isEditingWatermarkPreview: Boolean = false

    fun setWatermarkEditingPreview(active: Boolean) {
        if (isEditingWatermarkPreview == active) return
        isEditingWatermarkPreview = active
        _uiState.value.pageBitmaps.keys.toList().forEach { refreshStrippedPageBitmap(it) }
    }

    fun detectCurrentWatermark() {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDetectingWatermark = true) }
            val detected = securityEngine.detectWatermark(file)
            _uiState.update { it.copy(detectedWatermark = detected, isDetectingWatermark = false) }
        }
    }

    fun stageWatermarkOverlay(config: WatermarkConfig, isDeleted: Boolean = false) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val wmOverlay = PdfOverlay.WatermarkOverlay(
            id = "wm_${System.currentTimeMillis()}",
            pageIndex = _uiState.value.currentPage,
            config = config,
            isDeleted = isDeleted
        )
        _uiState.update { state ->
            val allPages = (0 until state.pageCount.coerceAtLeast(1)).toSet()
            val updatedOverlays = if (isDeleted && config.targetPages == null) {
                state.overlays.filterNot { it is PdfOverlay.WatermarkOverlay } + wmOverlay
            } else {
                val newPages = config.targetPages ?: allPages
                val remaining = state.overlays.mapNotNull { ov ->
                    if (ov !is PdfOverlay.WatermarkOverlay) {
                        ov
                    } else {
                        val prevPages = ov.config.targetPages ?: allPages
                        val left = prevPages - newPages
                        if (left.isEmpty()) null else ov.copy(config = ov.config.copy(targetPages = left))
                    }
                }
                remaining + wmOverlay
            }
            val anyActive = updatedOverlays.any { it is PdfOverlay.WatermarkOverlay && !it.isDeleted }
            state.copy(
                overlays = updatedOverlays,
                canUndo = true,
                canRedo = false,
                detectedWatermark = if (isDeleted && config.targetPages == null) {
                    DetectedWatermark(isPresent = false)
                } else if (!anyActive && isDeleted) {
                    DetectedWatermark(isPresent = false)
                } else {
                    DetectedWatermark(
                        isPresent = true,
                        summary = if (config.imageUri != null) "Image watermark" else "\"${config.text}\"",
                        config = config,
                        detectedPages = config.targetPages ?: allPages
                    )
                }
            )
        }
        val loadedPages = _uiState.value.pageBitmaps.keys.toSet()
        val affectedPages = (config.targetPages ?: loadedPages).intersect(loadedPages)
        affectedPages.forEach { refreshStrippedPageBitmap(it) }
    }

    fun stageLinkOverlay(
        draft: LinkDraftConfig,
        currentPage: Int,
        targetPages: Set<Int>? = null,
        isDeleted: Boolean = false
    ) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val pages = targetPages ?: (0 until _uiState.value.pageCount.coerceAtLeast(1)).toSet()
        val newOverlays = pages.map { pIdx ->
            val id = if (pIdx == currentPage && draft.editingLinkId != null) {
                draft.editingLinkId
            } else {
                "lnk_${pIdx}_${System.currentTimeMillis()}"
            }
            val ann = PdfLinkAnnotation(
                id = id,
                pageIndex = pIdx,
                rect = RectF(draft.rect),
                targetType = draft.targetType,
                url = draft.url,
                targetPage = draft.targetPage,
                labelText = draft.labelText,
                style = draft.style,
                colorArgb = draft.colorArgb
            )
            PdfOverlay.LinkOverlay(
                id = id,
                pageIndex = pIdx,
                link = ann,
                originalRect = when {
                    pIdx == currentPage -> draft.originalRect
                    isDeleted -> RectF(draft.rect)
                    else -> null
                },
                isDeleted = isDeleted
            )
        }
        val targetIds = newOverlays.map { it.id }.toSet()
        _uiState.update { state ->
            val filtered = state.overlays.filterNot {
                it is PdfOverlay.LinkOverlay && it.id in targetIds
            }
            state.copy(
                overlays = filtered + newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        pages.filter { it in _uiState.value.pageBitmaps }.forEach { refreshStrippedPageBitmap(it) }
    }

    fun applyWatermark(config: WatermarkConfig) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        if (config.text.isBlank() && config.imageUri.isNullOrBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying watermark...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_wm_${System.currentTimeMillis()}.pdf")
            securityEngine.addWatermark(file, tempOut, config, getApplication())
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val detected = securityEngine.detectWatermark(file)
                    _uiState.update {
                        it.copy(
                            pageBitmaps = emptyMap(),
                            reloadVersion = it.reloadVersion + 1,
                            detectedWatermark = detected,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Watermark applied"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, busyMessage = null, statusMessage = "Watermark failed: ${err.message}")
                    }
                }
        }
    }

    fun removeCurrentWatermark(targetPages: Set<Int>? = null) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Removing watermark...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_wm_rm_${System.currentTimeMillis()}.pdf")
            securityEngine.removeWatermark(file, tempOut, targetPages)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val detected = securityEngine.detectWatermark(file)
                    _uiState.update {
                        it.copy(
                            pageBitmaps = emptyMap(),
                            reloadVersion = it.reloadVersion + 1,
                            detectedWatermark = detected,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Watermark removed"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, busyMessage = null, statusMessage = "Remove failed: ${err.message}")
                    }
                }
        }
    }

    fun addWatermarkToCurrentPdf(text: String) {
        applyWatermark(WatermarkConfig(text = text))
    }

    fun loadPageAnnotations(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank() || _uiState.value.savedAnnotationsByPage.containsKey(pageIndex)) return
        viewModelScope.launch {
            val anns = pdfEngine.extractPageAnnotations(File(path), pageIndex)
            _uiState.update { it.copy(savedAnnotationsByPage = it.savedAnnotationsByPage + (pageIndex to anns)) }
        }
    }

    fun loadLinks(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLinks = true) }
            val links = pdfEngine.extractLinks(File(path), pageIndex)
            _uiState.update { it.copy(linksByPage = it.linksByPage + (pageIndex to links), isLoadingLinks = false) }
        }
    }

    fun saveLink(draft: LinkDraftConfig, currentPage: Int, targetPages: Set<Int>? = null) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Saving link...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_lnk_${System.currentTimeMillis()}.pdf")
            pdfEngine.saveLinkAnnotation(file, tempOut, draft, currentPage, targetPages)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val links = pdfEngine.extractLinks(file, currentPage)
                    _uiState.update {
                        it.copy(
                            pageBitmaps = emptyMap(),
                            linksByPage = mapOf(currentPage to links),
                            reloadVersion = it.reloadVersion + 1,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Link saved"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, busyMessage = null, statusMessage = "Link failed: ${err.message}")
                    }
                }
        }
    }

    fun removeLink(link: PdfLinkAnnotation) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Removing link...") }
            val tempOut = File(getApplication<Application>().cacheDir, "tmp_lnk_rm_${System.currentTimeMillis()}.pdf")
            pdfEngine.removeLinkAnnotation(file, tempOut, link)
                .onSuccess {
                    tempOut.copyTo(file, overwrite = true)
                    tempOut.delete()
                    val links = pdfEngine.extractLinks(file, link.pageIndex)
                    _uiState.update {
                        it.copy(
                            pageBitmaps = emptyMap(),
                            linksByPage = it.linksByPage + (link.pageIndex to links),
                            reloadVersion = it.reloadVersion + 1,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Link removed"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, busyMessage = null, statusMessage = "Remove failed: ${err.message}")
                    }
                }
        }
    }

    fun setTool(tool: AnnotationTool) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                selectedBlockId = if (tool == AnnotationTool.EDIT_EXISTING_TEXT) it.selectedBlockId else null,
                selectedObjectId = if (tool == AnnotationTool.EDIT_OBJECTS) it.selectedObjectId else null
            )
        }
        if (tool == AnnotationTool.EDIT_EXISTING_TEXT) {
            loadTextBlocks(_uiState.value.currentPage)
        } else if (tool == AnnotationTool.EDIT_OBJECTS) {
            loadGraphicObjects(_uiState.value.currentPage)
            loadTextBlocks(_uiState.value.currentPage)
        } else if (tool == AnnotationTool.EDIT_TABLES) {
            loadTextBlocks(_uiState.value.currentPage)
            loadGraphicObjects(_uiState.value.currentPage)
        } else if (tool == AnnotationTool.INK) {
            loadGraphicObjects(_uiState.value.currentPage)
        } else if (tool == AnnotationTool.HIGHLIGHT || tool == AnnotationTool.UNDERLINE || tool == AnnotationTool.STRIKETHROUGH) {
            loadTextBlocks(_uiState.value.currentPage)
            loadGraphicObjects(_uiState.value.currentPage)
        }
    }

    fun selectTextBlock(blockId: String?) {
        _uiState.update { it.copy(selectedBlockId = blockId) }
    }

    private fun movedOrDeletedGraphicRects(pageIndex: Int): List<RectF> {
        return _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .filter { it.pageIndex == pageIndex && !it.isDuplicate && (it.isDeleted || it.targetRect != it.originalRect) }
            .map { it.originalRect }
    }

    fun prepareInlineEdit(block: PdfTextBlock) {
        val pageIdx = block.pageIndex
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        val existingRects = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .filter { it.pageIndex == pageIdx }
            .map { it.originalRect }
        if (existingRects.any { it == block.rect }) return
        val allRects = existingRects + block.rect
        val graphicRects = movedOrDeletedGraphicRects(pageIdx)
        stripBitmapJobs[pageIdx]?.cancel()
        stripBitmapJobs[pageIdx] = viewModelScope.launch {
            val bmp = pdfEngine.renderPageWithStrippedText(File(path), pageIdx, allRects, 1080, graphicRects)
                ?: return@launch
            _uiState.update { state ->
                state.copy(pageBitmaps = state.pageBitmaps + (pageIdx to bmp))
            }
        }
    }

    fun restoreUneditedPageBitmap(pageIndex: Int, block: PdfTextBlock?) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        if (block != null) {
            val hasOverlay = _uiState.value.overlays
                .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .any { it.blockId == block.id }
            if (hasOverlay) return
        }
        val committedRects = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .filter { it.pageIndex == pageIndex }
            .map { it.originalRect }
        val graphicRects = movedOrDeletedGraphicRects(pageIndex)
        stripBitmapJobs[pageIndex]?.cancel()
        stripBitmapJobs[pageIndex] = viewModelScope.launch {
            val bmp = if (committedRects.isEmpty() && graphicRects.isEmpty()) {
                pdfEngine.renderPage(File(path), pageIndex, 1080)
            } else {
                pdfEngine.renderPageWithStrippedText(File(path), pageIndex, committedRects, 1080, graphicRects)
            } ?: return@launch
            _uiState.update { state ->
                state.copy(pageBitmaps = state.pageBitmaps + (pageIndex to bmp))
            }
        }
    }

    fun selectGraphicObject(objectId: String?) {
        _uiState.update { it.copy(selectedObjectId = objectId) }
    }

    private val extractionMutex = kotlinx.coroutines.sync.Mutex()
    private val loadingGraphicPages = mutableSetOf<Int>()

    private var visiblePages: Set<Int> = setOf(0)

    fun updateVisiblePages(pages: Set<Int>) {
        if (pages.isNotEmpty()) {
            visiblePages = pages
        }
    }

    private fun pruneOffscreenCaches(centerPage: Int) {
        val keepSet = if (visiblePages.isNotEmpty()) visiblePages else setOf(centerPage)
        extractedTextPages.removeAll { it !in keepSet }
        _uiState.update { state ->
            val editedPages = state.overlays.map { it.pageIndex }.toSet()
            val prunedText = state.textBlocksByPage.filterKeys { it in keepSet || it in editedPages }
            val prunedObjs = state.graphicObjectsByPage.filterKeys { it in keepSet || it in editedPages }
            state.copy(
                textBlocksByPage = prunedText,
                graphicObjectsByPage = prunedObjs
            )
        }
    }

    fun loadGraphicObjects(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank() || _uiState.value.graphicObjectsByPage.containsKey(pageIndex) || !loadingGraphicPages.add(pageIndex)) return
        viewModelScope.launch {
            try {
                extractionMutex.lock()
                val objs = try {
                    pdfEngine.extractGraphicObjects(File(path), pageIndex)
                } finally {
                    extractionMutex.unlock()
                }
                _uiState.update { state ->
                    state.copy(graphicObjectsByPage = state.graphicObjectsByPage + (pageIndex to objs))
                }
                pruneOffscreenCaches(_uiState.value.currentPage)
            } finally {
                loadingGraphicPages.remove(pageIndex)
            }
        }
    }

    fun loadHeaderFooterBlocksAllPages() {
        // Lazy-loaded per visible page and on sync to prevent memory spikes on large PDFs.
    }

    private var hfTextSyncJob: kotlinx.coroutines.Job? = null

    fun syncHeaderFooterTextBlockAcrossPages(
        sourceBlock: PdfTextBlock,
        newText: String,
        fontName: String,
        fontSizePt: Float,
        isBold: Boolean,
        isItalic: Boolean,
        isUnderline: Boolean,
        alignment: PdfTextAlign,
        lineSpacing: Float,
        colorArgb: Int,
        paragraphs: List<StyledParagraph>,
        targetRect: RectF? = null,
        targetPages: Set<Int>? = null
    ) {
        val path = _uiState.value.filePath
        val count = _uiState.value.pageCount
        val isLinkedGroup = sourceBlock.id.startsWith("hf_txt_")
        val groupPrefix = if (isLinkedGroup) sourceBlock.id.substringBeforeLast("_") + "_" else ""
        val srcText = sourceBlock.text.trim()
        if (path.isBlank() || count <= 1 || (!isLinkedGroup && srcText.isBlank())) return
        val file = File(path)
        hfTextSyncJob?.cancel()
        hfTextSyncJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            val affectedPages = mutableSetOf<Int>()
            val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
            if (!isLinkedGroup) {
                val missing = (0 until count).filter {
                    it != sourceBlock.pageIndex && (targetPages == null || it in targetPages) && it !in extractedTextPages
                }
                if (missing.isNotEmpty()) {
                    pdfEngine.extractTextBlocksForPages(file, missing, sampleColors = false)
                        .forEach { (p, blks) -> mergeExtractedBlocks(blocksMap, p, blks) }
                }
            }
            val currentOverlays = _uiState.value.overlays.toMutableList()
            for (p in 0 until count) {
                if (p == sourceBlock.pageIndex) continue
                if (targetPages != null && p !in targetPages) continue
                val blocks = blocksMap[p].orEmpty()
                val match = if (isLinkedGroup) {
                    blocks.firstOrNull { it.id.startsWith(groupPrefix) }
                } else {
                    blocks.firstOrNull { b ->
                        kotlin.math.abs(b.rect.left - sourceBlock.rect.left) < 0.03f &&
                            kotlin.math.abs(b.rect.top - sourceBlock.rect.top) < 0.03f &&
                            b.text.trim() == srcText
                    }
                } ?: continue
                val existingIdx = currentOverlays.indexOfLast {
                    it is PdfOverlay.ReplaceTextBlock && it.blockId == match.id
                }
                val curRect = targetRect?.let { RectF(it) }
                    ?: (currentOverlays.getOrNull(existingIdx) as? PdfOverlay.ReplaceTextBlock)?.targetRect
                    ?: match.rect
                val newOverlay = PdfOverlay.ReplaceTextBlock(
                    id = if (existingIdx >= 0) currentOverlays[existingIdx].id else "rep_${match.id}",
                    pageIndex = p,
                    blockId = match.id,
                    originalRect = if (isLinkedGroup) RectF(0f, 0f, 0f, 0f) else match.rect,
                    targetRect = curRect,
                    newText = newText,
                    fontName = fontName,
                    fontSizePt = fontSizePt,
                    isBold = isBold,
                    isItalic = isItalic,
                    isUnderline = isUnderline,
                    alignment = alignment,
                    lineSpacing = lineSpacing,
                    colorArgb = colorArgb,
                    paragraphs = paragraphs
                )
                if (existingIdx >= 0) {
                    currentOverlays[existingIdx] = newOverlay
                } else {
                    currentOverlays.add(newOverlay)
                }
                affectedPages.add(p)
            }
            val curPage = _uiState.value.currentPage
            _uiState.update {
                it.copy(
                    textBlocksByPage = blocksMap,
                    overlays = if (affectedPages.isNotEmpty()) currentOverlays else it.overlays,
                    pageBitmaps = it.pageBitmaps - affectedPages
                )
            }
            affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
        }
    }

    fun awaitPendingHeaderFooterSync(onComplete: () -> Unit) {
        val tJob = hfTextSyncJob
        val rJob = hfRectSyncJob
        val gJob = hfGraphicSyncJob
        val nJob = hfNumSyncJob
        val hasPending = (tJob?.isActive == true) || (rJob?.isActive == true) || (gJob?.isActive == true) || (nJob?.isActive == true)
        if (!hasPending) {
            onComplete()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying changes...") }
            try {
                tJob?.join()
                rJob?.join()
                gJob?.join()
                nJob?.join()
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
            onComplete()
        }
    }

    private var hfRectSyncJob: kotlinx.coroutines.Job? = null
    private var hfGraphicSyncJob: kotlinx.coroutines.Job? = null
    private var hfNumSyncJob: kotlinx.coroutines.Job? = null

    fun syncHeaderFooterTextRectAcrossPages(
        sourceBlock: PdfTextBlock,
        newRect: RectF,
        targetPages: Set<Int>? = null
    ) {
        val path = _uiState.value.filePath
        val count = _uiState.value.pageCount
        val isLinkedGroup = sourceBlock.id.startsWith("hf_txt_")
        val groupPrefix = if (isLinkedGroup) sourceBlock.id.substringBeforeLast("_") + "_" else ""
        val srcText = sourceBlock.text.trim()
        if (path.isBlank() || count <= 1 || (!isLinkedGroup && srcText.isBlank())) return
        val file = File(path)
        hfRectSyncJob?.cancel()
        hfRectSyncJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying changes...") }
            try {
                val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
            if (!isLinkedGroup) {
                val missing = (0 until count).filter {
                    it != sourceBlock.pageIndex && (targetPages == null || it in targetPages) && it !in extractedTextPages
                }
                if (missing.isNotEmpty()) {
                    pdfEngine.extractTextBlocksForPages(file, missing, sampleColors = false)
                        .forEach { (p, blks) -> mergeExtractedBlocks(blocksMap, p, blks) }
                }
            }
            val affectedPages = mutableSetOf<Int>()
            val currentOverlays = _uiState.value.overlays.toMutableList()
            for (p in 0 until count) {
                if (p == sourceBlock.pageIndex) continue
                if (targetPages != null && p !in targetPages) continue
                val blocks = blocksMap[p].orEmpty()
                val match = if (isLinkedGroup) {
                    blocks.firstOrNull { it.id.startsWith(groupPrefix) }
                } else {
                    blocks.firstOrNull { b ->
                        kotlin.math.abs(b.rect.left - sourceBlock.rect.left) < 0.03f &&
                            kotlin.math.abs(b.rect.top - sourceBlock.rect.top) < 0.03f &&
                            b.text.trim() == srcText
                    }
                } ?: continue
                val existingIdx = currentOverlays.indexOfLast {
                    it is PdfOverlay.ReplaceTextBlock && it.blockId == match.id
                }
                val ex = currentOverlays.getOrNull(existingIdx) as? PdfOverlay.ReplaceTextBlock
                val initStyle = match.initialParagraphs.firstOrNull()?.style
                val newOverlay = if (ex != null) {
                    ex.copy(targetRect = RectF(newRect))
                } else {
                    PdfOverlay.ReplaceTextBlock(
                        id = "rep_${match.id}",
                        pageIndex = p,
                        blockId = match.id,
                        originalRect = if (isLinkedGroup) RectF(0f, 0f, 0f, 0f) else match.rect,
                        targetRect = RectF(newRect),
                        newText = match.text,
                        fontName = initStyle?.fontName ?: "Times New Roman",
                        fontSizePt = initStyle?.fontSizePt ?: match.fontSizePt,
                        isBold = initStyle?.isBold ?: false,
                        isItalic = initStyle?.isItalic ?: false,
                        isUnderline = initStyle?.isUnderline ?: false,
                        alignment = initStyle?.alignment ?: PdfTextAlign.LEFT,
                        lineSpacing = initStyle?.lineSpacing ?: 1.17f,
                        colorArgb = initStyle?.colorArgb ?: 0xFF000000.toInt(),
                        paragraphs = match.initialParagraphs
                    )
                }
                if (existingIdx >= 0) currentOverlays[existingIdx] = newOverlay else currentOverlays.add(newOverlay)
                affectedPages.add(p)
            }
            val curPage = _uiState.value.currentPage
            _uiState.update {
                it.copy(
                    textBlocksByPage = blocksMap,
                    overlays = if (affectedPages.isNotEmpty()) currentOverlays else it.overlays,
                    pageBitmaps = it.pageBitmaps - affectedPages
                )
            }
            affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
        }
    }

    fun syncHeaderFooterGraphicObjectAcrossPages(
        sourceObj: PdfGraphicObject,
        targetRect: RectF,
        isDeleted: Boolean,
        targetPages: Set<Int>? = null
    ) {
        val path = _uiState.value.filePath
        val count = _uiState.value.pageCount
        if (path.isBlank() || count <= 1) return
        val file = File(path)
        hfGraphicSyncJob?.cancel()
        hfGraphicSyncJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying changes...") }
            try {
                val objsMap = _uiState.value.graphicObjectsByPage.toMutableMap()
            for (p in 0 until count) {
                if (p == sourceObj.pageIndex) continue
                if (targetPages != null && p !in targetPages) continue
                if (!objsMap.containsKey(p)) {
                    objsMap[p] = pdfEngine.extractGraphicObjects(file, p)
                }
            }
            val currentOverlays = _uiState.value.overlays.toMutableList()
            val sharedSnap = if (!isDeleted) {
                currentOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                    .lastOrNull { it.objectId == sourceObj.id }?.snapshotPath
                    ?: ensureObjectSnapshot(sourceObj)
            } else null
            val affectedPages = mutableSetOf<Int>()
            for (p in 0 until count) {
                if (p == sourceObj.pageIndex) continue
                if (targetPages != null && p !in targetPages) continue
                val objs = objsMap[p].orEmpty()
                val match = objs.firstOrNull { o ->
                    o.label == sourceObj.label &&
                        kotlin.math.abs(o.rect.left - sourceObj.rect.left) < 0.03f &&
                        kotlin.math.abs(o.rect.top - sourceObj.rect.top) < 0.03f
                } ?: continue
                val prevMove = currentOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                    .lastOrNull { it.objectId == match.id }
                currentOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == match.id }
                currentOverlays.add(
                    PdfOverlay.MoveGraphicObject(
                        id = prevMove?.id ?: "mv_${match.id}",
                        pageIndex = p,
                        objectId = match.id,
                        originalRect = match.rect,
                        targetRect = RectF(targetRect),
                        fillColorArgb = prevMove?.fillColorArgb ?: match.fillColorArgb,
                        strokeColorArgb = prevMove?.strokeColorArgb ?: match.strokeColorArgb,
                        isDeleted = isDeleted,
                        isDuplicate = prevMove?.isDuplicate ?: false,
                        isBehindText = prevMove?.isBehindText ?: false,
                        snapshotPath = prevMove?.snapshotPath ?: sharedSnap
                    )
                )
                affectedPages.add(p)
            }
            val curPage = _uiState.value.currentPage
            _uiState.update {
                it.copy(
                    graphicObjectsByPage = objsMap,
                    overlays = if (affectedPages.isNotEmpty()) currentOverlays else it.overlays,
                    pageBitmaps = it.pageBitmaps - affectedPages
                )
            }
            affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
        }
    }

    private fun ensureObjectSnapshot(obj: PdfGraphicObject): String? {
        val existingPath = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
            ?.snapshotPath
        if (existingPath != null && File(existingPath).exists()) return existingPath
        if (obj.label != "Picture" && (obj.fillColorArgb != null || obj.strokeColorArgb != null)) return null
        val bmp = _uiState.value.pageBitmaps[obj.pageIndex] ?: return null
        return runCatching {
            val x = (obj.rect.left * bmp.width).toInt().coerceIn(0, bmp.width - 1)
            val y = (obj.rect.top * bmp.height).toInt().coerceIn(0, bmp.height - 1)
            val w = (obj.rect.width() * bmp.width).toInt().coerceIn(1, bmp.width - x)
            val h = (obj.rect.height() * bmp.height).toInt().coerceIn(1, bmp.height - y)
            val crop = Bitmap.createBitmap(bmp, x, y, w, h).copy(Bitmap.Config.ARGB_8888, true)
            if (obj.label == "Stamp / Picture") {
                val textBlocks = _uiState.value.textBlocksByPage[obj.pageIndex].orEmpty()
                    .filter { RectF.intersects(it.rect, obj.rect) }
                val pixels = IntArray(w * h)
                crop.getPixels(pixels, 0, w, 0, 0, w, h)
                // Check outer border luminance of the crop to avoid stripping white text on dark objects
                var borderLumSum = 0L
                var borderCount = 0
                val step = (w / 12).coerceAtLeast(1)
                for (bx in 0 until w step step) {
                    for (by in listOf(0, h - 1)) {
                        val bc = pixels[by * w + bx]
                        borderLumSum += (0.299 * android.graphics.Color.red(bc) +
                            0.587 * android.graphics.Color.green(bc) +
                            0.114 * android.graphics.Color.blue(bc)).toLong()
                        borderCount++
                    }
                }
                val isLightPaperBorder = borderCount == 0 || (borderLumSum.toDouble() / borderCount) >= 180.0
                if (isLightPaperBorder) {
                    for (py in 0 until h) {
                        val ny = (y + py).toFloat() / bmp.height
                        for (px in 0 until w) {
                            val nx = (x + px).toFloat() / bmp.width
                            val c = pixels[py * w + px]
                            val r = android.graphics.Color.red(c)
                            val g = android.graphics.Color.green(c)
                            val b = android.graphics.Color.blue(c)
                            val lum = 0.299 * r + 0.587 * g + 0.114 * b
                            val chroma = maxOf(r, g, b) - minOf(r, g, b)
                            val inText = textBlocks.any { tb ->
                                nx >= tb.rect.left && nx <= tb.rect.right &&
                                    ny >= tb.rect.top && ny <= tb.rect.bottom
                            }
                            if ((lum > 222 && chroma < 25) || (inText && lum < 155 && chroma < 26)) {
                                pixels[py * w + px] = android.graphics.Color.TRANSPARENT
                            }
                        }
                    }
                    crop.setPixels(pixels, 0, w, 0, 0, w, h)
                }
            }
            val outFile = File(getApplication<Application>().cacheDir, "obj_snap_${obj.id}.png")
            java.io.FileOutputStream(outFile).use { out ->
                crop.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    private fun objectOverlapsText(pageIndex: Int, rect: RectF): Boolean {
        return _uiState.value.textBlocksByPage[pageIndex].orEmpty().any { blk ->
            RectF.intersects(blk.rect, rect)
        }
    }

    fun upsertGraphicObjectMove(
        obj: PdfGraphicObject,
        targetRect: RectF,
        pushUndo: Boolean = true
    ) {
        if (pushUndo) {
            undoStack.add(_uiState.value.overlays)
            redoStack.clear()
            _uiState.update { it.copy(canUndo = true, canRedo = false) }
        }
        val prev = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
        val snapPath = prev?.snapshotPath ?: ensureObjectSnapshot(obj)
        val origRect = prev?.originalRect ?: obj.rect
        val move = PdfOverlay.MoveGraphicObject(
            id = prev?.id ?: "obj_${obj.id}",
            pageIndex = obj.pageIndex,
            objectId = obj.id,
            originalRect = origRect,
            targetRect = RectF(targetRect),
            fillColorArgb = obj.fillColorArgb,
            strokeColorArgb = obj.strokeColorArgb,
            isBehindText = prev?.isBehindText ?: objectOverlapsText(obj.pageIndex, origRect),
            isDeleted = prev?.isDeleted ?: false,
            isDuplicate = prev?.isDuplicate ?: false,
            snapshotPath = snapPath
        )
        _uiState.update { state ->
            val filtered = state.overlays.filterNot {
                it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id
            }
            state.copy(overlays = filtered + move)
        }
        if (!move.isDuplicate && (prev == null || move.targetRect != move.originalRect)) {
            refreshStrippedPageBitmap(obj.pageIndex)
        }
    }

    fun toggleGraphicObjectsOrder(objs: List<PdfGraphicObject>) {
        if (objs.isEmpty()) return
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val first = objs.first()
        val firstPrev = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == first.id }
        val newBehind = !(firstPrev?.isBehindText ?: objectOverlapsText(first.pageIndex, firstPrev?.originalRect ?: first.rect))
        _uiState.update { state ->
            var cur = state.overlays
            for (obj in objs) {
                val prev = cur.filterIsInstance<PdfOverlay.MoveGraphicObject>().lastOrNull { it.objectId == obj.id }
                val snapPath = prev?.snapshotPath ?: ensureObjectSnapshot(obj)
                val origRect = prev?.originalRect ?: obj.rect
                val move = PdfOverlay.MoveGraphicObject(
                    id = prev?.id ?: "obj_${obj.id}",
                    pageIndex = obj.pageIndex,
                    objectId = obj.id,
                    originalRect = origRect,
                    targetRect = prev?.targetRect ?: RectF(obj.rect),
                    fillColorArgb = obj.fillColorArgb,
                    strokeColorArgb = obj.strokeColorArgb,
                    isBehindText = newBehind,
                    isDeleted = prev?.isDeleted ?: false,
                    isDuplicate = prev?.isDuplicate ?: false,
                    snapshotPath = snapPath
                )
                cur = cur.filterNot { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id } + move
            }
            state.copy(overlays = cur, canUndo = true, canRedo = false)
        }
    }

    fun deleteGraphicObjects(objs: List<PdfGraphicObject>) {
        if (objs.isEmpty()) return
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val pages = objs.map { it.pageIndex }.toSet()
        _uiState.update { state ->
            var cur = state.overlays
            for (obj in objs) {
                val prev = cur.filterIsInstance<PdfOverlay.MoveGraphicObject>().lastOrNull { it.objectId == obj.id }
                val move = PdfOverlay.MoveGraphicObject(
                    id = prev?.id ?: "obj_${obj.id}",
                    pageIndex = obj.pageIndex,
                    objectId = obj.id,
                    originalRect = prev?.originalRect ?: obj.rect,
                    targetRect = prev?.targetRect ?: RectF(obj.rect),
                    fillColorArgb = obj.fillColorArgb,
                    strokeColorArgb = obj.strokeColorArgb,
                    isBehindText = prev?.isBehindText ?: false,
                    isDeleted = true,
                    isDuplicate = prev?.isDuplicate ?: false,
                    snapshotPath = prev?.snapshotPath
                )
                cur = cur.filterNot { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id } + move
            }
            state.copy(overlays = cur, selectedObjectId = null, canUndo = true, canRedo = false)
        }
        pages.forEach { refreshStrippedPageBitmap(it) }
    }

    fun pasteGraphicObjects(objs: List<PdfGraphicObject>, targetPageIndex: Int): List<String> {
        if (objs.isEmpty()) return emptyList()
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val newObjs = mutableListOf<PdfGraphicObject>()
        val newMoves = mutableListOf<PdfOverlay.MoveGraphicObject>()
        val ts = System.currentTimeMillis()
        objs.forEachIndexed { idx, sourceObj ->
            val prev = _uiState.value.overlays
                .filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == sourceObj.id }
            val snapPath = prev?.snapshotPath ?: ensureObjectSnapshot(sourceObj)
            val baseRect = prev?.targetRect ?: sourceObj.rect
            val w = baseRect.width()
            val h = baseRect.height()
            val shifted = RectF(
                (baseRect.left + 0.03f).coerceIn(0f, 1f - w),
                (baseRect.top + 0.03f).coerceIn(0f, 1f - h),
                ((baseRect.left + 0.03f).coerceIn(0f, 1f - w)) + w,
                ((baseRect.top + 0.03f).coerceIn(0f, 1f - h)) + h
            )
            val newId = "obj_dup_${ts}_$idx"
            newObjs.add(sourceObj.copy(id = newId, pageIndex = targetPageIndex, rect = shifted))
            newMoves.add(
                PdfOverlay.MoveGraphicObject(
                    id = newId,
                    pageIndex = targetPageIndex,
                    objectId = newId,
                    originalRect = shifted,
                    targetRect = shifted,
                    fillColorArgb = sourceObj.fillColorArgb,
                    strokeColorArgb = sourceObj.strokeColorArgb,
                    isBehindText = prev?.isBehindText ?: false,
                    isDeleted = false,
                    isDuplicate = true,
                    snapshotPath = snapPath
                )
            )
        }
        _uiState.update { state ->
            val curObjs = state.graphicObjectsByPage[targetPageIndex].orEmpty()
            state.copy(
                graphicObjectsByPage = state.graphicObjectsByPage + (targetPageIndex to (curObjs + newObjs)),
                overlays = state.overlays + newMoves,
                selectedObjectId = newObjs.firstOrNull()?.id,
                canUndo = true,
                canRedo = false
            )
        }
        return newObjs.map { it.id }
    }

    fun toggleGraphicObjectOrder(obj: PdfGraphicObject) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val prev = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
        val snapPath = prev?.snapshotPath ?: ensureObjectSnapshot(obj)
        val origRect = prev?.originalRect ?: obj.rect
        val curBehind = prev?.isBehindText ?: objectOverlapsText(obj.pageIndex, origRect)
        val move = PdfOverlay.MoveGraphicObject(
            id = prev?.id ?: "obj_${obj.id}",
            pageIndex = obj.pageIndex,
            objectId = obj.id,
            originalRect = origRect,
            targetRect = prev?.targetRect ?: RectF(obj.rect),
            fillColorArgb = obj.fillColorArgb,
            strokeColorArgb = obj.strokeColorArgb,
            isBehindText = !curBehind,
            isDeleted = prev?.isDeleted ?: false,
            isDuplicate = prev?.isDuplicate ?: false,
            snapshotPath = snapPath
        )
        _uiState.update { state ->
            val filtered = state.overlays.filterNot {
                it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id
            }
            state.copy(overlays = filtered + move, canUndo = true, canRedo = false)
        }
    }

    fun deleteGraphicObject(obj: PdfGraphicObject) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val prev = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
        val move = PdfOverlay.MoveGraphicObject(
            id = prev?.id ?: "obj_${obj.id}",
            pageIndex = obj.pageIndex,
            objectId = obj.id,
            originalRect = prev?.originalRect ?: obj.rect,
            targetRect = prev?.targetRect ?: RectF(obj.rect),
            fillColorArgb = obj.fillColorArgb,
            strokeColorArgb = obj.strokeColorArgb,
            isBehindText = prev?.isBehindText ?: false,
            isDeleted = true,
            isDuplicate = prev?.isDuplicate ?: false,
            snapshotPath = prev?.snapshotPath
        )
        _uiState.update { state ->
            val filtered = state.overlays.filterNot {
                it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id
            }
            state.copy(
                overlays = filtered + move,
                selectedObjectId = null,
                canUndo = true,
                canRedo = false
            )
        }
        refreshStrippedPageBitmap(obj.pageIndex)
    }

    fun pasteGraphicObject(sourceObj: PdfGraphicObject, targetPageIndex: Int) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val prev = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == sourceObj.id }
        val snapPath = prev?.snapshotPath ?: ensureObjectSnapshot(sourceObj)
        val baseRect = prev?.targetRect ?: sourceObj.rect
        val w = baseRect.width()
        val h = baseRect.height()
        val shifted = RectF(
            (baseRect.left + 0.03f).coerceIn(0f, 1f - w),
            (baseRect.top + 0.03f).coerceIn(0f, 1f - h),
            ((baseRect.left + 0.03f).coerceIn(0f, 1f - w)) + w,
            ((baseRect.top + 0.03f).coerceIn(0f, 1f - h)) + h
        )
        val newId = "obj_dup_${System.currentTimeMillis()}"
        val newObj = sourceObj.copy(id = newId, pageIndex = targetPageIndex, rect = shifted)
        val move = PdfOverlay.MoveGraphicObject(
            id = newId,
            pageIndex = targetPageIndex,
            objectId = newId,
            originalRect = shifted,
            targetRect = shifted,
            fillColorArgb = sourceObj.fillColorArgb,
            strokeColorArgb = sourceObj.strokeColorArgb,
            isBehindText = prev?.isBehindText ?: false,
            isDeleted = false,
            isDuplicate = true,
            snapshotPath = snapPath
        )
        _uiState.update { state ->
            val curObjs = state.graphicObjectsByPage[targetPageIndex].orEmpty()
            state.copy(
                graphicObjectsByPage = state.graphicObjectsByPage + (targetPageIndex to (curObjs + newObj)),
                overlays = state.overlays + move,
                selectedObjectId = newId,
                canUndo = true,
                canRedo = false
            )
        }
    }


    private val APP_TABLE_TXT_REGEX = Regex("""^tbl_(?:add_)?txt_(.+)_(\d+)_(\d+)$""")

    fun detectTablesOnPage(pageIndex: Int): List<PdfDetectedTable> {
        val state = _uiState.value
        val activeBlocks = state.textBlocksByPage[pageIndex].orEmpty().filter { blk ->
            val ov = state.overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .lastOrNull { it.blockId == blk.id }
            ov == null || ov.newText.isNotEmpty() || ov.paragraphs.isNotEmpty()
        }

        val grouped = linkedMapOf<String, MutableList<Triple<Int, Int, PdfTextBlock>>>()
        val otherBlocks = mutableListOf<PdfTextBlock>()
        for (blk in activeBlocks) {
            val m = APP_TABLE_TXT_REGEX.matchEntire(blk.id)
            if (m != null) {
                val tableId = m.groupValues[1]
                val r = m.groupValues[2].toIntOrNull()
                val c = m.groupValues[3].toIntOrNull()
                if (r != null && c != null) {
                    grouped.getOrPut(tableId) { mutableListOf() }.add(Triple(r, c, blk))
                }
            } else {
                otherBlocks.add(blk)
            }
        }

        val appTables = grouped.entries.mapNotNull { (tableId, entries) ->
            val rows = entries
                .groupBy { it.first }
                .toSortedMap()
                .values
                .map { rowEntries -> rowEntries.sortedBy { it.second }.map { it.third } }
                .filter { it.isNotEmpty() }
            if (rows.isEmpty()) return@mapNotNull null

            val allRects = mutableListOf<RectF>()
            rows.flatten().forEach { blk ->
                val ov = state.overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                    .lastOrNull { it.blockId == blk.id }
                allRects.add(ov?.targetRect ?: blk.rect)
            }
            val cellPrefix = "tbl_cell_${tableId}_"
            state.graphicObjectsByPage[pageIndex].orEmpty().forEach { obj ->
                if (obj.id.startsWith(cellPrefix)) {
                    val mv = state.overlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                        .lastOrNull { it.objectId == obj.id }
                    if (mv?.isDeleted != true) {
                        allRects.add(mv?.targetRect ?: obj.rect)
                    }
                }
            }
            val union = RectF(
                allRects.minOf { it.left },
                allRects.minOf { it.top },
                allRects.maxOf { it.right },
                allRects.maxOf { it.bottom }
            )
            PdfDetectedTable("tbl_${pageIndex}_$tableId", pageIndex, union, rows)
        }

        val externalTables = if (otherBlocks.size >= 4) {
            val layoutBlocks = otherBlocks.mapIndexed { idx, blk ->
                val ov = state.overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                    .lastOrNull { it.blockId == blk.id }
                val r = ov?.targetRect ?: blk.rect
                val txt = ov?.newText ?: blk.text
                TableLayoutBlock(idx, r.left, r.top, r.right, r.bottom, txt)
            }
            val graphicBoxes = state.graphicObjectsByPage[pageIndex].orEmpty()
                .filter { !it.id.startsWith("tbl_cell_") }
                .map { g -> TableGraphicBox(g.rect.left, g.rect.top, g.rect.right, g.rect.bottom) }

            detectTablesFromLayout(layoutBlocks, graphicBoxes).mapIndexed { tIdx, group ->
                val rows = group.rows.map { row -> row.map { cell -> otherBlocks[cell.index] } }
                val union = RectF(group.left, group.top, group.right, group.bottom)
                PdfDetectedTable("ext_tbl_${pageIndex}_$tIdx", pageIndex, union, rows)
            }
        } else emptyList()

        return appTables + externalTables
    }

    fun updateTableCells(
        table: PdfDetectedTable,
        updatedTexts: List<List<String>>,
        headerBgColorArgb: Int? = null
    ) {
        if (updatedTexts.isEmpty()) return
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val state = _uiState.value
        val newOverlays = state.overlays.toMutableList()
        val newBlocks = mutableListOf<PdfTextBlock>()
        val newObjs = mutableListOf<PdfGraphicObject>()

        val origRows = table.rows.size
        val origCols = (table.rows.firstOrNull()?.size ?: 1).coerceAtLeast(1)
        val newRows = updatedTexts.size
        val newCols = (updatedTexts.firstOrNull()?.size ?: origCols).coerceAtLeast(1)
        val tableId = table.rows.firstOrNull()?.firstOrNull()?.id
            ?.let { APP_TABLE_TXT_REGEX.matchEntire(it)?.groupValues?.getOrNull(1) }
            ?: System.currentTimeMillis().toString()

        val pageGraphics = state.graphicObjectsByPage[table.pageIndex].orEmpty()
        val tableGraphics = pageGraphics.filter { g ->
            val ov = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == g.id }
            if (ov?.isDeleted == true) return@filter false
            val r = ov?.targetRect ?: g.rect
            r.centerY() in (table.rect.top - 0.008f)..(table.rect.bottom + 0.008f) &&
                r.right > table.rect.left - 0.03f && r.left < table.rect.right + 0.03f &&
                r.height() <= 0.12f
        }
        val fullWidthGraphics = tableGraphics.filter { it.rect.width() >= table.rect.width() * 0.70f }
        val fullLeft = if (fullWidthGraphics.isNotEmpty()) fullWidthGraphics.minOf { it.rect.left }
            else (table.rect.left - 0.008f).coerceAtLeast(0.02f)
        val fullRight = if (fullWidthGraphics.isNotEmpty()) fullWidthGraphics.maxOf { it.rect.right }
            else (table.rect.right + 0.008f).coerceAtMost(0.98f)
        val fullW = (fullRight - fullLeft).coerceAtLeast(0.1f)

        val rowStripes = tableGraphics.filter { it.rect.height() in 0.02f..0.08f }
        val avgRowH = if (rowStripes.isNotEmpty()) {
            rowStripes.map { it.rect.height() }.average().toFloat().coerceIn(0.028f, 0.06f)
        } else {
            (table.rect.height() / origRows.coerceAtLeast(1)).coerceIn(0.032f, 0.055f)
        }
        val stripeBottom = rowStripes.maxOfOrNull { it.rect.bottom } ?: table.rect.bottom
        val baseBottom = stripeBottom.coerceIn(table.rect.bottom, table.rect.bottom + 0.012f)

        fun isLightColor(argb: Int): Boolean {
            val r = android.graphics.Color.red(argb) / 255f
            val g = android.graphics.Color.green(argb) / 255f
            val b = android.graphics.Color.blue(argb) / 255f
            return (0.299f * r + 0.587f * g + 0.114f * b) >= 0.45f
        }

        fun fillForRow(rIdx: Int, fallback: Int): Int {
            val rowBlocks = table.rows.getOrNull(rIdx) ?: return fallback
            val rowTop = rowBlocks.minOf { it.rect.top }
            val rowBot = rowBlocks.maxOf { it.rect.bottom }
            val graphicFill = tableGraphics
                .filter { it.fillColorArgb != null && it.rect.centerY() in (rowTop - 0.004f)..(rowBot + 0.004f) }
                .maxByOrNull { it.rect.width() }
                ?.fillColorArgb
            val candidate = graphicFill ?: rowBlocks.firstOrNull()?.backgroundColorArgb ?: fallback
            return if (rIdx >= 1 && !isLightColor(candidate)) fallback else candidate
        }

        val headerFill = headerBgColorArgb ?: fillForRow(0, 0xFF0F172A.toInt())
        val oddRowFill = fillForRow(1, 0xFFF8FAFC.toInt())
        val evenRowFill = fillForRow(2, 0xFFFFFFFF.toInt())
        val cellStroke = rowStripes.firstOrNull { it.strokeColorArgb != null }?.strokeColorArgb

        val origColLefts = (0 until origCols).map { c ->
            table.rows.mapNotNull { r ->
                r.getOrNull(c)?.let { b ->
                    newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .lastOrNull { it.blockId == b.id }?.targetRect?.left ?: b.rect.left
                }
            }.minOrNull() ?: (fullLeft + c * (fullW / origCols))
        }

        fun colBounds(cIdx: Int): Pair<Float, Float> {
            if (newCols == origCols && origCols > 0) {
                val l = if (cIdx == 0) fullLeft else (origColLefts[cIdx] - 0.008f).coerceIn(fullLeft, fullRight - 0.02f)
                val r = if (cIdx == origCols - 1) fullRight else (origColLefts[cIdx + 1] - 0.008f).coerceIn(l + 0.02f, fullRight)
                return l to r
            }
            val colW = fullW / newCols
            val l = fullLeft + cIdx * colW
            return l to (l + colW)
        }

        fun rowBounds(rIdx: Int): Pair<Float, Float> {
            if (rIdx < origRows) {
                val rowRects = table.rows[rIdx].map { b ->
                    newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .lastOrNull { it.blockId == b.id }?.targetRect ?: b.rect
                }
                if (rowRects.isNotEmpty()) {
                    val rT = rowRects.minOf { it.top }
                    val rB = rowRects.maxOf { it.bottom }
                    val matchingStripe = rowStripes.firstOrNull { it.rect.top <= rB && it.rect.bottom >= rT }
                    return if (matchingStripe != null) matchingStripe.rect.top to matchingStripe.rect.bottom
                    else (rT - 0.004f) to (rB + 0.004f)
                }
            }
            val extraIdx = rIdx - origRows
            val t = (baseBottom + extraIdx * avgRowH).coerceAtMost(0.98f - avgRowH)
            return t to (t + avgRowH).coerceAtMost(0.98f)
        }

        // Blank out removed rows or columns
        table.rows.forEachIndexed { rIdx, row ->
            row.forEachIndexed { cIdx, blk ->
                if (rIdx >= newRows || cIdx >= newCols) {
                    val prev = newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .lastOrNull { it.blockId == blk.id }
                    newOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == blk.id }
                    newOverlays.add(
                        PdfOverlay.ReplaceTextBlock(
                            id = "edit_${blk.id}",
                            pageIndex = blk.pageIndex,
                            blockId = blk.id,
                            originalRect = blk.rect,
                            targetRect = prev?.targetRect ?: blk.rect,
                            newText = "",
                            fontSizePt = blk.fontSizePt,
                            backgroundColorArgb = blk.backgroundColorArgb,
                            pageWidthPt = blk.pageWidthPt,
                            paragraphs = emptyList()
                        )
                    )
                    val cellObjId = "tbl_cell_${tableId}_${rIdx}_${cIdx}"
                    val prevCellMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                        .lastOrNull { it.objectId == cellObjId }
                    if (prevCellMove != null || state.graphicObjectsByPage[table.pageIndex].orEmpty().any { it.id == cellObjId }) {
                        newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == cellObjId }
                        newOverlays.add(
                            PdfOverlay.MoveGraphicObject(
                                id = prevCellMove?.id ?: cellObjId,
                                pageIndex = table.pageIndex,
                                objectId = cellObjId,
                                originalRect = prevCellMove?.originalRect ?: blk.rect,
                                targetRect = prevCellMove?.targetRect ?: blk.rect,
                                fillColorArgb = prevCellMove?.fillColorArgb,
                                strokeColorArgb = prevCellMove?.strokeColorArgb,
                                isDeleted = true,
                                isDuplicate = prevCellMove?.isDuplicate ?: true
                            )
                        )
                    }
                }
            }
        }

        val templateBlock = table.rows.lastOrNull()?.firstOrNull() ?: table.rows.firstOrNull()?.firstOrNull()
        val baseFontPt = templateBlock?.fontSizePt ?: 10f

        for (rIdx in 0 until newRows) {
            val rowTexts = updatedTexts[rIdx]
            val (rTop, rBot) = rowBounds(rIdx)
            for (cIdx in 0 until newCols) {
                val newTxt = rowTexts.getOrNull(cIdx).orEmpty()
                val existingBlk = table.rows.getOrNull(rIdx)?.getOrNull(cIdx)
                val (cLeft, cRight) = colBounds(cIdx)

                if (existingBlk != null) {
                    val prev = newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .lastOrNull { it.blockId == existingBlk.id }
                    val curRect = prev?.targetRect ?: existingBlk.rect
                    val targetRect = if (newCols != origCols) {
                        RectF(cLeft + 0.004f, curRect.top, (cRight - 0.004f).coerceAtLeast(cLeft + 0.02f), curRect.bottom)
                    } else curRect

                    if (newTxt != existingBlk.text || (rIdx == 0 && headerBgColorArgb != null) || newCols != origCols) {
                        val baseParas = (prev?.paragraphs?.takeIf { it.isNotEmpty() } ?: existingBlk.initialParagraphs)
                            .ifEmpty { existingBlk.text.lines().map { StyledParagraph(it, ParagraphStyle(fontSizePt = existingBlk.fontSizePt)) } }
                        val templateStyle = baseParas.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = existingBlk.fontSizePt)
                        val effStyle = if (rIdx == 0 && headerBgColorArgb != null) {
                            templateStyle.copy(shadingColorArgb = headerBgColorArgb, colorArgb = 0xFFFFFFFF.toInt(), isBold = true)
                        } else templateStyle
                        val updatedParas = newTxt.lines().mapIndexed { lIdx, line ->
                            StyledParagraph(line, baseParas.getOrNull(lIdx)?.style?.let {
                                if (rIdx == 0 && headerBgColorArgb != null) it.copy(shadingColorArgb = headerBgColorArgb, colorArgb = 0xFFFFFFFF.toInt(), isBold = true) else it
                            } ?: effStyle)
                        }
                        val first = updatedParas.firstOrNull()?.style ?: effStyle
                        newOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == existingBlk.id }
                        newOverlays.add(
                            PdfOverlay.ReplaceTextBlock(
                                id = "edit_${existingBlk.id}",
                                pageIndex = existingBlk.pageIndex,
                                blockId = existingBlk.id,
                                originalRect = existingBlk.rect,
                                targetRect = targetRect,
                                newText = newTxt,
                                fontName = first.fontName,
                                fontSizePt = first.fontSizePt,
                                isBold = first.isBold,
                                isItalic = first.isItalic,
                                isUnderline = first.isUnderline,
                                alignment = first.alignment,
                                lineSpacing = first.lineSpacing,
                                colorArgb = first.colorArgb,
                                backgroundColorArgb = existingBlk.backgroundColorArgb,
                                pageWidthPt = existingBlk.pageWidthPt,
                                paragraphs = updatedParas
                            )
                        )
                    }
                    if (rIdx == 0 && headerBgColorArgb != null) {
                        val cellObjId = "tbl_cell_${tableId}_0_${cIdx}"
                        val prevMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                            .lastOrNull { it.objectId == cellObjId }
                        if (prevMove != null) {
                            newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == cellObjId }
                            newOverlays.add(prevMove.copy(fillColorArgb = headerBgColorArgb))
                        }
                    }
                } else {
                    // Newly added row or column cell
                    val cellRect = RectF(cLeft, rTop, cRight, rBot)
                    val fillCol = when {
                        rIdx == 0 -> headerFill
                        rIdx % 2 == 1 -> oddRowFill
                        else -> evenRowFill
                    }
                    val cellObjId = "tbl_cell_${tableId}_${rIdx}_${cIdx}"
                    newObjs.add(
                        PdfGraphicObject(
                            id = cellObjId,
                            pageIndex = table.pageIndex,
                            rect = cellRect,
                            fillColorArgb = fillCol,
                            strokeColorArgb = cellStroke,
                            label = "Table Cell"
                        )
                    )
                    newOverlays.add(
                        PdfOverlay.MoveGraphicObject(
                            id = cellObjId,
                            pageIndex = table.pageIndex,
                            objectId = cellObjId,
                            originalRect = cellRect,
                            targetRect = cellRect,
                            fillColorArgb = fillCol,
                            strokeColorArgb = cellStroke,
                            isBehindText = true,
                            isDuplicate = true
                        )
                    )
                    val refRow = if (rIdx == 0) table.rows.firstOrNull()
                        else table.rows.lastOrNull { it != table.rows.firstOrNull() } ?: table.rows.firstOrNull()
                    val refBlk = refRow?.getOrNull(cIdx.coerceAtMost((refRow.size - 1).coerceAtLeast(0))) ?: templateBlock
                    val refOverlay = refBlk?.let { rb ->
                        newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>().lastOrNull { it.blockId == rb.id }
                    }
                    val refStyle = refOverlay?.paragraphs?.firstOrNull()?.style
                        ?: refBlk?.initialParagraphs?.firstOrNull()?.style
                    val style = if (refStyle != null) {
                        refStyle.copy(
                            colorArgb = if (rIdx == 0 && !isLightColor(fillCol)) 0xFFFFFFFF.toInt()
                                else if (rIdx >= 1 && isLightColor(refStyle.colorArgb)) 0xFF111827.toInt()
                                else refStyle.colorArgb,
                            isBold = if (rIdx == 0) true else refStyle.isBold,
                            shadingColorArgb = 0,
                            highlightColorArgb = 0
                        )
                    } else {
                        val textColor = if (rIdx == 0) 0xFFFFFFFF.toInt() else 0xFF111827.toInt()
                        ParagraphStyle(
                            fontName = "Arial",
                            fontSizePt = baseFontPt,
                            isBold = (rIdx == 0),
                            colorArgb = textColor
                        )
                    }
                    val textRect = RectF(cLeft + 0.006f, rTop + 0.004f, (cRight - 0.006f).coerceAtLeast(cLeft + 0.02f), (rBot - 0.004f).coerceAtLeast(rTop + 0.015f))
                    val blkId = "tbl_txt_${tableId}_${rIdx}_${cIdx}"
                    val para = StyledParagraph(newTxt, style)
                    newBlocks.add(
                        PdfTextBlock(
                            id = blkId,
                            pageIndex = table.pageIndex,
                            rect = textRect,
                            text = newTxt,
                            fontSizePt = style.fontSizePt,
                            backgroundColorArgb = fillCol,
                            pageWidthPt = refBlk?.pageWidthPt ?: templateBlock?.pageWidthPt ?: 595f,
                            initialParagraphs = listOf(para)
                        )
                    )
                    newOverlays.add(
                        PdfOverlay.ReplaceTextBlock(
                            id = "edit_$blkId",
                            pageIndex = table.pageIndex,
                            blockId = blkId,
                            originalRect = textRect,
                            targetRect = textRect,
                            newText = newTxt,
                            fontName = style.fontName,
                            fontSizePt = style.fontSizePt,
                            isBold = style.isBold,
                            isItalic = style.isItalic,
                            isUnderline = style.isUnderline,
                            alignment = style.alignment,
                            lineSpacing = style.lineSpacing,
                            colorArgb = style.colorArgb,
                            backgroundColorArgb = fillCol,
                            pageWidthPt = refBlk?.pageWidthPt ?: templateBlock?.pageWidthPt ?: 595f,
                            paragraphs = listOf(para)
                        )
                    )
                }
            }
        }

        _uiState.update { cur ->
            val curBlocks = cur.textBlocksByPage[table.pageIndex].orEmpty()
            val curObjs = cur.graphicObjectsByPage[table.pageIndex].orEmpty()
            cur.copy(
                textBlocksByPage = if (newBlocks.isNotEmpty()) cur.textBlocksByPage + (table.pageIndex to (curBlocks + newBlocks)) else cur.textBlocksByPage,
                graphicObjectsByPage = if (newObjs.isNotEmpty()) cur.graphicObjectsByPage + (table.pageIndex to (curObjs + newObjs)) else cur.graphicObjectsByPage,
                overlays = newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        refreshStrippedPageBitmap(table.pageIndex)
    }

    fun moveOrResizeTable(table: PdfDetectedTable, newRect: RectF) {
        val oldRect = table.rect
        val oldW = oldRect.width().coerceAtLeast(0.01f)
        val oldH = oldRect.height().coerceAtLeast(0.01f)
        val newW = newRect.width().coerceAtLeast(0.04f)
        val newH = newRect.height().coerceAtLeast(0.04f)
        val fontScale = minOf(newW / oldW, newH / oldH).coerceIn(0.55f, 1.8f)

        fun mapRect(src: RectF): RectF {
            val relL = (src.left - oldRect.left) / oldW
            val relT = (src.top - oldRect.top) / oldH
            val relR = (src.right - oldRect.left) / oldW
            val relB = (src.bottom - oldRect.top) / oldH
            return RectF(
                (newRect.left + relL * newW).coerceIn(0f, 1f),
                (newRect.top + relT * newH).coerceIn(0f, 1f),
                (newRect.left + relR * newW).coerceIn(0f, 1f),
                (newRect.top + relB * newH).coerceIn(0f, 1f)
            )
        }

        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val state = _uiState.value
        val newOverlays = state.overlays.toMutableList()

        table.rows.flatten().forEach { blk ->
            val prev = newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .lastOrNull { it.blockId == blk.id }
            val curRect = prev?.targetRect ?: blk.rect
            val mappedRect = mapRect(curRect)
            val baseParas = (prev?.paragraphs?.takeIf { it.isNotEmpty() } ?: blk.initialParagraphs)
                .ifEmpty { blk.text.lines().map { StyledParagraph(it, ParagraphStyle(fontSizePt = blk.fontSizePt)) } }
            val scaledParas = if (kotlin.math.abs(fontScale - 1f) > 0.05f) {
                baseParas.map { p -> p.copy(style = p.style.copy(fontSizePt = (p.style.fontSizePt * fontScale).coerceIn(6f, 48f))) }
            } else baseParas
            val first = scaledParas.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = blk.fontSizePt)
            newOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == blk.id }
            newOverlays.add(
                PdfOverlay.ReplaceTextBlock(
                    id = prev?.id ?: "edit_${blk.id}",
                    pageIndex = blk.pageIndex,
                    blockId = blk.id,
                    originalRect = blk.rect,
                    targetRect = mappedRect,
                    newText = prev?.newText ?: blk.text,
                    fontName = prev?.fontName ?: first.fontName,
                    fontSizePt = if (kotlin.math.abs(fontScale - 1f) > 0.05f) first.fontSizePt else (prev?.fontSizePt ?: first.fontSizePt),
                    isBold = prev?.isBold ?: first.isBold,
                    isItalic = prev?.isItalic ?: first.isItalic,
                    isUnderline = prev?.isUnderline ?: first.isUnderline,
                    alignment = prev?.alignment ?: first.alignment,
                    lineSpacing = prev?.lineSpacing ?: first.lineSpacing,
                    colorArgb = prev?.colorArgb ?: first.colorArgb,
                    backgroundColorArgb = blk.backgroundColorArgb,
                    pageWidthPt = blk.pageWidthPt,
                    paragraphs = scaledParas
                )
            )
        }

        state.graphicObjectsByPage[table.pageIndex].orEmpty().forEach { obj ->
            val prevMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            if (prevMove?.isDeleted == true) return@forEach
            val curObjRect = prevMove?.targetRect ?: obj.rect
            val cx = curObjRect.centerX()
            val cy = curObjRect.centerY()
            val insideTable = cx in (oldRect.left - 0.02f)..(oldRect.right + 0.02f) &&
                cy in (oldRect.top - 0.02f)..(oldRect.bottom + 0.02f) &&
                curObjRect.width() <= oldW + 0.05f &&
                curObjRect.height() <= oldH + 0.05f
            if (insideTable) {
                val mappedObjRect = mapRect(curObjRect)
                newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id }
                newOverlays.add(
                    PdfOverlay.MoveGraphicObject(
                        id = prevMove?.id ?: "move_${obj.id}",
                        pageIndex = obj.pageIndex,
                        objectId = obj.id,
                        originalRect = obj.rect,
                        targetRect = mappedObjRect,
                        fillColorArgb = prevMove?.fillColorArgb ?: obj.fillColorArgb,
                        strokeColorArgb = prevMove?.strokeColorArgb ?: obj.strokeColorArgb,
                        isBehindText = prevMove?.isBehindText ?: true,
                        isDuplicate = prevMove?.isDuplicate ?: false
                    )
                )
            }
        }

        _uiState.update { it.copy(overlays = newOverlays, canUndo = true, canRedo = false) }
        refreshStrippedPageBitmap(table.pageIndex)
    }

    fun deleteTable(table: PdfDetectedTable) {
        val tableId = table.rows.firstOrNull()?.firstOrNull()?.id
            ?.let { APP_TABLE_TXT_REGEX.matchEntire(it)?.groupValues?.getOrNull(1) }
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val state = _uiState.value
        val newOverlays = state.overlays.toMutableList()

        table.rows.flatten().forEach { blk ->
            val prev = newOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .lastOrNull { it.blockId == blk.id }
            newOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == blk.id }
            newOverlays.add(
                PdfOverlay.ReplaceTextBlock(
                    id = "edit_${blk.id}",
                    pageIndex = blk.pageIndex,
                    blockId = blk.id,
                    originalRect = blk.rect,
                    targetRect = prev?.targetRect ?: blk.rect,
                    newText = "",
                    fontSizePt = blk.fontSizePt,
                    backgroundColorArgb = blk.backgroundColorArgb,
                    pageWidthPt = blk.pageWidthPt,
                    paragraphs = emptyList()
                )
            )
        }
        val cellPrefix = tableId?.let { "tbl_cell_${it}_" }
        state.graphicObjectsByPage[table.pageIndex].orEmpty().forEach { obj ->
            val matchesAppTable = cellPrefix != null && obj.id.startsWith(cellPrefix)
            val prevMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            val r = prevMove?.targetRect ?: obj.rect
            val matchesExternalTable = cellPrefix == null &&
                prevMove?.isDeleted != true &&
                r.centerY() in (table.rect.top - 0.008f)..(table.rect.bottom + 0.008f) &&
                r.right > table.rect.left - 0.03f &&
                r.left < table.rect.right + 0.03f &&
                r.height() <= 0.12f
            if (matchesAppTable || matchesExternalTable) {
                newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id }
                newOverlays.add(
                    PdfOverlay.MoveGraphicObject(
                        id = prevMove?.id ?: obj.id,
                        pageIndex = obj.pageIndex,
                        objectId = obj.id,
                        originalRect = obj.rect,
                        targetRect = prevMove?.targetRect ?: obj.rect,
                        fillColorArgb = prevMove?.fillColorArgb ?: obj.fillColorArgb,
                        strokeColorArgb = prevMove?.strokeColorArgb ?: obj.strokeColorArgb,
                        isDeleted = true,
                        isDuplicate = prevMove?.isDuplicate ?: (cellPrefix != null)
                    )
                )
            }
        }

        _uiState.update { it.copy(overlays = newOverlays, canUndo = true, canRedo = false) }
        refreshStrippedPageBitmap(table.pageIndex)
    }

    fun insertTable(
        pageIndex: Int,
        rowsData: List<List<String>>,
        headerColorArgb: Int,
        rowColorArgb: Int,
        borderColorArgb: Int,
        yNorm: Float = 0.25f
    ) {
        val rowCount = rowsData.size.coerceAtLeast(1)
        val colCount = (rowsData.firstOrNull()?.size ?: 1).coerceAtLeast(1)
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()

        val tableLeft = 0.08f
        val tableRight = 0.92f
        val tableWidth = tableRight - tableLeft
        val colWidth = tableWidth / colCount
        val rowHeight = 0.044f
        val maxTop = (0.95f - rowCount * rowHeight).coerceAtLeast(0.04f)
        val tableTop = yNorm.coerceIn(0.04f, maxTop)
        val ts = System.currentTimeMillis()

        val newBlocks = mutableListOf<PdfTextBlock>()
        val newObjs = mutableListOf<PdfGraphicObject>()
        val newOverlays = mutableListOf<PdfOverlay>()

        for (r in 0 until rowCount) {
            val rTop = tableTop + r * rowHeight
            val rBottom = (rTop + rowHeight).coerceAtMost(0.98f)
            val fillCol = when {
                r == 0 -> headerColorArgb
                r % 2 == 1 -> rowColorArgb
                else -> 0xFFFFFFFF.toInt()
            }
            for (c in 0 until colCount) {
                val cLeft = tableLeft + c * colWidth
                val cRight = cLeft + colWidth
                val cellRect = RectF(cLeft, rTop, cRight, rBottom)
                val cellObjId = "tbl_cell_${ts}_${r}_${c}"
                newObjs.add(
                    PdfGraphicObject(
                        id = cellObjId,
                        pageIndex = pageIndex,
                        rect = cellRect,
                        fillColorArgb = fillCol,
                        strokeColorArgb = borderColorArgb,
                        label = "Table Cell"
                    )
                )
                newOverlays.add(
                    PdfOverlay.MoveGraphicObject(
                        id = cellObjId,
                        pageIndex = pageIndex,
                        objectId = cellObjId,
                        originalRect = cellRect,
                        targetRect = cellRect,
                        fillColorArgb = fillCol,
                        strokeColorArgb = borderColorArgb,
                        isBehindText = true,
                        isDuplicate = true
                    )
                )

                val text = rowsData.getOrNull(r)?.getOrNull(c).orEmpty()
                val textColor = if (r == 0 && headerColorArgb != 0xFFFFFFFF.toInt()) 0xFFFFFFFF.toInt() else 0xFF111827.toInt()
                val style = ParagraphStyle(
                    fontName = "Arial",
                    fontSizePt = 10f,
                    isBold = (r == 0),
                    colorArgb = textColor
                )
                val textRect = RectF(cLeft + 0.008f, rTop + 0.006f, cRight - 0.008f, rBottom - 0.004f)
                val blkId = "tbl_txt_${ts}_${r}_${c}"
                val para = StyledParagraph(text, style)
                newBlocks.add(
                    PdfTextBlock(
                        id = blkId,
                        pageIndex = pageIndex,
                        rect = textRect,
                        text = text,
                        fontSizePt = 10f,
                        pageWidthPt = 595f,
                        initialParagraphs = listOf(para)
                    )
                )
                newOverlays.add(
                    PdfOverlay.ReplaceTextBlock(
                        id = "edit_$blkId",
                        pageIndex = pageIndex,
                        blockId = blkId,
                        originalRect = textRect,
                        targetRect = textRect,
                        newText = text,
                        fontName = "Arial",
                        fontSizePt = 10f,
                        isBold = (r == 0),
                        isItalic = false,
                        isUnderline = false,
                        alignment = PdfTextAlign.LEFT,
                        lineSpacing = 0f,
                        colorArgb = textColor,
                        backgroundColorArgb = 0xFFFFFFFF.toInt(),
                        pageWidthPt = 595f,
                        paragraphs = listOf(para)
                    )
                )
            }
        }

        _uiState.update { state ->
            val curBlocks = state.textBlocksByPage[pageIndex].orEmpty()
            val curObjs = state.graphicObjectsByPage[pageIndex].orEmpty()
            state.copy(
                textBlocksByPage = state.textBlocksByPage + (pageIndex to (curBlocks + newBlocks)),
                graphicObjectsByPage = state.graphicObjectsByPage + (pageIndex to (curObjs + newObjs)),
                overlays = state.overlays + newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
    }


    fun loadTextBlocks(pageIndex: Int, preloadNeighbors: Boolean = true) {
        val path = _uiState.value.filePath
        if (path.isBlank() || pageIndex !in 0 until _uiState.value.pageCount || pageIndex in extractedTextPages) return
        extractedTextPages.add(pageIndex)
        viewModelScope.launch {
            extractionMutex.lock()
            val blocks = try {
                pdfEngine.extractTextBlocks(File(path), pageIndex)
            } finally {
                extractionMutex.unlock()
            }
            _uiState.update { state ->
                val synthetic = state.textBlocksByPage[pageIndex].orEmpty().filter {
                    it.id.startsWith("hf_txt_") || it.id.startsWith("hf_num_") || it.id.startsWith("user_txt_")
                }
                state.copy(textBlocksByPage = state.textBlocksByPage + (pageIndex to (blocks + synthetic)))
            }
            if (preloadNeighbors) {
                pruneOffscreenCaches(_uiState.value.currentPage)
            }
        }
    }

    fun upsertTextBlockEdit(
        block: PdfTextBlock,
        targetRect: RectF,
        newText: String,
        fontName: String,
        fontSizePt: Float,
        isBold: Boolean,
        isItalic: Boolean,
        isUnderline: Boolean,
        alignment: PdfTextAlign,
        lineSpacing: Float,
        colorArgb: Int,
        paragraphs: List<StyledParagraph> = block.initialParagraphs,
        pushUndo: Boolean = true
    ) {
        val hadExisting = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .any { it.blockId == block.id }
        if (pushUndo || !hadExisting) {
            undoStack.add(_uiState.value.overlays)
            redoStack.clear()
            _uiState.update { it.copy(canUndo = true, canRedo = false) }
        }
        val replacement = PdfOverlay.ReplaceTextBlock(
            id = "edit_${block.id}",
            pageIndex = block.pageIndex,
            blockId = block.id,
            originalRect = block.rect,
            targetRect = RectF(targetRect),
            newText = newText,
            fontName = fontName,
            fontSizePt = fontSizePt,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            alignment = alignment,
            lineSpacing = lineSpacing,
            colorArgb = colorArgb,
            backgroundColorArgb = block.backgroundColorArgb,
            pageWidthPt = block.pageWidthPt,
            paragraphs = paragraphs
        )
        val prevStrippedIds = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .filter { it.pageIndex == block.pageIndex }
            .map { it.blockId }
            .toSet()

        _uiState.update { state ->
            val filtered = state.overlays.filterNot {
                it is PdfOverlay.ReplaceTextBlock && it.blockId == block.id
            }
            state.copy(overlays = filtered + replacement)
        }

        if (block.id !in prevStrippedIds) {
            refreshStrippedPageBitmap(block.pageIndex)
        }
    }

    fun loadAllPageAnnotationsForRecords() {
        val state = _uiState.value
        val path = state.filePath
        if (path.isBlank() || state.pageCount <= 0) return
        val missingPages = (0 until state.pageCount).filter { !state.savedAnnotationsByPage.containsKey(it) }
        if (missingPages.isEmpty()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val loaded = mutableMapOf<Int, List<PdfSavedAnnotation>>()
            val file = File(path)
            for (p in missingPages) {
                loaded[p] = pdfEngine.extractPageAnnotations(file, p)
            }
            _uiState.update { cur ->
                cur.copy(savedAnnotationsByPage = cur.savedAnnotationsByPage + loaded)
            }
        }
    }

    fun buildAnnotationRecords(state: PdfViewerUiState): List<AnnotationRecord> {
        val deletedIds = state.overlays
            .filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
            .map { it.annotationId }
            .toSet()
        val out = mutableListOf<AnnotationRecord>()

        fun cleanPdfSnippetText(raw:String):String{var x=raw;listOf("\u00E2\u20AC\u00A2" to "\u2022","\u00E2\u20AC\u201D" to "\u2014","\u00E2\u20AC\u201C" to "\u2013","\u00E2\u20AC\u2122" to "'","\u00E2\u20AC\u0153" to "\"","\u00E2\u20AC\u009D" to "\"").forEach{(a,b)->x=x.replace(a,b)};return x.replace(Regex("\\s+")," ").trim()}

        fun formatStartEndSnippet(text:String,multiLine:Boolean=false):String{val c=cleanPdfSnippetText(text);if(c.isBlank())return "";val w=c.split(" ").filter{it.isNotBlank()};if(!multiLine&&c.length<=48&&w.size<=6)return c;if(w.size<=4)return c;return " ... "}

        fun snippetFromTextBlocks(pageIdx:Int,rect:RectF):String{val hits=state.textBlocksByPage[pageIdx].orEmpty().filter{blk->(minOf(blk.rect.right,rect.right)-maxOf(blk.rect.left,rect.left))>0f&&(minOf(blk.rect.bottom,rect.bottom)-maxOf(blk.rect.top,rect.top))>0f};if(hits.isEmpty())return "";val ord=hits.sortedWith(compareBy({it.rect.top},{it.rect.left}));val multi=ord.size>1;val comb=ord.joinToString(" "){blk->val t=cleanPdfSnippetText(blk.text);val bw=(blk.rect.right-blk.rect.left).coerceAtLeast(1f);val ovW=(minOf(blk.rect.right,rect.right)-maxOf(blk.rect.left,rect.left)).coerceIn(0f,bw);if(t.length>24&&ovW<bw*0.85f){val f0=((maxOf(blk.rect.left,rect.left)-blk.rect.left)/bw).coerceIn(0f,0.85f);val f1=((minOf(blk.rect.right,rect.right)-blk.rect.left)/bw).coerceIn(f0+0.1f,1f);val sub=t.substring((f0*t.length).toInt().coerceIn(0,t.length),(f1*t.length).toInt().coerceIn(0,t.length)).trim();if(sub.length>=4)sub else t}else t};return formatStartEndSnippet(comb,multi)}

        state.savedAnnotationsByPage.forEach { (pageIdx, anns) ->
            for (ann in anns) {
                if (ann.id in deletedIds) continue
                val category = when {
                    ann.kind == PdfAnnotationKind.NOTE || ann.subtype.equals("Text", ignoreCase = true) ->
                        AnnotationRecordCategory.NOTE
                    ann.kind == PdfAnnotationKind.INK || ann.subtype.equals("Ink", ignoreCase = true) ->
                        AnnotationRecordCategory.DRAWING
                    ann.subtype.equals("Underline", ignoreCase = true) ->
                        AnnotationRecordCategory.UNDERLINE
                    ann.subtype.equals("StrikeOut", ignoreCase = true) ->
                        AnnotationRecordCategory.STRIKETHROUGH
                    else -> AnnotationRecordCategory.HIGHLIGHT
                }
                val snippet = cleanPdfSnippetText(ann.noteText).ifBlank {
                    if (category != AnnotationRecordCategory.DRAWING) snippetFromTextBlocks(pageIdx, ann.rect) else ""
                }.ifBlank { "${category.label} on page ${pageIdx + 1}" }
                out.add(
                    AnnotationRecord(
                        id = "saved_${ann.id}",
                        pageIndex = pageIdx,
                        category = category,
                        colorArgb = ann.colorArgb,
                        textSnippet = snippet,
                        rect = ann.rect,
                        isSavedInPdf = true,
                        nativeAnnotation = ann
                    )
                )
            }
        }

        for (ov in state.overlays) {
            when (ov) {
                is PdfOverlay.BoxAnnotation -> {
                    val category = when (ov.type) {
                        AnnotationTool.HIGHLIGHT -> AnnotationRecordCategory.HIGHLIGHT
                        AnnotationTool.UNDERLINE -> AnnotationRecordCategory.UNDERLINE
                        AnnotationTool.STRIKETHROUGH -> AnnotationRecordCategory.STRIKETHROUGH
                        AnnotationTool.STICKY_NOTE -> AnnotationRecordCategory.NOTE
                        else -> continue
                    }
                    val snippet = cleanPdfSnippetText(ov.noteText).ifBlank {
                        snippetFromTextBlocks(ov.pageIndex, ov.rect)
                    }.ifBlank { "${category.label} on page ${ov.pageIndex + 1}" }
                    out.add(
                        AnnotationRecord(
                            id = "ov_${ov.id}",
                            pageIndex = ov.pageIndex,
                            category = category,
                            colorArgb = ov.colorArgb,
                            textSnippet = snippet,
                            rect = ov.rect,
                            isSavedInPdf = false,
                            overlayId = ov.id
                        )
                    )
                }
                is PdfOverlay.InkStroke -> {
                    if (ov.points.isEmpty()) continue
                    val minX = ov.points.minOf { it.first }
                    val maxX = ov.points.maxOf { it.first }
                    val minY = ov.points.minOf { it.second }
                    val maxY = ov.points.maxOf { it.second }
                    val category = if (ov.isHighlighter) AnnotationRecordCategory.HIGHLIGHT else AnnotationRecordCategory.DRAWING
                    out.add(
                        AnnotationRecord(
                            id = "ov_${ov.id}",
                            pageIndex = ov.pageIndex,
                            category = category,
                            colorArgb = ov.colorArgb,
                            textSnippet = "${category.label} stroke (${ov.points.size} pts)",
                            rect = RectF(minX, minY, maxX, maxY),
                            isSavedInPdf = false,
                            overlayId = ov.id
                        )
                    )
                }
                else -> {}
            }
        }

        val seen = HashSet<String>()
        return out.mapIndexed { i, r ->
            if (seen.add(r.id)) r else r.copy(id = "${r.id}_dup_$i")
        }.sortedWith(compareBy({ it.pageIndex }, { it.rect.top }, { it.rect.left }))
    }

    fun deleteAnnotationRecord(record: AnnotationRecord) {
        val current = _uiState.value.overlays
        undoStack.add(current)
        redoStack.clear()
        if (record.overlayId != null) {
            _uiState.update { state ->
                state.copy(
                    overlays = state.overlays.filterNot { it.id == record.overlayId },
                    canUndo = true,
                    canRedo = false
                )
            }
        } else if (record.nativeAnnotation != null) {
            val ann = record.nativeAnnotation
            val del = PdfOverlay.DeleteNativeAnnotation(
                id = "del_ann_${ann.id}",
                pageIndex = record.pageIndex,
                annotationId = ann.id,
                rect = ann.rect,
                kind = ann.kind
            )
            _uiState.update { state ->
                state.copy(
                    overlays = state.overlays + del,
                    canUndo = true,
                    canRedo = false
                )
            }
            refreshStrippedPageBitmap(record.pageIndex)
        }
    }

    fun updateNoteRecordText(record: AnnotationRecord, newText: String) {
        if (record.overlayId == null) return
        val current = _uiState.value.overlays
        undoStack.add(current)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.map { ov ->
                    if (ov is PdfOverlay.BoxAnnotation && ov.id == record.overlayId) {
                        ov.copy(noteText = newText)
                    } else ov
                },
                canUndo = true,
                canRedo = false
            )
        }
    }

    private fun refreshStrippedPageBitmap(pageIndex: Int) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        val textRects = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .filter { it.pageIndex == pageIndex }
            .map { it.originalRect }
        val linkGraphicRects = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.LinkOverlay>()
            .filter { it.pageIndex == pageIndex && it.originalRect != null }
            .mapNotNull { it.originalRect }
        val graphicRects = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .filter { it.pageIndex == pageIndex && !it.isDuplicate && (it.isDeleted || it.targetRect != it.originalRect) }
            .map { it.originalRect } + linkGraphicRects
        val stripWatermark = isEditingWatermarkPreview || _uiState.value.overlays.any {
            it is PdfOverlay.WatermarkOverlay && (it.config.targetPages == null || it.config.targetPages.contains(pageIndex))
        }
        val deletedNativeAnns = _uiState.value.overlays
            .filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
            .filter { it.pageIndex == pageIndex }
        stripBitmapJobs[pageIndex]?.cancel()
        stripBitmapJobs[pageIndex] = viewModelScope.launch {
            val bmp = pdfEngine.renderPageWithStrippedText(
                File(path),
                pageIndex,
                textRects,
                1080,
                graphicRects,
                stripWatermark,
                deletedNativeAnns
            )
                ?: return@launch
            _uiState.update { state ->
                state.copy(pageBitmaps = state.pageBitmaps + (pageIndex to bmp))
            }
        }
    }

    fun setColor(argb: Int) {
        _uiState.update { it.copy(activeColorArgb = argb) }
    }

    fun addOverlay(overlay: PdfOverlay) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { it.copy(overlays = it.overlays + overlay, canUndo = true, canRedo = false) }
    }

    fun addTextOverlay(pageIndex: Int, xNorm: Float, yNorm: Float, text: String) {
        if (text.isBlank()) return
        addOverlay(
            PdfOverlay.TextOverlay(
                id = UUID.randomUUID().toString(),
                pageIndex = pageIndex,
                xNorm = xNorm,
                yNorm = yNorm,
                text = text,
                colorArgb = _uiState.value.activeColorArgb
            )
        )
    }

    fun addStamp(pageIndex: Int, stamp: StampType, xNorm: Float? = null, yNorm: Float? = null) {
        val rect = if (xNorm != null && yNorm != null) {
            val halfW = 0.18f
            val halfH = 0.04f
            val l = (xNorm - halfW).coerceIn(0.04f, 0.96f - halfW * 2f)
            val t = (yNorm - halfH).coerceIn(0.04f, 0.96f - halfH * 2f)
            RectF(l, t, l + halfW * 2f, t + halfH * 2f)
        } else {
            RectF(0.30f, 0.42f, 0.70f, 0.50f)
        }
        addOverlay(
            PdfOverlay.StampOverlay(
                id = UUID.randomUUID().toString(),
                pageIndex = pageIndex,
                rect = rect,
                stamp = stamp
            )
        )
    }

    fun updateNoteOverlay(id: String, newText: String) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.map { ov ->
                    if (ov is PdfOverlay.BoxAnnotation && ov.id == id) ov.copy(noteText = newText) else ov
                },
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun deleteOverlayById(id: String) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.filterNot { it.id == id },
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun eraseNotesAt(pageIndex: Int, xNorm: Float, yNorm: Float, radius: Float = 0.03f) {
        val current = _uiState.value.overlays
        val toRemove = current.filter { ov ->
            ov.pageIndex == pageIndex && ov is PdfOverlay.BoxAnnotation &&
                ov.type == AnnotationTool.STICKY_NOTE &&
                xNorm in (ov.rect.left - radius)..(ov.rect.right + radius) &&
                yNorm in (ov.rect.top - radius)..(ov.rect.bottom + radius)
        }.map { it.id }.toSet()
        val deletedIds = current.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
            .filter { it.pageIndex == pageIndex }
            .map { it.annotationId }
            .toSet()
        val nativeToDelete = _uiState.value.savedAnnotationsByPage[pageIndex].orEmpty().filter { ann ->
            ann.kind == PdfAnnotationKind.NOTE &&
                ann.id !in deletedIds &&
                xNorm in (ann.rect.left - radius)..(ann.rect.right + radius) &&
                yNorm in (ann.rect.top - radius)..(ann.rect.bottom + radius)
        }
        if (toRemove.isEmpty() && nativeToDelete.isEmpty()) return
        undoStack.add(current)
        redoStack.clear()
        val nativeDelOverlays = nativeToDelete.map { ann ->
            PdfOverlay.DeleteNativeAnnotation(
                id = "del_ann_${ann.id}",
                pageIndex = pageIndex,
                annotationId = ann.id,
                rect = ann.rect,
                kind = ann.kind
            )
        }
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.filterNot { it.id in toRemove } + nativeDelOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        if (nativeDelOverlays.isNotEmpty()) {
            refreshStrippedPageBitmap(pageIndex)
        }
    }

    fun eraseSignatureAt(pageIndex: Int, xNorm: Float, yNorm: Float, radius: Float = 0.02f) {
        val current = _uiState.value.overlays
        val hit = current.filterIsInstance<PdfOverlay.ImageOverlay>()
            .lastOrNull { ov ->
                ov.pageIndex == pageIndex &&
                    xNorm in (ov.rect.left - radius)..(ov.rect.right + radius) &&
                    yNorm in (ov.rect.top - radius)..(ov.rect.bottom + radius)
            }
        if (hit != null) {
            undoStack.add(current)
            redoStack.clear()
            _uiState.update { state ->
                state.copy(
                    overlays = state.overlays.filterNot { it.id == hit.id },
                    selectedImageOverlayId = if (state.selectedImageOverlayId == hit.id) null else state.selectedImageOverlayId,
                    canUndo = true,
                    canRedo = false
                )
            }
            return
        }

        val savedHit = _uiState.value.graphicObjectsByPage[pageIndex].orEmpty().lastOrNull { obj ->
            if (obj.label != "Picture") return@lastOrNull false
            val prevMove = current.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            if (prevMove?.isDeleted == true) return@lastOrNull false
            val r = prevMove?.targetRect ?: obj.rect
            xNorm in (r.left - radius)..(r.right + radius) &&
                yNorm in (r.top - radius)..(r.bottom + radius)
        } ?: return

        undoStack.add(current)
        redoStack.clear()
        val prevMove = current.filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == savedHit.id }
        val newOverlays = current.filterNot {
            it is PdfOverlay.MoveGraphicObject && it.objectId == savedHit.id
        } + PdfOverlay.MoveGraphicObject(
            id = prevMove?.id ?: "del_${savedHit.id}",
            pageIndex = savedHit.pageIndex,
            objectId = savedHit.id,
            originalRect = savedHit.rect,
            targetRect = prevMove?.targetRect ?: savedHit.rect,
            fillColorArgb = prevMove?.fillColorArgb ?: savedHit.fillColorArgb,
            strokeColorArgb = prevMove?.strokeColorArgb ?: savedHit.strokeColorArgb,
            isDeleted = true,
            isDuplicate = prevMove?.isDuplicate ?: false
        )
        _uiState.update { state ->
            state.copy(
                overlays = newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        refreshStrippedPageBitmap(pageIndex)
    }

    fun createInlineTextBlock(
        pageIndex: Int,
        xNorm: Float,
        yNorm: Float,
        isHeaderFooter: Boolean = false,
        targetPages: Set<Int>? = null
    ) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val left = xNorm.coerceIn(0.04f, 0.82f)
        val top = (yNorm - 0.010f).coerceIn(0.015f, 0.96f)
        val right = (left + 0.16f).coerceAtMost(0.96f)
        val bottom = (top + 0.024f).coerceAtMost(0.98f)
        val rect = RectF(left, top, right, bottom)
        val ts = System.currentTimeMillis()
        val style = ParagraphStyle(
            fontName = "Arial",
            fontSizePt = 10f,
            colorArgb = 0xFF111827.toInt()
        )
        val para = StyledParagraph("", style)
        val resolvedPages = if (isHeaderFooter) {
            ((targetPages ?: (0 until _uiState.value.pageCount).toSet()) + pageIndex)
                .filter { it in 0 until _uiState.value.pageCount }
                .sorted()
        } else {
            listOf(pageIndex)
        }
        val newBlocksByPage = _uiState.value.textBlocksByPage.toMutableMap()
        val newOverlays = mutableListOf<PdfOverlay>()
        var selectedId = ""
        for (p in resolvedPages) {
            val blkId = if (isHeaderFooter) "hf_txt_${ts}_$p" else "user_txt_$ts"
            if (p == pageIndex) selectedId = blkId
            val newBlk = PdfTextBlock(
                id = blkId,
                pageIndex = p,
                rect = RectF(rect),
                text = "",
                fontSizePt = 10f,
                pageWidthPt = 595f,
                initialParagraphs = listOf(para)
            )
            val replaceOv = PdfOverlay.ReplaceTextBlock(
                id = "edit_$blkId",
                pageIndex = p,
                blockId = blkId,
                originalRect = RectF(0f, 0f, 0f, 0f),
                targetRect = RectF(rect),
                newText = "",
                fontName = "Arial",
                fontSizePt = 10f,
                colorArgb = 0xFF111827.toInt(),
                backgroundColorArgb = 0xFFFFFFFF.toInt(),
                pageWidthPt = 595f,
                paragraphs = listOf(para)
            )
            newBlocksByPage[p] = newBlocksByPage[p].orEmpty() + newBlk
            newOverlays.add(replaceOv)
        }
        _uiState.update { state ->
            state.copy(
                textBlocksByPage = newBlocksByPage,
                overlays = state.overlays + newOverlays,
                selectedBlockId = selectedId,
                activeTool = if (isHeaderFooter) state.activeTool else AnnotationTool.EDIT_EXISTING_TEXT,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun addImageOrSignature(
        pageIndex: Int,
        imagePath: String,
        xNorm: Float? = null,
        yNorm: Float? = null,
        isSignature: Boolean = false,
        isHeaderFooter: Boolean = false,
        targetPages: Set<Int>? = null
    ) {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(imagePath, opts)
        val aspect = if (opts.outWidth > 0 && opts.outHeight > 0) {
            (opts.outHeight.toFloat() / opts.outWidth.toFloat()) * (595f / 842f)
        } else 0.55f
        val boxW = if (isHeaderFooter) 0.14f else 0.32f
        val boxH = (boxW * aspect).coerceIn(if (isHeaderFooter) 0.03f else 0.08f, if (isHeaderFooter) 0.11f else 0.44f)
        val rect = if (xNorm != null && yNorm != null) {
            val left = (xNorm - boxW / 2f).coerceIn(0.02f, 0.98f - boxW)
            val top = (yNorm - boxH / 2f).coerceIn(0.015f, 0.985f - boxH)
            RectF(left, top, left + boxW, top + boxH)
        } else {
            RectF(0.28f, 0.72f, 0.28f + boxW, (0.72f + boxH).coerceAtMost(0.96f))
        }
        val ts = System.currentTimeMillis()
        val resolvedPages = if (isHeaderFooter) {
            ((targetPages ?: (0 until _uiState.value.pageCount).toSet()) + pageIndex)
                .filter { it in 0 until _uiState.value.pageCount }
                .sorted()
        } else {
            listOf(pageIndex)
        }
        val additions = resolvedPages.map { p ->
            val id = if (isHeaderFooter) "hf_img_${ts}_$p" else UUID.randomUUID().toString()
            PdfOverlay.ImageOverlay(
                id = id,
                pageIndex = p,
                rect = RectF(rect),
                imagePath = imagePath,
                isSignature = isSignature
            )
        }
        val selectedId = additions.firstOrNull { it.pageIndex == pageIndex }?.id ?: additions.first().id
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays + additions,
                selectedImageOverlayId = selectedId,
                selectedBlockId = null,
                selectedObjectId = null,
                canUndo = true,
                canRedo = false
            )
        }
    }


    fun placeSignatureOnAllPages(overlayId: String) {
        val current = _uiState.value.overlays
        val src = current.filterIsInstance<PdfOverlay.ImageOverlay>()
            .firstOrNull { it.id == overlayId } ?: return
        val pageCount = _uiState.value.pageCount
        if (pageCount <= 1) return
        val additions = (0 until pageCount).mapNotNull { p ->
            if (p == src.pageIndex) return@mapNotNull null
            val alreadyExists = current.filterIsInstance<PdfOverlay.ImageOverlay>().any { ov ->
                ov.pageIndex == p && ov.imagePath == src.imagePath &&
                    kotlin.math.abs(ov.rect.left - src.rect.left) < 0.02f &&
                    kotlin.math.abs(ov.rect.top - src.rect.top) < 0.02f
            }
            if (alreadyExists) null
            else src.copy(
                id = UUID.randomUUID().toString(),
                pageIndex = p,
                rect = RectF(src.rect)
            )
        }
        if (additions.isEmpty()) return
        undoStack.add(current)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays + additions,
                selectedImageOverlayId = null,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun selectImageOverlay(id: String?) {
        _uiState.update {
            it.copy(
                selectedImageOverlayId = id,
                selectedBlockId = if (id != null) null else it.selectedBlockId,
                selectedObjectId = if (id != null) null else it.selectedObjectId
            )
        }
    }

    fun moveOrResizeImageOverlay(id: String, newRect: RectF, pushUndo: Boolean = true) {
        if (pushUndo) {
            undoStack.add(_uiState.value.overlays)
            redoStack.clear()
        }
        val isHfGroup = id.startsWith("hf_img_")
        val prefix = if (isHfGroup) id.substringBeforeLast("_") + "_" else ""
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.map { ov ->
                    if (ov is PdfOverlay.ImageOverlay && (ov.id == id || (isHfGroup && ov.id.startsWith(prefix)))) {
                        ov.copy(rect = RectF(newRect))
                    } else ov
                },
                canUndo = undoStack.isNotEmpty(),
                canRedo = if (pushUndo) false else state.canRedo
            )
        }
    }

    fun rotateImageOverlay(id: String) {
        val ov = _uiState.value.overlays.filterIsInstance<PdfOverlay.ImageOverlay>()
            .firstOrNull { it.id == id } ?: return
        val src = android.graphics.BitmapFactory.decodeFile(ov.imagePath) ?: return
        val matrix = android.graphics.Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        val outFile = File(getApplication<Application>().cacheDir, "img_rot_${System.currentTimeMillis()}.png")
        outFile.outputStream().use { rotated.compress(Bitmap.CompressFormat.PNG, 100, it) }
        rotated.recycle()

        val cx = ov.rect.centerX()
        val cy = ov.rect.centerY()
        val newW = (ov.rect.height() * (842f / 595f)).coerceIn(0.06f, 0.90f)
        val newH = (ov.rect.width() * (595f / 842f)).coerceIn(0.05f, 0.85f)
        val left = (cx - newW / 2f).coerceIn(0.02f, 0.98f - newW)
        val top = (cy - newH / 2f).coerceIn(0.02f, 0.98f - newH)
        val newRect = RectF(left, top, left + newW, top + newH)

        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.map { item ->
                    if (item is PdfOverlay.ImageOverlay && item.id == id) {
                        item.copy(imagePath = outFile.absolutePath, rect = newRect)
                    } else item
                },
                canUndo = true,
                canRedo = false
            )
        }
    }


    fun cropImageOverlay(
        id: String,
        cropLeft: Float,
        cropTop: Float,
        cropRight: Float,
        cropBottom: Float
    ) {
        val ov = _uiState.value.overlays.filterIsInstance<PdfOverlay.ImageOverlay>()
            .firstOrNull { it.id == id } ?: return
        val src = android.graphics.BitmapFactory.decodeFile(ov.imagePath) ?: return
        val l = cropLeft.coerceIn(0f, 0.9f)
        val t = cropTop.coerceIn(0f, 0.9f)
        val r = cropRight.coerceIn(l + 0.05f, 1f)
        val b = cropBottom.coerceIn(t + 0.05f, 1f)
        val px = (l * src.width).toInt().coerceIn(0, src.width - 2)
        val py = (t * src.height).toInt().coerceIn(0, src.height - 2)
        val pw = ((r - l) * src.width).toInt().coerceIn(2, src.width - px)
        val ph = ((b - t) * src.height).toInt().coerceIn(2, src.height - py)
        val cropped = Bitmap.createBitmap(src, px, py, pw, ph)
        if (cropped !== src) src.recycle()
        val outFile = File(getApplication<Application>().cacheDir, "img_crop_${System.currentTimeMillis()}.png")
        outFile.outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
        cropped.recycle()

        val oldW = ov.rect.width()
        val oldH = ov.rect.height()
        val newRect = RectF(
            ov.rect.left + l * oldW,
            ov.rect.top + t * oldH,
            ov.rect.left + r * oldW,
            ov.rect.top + b * oldH
        )

        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.map { item ->
                    if (item is PdfOverlay.ImageOverlay && item.id == id) {
                        item.copy(imagePath = outFile.absolutePath, rect = newRect)
                    } else item
                },
                canUndo = true,
                canRedo = false
            )
        }
    }


    fun deleteImageOverlay(id: String) {
        undoStack.add(_uiState.value.overlays)
        redoStack.clear()
        val isHfGroup = id.startsWith("hf_img_")
        val prefix = if (isHfGroup) id.substringBeforeLast("_") + "_" else ""
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.filterNot {
                    it is PdfOverlay.ImageOverlay && (it.id == id || (isHfGroup && it.id.startsWith(prefix)))
                },
                selectedImageOverlayId = if (state.selectedImageOverlayId == id) null else state.selectedImageOverlayId,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun eraseDrawingsAt(pageIndex: Int, xNorm: Float, yNorm: Float, radius: Float = 0.032f) {
        val current = _uiState.value.overlays
        val toRemove = current.filter { ov ->
            ov.pageIndex == pageIndex && ov is PdfOverlay.InkStroke &&
                ov.points.any { (px, py) ->
                    kotlin.math.hypot(px - xNorm, py - yNorm) <= radius
                }
        }.map { it.id }.toSet()

        val savedToDelete = _uiState.value.graphicObjectsByPage[pageIndex].orEmpty().filter { obj ->
            if (obj.label != "Drawing") return@filter false
            val prevMove = current.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            if (prevMove?.isDeleted == true) return@filter false
            val r = prevMove?.targetRect ?: obj.rect
            xNorm in (r.left - radius * 0.6f)..(r.right + radius * 0.6f) &&
                yNorm in (r.top - radius * 0.6f)..(r.bottom + radius * 0.6f)
        }

        val deletedNativeIds = current.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
            .filter { it.pageIndex == pageIndex }
            .map { it.annotationId }
            .toSet()
        val nativeToDelete = _uiState.value.savedAnnotationsByPage[pageIndex].orEmpty().filter { ann ->
            ann.kind == PdfAnnotationKind.INK &&
                ann.id !in deletedNativeIds &&
                xNorm in (ann.rect.left - radius)..(ann.rect.right + radius) &&
                yNorm in (ann.rect.top - radius)..(ann.rect.bottom + radius)
        }

        if (toRemove.isEmpty() && savedToDelete.isEmpty() && nativeToDelete.isEmpty()) return
        undoStack.add(current)
        redoStack.clear()
        val newOverlays = current.filterNot { it.id in toRemove }.toMutableList()
        nativeToDelete.forEach { ann ->
            newOverlays.add(
                PdfOverlay.DeleteNativeAnnotation(
                    id = "del_ann_${ann.id}",
                    pageIndex = pageIndex,
                    annotationId = ann.id,
                    rect = ann.rect,
                    kind = ann.kind
                )
            )
        }
        savedToDelete.forEach { obj ->
            val prevMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id }
            newOverlays.add(
                PdfOverlay.MoveGraphicObject(
                    id = prevMove?.id ?: "del_${obj.id}",
                    pageIndex = obj.pageIndex,
                    objectId = obj.id,
                    originalRect = obj.rect,
                    targetRect = prevMove?.targetRect ?: obj.rect,
                    fillColorArgb = prevMove?.fillColorArgb ?: obj.fillColorArgb,
                    strokeColorArgb = prevMove?.strokeColorArgb ?: obj.strokeColorArgb,
                    isDeleted = true,
                    isDuplicate = prevMove?.isDuplicate ?: false
                )
            )
        }
        _uiState.update { state ->
            state.copy(
                overlays = newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        if (savedToDelete.isNotEmpty()) {
            refreshStrippedPageBitmap(pageIndex)
        }
    }

    fun eraseMarkupsAt(pageIndex: Int, xNorm: Float, yNorm: Float, radius: Float = 0.025f) {
        val current = _uiState.value.overlays
        val toRemove = current.filter { ov ->
            ov.pageIndex == pageIndex && ov is PdfOverlay.BoxAnnotation &&
                (ov.type == AnnotationTool.HIGHLIGHT ||
                    ov.type == AnnotationTool.UNDERLINE ||
                    ov.type == AnnotationTool.STRIKETHROUGH) &&
                xNorm in (ov.rect.left - radius)..(ov.rect.right + radius) &&
                yNorm in (ov.rect.top - radius)..(ov.rect.bottom + radius)
        }.map { it.id }.toSet()

        val savedToDelete = _uiState.value.graphicObjectsByPage[pageIndex].orEmpty().filter { obj ->
            if (obj.label != "Markup") return@filter false
            val prevMove = current.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            if (prevMove?.isDeleted == true) return@filter false
            val r = prevMove?.targetRect ?: obj.rect
            xNorm in (r.left - radius)..(r.right + radius) &&
                yNorm in (r.top - radius)..(r.bottom + radius)
        }

        val deletedNativeIds = current.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
            .filter { it.pageIndex == pageIndex }
            .map { it.annotationId }
            .toSet()
        val nativeToDelete = _uiState.value.savedAnnotationsByPage[pageIndex].orEmpty().filter { ann ->
            ann.kind == PdfAnnotationKind.MARKUP &&
                ann.id !in deletedNativeIds &&
                xNorm in (ann.rect.left - radius)..(ann.rect.right + radius) &&
                yNorm in (ann.rect.top - radius)..(ann.rect.bottom + radius)
        }

        if (toRemove.isEmpty() && savedToDelete.isEmpty() && nativeToDelete.isEmpty()) return
        undoStack.add(current)
        redoStack.clear()
        val newOverlays = current.filterNot { it.id in toRemove }.toMutableList()
        nativeToDelete.forEach { ann ->
            newOverlays.add(
                PdfOverlay.DeleteNativeAnnotation(
                    id = "del_ann_${ann.id}",
                    pageIndex = pageIndex,
                    annotationId = ann.id,
                    rect = ann.rect,
                    kind = ann.kind
                )
            )
        }
        savedToDelete.forEach { obj ->
            val prevMove = newOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
                .lastOrNull { it.objectId == obj.id }
            newOverlays.removeAll { it is PdfOverlay.MoveGraphicObject && it.objectId == obj.id }
            newOverlays.add(
                PdfOverlay.MoveGraphicObject(
                    id = prevMove?.id ?: "del_mk_${obj.id}",
                    pageIndex = obj.pageIndex,
                    objectId = obj.id,
                    originalRect = obj.rect,
                    targetRect = prevMove?.targetRect ?: obj.rect,
                    fillColorArgb = prevMove?.fillColorArgb ?: obj.fillColorArgb,
                    strokeColorArgb = prevMove?.strokeColorArgb ?: obj.strokeColorArgb,
                    isDeleted = true,
                    isDuplicate = prevMove?.isDuplicate ?: false
                )
            )
        }
        _uiState.update { state ->
            state.copy(
                overlays = newOverlays,
                canUndo = true,
                canRedo = false
            )
        }
        if (savedToDelete.isNotEmpty() || nativeToDelete.isNotEmpty()) {
            refreshStrippedPageBitmap(pageIndex)
        }
    }

    fun clearDrawingsOnPage(pageIndex: Int) {
        val current = _uiState.value.overlays
        if (current.none { it.pageIndex == pageIndex && it is PdfOverlay.InkStroke }) return
        undoStack.add(current)
        redoStack.clear()
        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.filterNot { it.pageIndex == pageIndex && it is PdfOverlay.InkStroke },
                canUndo = true,
                canRedo = false
            )
        }
    }


    fun saveAndPlaceSignature(label: String, bitmap: Bitmap, pageIndex: Int) {
        viewModelScope.launch {
            val saved = fileRepo.saveSignature(label, bitmap)
            addImageOrSignature(pageIndex, saved.imagePath)
        }
    }

    fun saveSignatureForPlacement(label: String, bitmap: Bitmap, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val saved = fileRepo.saveSignature(label, bitmap)
            onReady(saved.imagePath)
        }
    }

    fun deleteSavedSignature(sig: com.propdf.editor.data.db.SignatureEntity) {
        viewModelScope.launch {
            fileRepo.deleteSignature(sig)
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(_uiState.value.overlays)
        val loadedPages = _uiState.value.pageBitmaps.keys
        val affectedPages = (_uiState.value.overlays + prev).flatMap { ov ->
            when (ov) {
                is PdfOverlay.ReplaceTextBlock, is PdfOverlay.MoveGraphicObject, is PdfOverlay.LinkOverlay, is PdfOverlay.DeleteNativeAnnotation -> listOf(ov.pageIndex)
                is PdfOverlay.WatermarkOverlay -> ov.config.targetPages?.toList() ?: loadedPages.toList()
                else -> emptyList()
            }
        }.toSet()
        _uiState.update {
            it.copy(
                overlays = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        affectedPages.filter { it in loadedPages }.forEach { refreshStrippedPageBitmap(it) }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(_uiState.value.overlays)
        val loadedPages = _uiState.value.pageBitmaps.keys
        val affectedPages = (_uiState.value.overlays + next).flatMap { ov ->
            when (ov) {
                is PdfOverlay.ReplaceTextBlock, is PdfOverlay.MoveGraphicObject, is PdfOverlay.LinkOverlay, is PdfOverlay.DeleteNativeAnnotation -> listOf(ov.pageIndex)
                is PdfOverlay.WatermarkOverlay -> ov.config.targetPages?.toList() ?: loadedPages.toList()
                else -> emptyList()
            }
        }.toSet()
        _uiState.update {
            it.copy(
                overlays = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        affectedPages.filter { it in loadedPages }.forEach { refreshStrippedPageBitmap(it) }
    }

    fun search(query: String) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val matches = pdfEngine.searchText(File(path), query)
            _uiState.update { it.copy(searchResults = matches, isBusy = false, busyMessage = null) }
        }
    }

    fun saveChanges() {
        val state = _uiState.value
        if (state.isBusy) return
        val file = File(state.filePath)
        if (!file.exists() || (state.overlays.isEmpty() && !state.canUndo)) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Saving...") }
            val redactions = state.overlays
                .filterIsInstance<PdfOverlay.BoxAnnotation>()
                .filter { it.type == AnnotationTool.REDACT }
            val normalOverlays = state.overlays.filterNot {
                it is PdfOverlay.BoxAnnotation && it.type == AnnotationTool.REDACT
            }

            var result = if (normalOverlays.isNotEmpty() || state.canUndo) {
                pdfEngine.saveOverlaysToPdf(file, normalOverlays, file)
            } else {
                Result.success(file)
            }

            if (result.isSuccess && redactions.isNotEmpty()) {
                val grouped = redactions.groupBy({ it.pageIndex }, { it.rect })
                result = securityEngine.redactPdf(getApplication(), file, file, grouped)
            }

            result.onSuccess {
                undoStack.clear()
                redoStack.clear()
                fileRepo.registerPdfFile(file, state.fileName)
                val savedNotes = pdfEngine.extractSavedAnnotations(file)
                val detectedWm = securityEngine.detectWatermark(file)
                extractedTextPages.clear()
                _uiState.update {
                    it.copy(
                        overlays = savedNotes,
                        textBlocksByPage = emptyMap(),
                        graphicObjectsByPage = emptyMap(),
                        linksByPage = emptyMap(),
                        savedAnnotationsByPage = emptyMap(),
                        detectedWatermark = detectedWm,
                        pageBitmaps = emptyMap(),
                        reloadVersion = it.reloadVersion + 1,
                        canUndo = false,
                        canRedo = false,
                        isBusy = false,
                        busyMessage = null,
                        statusMessage = "Saved changes to PDF"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, busyMessage = null, statusMessage = "Save failed: ${err.message}")
                }
            }
        }
    }

    fun saveFormUpdates(updates: Map<String, String>) {
        val file = File(_uiState.value.filePath)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Saving form...") }
            pdfEngine.saveFormFields(file, updates)
                .onSuccess {
                    val refreshed = pdfEngine.getFormFields(file)
                    _uiState.update {
                        it.copy(
                            formFields = refreshed,
                            pageBitmaps = emptyMap(),
                            reloadVersion = it.reloadVersion + 1,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "Form fields saved"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, busyMessage = null, statusMessage = "Form save error: ${err.message}")
                    }
                }
        }
    }

    fun scanAllPageNumbers(
        onResult: (PageNumberFormat, Boolean, HFAlign, Int) -> Unit
    ) {
        val path = _uiState.value.filePath
        val count = _uiState.value.pageCount
        if (path.isBlank() || count <= 0) {
            onResult(PageNumberFormat.PLAIN, false, HFAlign.CENTER, 0)
            return
        }
        val file = File(path)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Scanning page numbers...") }
            try {
                val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
                val currentOverlays = _uiState.value.overlays
                val foundMap = mutableMapOf<Int, PdfTextBlock>()
                val fmtCounts = mutableMapOf<PageNumberFormat, Int>()
                var headerHits = 0
                var footerHits = 0
                val alignCounts = mutableMapOf<HFAlign, Int>()

                val missingPages = (0 until count).filter { it !in extractedTextPages }
                if (missingPages.isNotEmpty()) {
                    pdfEngine.extractTextBlocksForPages(file, missingPages, sampleColors = false)
                        .forEach { (p, blks) -> mergeExtractedBlocks(blocksMap, p, blks) }
                }

                for (p in 0 until count) {
                    val pageOverlays = currentOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .filter { it.pageIndex == p }
                    val byBlockId = pageOverlays.associateBy { it.blockId }

                    var matchedBlock: PdfTextBlock? = null
                    var matchedFmt: PageNumberFormat? = null

                    // 1. Check live hf_num_ overlays first
                    val liveNumOv = pageOverlays.lastOrNull {
                        it.id.startsWith("hf_num_") && it.newText.isNotBlank() && !it.id.startsWith("hf_num_rm_")
                    }
                    if (liveNumOv != null) {
                        matchedFmt = pdfEngine.matchNumberFormat(liveNumOv.newText) ?: PageNumberFormat.PLAIN
                        matchedBlock = PdfTextBlock(
                            id = liveNumOv.blockId,
                            pageIndex = p,
                            rect = RectF(liveNumOv.targetRect),
                            text = liveNumOv.newText,
                            fontSizePt = liveNumOv.fontSizePt,
                            pageWidthPt = liveNumOv.pageWidthPt
                        )
                    } else {
                        // 2. Check existing PDF blocks + live ReplaceTextBlock edits in header/footer zones
                        val blocks = blocksMap[p].orEmpty()
                        for (b in blocks) {
                            val ov = byBlockId[b.id]
                            if (ov != null && ov.newText.isBlank()) continue
                            val effText = (ov?.newText ?: b.text).trim()
                            val effRect = ov?.targetRect ?: b.rect
                            val inZone = effRect.centerY() <= 0.26f || effRect.centerY() >= 0.74f
                            if (!inZone) continue
                            val fmt = pdfEngine.matchNumberFormat(effText)
                            if (fmt != null) {
                                matchedBlock = b.copy(rect = RectF(effRect), text = effText)
                                matchedFmt = fmt
                                break
                            }
                        }
                        // 2b. Fallback: embedded page number inside a header/footer block (e.g. "Footer  1")
                        if (matchedBlock == null) {
                            for (b in blocks) {
                                val ov = byBlockId[b.id]
                                if (ov != null && ov.newText.isBlank()) continue
                                val effText = (ov?.newText ?: b.text).trim()
                                val effRect = ov?.targetRect ?: b.rect
                                val inZone = effRect.centerY() <= 0.26f || effRect.centerY() >= 0.74f
                                if (!inZone) continue
                                val fmt = pdfEngine.matchEmbeddedNumberFormat(effText) ?: continue
                                matchedBlock = b.copy(rect = RectF(effRect), text = effText)
                                matchedFmt = fmt
                                break
                            }
                        }
                        // 3. Also check user-added hf_txt_ overlays in header/footer zones
                        if (matchedBlock == null) {
                            val hfTxtOv = pageOverlays.lastOrNull { ov ->
                                ov.id.contains("hf_txt_") && ov.newText.isNotBlank() &&
                                    (ov.targetRect.centerY() <= 0.26f || ov.targetRect.centerY() >= 0.74f) &&
                                    pdfEngine.matchEmbeddedNumberFormat(ov.newText) != null
                            }
                            if (hfTxtOv != null) {
                                matchedFmt = pdfEngine.matchEmbeddedNumberFormat(hfTxtOv.newText)
                                matchedBlock = PdfTextBlock(
                                    id = hfTxtOv.blockId,
                                    pageIndex = p,
                                    rect = RectF(hfTxtOv.targetRect),
                                    text = hfTxtOv.newText,
                                    fontSizePt = hfTxtOv.fontSizePt,
                                    pageWidthPt = hfTxtOv.pageWidthPt
                                )
                            }
                        }
                    }

                    if (matchedBlock != null && matchedFmt != null) {
                        foundMap[p] = matchedBlock
                        fmtCounts[matchedFmt] = (fmtCounts[matchedFmt] ?: 0) + 1
                        if (matchedBlock.rect.centerY() <= 0.5f) headerHits++ else footerHits++
                        val al = when {
                            matchedBlock.rect.centerX() < 0.34f -> HFAlign.LEFT
                            matchedBlock.rect.centerX() > 0.66f -> HFAlign.RIGHT
                            else -> HFAlign.CENTER
                        }
                        alignCounts[al] = (alignCounts[al] ?: 0) + 1
                    }
                }

                _uiState.update {
                    it.copy(
                        textBlocksByPage = blocksMap,
                        detectedPageNumberBlocks = foundMap
                    )
                }
                val bestFmt = fmtCounts.maxByOrNull { it.value }?.key ?: PageNumberFormat.PLAIN
                val bestInHeader = headerHits > footerHits
                val bestAlign = alignCounts.maxByOrNull { it.value }?.key ?: HFAlign.CENTER
                onResult(bestFmt, bestInHeader, bestAlign, foundMap.size)
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
        }
    }

    fun applyLivePageNumbers(
        format: PageNumberFormat,
        inHeader: Boolean,
        align: HFAlign,
        startNumber: Int,
        targetPages: Set<Int>?
    ) {
        if (format == PageNumberFormat.NONE) {
            removePageNumbersOnly(targetPages)
            return
        }
        val path = _uiState.value.filePath
        val count = _uiState.value.pageCount
        if (path.isBlank() || count <= 0) return
        val file = File(path)
        hfNumSyncJob?.cancel()
        hfNumSyncJob = viewModelScope.launch {
            kotlinx.coroutines.delay(150)
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying page numbers...") }
            try {
                val activePages = (targetPages ?: (0 until count).toSet())
                    .filter { it in 0 until count }
                    .sorted()
                if (activePages.isEmpty()) return@launch
                val totalDisplay = activePages.size.coerceAtLeast(1)

                val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
                val detected = _uiState.value.detectedPageNumberBlocks.toMutableMap()
                val currentOverlays = _uiState.value.overlays.toMutableList()

                // Remove old hf_num_ previews (preserving hf_num_rm_ so moved/replaced original numbers stay hidden)
                val staleNumPages = currentOverlays
                    .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                    .filter { it.id.startsWith("hf_num_") && !it.id.startsWith("hf_num_rm_") }
                    .map { it.pageIndex }
                    .toSet()
                currentOverlays.removeAll { ov ->
                    ov is PdfOverlay.ReplaceTextBlock &&
                        ov.id.startsWith("hf_num_") &&
                        !ov.id.startsWith("hf_num_rm_")
                }
                for (sp in staleNumPages) {
                    if (sp !in activePages) {
                        currentOverlays.removeAll { ov ->
                            ov is PdfOverlay.ReplaceTextBlock &&
                                ov.pageIndex == sp &&
                                ov.id.startsWith("hf_num_rm_")
                        }
                        blocksMap[sp] = blocksMap[sp].orEmpty().filterNot { it.id.startsWith("hf_num_") }
                        val origNumBlk = blocksMap[sp].orEmpty().firstOrNull { b ->
                            val inZone = b.rect.centerY() <= 0.26f || b.rect.centerY() >= 0.74f
                            inZone && pdfEngine.matchNumberFormat(b.text.trim()) != null
                        }
                        if (origNumBlk != null) {
                            detected[sp] = origNumBlk
                        } else if (detected[sp]?.id?.startsWith("hf_num_") == true) {
                            detected.remove(sp)
                        }
                    }
                }

                val yTop = if (inHeader) 0.036f else 0.935f
                val boxH = 0.024f
                val pdfAlign = when (align) {
                    HFAlign.LEFT -> PdfTextAlign.LEFT
                    HFAlign.CENTER -> PdfTextAlign.CENTER
                    HFAlign.RIGHT -> PdfTextAlign.RIGHT
                }
                fun fitWidthFor(txt: String): Float =
                    (txt.length * 0.0115f + 0.022f).coerceIn(0.042f, 0.24f)

                fun fitRectAround(base: RectF, targetW: Float, a: PdfTextAlign): RectF {
                    val h = base.height().coerceAtLeast(boxH)
                    return when (a) {
                        PdfTextAlign.LEFT -> {
                            val l = base.left.coerceIn(0.02f, (0.98f - targetW).coerceAtLeast(0.02f))
                            RectF(l, base.top, (l + targetW).coerceAtMost(0.98f), (base.top + h).coerceAtMost(0.985f))
                        }
                        PdfTextAlign.RIGHT -> {
                            val r = base.right.coerceIn((0.02f + targetW).coerceAtMost(0.98f), 0.98f)
                            RectF((r - targetW).coerceAtLeast(0.02f), base.top, r, (base.top + h).coerceAtMost(0.985f))
                        }
                        else -> {
                            val cx = base.centerX().coerceIn(0.02f + targetW / 2f, 0.98f - targetW / 2f)
                            RectF(cx - targetW / 2f, base.top, cx + targetW / 2f, (base.top + h).coerceAtMost(0.985f))
                        }
                    }
                }

                val affectedPages = staleNumPages.toMutableSet()
                val missingNumPages = activePages.filter { it !in extractedTextPages }
                if (missingNumPages.isNotEmpty()) {
                    pdfEngine.extractTextBlocksForPages(file, missingNumPages, sampleColors = false)
                        .forEach { (p, blks) -> mergeExtractedBlocks(blocksMap, p, blks) }
                }
                activePages.forEachIndexed { idx, p ->
                    blocksMap[p] = blocksMap[p].orEmpty().filterNot { it.id.startsWith("hf_num_") }
                    val numStr = pdfEngine.formatPageNumber(startNumber + idx, totalDisplay, format)
                    val fitW = fitWidthFor(numStr)
                    val slotRect = when (align) {
                        HFAlign.LEFT -> RectF(0.06f, yTop, (0.06f + fitW).coerceAtMost(0.96f), yTop + boxH)
                        HFAlign.CENTER -> RectF(0.5f - fitW / 2f, yTop, 0.5f + fitW / 2f, yTop + boxH)
                        HFAlign.RIGHT -> RectF((0.94f - fitW).coerceAtLeast(0.04f), yTop, 0.94f, yTop + boxH)
                    }
                    val prevDetected = detected[p]
                    val existingOrig = prevDetected?.takeIf { !it.id.startsWith("hf_num_") }

                    if (existingOrig != null && !existingOrig.id.startsWith("hf_txt_")) {
                        val origInHeader = existingOrig.rect.centerY() <= 0.5f
                        val origAlign = when {
                            existingOrig.rect.centerX() < 0.34f -> HFAlign.LEFT
                            existingOrig.rect.centerX() > 0.66f -> HFAlign.RIGHT
                            else -> HFAlign.CENTER
                        }
                        val sameSpot = (origInHeader == inHeader) && (origAlign == align)
                        currentOverlays.removeAll {
                            it is PdfOverlay.ReplaceTextBlock && it.blockId == existingOrig.id
                        }
                        if (sameSpot) {
                            val fittedRect = fitRectAround(existingOrig.rect, fitW, pdfAlign)
                            val ov = PdfOverlay.ReplaceTextBlock(
                                id = "hf_num_$p",
                                pageIndex = p,
                                blockId = existingOrig.id,
                                originalRect = existingOrig.rect,
                                targetRect = fittedRect,
                                newText = numStr,
                                fontName = "Arial",
                                fontSizePt = existingOrig.fontSizePt.coerceIn(7f, 20f),
                                alignment = pdfAlign,
                                colorArgb = 0xFF111827.toInt()
                            )
                            currentOverlays.add(ov)
                            detected[p] = existingOrig.copy(rect = fittedRect, text = numStr)
                        } else {
                            currentOverlays.add(
                                PdfOverlay.ReplaceTextBlock(
                                    id = "hf_num_rm_${existingOrig.id}",
                                    pageIndex = p,
                                    blockId = existingOrig.id,
                                    originalRect = existingOrig.rect,
                                    targetRect = existingOrig.rect,
                                    newText = ""
                                )
                            )
                            val newId = "hf_num_$p"
                            currentOverlays.add(
                                PdfOverlay.ReplaceTextBlock(
                                    id = newId,
                                    pageIndex = p,
                                    blockId = newId,
                                    originalRect = RectF(0f, 0f, 0f, 0f),
                                    targetRect = RectF(slotRect),
                                    newText = numStr,
                                    fontName = "Arial",
                                    fontSizePt = 10f,
                                    alignment = pdfAlign,
                                    colorArgb = 0xFF111827.toInt()
                                )
                            )
                            val newBlk = PdfTextBlock(
                                id = newId,
                                pageIndex = p,
                                rect = RectF(slotRect),
                                text = numStr,
                                fontSizePt = 10f,
                                pageWidthPt = 595f,
                                initialParagraphs = listOf(
                                    StyledParagraph(
                                        numStr,
                                        ParagraphStyle(
                                            fontName = "Arial",
                                            fontSizePt = 10f,
                                            alignment = pdfAlign,
                                            colorArgb = 0xFF111827.toInt()
                                        )
                                    )
                                )
                            )
                            blocksMap[p] = blocksMap[p].orEmpty() + newBlk
                            detected[p] = newBlk
                        }
                    } else {
                        // Preserve moved position if prevDetected was already an hf_num_ in the same header/footer zone & alignment
                        val targetRect = if (prevDetected != null && prevDetected.id.startsWith("hf_num_")) {
                            val prevInHeader = prevDetected.rect.centerY() <= 0.5f
                            val prevAlign = when {
                                prevDetected.rect.centerX() < 0.34f -> HFAlign.LEFT
                                prevDetected.rect.centerX() > 0.66f -> HFAlign.RIGHT
                                else -> HFAlign.CENTER
                            }
                            if (prevInHeader == inHeader && prevAlign == align) {
                                fitRectAround(prevDetected.rect, fitW, pdfAlign)
                            } else {
                                RectF(slotRect)
                            }
                        } else {
                            RectF(slotRect)
                        }
                        val newId = "hf_num_$p"
                        currentOverlays.add(
                            PdfOverlay.ReplaceTextBlock(
                                id = newId,
                                pageIndex = p,
                                blockId = newId,
                                originalRect = RectF(0f, 0f, 0f, 0f),
                                targetRect = targetRect,
                                newText = numStr,
                                fontName = "Arial",
                                fontSizePt = 10f,
                                alignment = pdfAlign,
                                colorArgb = 0xFF111827.toInt()
                            )
                        )
                        val newBlk = PdfTextBlock(
                            id = newId,
                            pageIndex = p,
                            rect = targetRect,
                            text = numStr,
                            fontSizePt = 10f,
                            pageWidthPt = 595f,
                            initialParagraphs = listOf(
                                StyledParagraph(
                                    numStr,
                                    ParagraphStyle(
                                        fontName = "Arial",
                                        fontSizePt = 10f,
                                        alignment = pdfAlign,
                                        colorArgb = 0xFF111827.toInt()
                                    )
                                )
                            )
                        )
                        blocksMap[p] = blocksMap[p].orEmpty() + newBlk
                        detected[p] = newBlk
                    }
                    affectedPages.add(p)
                }

                val curPage = _uiState.value.currentPage
                _uiState.update {
                    it.copy(
                        textBlocksByPage = blocksMap,
                        overlays = currentOverlays,
                        detectedPageNumberBlocks = detected,
                        pageBitmaps = it.pageBitmaps - affectedPages,
                        canUndo = true
                    )
                }
                affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
        }
    }

    fun moveLivePageNumbersRect(
        newRect: RectF,
        format: PageNumberFormat,
        startNumber: Int,
        targetPages: Set<Int>?
    ) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val activePages = (targetPages ?: (0 until count).toSet())
            .filter { it in 0 until count }
            .sorted()
        if (activePages.isEmpty()) return
        val totalDisplay = activePages.size.coerceAtLeast(1)
        val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
        val detected = _uiState.value.detectedPageNumberBlocks.toMutableMap()
        val currentOverlays = _uiState.value.overlays.toMutableList()
        val affectedPages = mutableSetOf<Int>()

        undoStack.add(currentOverlays.toList())
        redoStack.clear()

        val pdfAlign = when {
            newRect.centerX() < 0.34f -> PdfTextAlign.LEFT
            newRect.centerX() > 0.66f -> PdfTextAlign.RIGHT
            else -> PdfTextAlign.CENTER
        }

        activePages.forEachIndexed { idx, p ->
            val numStr = pdfEngine.formatPageNumber(startNumber + idx, totalDisplay, format)
            val existingOrig = detected[p]?.takeIf { !it.id.startsWith("hf_num_") && !it.id.startsWith("hf_txt_") }
            if (existingOrig != null) {
                currentOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == existingOrig.id }
                currentOverlays.add(
                    PdfOverlay.ReplaceTextBlock(
                        id = "hf_num_rm_${existingOrig.id}",
                        pageIndex = p,
                        blockId = existingOrig.id,
                        originalRect = existingOrig.rect,
                        targetRect = existingOrig.rect,
                        newText = ""
                    )
                )
            }
            val newId = "hf_num_$p"
            currentOverlays.removeAll {
                it is PdfOverlay.ReplaceTextBlock && it.pageIndex == p && it.id == newId
            }
            currentOverlays.add(
                PdfOverlay.ReplaceTextBlock(
                    id = newId,
                    pageIndex = p,
                    blockId = newId,
                    originalRect = RectF(0f, 0f, 0f, 0f),
                    targetRect = RectF(newRect),
                    newText = numStr,
                    fontName = "Arial",
                    fontSizePt = 10f,
                    alignment = pdfAlign,
                    colorArgb = 0xFF111827.toInt()
                )
            )
            val newBlk = PdfTextBlock(
                id = newId,
                pageIndex = p,
                rect = RectF(newRect),
                text = numStr,
                fontSizePt = 10f,
                pageWidthPt = 595f,
                initialParagraphs = listOf(
                    StyledParagraph(
                        numStr,
                        ParagraphStyle(
                            fontName = "Arial",
                            fontSizePt = 10f,
                            alignment = pdfAlign,
                            colorArgb = 0xFF111827.toInt()
                        )
                    )
                )
            )
            blocksMap[p] = blocksMap[p].orEmpty().filterNot { it.id.startsWith("hf_num_") } + newBlk
            detected[p] = newBlk
            affectedPages.add(p)
        }

        val curPage = _uiState.value.currentPage
        _uiState.update {
            it.copy(
                textBlocksByPage = blocksMap,
                overlays = currentOverlays,
                detectedPageNumberBlocks = detected,
                pageBitmaps = it.pageBitmaps - affectedPages,
                canUndo = true,
                canRedo = false
            )
        }
        affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
    }

    fun removePageNumbersOnly(targetPages: Set<Int>? = null) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val activePages = (targetPages ?: (0 until count).toSet()).filter { it in 0 until count }.toSet()
        val currentOverlays = _uiState.value.overlays.toMutableList()
        val detected = _uiState.value.detectedPageNumberBlocks.toMutableMap()
        val affectedPages = mutableSetOf<Int>()

        undoStack.add(currentOverlays.toList())
        redoStack.clear()

        currentOverlays.removeAll { ov ->
            ov is PdfOverlay.ReplaceTextBlock &&
                ov.pageIndex in activePages &&
                ov.id.startsWith("hf_num_")
        }

        val blocksMap = _uiState.value.textBlocksByPage.toMutableMap()
        for (p in activePages) {
            blocksMap[p] = blocksMap[p].orEmpty().filterNot { it.id.startsWith("hf_num_") }
            val orig = detected[p]
            if (orig != null && !orig.id.startsWith("hf_num_")) {
                currentOverlays.removeAll { it is PdfOverlay.ReplaceTextBlock && it.blockId == orig.id }
                currentOverlays.add(
                    PdfOverlay.ReplaceTextBlock(
                        id = "hf_num_rm_${orig.id}",
                        pageIndex = p,
                        blockId = orig.id,
                        originalRect = orig.rect,
                        targetRect = orig.rect,
                        newText = ""
                    )
                )
            }
            if (detected.remove(p) != null) {
                affectedPages.add(p)
            }
        }

        val curPage = _uiState.value.currentPage
        _uiState.update {
            it.copy(
                textBlocksByPage = blocksMap,
                overlays = currentOverlays,
                detectedPageNumberBlocks = detected,
                pageBitmaps = it.pageBitmaps - affectedPages,
                canUndo = true,
                canRedo = false,
                statusMessage = "Page numbers removed"
            )
        }
        affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
    }

    fun detectHeaderFooter(onResult: (DetectedHeaderFooter) -> Unit) {
        val path = _uiState.value.filePath
        if (path.isBlank()) {
            onResult(DetectedHeaderFooter())
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val detected = pdfEngine.detectHeaderFooter(File(path))
            _uiState.update { it.copy(isBusy = false) }
            onResult(detected)
        }
    }

    fun applyHeaderFooter(config: HeaderFooterConfig) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        val file = File(path)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Applying header & footer...") }
            try {
                val additions = pdfEngine.buildApplyHeaderFooterOverlays(file, config)
                if (additions.isEmpty()) {
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "No header or footer changes") }
                    return@launch
                }
                val current = _uiState.value.overlays
                undoStack.add(current)
                redoStack.clear()
                val affectedPages = additions.map { it.pageIndex }.toSet()
                val filtered = current.filterNot { ov ->
                    ov.pageIndex in affectedPages && (
                        (config.applyHeader && (ov.id.startsWith("hf_add_${ov.pageIndex}_h") || ov.id.startsWith("hf_line_h_") || ov.id.startsWith("hf_logo_h_"))) ||
                            (config.applyFooter && (ov.id.startsWith("hf_add_${ov.pageIndex}_f") || ov.id.startsWith("hf_line_f_") || ov.id.startsWith("hf_logo_f_")))
                        )
                }
                val curPage = _uiState.value.currentPage
                _uiState.update {
                    it.copy(
                        overlays = filtered + additions,
                        canUndo = true,
                        canRedo = false,
                        isBusy = false,
                        busyMessage = null,
                        pageBitmaps = it.pageBitmaps - affectedPages,
                        statusMessage = "Updated (tap Save to commit, or Undo)"
                    )
                }
                affectedPages.filter { kotlin.math.abs(it - curPage) <= 1 }.forEach { refreshStrippedPageBitmap(it) }
            } finally {
                _uiState.update { it.copy(isBusy = false, busyMessage = null) }
            }
        }
    }

    fun removeHeaderFooter(removeHeader: Boolean, removeFooter: Boolean) {
        val path = _uiState.value.filePath
        if (path.isBlank()) return
        val file = File(path)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val current = _uiState.value.overlays
            val unsavedToRemove = current.filter { ov ->
                val isImgInZone = ov is PdfOverlay.ImageOverlay && (
                    (removeHeader && ov.rect.centerY() < 0.24f) ||
                        (removeFooter && ov.rect.centerY() > 0.76f)
                    )
                val isTxtInZone = ov is PdfOverlay.ReplaceTextBlock && ov.id.contains("hf_txt_") && (
                    (removeHeader && ov.targetRect.centerY() < 0.24f) ||
                        (removeFooter && ov.targetRect.centerY() > 0.76f)
                    )
                isImgInZone || isTxtInZone ||
                    (removeHeader && (ov.id.startsWith("hf_add_${ov.pageIndex}_h") || ov.id.startsWith("hf_line_h_") || ov.id.startsWith("hf_logo_h_"))) ||
                    (removeFooter && (ov.id.startsWith("hf_add_${ov.pageIndex}_f") || ov.id.startsWith("hf_line_f_") || ov.id.startsWith("hf_logo_f_")))
            }.map { it.id }.toSet()
            val savedRemovals = pdfEngine.buildRemoveHeaderFooterOverlays(file, removeHeader, removeFooter)

            if (unsavedToRemove.isEmpty() && savedRemovals.isEmpty()) {
                _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "No matching header or footer found") }
                return@launch
            }

            undoStack.add(current)
            redoStack.clear()
            val updated = current.filterNot { it.id in unsavedToRemove } + savedRemovals
            val affectedPages = (savedRemovals.map { it.pageIndex } +
                current.filter { it.id in unsavedToRemove }.map { it.pageIndex }).toSet()

            _uiState.update {
                it.copy(
                    overlays = updated,
                    canUndo = true,
                    canRedo = false,
                    isBusy = false, busyMessage = null,
                    statusMessage = "Removed (tap Save to commit, or Undo)"
                )
            }
            affectedPages.forEach { refreshStrippedPageBitmap(it) }
        }
    }

    fun toggleReadAloud() {
        if (_uiState.value.isSpeaking) {
            tts?.stop()
            _uiState.update { it.copy(isSpeaking = false) }
            return
        }
        val path = _uiState.value.filePath
        val page = _uiState.value.currentPage
        if (!ttsReady || path.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Text-to-Speech not ready") }
            return
        }
        viewModelScope.launch {
            val text = pdfEngine.extractPageText(File(path), page)
            if (text.isBlank()) {
                _uiState.update { it.copy(statusMessage = "No selectable text on this page") }
            } else {
                _uiState.update { it.copy(isSpeaking = true) }
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "page_$page")
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun exportCurrentPdf(
        suffix: String,
        busyLabel: String,
        action: suspend (File, File) -> Result<File>,
        onExported: (File) -> Unit
    ) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = busyLabel) }
            val out = fileRepo.uniqueFile(fileRepo.workspaceDir, "${file.nameWithoutExtension}$suffix")
            action(file, out)
                .onSuccess {
                    _uiState.update { s -> s.copy(isBusy = false, busyMessage = null, statusMessage = "Exported ${it.name}") }
                    onExported(it)
                }
                .onFailure { err ->
                    _uiState.update { s -> s.copy(isBusy = false, busyMessage = null, statusMessage = "Export failed: ${err.message}") }
                }
        }
    }

    fun exportToDocx(onExported: (File) -> Unit) =
        exportCurrentPdf(".docx", "Exporting Word (.docx)...", converterEngine::pdfToDocx, onExported)

    fun exportToPptx(onExported: (File) -> Unit) =
        exportCurrentPdf(".pptx", "Exporting PowerPoint (.pptx)...", converterEngine::pdfToPptx, onExported)

    fun exportToXlsx(onExported: (File) -> Unit) =
        exportCurrentPdf(".xlsx", "Exporting Excel (.xlsx)...", converterEngine::pdfToXlsx, onExported)

    fun exportToHtml(onExported: (File) -> Unit) =
        exportCurrentPdf(".html", "Exporting HTML...", converterEngine::pdfToHtml, onExported)

    fun exportToPdfA(onExported: (File) -> Unit) =
        exportCurrentPdf("_pdfa.pdf", "Exporting PDF/A...", converterEngine::pdfToPdfA, onExported)

    fun exportToText(onExported: (File) -> Unit) =
        exportCurrentPdf(".txt", "Exporting Text...", converterEngine::pdfToText, onExported)

    fun exportToImages(format: String = "JPG", onExported: (List<File>) -> Unit) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Exporting ${format.uppercase()} images...") }
            val dir = File(fileRepo.workspaceDir, "${file.nameWithoutExtension}_${format.lowercase()}")
            converterEngine.pdfToImages(file, dir, format)
                .onSuccess { list ->
                    _uiState.update { s ->
                        s.copy(isBusy = false, busyMessage = null, statusMessage = "Exported ${list.size} ${format.uppercase()} images to ${dir.name}")
                    }
                    onExported(list)
                }
                .onFailure { err ->
                    _uiState.update { s ->
                        s.copy(isBusy = false, busyMessage = null, statusMessage = "Export failed: ${err.message}")
                    }
                }
        }
    }

    fun runOcrToMakeEditable(onDone: () -> Unit = {}) {
        val file = File(_uiState.value.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Running OCR to make PDF editable...") }
            val out = fileRepo.uniqueFile(
                fileRepo.workspaceDir,
                "${file.nameWithoutExtension}_editable.pdf"
            )
            ocrEngine.makePdfEditableWithOcr(file, out)
                .onSuccess { editableFile ->
                    fileRepo.registerPdfFile(editableFile, editableFile.name)
                    extractedTextPages.clear()
                    _uiState.update {
                        it.copy(
                            filePath = editableFile.absolutePath,
                            fileName = editableFile.name,
                            textBlocksByPage = emptyMap(),
                            graphicObjectsByPage = emptyMap(),
                            pageBitmaps = emptyMap(),
                            overlays = emptyList(),
                            reloadVersion = it.reloadVersion + 1,
                            activeTool = AnnotationTool.EDIT_EXISTING_TEXT,
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "OCR completeâ€”tap any text to edit"
                        )
                    }
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyMessage = null,
                            statusMessage = "OCR failed: ${err.message}"
                        )
                    }
                }
        }
    }

    fun saveExportedToFolder(treeUri: android.net.Uri, filesWithMime: List<Pair<File, String>>) {
        if (filesWithMime.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Saving to folder...") }
            converterEngine.saveFilesToTreeUri(treeUri, filesWithMime)
                .onSuccess { count ->
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "Saved $count file(s) to selected folder") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, busyMessage = null, statusMessage = "Folder save failed: ${err.message}") }
                }
        }
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        super.onCleared()
    }
}

internal data class TableLayoutBlock(
    val index: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val text: String
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerY: Float get() = (top + bottom) * 0.5f
}

internal data class TableGraphicBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

internal data class DetectedTableGroup(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val rows: List<List<TableLayoutBlock>>
)

private val BULLET_MARKER_REGEX = Regex("""^(?:[â€¢â—¦â–ªâ–«â€£âƒ\-â€“â€”*]|\d{1,2}[.)])$""")

internal fun detectTablesFromLayout(
    blocks: List<TableLayoutBlock>,
    graphicBoxes: List<TableGraphicBox> = emptyList()
): List<DetectedTableGroup> {
    if (blocks.size < 4) return emptyList()

    val filtered = blocks.filter { b ->
        val trimmed = b.text.trim()
        trimmed.isNotEmpty() &&
            b.height <= 0.12f &&
            !(b.width < 0.055f && BULLET_MARKER_REGEX.matches(trimmed))
    }.sortedBy { it.top }

    val rowClusters = mutableListOf<MutableList<TableLayoutBlock>>()
    for (b in filtered) {
        val matchRow = rowClusters.lastOrNull()?.takeIf { row ->
            val rowTop = row.minOf { it.top }
            val rowBot = row.maxOf { it.bottom }
            val rowCenterY = (rowTop + rowBot) * 0.5f
            val overlap = minOf(b.bottom, rowBot) - maxOf(b.top, rowTop)
            val minH = minOf(b.height, rowBot - rowTop).coerceAtLeast(0.005f)
            kotlin.math.abs(b.centerY - rowCenterY) < 0.020f || overlap > minH * 0.35f
        }
        if (matchRow != null) {
            matchRow.add(b)
        } else {
            rowClusters.add(mutableListOf(b))
        }
    }

    val multiColRows = rowClusters
        .map { row -> row.sortedBy { it.left } }
        .filter { it.size >= 2 }

    if (multiColRows.size < 2) return emptyList()

    val tables = mutableListOf<DetectedTableGroup>()

    fun tryCommit(rows: List<List<TableLayoutBlock>>) {
        val colCount = rows.firstOrNull()?.size ?: 0
        val left = rows.flatten().minOf { it.left }
        val top = rows.flatten().minOf { it.top }
        val right = rows.flatten().maxOf { it.right }
        val bottom = rows.flatten().maxOf { it.bottom }

        val hasFullWidthGraphic = hasFullWidthTableGraphic(left, top, right, bottom, graphicBoxes)
        val hasMergedBodyRow = rows.size == 2 && colCount >= 2 && hasFullWidthGraphic &&
            rows[1].any { it.text.lines().size >= 2 || it.height > 0.03f }
        val hasEnoughRows = rows.size >= 3 || (rows.size >= 2 && colCount >= 3) || hasMergedBodyRow
        if (!hasEnoughRows) return

        if (isCardGridCandidate(rows, left, top, right, bottom, graphicBoxes, hasFullWidthGraphic)) return
        tables.add(DetectedTableGroup(left, top, right, bottom, rows.toList()))
    }

    var currentRows = mutableListOf(multiColRows.first())
    for (i in 1 until multiColRows.size) {
        val prevRow = currentRows.last()
        val curRow = multiColRows[i]
        val prevBot = prevRow.maxOf { it.bottom }
        val curTop = curRow.minOf { it.top }
        val vGap = curTop - prevBot
        val sameColCount = curRow.size == prevRow.size
        val allColsAligned = sameColCount && (0 until curRow.size).all { c ->
            kotlin.math.abs(curRow[c].left - prevRow[c].left) < 0.06f
        }
        if (vGap in -0.01f..0.048f && allColsAligned) {
            currentRows.add(curRow)
        } else {
            tryCommit(currentRows)
            currentRows = mutableListOf(curRow)
        }
    }
    tryCommit(currentRows)
    return tables
}

private fun hasFullWidthTableGraphic(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    graphicBoxes: List<TableGraphicBox>
): Boolean {
    val tableW = (right - left).coerceAtLeast(0.01f)
    return graphicBoxes.any { g ->
        g.right > left - 0.03f && g.left < right + 0.03f &&
            g.bottom > top - 0.03f && g.top < bottom + 0.03f &&
            (g.right - g.left) >= tableW * 0.70f && (g.bottom - g.top) <= 0.12f
    }
}

private fun isCardGridCandidate(
    rows: List<List<TableLayoutBlock>>,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    graphicBoxes: List<TableGraphicBox>,
    hasFullWidthTableGraphic: Boolean = hasFullWidthTableGraphic(left, top, right, bottom, graphicBoxes)
): Boolean {
    if (hasFullWidthTableGraphic) return false
    val tableW = (right - left).coerceAtLeast(0.01f)
    val overlapping = graphicBoxes.filter { g ->
        g.right > left - 0.03f && g.left < right + 0.03f &&
            g.bottom > top - 0.03f && g.top < bottom + 0.03f
    }

    val singleColCardCount = overlapping.count { g ->
        val w = g.right - g.left
        val h = g.bottom - g.top
        w in (tableW * 0.25f)..(tableW * 0.58f) && h >= 0.06f
    }
    if (singleColCardCount >= 2) return true

    val colCount = rows.firstOrNull()?.size ?: 0
    if (colCount == 2 && rows.size >= 4 && rows.size % 2 == 0) {
        val pairsLookLikeCards = (0 until rows.size step 2).all { idx ->
            val headingRow = rows[idx]
            val bodyRow = rows[idx + 1]
            val headingShort = headingRow.all { it.height < 0.025f && it.text.trim().length < 48 }
            val bodyTall = bodyRow.any { it.height > 0.040f || it.text.trim().length > 65 }
            headingShort && bodyTall
        }
        if (pairsLookLikeCards) return true
    }
    return false
}

