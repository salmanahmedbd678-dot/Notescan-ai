package com.example

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.DocumentEntity
import com.example.engine.OpenCvInitializer
import com.example.ui.components.DocumentViewerModal
import com.example.ui.components.GalleryImportPreviewDialog
import com.example.ui.screens.CameraScanScreen
import com.example.ui.screens.CropPerspectiveScreen
import com.example.ui.screens.EnhanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrganizerScreen
import com.example.ui.screens.PdfPreviewScreen
import com.example.ui.theme.NoteScanAITheme
import com.example.ui.viewmodel.DocumentViewModel
import com.example.ui.viewmodel.ScanSessionViewModel

sealed class Screen {
    data object Home : Screen()
    data object Camera : Screen()
    data object Crop : Screen()
    data object Enhance : Screen()
    data object Organizer : Screen()
    data object PdfPreview : Screen()
}

private enum class GalleryImportSource {
    HOME,
    CAMERA,
    ORGANIZER
}

private const val MAX_GALLERY_PICK_ITEMS = 30

class MainActivity : ComponentActivity() {

    private val documentViewModel: DocumentViewModel by viewModels()
    private val scanViewModel: ScanSessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        OpenCvInitializer.ensureInitialized()

        setContent {
            NoteScanAITheme {
                MainAppNavHost(
                    documentViewModel = documentViewModel,
                    scanViewModel = scanViewModel
                )
            }
        }
    }
}

@Composable
fun MainAppNavHost(
    documentViewModel: DocumentViewModel,
    scanViewModel: ScanSessionViewModel
) {
    val context = LocalContext.current
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    var viewingDocument by remember { mutableStateOf<DocumentEntity?>(null) }
    var cameraOpenedFromOrganizer by remember { mutableStateOf(false) }
    var galleryImportSource by remember { mutableStateOf(GalleryImportSource.HOME) }
    var appendGallerySelection by remember { mutableStateOf(false) }

    val homeUiState by documentViewModel.uiState.collectAsState()
    val scanUiState by scanViewModel.uiState.collectAsState()

    // Zero-permission system multi-photo picker supporting single & multi-image selection in order
    val multiGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_GALLERY_PICK_ITEMS)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scanViewModel.stageGalleryUris(uris = uris, append = appendGallerySelection)
        }
        appendGallerySelection = false
    }

    fun launchGalleryPicker(source: GalleryImportSource, append: Boolean) {
        galleryImportSource = source
        appendGallerySelection = append
        multiGalleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val availableFolderNames = remember(homeUiState.folders) {
        homeUiState.folders.map { it.name }.ifEmpty {
            listOf("Lecture Notes", "Assignments", "Exams & Cheatsheets", "Lab Reports", "Research Papers")
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) + scaleIn(
                    initialScale = 0.985f,
                    animationSpec = tween(220)
                )) togetherWith fadeOut(animationSpec = tween(170))
            },
            label = "screen_transition"
        ) { screen ->
            when (screen) {
                is Screen.Home -> {
                    HomeScreen(
                        viewModel = documentViewModel,
                        onStartScan = {
                            val activeFolder = documentViewModel.selectedFolder.value ?: "Lecture Notes"
                            scanViewModel.startNewSession(folder = activeFolder)
                            cameraOpenedFromOrganizer = false
                            currentScreen = Screen.Camera
                        },
                        onOpenGalleryScan = {
                            launchGalleryPicker(GalleryImportSource.HOME, append = false)
                        },
                        onViewDocument = { doc ->
                            viewingDocument = doc
                        }
                    )
                }

                is Screen.Camera -> {
                    CameraScanScreen(
                        viewModel = scanViewModel,
                        onCancelAndExit = {
                            scanViewModel.cancelRetakingPage()
                            scanViewModel.discardCameraVisitPages()
                            currentScreen = if (cameraOpenedFromOrganizer && scanViewModel.uiState.value.pages.isNotEmpty()) {
                                Screen.Organizer
                            } else {
                                Screen.Home
                            }
                        },
                        onFinishScanning = {
                            scanViewModel.cancelRetakingPage()
                            currentScreen = Screen.Organizer
                        },
                        onOpenGalleryPicker = {
                            launchGalleryPicker(GalleryImportSource.CAMERA, append = false)
                        }
                    )
                }

                is Screen.Crop -> {
                    CropPerspectiveScreen(
                        viewModel = scanViewModel,
                        onBack = { currentScreen = Screen.Organizer },
                        onRetakePage = { pageIdx ->
                            scanViewModel.markCameraVisitBaseline()
                            scanViewModel.startRetakingPage(pageIdx)
                            cameraOpenedFromOrganizer = true
                            currentScreen = Screen.Camera
                        },
                        onConfirmCrop = { currentScreen = Screen.Organizer },
                        onProceedToEnhance = { currentScreen = Screen.Enhance }
                    )
                }

                is Screen.Enhance -> {
                    EnhanceScreen(
                        viewModel = scanViewModel,
                        onBack = { currentScreen = Screen.Organizer },
                        onDone = { currentScreen = Screen.Organizer }
                    )
                }

                is Screen.Organizer -> {
                    OrganizerScreen(
                        viewModel = scanViewModel,
                        onBackToCamera = {
                            scanViewModel.markCameraVisitBaseline()
                            cameraOpenedFromOrganizer = true
                            currentScreen = Screen.Camera
                        },
                        onAddMoreFromCamera = {
                            scanViewModel.markCameraVisitBaseline()
                            cameraOpenedFromOrganizer = true
                            currentScreen = Screen.Camera
                        },
                        onAddMoreFromGallery = {
                            launchGalleryPicker(GalleryImportSource.ORGANIZER, append = false)
                        },
                        onEditCrop = { pageIdx ->
                            scanViewModel.setCurrentEditingIndex(pageIdx)
                            currentScreen = Screen.Crop
                        },
                        onEditEnhance = { pageIdx ->
                            scanViewModel.setCurrentEditingIndex(pageIdx)
                            currentScreen = Screen.Enhance
                        },
                        onProceedToPdf = { currentScreen = Screen.PdfPreview }
                    )
                }

                is Screen.PdfPreview -> {
                    PdfPreviewScreen(
                        viewModel = scanViewModel,
                        availableFolders = availableFolderNames,
                        onBack = { currentScreen = Screen.Organizer },
                        onFinishToHome = {
                            cameraOpenedFromOrganizer = false
                            currentScreen = Screen.Home
                        }
                    )
                }
            }
        }

        // Multi-image gallery preview & ordered batch import overlay
        if (scanUiState.stagedGalleryUris.isNotEmpty() || scanUiState.isImportingGallery) {
            GalleryImportPreviewDialog(
                stagedUris = scanUiState.stagedGalleryUris,
                selectedUriStrings = scanUiState.selectedGalleryUriStrings,
                isImporting = scanUiState.isImportingGallery,
                progressCurrent = scanUiState.importProgressCurrent,
                progressTotal = scanUiState.importProgressTotal,
                onToggleSelect = { uri -> scanViewModel.toggleGalleryUriSelection(uri) },
                onToggleSelectAll = { scanViewModel.toggleSelectAllGalleryUris() },
                onAddMore = { launchGalleryPicker(galleryImportSource, append = true) },
                onConfirmImport = {
                    val activeFolder = documentViewModel.selectedFolder.value ?: "Lecture Notes"
                    val isFresh = galleryImportSource == GalleryImportSource.HOME
                    scanViewModel.importSelectedGalleryUris(
                        context = context,
                        startFreshSession = isFresh,
                        folder = if (isFresh) activeFolder else null
                    ) { imported, skipped ->
                        if (skipped > 0) {
                            Toast.makeText(
                                context,
                                "Skipped $skipped unreadable photo(s)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        if (imported > 0) {
                            when (galleryImportSource) {
                                GalleryImportSource.HOME -> {
                                    cameraOpenedFromOrganizer = false
                                    currentScreen = Screen.Organizer
                                }
                                GalleryImportSource.CAMERA -> {
                                    val label = if (imported == 1) "page" else "pages"
                                    Toast.makeText(
                                        context,
                                        "Added $imported $label to batch",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                GalleryImportSource.ORGANIZER -> {
                                    val label = if (imported == 1) "page" else "pages"
                                    Toast.makeText(
                                        context,
                                        "Imported $imported $label",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                },
                onDismiss = { scanViewModel.clearStagedGalleryUris() }
            )
        }

        // Document viewer modal opened from Home
        viewingDocument?.let { doc ->
            DocumentViewerModal(
                document = doc,
                onDismiss = { viewingDocument = null }
            )
        }
    }
}
