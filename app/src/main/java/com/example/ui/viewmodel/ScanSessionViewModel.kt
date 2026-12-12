package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.DocumentRepository
import com.example.engine.DocumentEdgeDetector
import com.example.engine.EnhancementParams
import com.example.engine.FilterMode
import com.example.engine.ImageEnhancer
import com.example.engine.ImageUtils
import com.example.engine.PdfManager
import com.example.engine.PerspectiveWarper
import com.example.engine.QuadPoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ScannedPage(
    val id: String = UUID.randomUUID().toString(),
    val rawBitmap: Bitmap,
    val quad: QuadPoints,
    val croppedBitmap: Bitmap,
    val enhancedBitmap: Bitmap,
    val thumbnailBitmap: Bitmap = ImageUtils.createThumbnail(enhancedBitmap),
    val rotationDegrees: Int = 0,
    val params: EnhancementParams = EnhancementParams(),
    val isAutoDetected: Boolean = true,
    val detectionConfidence: Float = 1f,
    val isProcessing: Boolean = false
)

enum class ScanWorkflowStep {
    CAMERA,
    CROP,
    ENHANCE,
    ORGANIZER,
    PDF_PREVIEW
}

data class ScanSessionUiState(
    val currentStep: ScanWorkflowStep = ScanWorkflowStep.CAMERA,
    val pages: List<ScannedPage> = emptyList(),
    val currentEditingIndex: Int = 0,
    val isProcessing: Boolean = false,
    val pendingProcessingCount: Int = 0,
    val retakingPageIndex: Int? = null,
    val sessionBaselinePageIds: Set<String> = emptySet(),
    val stagedGalleryUris: List<Uri> = emptyList(),
    val selectedGalleryUriStrings: Set<String> = emptySet(),
    val isImportingGallery: Boolean = false,
    val importProgressCurrent: Int = 0,
    val importProgressTotal: Int = 0,
    val suggestedDocTitle: String = "",
    val selectedFolder: String = "Lecture Notes",
    val generatedPdfFile: File? = null,
    val renderedPdfPages: List<Bitmap> = emptyList(),
    val savedDocumentId: Long? = null
) {
    val newlyAddedCount: Int
        get() = pages.count { it.id !in sessionBaselinePageIds }

    val selectedGalleryUrisInOrder: List<Uri>
        get() = stagedGalleryUris.filter { it.toString() in selectedGalleryUriStrings }
}

class ScanSessionViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)

    // Serializes heavy OpenCV auto-crop & enhance operations to keep memory flat during rapid batch captures
    private val processingMutex = Mutex()
    private val processedCaptureTokens = mutableSetOf<String>()
    private var sessionGeneration: Long = 0L
    private var enhanceJob: Job? = null
    private var galleryImportJob: Job? = null

    private val _uiState = MutableStateFlow(
        ScanSessionUiState(
            suggestedDocTitle = generateDefaultTitle()
        )
    )
    val uiState: StateFlow<ScanSessionUiState> = _uiState.asStateFlow()

    private fun generateDefaultTitle(): String {
        val sdf = SimpleDateFormat("MMM dd • HH:mm", Locale.getDefault())
        return "Notes_${sdf.format(Date())}"
    }

    fun startNewSession(folder: String = "Lecture Notes") {
        sessionGeneration++
        enhanceJob?.cancel()
        galleryImportJob?.cancel()
        processedCaptureTokens.clear()
        _uiState.value = ScanSessionUiState(
            suggestedDocTitle = generateDefaultTitle(),
            selectedFolder = folder
        )
    }

    /**
     * Marks the currently existing pages as baseline before returning to the camera to append more pages.
     * Canceling from the camera will then discard only pages captured during this camera visit.
     */
    fun markCameraVisitBaseline() {
        _uiState.update { state ->
            state.copy(
                sessionBaselinePageIds = state.pages.map { it.id }.toSet(),
                retakingPageIndex = null
            )
        }
    }

    fun discardCameraVisitPages() {
        val baseline = _uiState.value.sessionBaselinePageIds
        if (baseline.isEmpty()) {
            discardSession()
        } else {
            _uiState.update { state ->
                val kept = state.pages.filter { it.id in baseline }
                state.copy(
                    pages = kept,
                    currentEditingIndex = state.currentEditingIndex.coerceIn(0, maxOf(0, kept.size - 1)),
                    retakingPageIndex = null,
                    pendingProcessingCount = kept.count { it.isProcessing }
                )
            }
        }
    }

    fun discardSession() {
        startNewSession(folder = _uiState.value.selectedFolder)
    }

    fun startRetakingPage(index: Int) {
        if (index in _uiState.value.pages.indices) {
            _uiState.update { it.copy(retakingPageIndex = index, currentEditingIndex = index) }
        }
    }

    fun cancelRetakingPage() {
        _uiState.update { it.copy(retakingPageIndex = null) }
    }

    fun setStep(step: ScanWorkflowStep) {
        _uiState.update { it.copy(currentStep = step) }
    }

    fun setCurrentEditingIndex(index: Int) {
        val clamped = index.coerceIn(0, maxOf(0, _uiState.value.pages.size - 1))
        _uiState.update { it.copy(currentEditingIndex = clamped) }
    }

    fun setDocTitle(title: String) {
        _uiState.update { it.copy(suggestedDocTitle = title) }
    }

    fun setFolder(folder: String) {
        _uiState.update { it.copy(selectedFolder = folder) }
    }

    // region Gallery Multi-Selection Staging & Ordered Import

    fun stageGalleryUris(uris: List<Uri>, append: Boolean = false) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val combined = if (append) {
                (state.stagedGalleryUris + uris).distinctBy { it.toString() }
            } else {
                uris.distinctBy { it.toString() }
            }
            val newUriKeys = uris.map { it.toString() }.toSet()
            val updatedSelection = if (append) {
                state.selectedGalleryUriStrings + newUriKeys
            } else {
                combined.map { it.toString() }.toSet()
            }
            state.copy(
                stagedGalleryUris = combined,
                selectedGalleryUriStrings = updatedSelection
            )
        }
    }

    fun toggleGalleryUriSelection(uri: Uri) {
        val key = uri.toString()
        _uiState.update { state ->
            val updated = if (key in state.selectedGalleryUriStrings) {
                state.selectedGalleryUriStrings - key
            } else {
                state.selectedGalleryUriStrings + key
            }
            state.copy(selectedGalleryUriStrings = updated)
        }
    }

    fun toggleSelectAllGalleryUris() {
        _uiState.update { state ->
            val allSelected = state.stagedGalleryUris.isNotEmpty() &&
                state.selectedGalleryUriStrings.size == state.stagedGalleryUris.size
            state.copy(
                selectedGalleryUriStrings = if (allSelected) {
                    emptySet()
                } else {
                    state.stagedGalleryUris.map { it.toString() }.toSet()
                }
            )
        }
    }

    fun clearStagedGalleryUris() {
        galleryImportJob?.cancel()
        _uiState.update {
            it.copy(
                stagedGalleryUris = emptyList(),
                selectedGalleryUriStrings = emptySet(),
                isImportingGallery = false,
                importProgressCurrent = 0,
                importProgressTotal = 0
            )
        }
    }

    /**
     * Imports all currently selected staged URIs sequentially in their exact selection order
     * so large batches preserve quality without memory spikes or UI freezes.
     */
    fun importSelectedGalleryUris(
        context: Context,
        startFreshSession: Boolean = false,
        folder: String? = null,
        onComplete: (importedCount: Int, skippedCount: Int) -> Unit
    ) {
        val urisToImport = _uiState.value.selectedGalleryUrisInOrder
        if (urisToImport.isEmpty()) {
            clearStagedGalleryUris()
            onComplete(0, 0)
            return
        }
        val appContext = context.applicationContext
        val targetFolder = folder ?: _uiState.value.selectedFolder

        if (startFreshSession) {
            sessionGeneration++
            enhanceJob?.cancel()
            processedCaptureTokens.clear()
            _uiState.update {
                ScanSessionUiState(
                    suggestedDocTitle = generateDefaultTitle(),
                    selectedFolder = targetFolder,
                    stagedGalleryUris = it.stagedGalleryUris,
                    selectedGalleryUriStrings = it.selectedGalleryUriStrings,
                    isImportingGallery = true,
                    importProgressCurrent = 0,
                    importProgressTotal = urisToImport.size
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isImportingGallery = true,
                    importProgressCurrent = 0,
                    importProgressTotal = urisToImport.size
                )
            }
        }

        val capturedGeneration = sessionGeneration
        galleryImportJob?.cancel()
        galleryImportJob = viewModelScope.launch {
            var imported = 0
            var skipped = 0
            val importedPages = mutableListOf<ScannedPage>()

            for ((idx, uri) in urisToImport.withIndex()) {
                if (capturedGeneration != sessionGeneration) return@launch
                _uiState.update {
                    it.copy(importProgressCurrent = idx + 1, importProgressTotal = urisToImport.size)
                }

                val page = withContext(Dispatchers.Default) {
                    val decoded = ImageUtils.decodeUriWithExif(appContext, uri)
                        ?: return@withContext null
                    buildProcessedPage(id = UUID.randomUUID().toString(), bitmap = decoded)
                }

                if (page != null) {
                    importedPages.add(page)
                    imported++
                } else {
                    skipped++
                }
            }

            if (capturedGeneration != sessionGeneration) return@launch

            _uiState.update { state ->
                val mergedPages = state.pages + importedPages
                val nextIndex = if (importedPages.isNotEmpty() && state.pages.isEmpty()) {
                    0
                } else {
                    maxOf(0, mergedPages.size - 1)
                }
                state.copy(
                    pages = mergedPages,
                    currentEditingIndex = nextIndex,
                    stagedGalleryUris = emptyList(),
                    selectedGalleryUriStrings = emptySet(),
                    isImportingGallery = false,
                    importProgressCurrent = 0,
                    importProgressTotal = 0
                )
            }
            onComplete(imported, skipped)
        }
    }

    // endregion

    /**
     * Immediately enqueues a newly captured photo into the temporary batch session in exact capture
     * order (or replaces [ScanSessionUiState.retakingPageIndex] if retaking a page), then runs
     * OpenCV boundary detection, perspective warp, and enhancement sequentially off the main thread.
     *
     * Returns true if the page was accepted (false if rejected as a duplicate capture token).
     */
    fun addCapturedImage(
        bitmap: Bitmap,
        proceedToCrop: Boolean = false,
        captureToken: String? = null
    ): Boolean {
        if (captureToken != null && !processedCaptureTokens.add(captureToken)) {
            return false
        }

        val generation = sessionGeneration
        val pageId = UUID.randomUUID().toString()
        val fastThumb = ImageUtils.createThumbnail(bitmap, maxDim = 320)
        val initialQuad = QuadPoints.defaultNormalizedQuad(0.02f)
        val defaultParams = EnhancementParams(mode = FilterMode.COLOR, isAutoEnhanced = true)
        val placeholderPage = ScannedPage(
            id = pageId,
            rawBitmap = bitmap,
            quad = initialQuad,
            croppedBitmap = bitmap,
            enhancedBitmap = bitmap,
            thumbnailBitmap = fastThumb,
            params = defaultParams,
            isAutoDetected = false,
            detectionConfidence = 0f,
            isProcessing = true
        )

        var wasRetake = false
        _uiState.update { state ->
            val retakeIdx = state.retakingPageIndex
            val updatedPages = state.pages.toMutableList()
            val targetIndex = if (retakeIdx != null && retakeIdx in updatedPages.indices) {
                wasRetake = true
                updatedPages[retakeIdx] = placeholderPage
                retakeIdx
            } else {
                updatedPages.add(placeholderPage)
                updatedPages.size - 1
            }
            state.copy(
                pages = updatedPages,
                currentEditingIndex = targetIndex,
                retakingPageIndex = null,
                pendingProcessingCount = updatedPages.count { it.isProcessing },
                currentStep = if (proceedToCrop && !wasRetake) ScanWorkflowStep.CROP else state.currentStep
            )
        }

        viewModelScope.launch {
            val processed = processingMutex.withLock {
                if (generation != sessionGeneration) return@launch
                // Skip heavy processing if user already deleted or replaced this page while queued
                if (_uiState.value.pages.none { it.id == pageId }) return@launch
                withContext(Dispatchers.Default) {
                    buildProcessedPage(id = pageId, bitmap = bitmap, params = defaultParams)
                }
            }

            if (generation != sessionGeneration) return@launch
            _uiState.update { state ->
                val idx = state.pages.indexOfFirst { it.id == pageId }
                if (idx == -1) {
                    state.copy(pendingProcessingCount = state.pages.count { it.isProcessing })
                } else {
                    val list = state.pages.toMutableList()
                    list[idx] = processed
                    state.copy(
                        pages = list,
                        pendingProcessingCount = list.count { it.isProcessing }
                    )
                }
            }
        }
        return true
    }

    private fun buildProcessedPage(
        id: String,
        bitmap: Bitmap,
        params: EnhancementParams = EnhancementParams(mode = FilterMode.COLOR, isAutoEnhanced = true)
    ): ScannedPage {
        val detection = DocumentEdgeDetector.detectDocument(bitmap)
        val cropped = PerspectiveWarper.warpPerspective(bitmap, detection.quad)
        val enhanced = ImageEnhancer.enhance(cropped, params)
        val thumb = ImageUtils.createThumbnail(enhanced)
        return ScannedPage(
            id = id,
            rawBitmap = bitmap,
            quad = detection.quad,
            croppedBitmap = cropped,
            enhancedBitmap = enhanced,
            thumbnailBitmap = thumb,
            params = params,
            isAutoDetected = detection.isAutoDetected,
            detectionConfidence = detection.confidence,
            isProcessing = false
        )
    }

    /**
     * Re-runs OpenCV document boundary detection off the main thread for [index].
     */
    fun reRunAutoDetect(index: Int, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val page = _uiState.value.pages.getOrNull(index)
            if (page == null) {
                _uiState.update { it.copy(isProcessing = false) }
                onResult(false)
                return@launch
            }
            val pageId = page.id
            val detection = withContext(Dispatchers.Default) {
                DocumentEdgeDetector.detectDocument(page.rawBitmap)
            }

            _uiState.update { state ->
                val list = state.pages.toMutableList()
                val currentIdx = list.indexOfFirst { it.id == pageId }
                if (currentIdx in list.indices) {
                    list[currentIdx] = list[currentIdx].copy(
                        quad = detection.quad,
                        isAutoDetected = detection.isAutoDetected,
                        detectionConfidence = detection.confidence
                    )
                }
                state.copy(pages = list, isProcessing = false)
            }
            onResult(detection.isAutoDetected)
        }
    }

    /**
     * Rotates the raw capture AND its normalized quad 90° clockwise from the crop editor.
     */
    fun rotateRawPageInCrop(index: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val page = _uiState.value.pages.getOrNull(index)
            if (page == null) {
                _uiState.update { it.copy(isProcessing = false) }
                return@launch
            }
            val pageId = page.id
            val result = withContext(Dispatchers.Default) {
                val rotatedRaw = PerspectiveWarper.rotateBitmap(page.rawBitmap, 90f)
                val rotatedQuad = page.quad.rotated90Clockwise()
                val reCropped = PerspectiveWarper.warpPerspective(rotatedRaw, rotatedQuad)
                val reEnhanced = ImageEnhancer.enhance(reCropped, page.params)
                val thumb = ImageUtils.createThumbnail(reEnhanced)
                page.copy(
                    rawBitmap = rotatedRaw,
                    quad = rotatedQuad,
                    croppedBitmap = reCropped,
                    enhancedBitmap = reEnhanced,
                    thumbnailBitmap = thumb
                )
            }
            _uiState.update { state ->
                val list = state.pages.toMutableList()
                val currentIdx = list.indexOfFirst { it.id == pageId }
                if (currentIdx in list.indices) {
                    list[currentIdx] = result
                }
                state.copy(pages = list, isProcessing = false)
            }
        }
    }

    /**
     * Update crop quad corners for page and re-warp high-resolution image off the main thread.
     */
    fun updateCrop(index: Int, newQuad: QuadPoints, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val page = _uiState.value.pages.getOrNull(index)
            if (page == null) {
                _uiState.update { it.copy(isProcessing = false) }
                onDone()
                return@launch
            }
            val pageId = page.id
            val updated = withContext(Dispatchers.Default) {
                val validQuad = newQuad.clamped()
                val reCropped = PerspectiveWarper.warpPerspective(page.rawBitmap, validQuad)
                val rotated = if (page.rotationDegrees != 0) {
                    PerspectiveWarper.rotateBitmap(reCropped, page.rotationDegrees.toFloat())
                } else reCropped
                val reEnhanced = ImageEnhancer.enhance(rotated, page.params)
                val thumb = ImageUtils.createThumbnail(reEnhanced)

                page.copy(
                    quad = validQuad,
                    croppedBitmap = rotated,
                    enhancedBitmap = reEnhanced,
                    thumbnailBitmap = thumb
                )
            }

            _uiState.update { state ->
                val newPages = state.pages.toMutableList()
                val currentIdx = newPages.indexOfFirst { it.id == pageId }
                if (currentIdx in newPages.indices) {
                    newPages[currentIdx] = updated
                }
                state.copy(pages = newPages, isProcessing = false)
            }
            onDone()
        }
    }

    /**
     * Update enhancement params (FilterMode, brightness, contrast, sharpness, auto-enhance)
     * independently for [index], cancelling superseded in-flight renders.
     */
    fun updateEnhancement(index: Int, params: EnhancementParams) {
        val page = _uiState.value.pages.getOrNull(index) ?: return
        val pageId = page.id
        enhanceJob?.cancel()
        enhanceJob = viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val (enhanced, thumb) = withContext(Dispatchers.Default) {
                val out = ImageEnhancer.enhance(page.croppedBitmap, params)
                out to ImageUtils.createThumbnail(out)
            }
            _uiState.update { state ->
                val currentIdx = state.pages.indexOfFirst { it.id == pageId }
                if (currentIdx in state.pages.indices) {
                    val newPages = state.pages.toMutableList()
                    newPages[currentIdx] = newPages[currentIdx].copy(
                        enhancedBitmap = enhanced,
                        thumbnailBitmap = thumb,
                        params = params
                    )
                    state.copy(pages = newPages, isProcessing = false)
                } else {
                    state.copy(isProcessing = false)
                }
            }
        }
    }

    fun applyEnhancementToAll(params: EnhancementParams) {
        val generation = sessionGeneration
        enhanceJob?.cancel()
        enhanceJob = viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val snapshot = _uiState.value.pages
            val results = withContext(Dispatchers.Default) {
                snapshot.associate { page ->
                    val enhanced = ImageEnhancer.enhance(page.croppedBitmap, params)
                    page.id to (enhanced to ImageUtils.createThumbnail(enhanced))
                }
            }
            if (generation != sessionGeneration) return@launch
            _uiState.update { state ->
                val newPages = state.pages.map { page ->
                    val pair = results[page.id]
                    if (pair != null) {
                        page.copy(enhancedBitmap = pair.first, thumbnailBitmap = pair.second, params = params)
                    } else {
                        page
                    }
                }
                state.copy(pages = newPages, isProcessing = false)
            }
        }
    }

    fun rotatePage(index: Int, degreesDelta: Float = 90f) {
        val page = _uiState.value.pages.getOrNull(index) ?: return
        val pageId = page.id
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val result = withContext(Dispatchers.Default) {
                val newRotation = (page.rotationDegrees + degreesDelta.toInt()) % 360
                val rotatedCropped = PerspectiveWarper.rotateBitmap(page.croppedBitmap, degreesDelta)
                val rotatedEnhanced = ImageEnhancer.enhance(rotatedCropped, page.params)
                val thumb = ImageUtils.createThumbnail(rotatedEnhanced)
                Triple(rotatedCropped, rotatedEnhanced, thumb) to newRotation
            }
            _uiState.update { state ->
                val currentIdx = state.pages.indexOfFirst { it.id == pageId }
                if (currentIdx in state.pages.indices) {
                    val newPages = state.pages.toMutableList()
                    newPages[currentIdx] = newPages[currentIdx].copy(
                        croppedBitmap = result.first.first,
                        enhancedBitmap = result.first.second,
                        thumbnailBitmap = result.first.third,
                        rotationDegrees = result.second
                    )
                    state.copy(pages = newPages, isProcessing = false)
                } else {
                    state.copy(isProcessing = false)
                }
            }
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex in state.pages.indices && toIndex in state.pages.indices && fromIndex != toIndex) {
                val list = state.pages.toMutableList()
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
                state.copy(pages = list, currentEditingIndex = toIndex)
            } else {
                state
            }
        }
    }

    fun duplicatePage(index: Int) {
        _uiState.update { state ->
            if (index in state.pages.indices) {
                val page = state.pages[index]
                val copy = page.copy(id = UUID.randomUUID().toString())
                val list = state.pages.toMutableList()
                list.add(index + 1, copy)
                state.copy(
                    pages = list,
                    pendingProcessingCount = list.count { it.isProcessing }
                )
            } else {
                state
            }
        }
    }

    fun deletePage(index: Int) {
        _uiState.update { state ->
            if (index in state.pages.indices) {
                val list = state.pages.toMutableList()
                list.removeAt(index)
                val nextIndex = (index - 1).coerceAtLeast(0).coerceAtMost(maxOf(0, list.size - 1))
                val updatedRetake = when (val r = state.retakingPageIndex) {
                    null -> null
                    index -> null
                    else -> if (r > index) r - 1 else r
                }
                state.copy(
                    pages = list,
                    currentEditingIndex = nextIndex,
                    retakingPageIndex = updatedRetake,
                    pendingProcessingCount = list.count { it.isProcessing },
                    currentStep = if (list.isEmpty()) ScanWorkflowStep.CAMERA else state.currentStep
                )
            } else {
                state
            }
        }
    }

    /**
     * Generate the PDF and prepare preview
     */
    fun buildPdfAndPreview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val state = _uiState.value
            if (state.pages.isEmpty()) {
                _uiState.update { it.copy(isProcessing = false) }
                return@launch
            }

            val app = getApplication<Application>()
            val pdfFile = withContext(Dispatchers.IO) {
                val enhancedBitmaps = state.pages.map { it.enhancedBitmap }
                PdfManager.createPdf(app, enhancedBitmaps, state.suggestedDocTitle)
            }

            val renderedPreview = withContext(Dispatchers.IO) {
                PdfManager.renderPdfPages(pdfFile, maxPages = 10)
            }

            _uiState.update {
                it.copy(
                    isProcessing = false,
                    generatedPdfFile = pdfFile,
                    renderedPdfPages = renderedPreview,
                    currentStep = ScanWorkflowStep.PDF_PREVIEW
                )
            }
        }
    }

    /**
     * Save to Database and persist
     */
    fun finalizeAndSaveDocument(onSuccess: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val state = _uiState.value
            if (state.pages.isEmpty()) {
                _uiState.update { it.copy(isProcessing = false) }
                return@launch
            }

            val pagesPair = state.pages.map { Pair(it.rawBitmap, it.enhancedBitmap) }
            val docId = repository.saveScannedDocument(
                title = state.suggestedDocTitle.ifBlank { generateDefaultTitle() },
                folder = state.selectedFolder,
                pages = pagesPair
            )

            _uiState.update { it.copy(isProcessing = false, savedDocumentId = docId) }
            onSuccess(docId)
        }
    }
}
