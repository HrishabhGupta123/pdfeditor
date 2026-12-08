package com.propdf.editor.ui.viewer

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.BorderAll
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Subscript
import androidx.compose.material.icons.filled.Superscript
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle as ComposeParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.propdf.editor.data.FileRepository
import com.propdf.editor.domain.AnnotationRecord
import com.propdf.editor.domain.AnnotationRecordCategory
import com.propdf.editor.domain.AnnotationTool
import com.propdf.editor.domain.CompressionPreset
import com.propdf.editor.domain.FontCatalog
import com.propdf.editor.domain.ParagraphStyle
import com.propdf.editor.domain.PdfDetectedTable
import com.propdf.editor.domain.PdfGraphicObject
import com.propdf.editor.domain.PdfOverlay
import com.propdf.editor.domain.PdfTextAlign
import com.propdf.editor.domain.PdfTextBlock
import com.propdf.editor.domain.SensitiveMatch
import com.propdf.editor.domain.StampType
import com.propdf.editor.domain.LinkDraftConfig
import com.propdf.editor.domain.PdfLinkAnnotation
import com.propdf.editor.domain.PdfLinkStyle
import com.propdf.editor.domain.PdfLinkTargetType
import com.propdf.editor.domain.WatermarkConfig
import com.propdf.editor.domain.WatermarkPageScope
import com.propdf.editor.domain.WatermarkPositionPreset
import com.propdf.editor.domain.RichTextOps
import com.propdf.editor.domain.StyledParagraph
import com.propdf.editor.domain.StyledRun
import com.propdf.editor.ui.editor.ColorPickerDialog
import com.propdf.editor.ui.editor.SignaturePadDialog
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val BarDarkBg = Color(0xFF1E2430)
private val CanvasDarkBg = Color(0xFF12161F)
private val PillDarkBg = Color(0xFF283040)
private val ActiveAccent = Color(0xFF38BDF8)
private val RICH_PALETTE_COLORS = listOf(
    0xFFDC2626.toInt(), 0xFFEA580C.toInt(), 0xFFD97706.toInt(), 0xFF16A34A.toInt(),
    0xFF0D9488.toInt(), 0xFF2563EB.toInt(), 0xFF7C3AED.toInt(), 0xFFDB2777.toInt(),
    0xFF000000.toInt(), 0xFF475569.toInt(), 0xFFFFFFFF.toInt()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    filePath: String,
    fileRepository: FileRepository,
    onBack: () -> Unit,
    onOpenOrganizer: (String) -> Unit,
    viewModel: PdfViewerViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val savedSignatures by viewModel.savedSignatures.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showThreeDotSheet by remember { mutableStateOf(false) }
    var showViewSettingsInSheet by remember { mutableStateOf(false) }
    var showCommentListDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showConfirmRedactDialog by remember { mutableStateOf(false) }
    var showWatermarkMode by remember { mutableStateOf(false) }
    var watermarkConfig by remember { mutableStateOf(WatermarkConfig()) }
    var watermarkSubPanel by remember { mutableStateOf<String?>(null) }
    var watermarkAddingOrEditing by remember { mutableStateOf(false) }
    var isWatermarkMoveMode by remember { mutableStateOf(false) }
    var watermarkInlineEditing by remember { mutableStateOf(false) }
    val watermarkImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            watermarkConfig = watermarkConfig.copy(imageUri = uri.toString())
        }
    }
    LaunchedEffect(showWatermarkMode, watermarkAddingOrEditing) {
        viewModel.setWatermarkEditingPreview(showWatermarkMode && watermarkAddingOrEditing)
    }
    LaunchedEffect(showWatermarkMode, state.detectedWatermark) {
        if (showWatermarkMode && !watermarkAddingOrEditing) {
            val stagedForPage = state.overlays
                .filterIsInstance<PdfOverlay.WatermarkOverlay>()
                .lastOrNull { it.config.targetPages == null || it.config.targetPages.contains(state.currentPage) }
            if (stagedForPage != null && !stagedForPage.isDeleted) {
                watermarkConfig = stagedForPage.config
            } else if (stagedForPage == null &&
                state.detectedWatermark.isPresent &&
                state.detectedWatermark.config != null &&
                (state.detectedWatermark.detectedPages.isEmpty() || state.detectedWatermark.detectedPages.contains(state.currentPage))
            ) {
                watermarkConfig = state.detectedWatermark.config!!
            } else {
                val hasOtherWatermarks = state.overlays.any { it is PdfOverlay.WatermarkOverlay && !it.isDeleted } ||
                    state.detectedWatermark.isPresent
                watermarkConfig = WatermarkConfig(
                    pageScope = if (hasOtherWatermarks) WatermarkPageScope.CURRENT else WatermarkPageScope.ALL
                )
            }
        }
    }
    BackHandler(enabled = showWatermarkMode) {
        showWatermarkMode = false
        watermarkInlineEditing = false
        isWatermarkMoveMode = false
        watermarkSubPanel = null
    }

    var showLinkMode by remember { mutableStateOf(false) }
    var linkDraft by remember { mutableStateOf(LinkDraftConfig()) }
    var linkSubPanel by remember { mutableStateOf<String?>(null) }
    var linkAddingOrEditing by remember { mutableStateOf(false) }
    var isLinkMoveMode by remember { mutableStateOf(false) }
    var showLinkTargetDialog by remember { mutableStateOf(false) }
    LaunchedEffect(state.currentPage, state.reloadVersion, showLinkMode) {
        viewModel.loadLinks(state.currentPage)
    }
    BackHandler(enabled = showLinkMode) {
        showLinkMode = false
        linkAddingOrEditing = false
        linkSubPanel = null
    }

    var showSearchSheet by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showStampDialog by remember { mutableStateOf(false) }
    var showFormsDialog by remember { mutableStateOf(false) }
    var showJumpPageDialog by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showHighlightSheet by remember { mutableStateOf(false) }
    var showFillSignSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var pendingViewerExportFiles by remember { mutableStateOf<List<Pair<File, String>>>(emptyList()) }
    val exportFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        val files = pendingViewerExportFiles
        pendingViewerExportFiles = emptyList()
        if (treeUri != null && files.isNotEmpty()) {
            viewModel.saveExportedToFolder(treeUri, files)
        }
    }
    var showMoreToolsSheet by remember { mutableStateOf(false) }
    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var showHeaderFooterBar by remember { mutableStateOf(false) }
    var hfInitialTab by remember { mutableStateOf(2) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var detectedHeaderFooter by remember { mutableStateOf<com.propdf.editor.domain.DetectedHeaderFooter?>(null) }
    var hfActiveZone by remember { mutableStateOf<String?>(null) } // "HEADER" or "FOOTER"
    var showHfMarginBar by remember { mutableStateOf(false) }
    var hfHeaderMarginOverride by remember { mutableStateOf<Float?>(null) }
    var hfFooterMarginOverride by remember { mutableStateOf<Float?>(null) }
    var pendingHfAddTextZone by remember { mutableStateOf<String?>(null) }
    var pendingHfAddImageZone by remember { mutableStateOf<String?>(null) }
    var hfTargetPages by remember { mutableStateOf<Set<Int>?>(null) } // null = all pages
    var showHfCustomPagesDialog by remember { mutableStateOf(false) }
    var hfNumFormat by remember { mutableStateOf(com.propdf.editor.domain.PageNumberFormat.PLAIN) }
    var hfNumInHeader by remember { mutableStateOf(false) }
    var hfNumAlign by remember { mutableStateOf(com.propdf.editor.domain.HFAlign.CENTER) }
    var hfNumStart by remember { mutableStateOf(1) }
    var showHfNumFormatMenu by remember { mutableStateOf(false) }
    var showHfNumPositionDialog by remember { mutableStateOf(false) }
    var showHfNumStartDialog by remember { mutableStateOf(false) }
    var isNumMoveMode by remember { mutableStateOf(false) }
    val effectiveHeaderBottom = hfHeaderMarginOverride ?: (detectedHeaderFooter?.headerBottomNorm ?: 0.11f)
    val effectiveFooterTop = hfFooterMarginOverride ?: (detectedHeaderFooter?.footerTopNorm ?: 0.89f)

    var pendingTextTap by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
    var pendingNoteTap by remember { mutableStateOf<Pair<Int, RectF>?>(null) }
    var editingTextBlock by remember { mutableStateOf<PdfTextBlock?>(null) }
    var isInlineEditing by remember { mutableStateOf(false) }
    var inlineTextSelection by remember { mutableStateOf(TextRange.Zero) }
    var hasPointerPlaced by remember { mutableStateOf(false) }
    var pendingDoubleTapPosNorm by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var showInlineFormatTray by remember { mutableStateOf(false) }
    var isMoveMode by remember { mutableStateOf(false) }
    var isObjectMoveMode by remember { mutableStateOf(false) }
    var isImageMoveMode by remember { mutableStateOf(false) }
    var isObjectMultiSelectMode by remember { mutableStateOf(false) }
    var multiSelectedObjectIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var copiedGraphicObjs by remember { mutableStateOf<List<PdfGraphicObject>>(emptyList()) }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var multiSelectedBlockIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showFormatTextSheet by remember { mutableStateOf(false) }
    var showInsertTableDialog by remember { mutableStateOf(false) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var pendingIsSignature by remember { mutableStateOf(false) }
    var pendingTableInsert by remember { mutableStateOf<Pair<List<List<String>>, Int>?>(null) }
    var editingTable by remember { mutableStateOf<PdfDetectedTable?>(null) }
    var movingTable by remember { mutableStateOf<PdfDetectedTable?>(null) }
    var croppingImageOverlay by remember { mutableStateOf<PdfOverlay.ImageOverlay?>(null) }
    var drawThicknessNorm by remember { mutableFloatStateOf(0.005f) }
    var drawOpacity by remember { mutableFloatStateOf(1f) }
    var drawBaseColor by remember { mutableStateOf(0xFFDC2626.toInt()) }
    var isDrawEraser by remember { mutableStateOf(false) }
    var isMarkupEraser by remember { mutableStateOf(false) }
    var isNoteEraser by remember { mutableStateOf(false) }
    var isSignEraser by remember { mutableStateOf(false) }
    LaunchedEffect(isSignEraser, state.currentPage) {
        if (isSignEraser) {
            viewModel.loadGraphicObjects(state.currentPage)
        }
    }
    var editingNoteOverlay by remember { mutableStateOf<PdfOverlay.BoxAnnotation?>(null) }
    var pendingStampInsert by remember { mutableStateOf<StampType?>(null) }
    var drawMode by remember { mutableStateOf("PEN") } // PEN, HIGHLIGHT, LINE, RECT, CIRCLE
    var showDrawColorSheet by remember { mutableStateOf(false) }
    var showDrawThicknessSheet by remember { mutableStateOf(false) }
    val isMarkupTool = state.activeTool == AnnotationTool.HIGHLIGHT ||
        state.activeTool == AnnotationTool.UNDERLINE ||
        state.activeTool == AnnotationTool.STRIKETHROUGH
    val selectedImageOverlay = state.overlays.filterIsInstance<PdfOverlay.ImageOverlay>()
        .firstOrNull { it.id == state.selectedImageOverlayId }
    var activeParaIndex by remember { mutableStateOf(-1) } // -1 = All paragraphs
    var searchQuery by remember { mutableStateOf("") }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampPan(offset: Offset, scale: Float): Offset {
        if (scale <= 1.01f || viewportSize.width == 0 || viewportSize.height == 0) return Offset.Zero
        val maxX = (viewportSize.width * (scale - 1f)) / 2f
        val maxY = (viewportSize.height * (scale - 1f)) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY)
        )
    }

    fun focusHeaderFooterZone(isHeader: Boolean) {
        val nextZone = if (isHeader) "HEADER" else "FOOTER"
        if (hfActiveZone != nextZone) {
            hfTargetPages = null
        }
        hfActiveZone = nextZone
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val tmp = File(context.cacheDir, "img_${System.currentTimeMillis()}.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmp).use { out -> input.copyTo(out) }
                }
                pendingIsSignature = false
                pendingImagePath = tmp.absolutePath
            }
        }
    }

    fun handlePageTapPlacement(pageIdx: Int, xNorm: Float, yNorm: Float) {
        val imgPath = pendingImagePath
        val tblData = pendingTableInsert
        val stampType = pendingStampInsert
        val hfTxtZone = pendingHfAddTextZone
        val hfImgZone = pendingHfAddImageZone
        when {
            imgPath != null -> {
                if (hfImgZone != null && hfTargetPages != null && pageIdx !in hfTargetPages!!) {
                    return
                }
                val finalY = when (hfImgZone) {
                    "HEADER" -> yNorm.coerceIn(0.02f, (effectiveHeaderBottom - 0.02f).coerceAtLeast(0.03f))
                    "FOOTER" -> yNorm.coerceIn(effectiveFooterTop, 0.96f)
                    else -> yNorm
                }
                viewModel.addImageOrSignature(
                    pageIndex = pageIdx,
                    imagePath = imgPath,
                    xNorm = xNorm,
                    yNorm = finalY,
                    isSignature = pendingIsSignature,
                    isHeaderFooter = hfImgZone != null,
                    targetPages = if (hfImgZone != null) hfTargetPages else null
                )
                pendingImagePath = null
                pendingIsSignature = false
                if (hfImgZone != null) hfTargetPages = null
                pendingHfAddImageZone = null
            }
            hfTxtZone != null -> {
                if (hfTargetPages != null && pageIdx !in hfTargetPages!!) {
                    return
                }
                val finalY = when (hfTxtZone) {
                    "HEADER" -> yNorm.coerceIn(0.02f, (effectiveHeaderBottom - 0.02f).coerceAtLeast(0.03f))
                    else -> yNorm.coerceIn(effectiveFooterTop, 0.96f)
                }
                viewModel.createInlineTextBlock(
                    pageIndex = pageIdx,
                    xNorm = xNorm,
                    yNorm = finalY,
                    isHeaderFooter = true,
                    targetPages = hfTargetPages
                )
                isInlineEditing = true
                pendingHfAddTextZone = null
                hfTargetPages = null
            }
            tblData != null -> {
                viewModel.insertTable(
                    pageIndex = pageIdx,
                    rowsData = tblData.first,
                    headerColorArgb = tblData.second,
                    rowColorArgb = 0xFFF3F4F6.toInt(),
                    borderColorArgb = 0xFFCBD5E1.toInt(),
                    yNorm = yNorm
                )
                pendingTableInsert = null
            }
            stampType != null -> {
                viewModel.addStamp(pageIdx, stampType, xNorm, yNorm)
                pendingStampInsert = null
            }
            else -> {
                viewModel.createInlineTextBlock(pageIdx, xNorm, yNorm)
                isInlineEditing = true
            }
        }
    }

    fun handleInlineTextChange(block: PdfTextBlock, newText: String) {
        val existing = state.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .lastOrNull { it.blockId == block.id }
        val oldParas = (existing?.paragraphs?.takeIf { it.isNotEmpty() } ?: block.initialParagraphs)
            .ifEmpty { block.text.lines().map { StyledParagraph(it, ParagraphStyle(fontSizePt = block.fontSizePt)) } }
        val oldText = oldParas.joinToString("\n") { it.text }
        val fallbackStyle = oldParas.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = block.fontSizePt)
        val updatedParas = RichTextOps.applyTextEdit(oldParas, oldText, newText, fallbackStyle)
        val updatedRect = existing?.targetRect ?: block.rect
        val first = updatedParas.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = block.fontSizePt)
        viewModel.upsertTextBlockEdit(
            block = block,
            targetRect = updatedRect,
            newText = newText,
            fontName = first.fontName,
            fontSizePt = first.fontSizePt,
            isBold = first.isBold,
            isItalic = first.isItalic,
            isUnderline = first.isUnderline,
            alignment = first.alignment,
            lineSpacing = first.lineSpacing,
            colorArgb = first.colorArgb,
            paragraphs = updatedParas,
            pushUndo = existing == null
        )
        if (showHeaderFooterBar) {
            viewModel.syncHeaderFooterTextBlockAcrossPages(
                sourceBlock = block,
                newText = newText,
                fontName = first.fontName,
                fontSizePt = first.fontSizePt,
                isBold = first.isBold,
                isItalic = first.isItalic,
                isUnderline = first.isUnderline,
                alignment = first.alignment,
                lineSpacing = first.lineSpacing,
                colorArgb = first.colorArgb,
                paragraphs = updatedParas,
                targetRect = updatedRect,
                targetPages = hfTargetPages
            )
        }
    }

    fun handleMoveOrResizeBlock(block: PdfTextBlock, newRect: RectF, pushUndo: Boolean) {
        val clampedRect = if (showHeaderFooterBar) {
            val r = RectF(newRect)
            val bh = r.height().coerceAtLeast(0.01f)
            if (block.rect.centerY() <= effectiveHeaderBottom + 0.03f) {
                r.top = r.top.coerceIn(0.005f, (effectiveHeaderBottom - bh).coerceAtLeast(0.005f))
                r.bottom = (r.top + bh).coerceAtMost(effectiveHeaderBottom)
            } else if (block.rect.centerY() >= effectiveFooterTop - 0.03f) {
                r.top = r.top.coerceIn(effectiveFooterTop, (0.995f - bh).coerceAtLeast(effectiveFooterTop))
                r.bottom = (r.top + bh).coerceAtMost(0.995f)
            }
            r
        } else newRect

        val existing = state.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .lastOrNull { it.blockId == block.id }
        val initStyle = block.initialParagraphs.firstOrNull()?.style
        viewModel.upsertTextBlockEdit(
            block = block,
            targetRect = clampedRect,
            newText = existing?.newText ?: block.text,
            fontName = existing?.fontName ?: initStyle?.fontName ?: "Arial",
            fontSizePt = existing?.fontSizePt ?: initStyle?.fontSizePt ?: block.fontSizePt,
            isBold = existing?.isBold ?: initStyle?.isBold ?: false,
            isItalic = existing?.isItalic ?: initStyle?.isItalic ?: false,
            isUnderline = existing?.isUnderline ?: initStyle?.isUnderline ?: false,
            alignment = existing?.alignment ?: initStyle?.alignment ?: PdfTextAlign.LEFT,
            lineSpacing = existing?.lineSpacing ?: initStyle?.lineSpacing ?: 0f,
            colorArgb = existing?.colorArgb ?: initStyle?.colorArgb ?: 0xFF000000.toInt(),
            paragraphs = existing?.paragraphs ?: block.initialParagraphs,
            pushUndo = pushUndo
        )
        if (showHeaderFooterBar && pushUndo) {
            viewModel.syncHeaderFooterTextRectAcrossPages(block, clampedRect, targetPages = hfTargetPages)
        }
    }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri: Uri? ->
        if (destUri != null) {
            scope.launch {
                fileRepository.exportToUri(File(state.filePath), destUri)
                    .onSuccess { snackbarHostState.showSnackbar("Saved copy to device") }
                    .onFailure { snackbarHostState.showSnackbar("Save copy failed: ${it.message}") }
            }
        }
    }

    LaunchedEffect(filePath) {
        viewModel.loadDocument(filePath)
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val selectedBlock = state.selectedBlockId?.let { selId ->
        state.textBlocksByPage.values.flatten().firstOrNull { it.id == selId }
    }
    val selectedObject = state.selectedObjectId?.let { selId ->
        state.graphicObjectsByPage.values.flatten().firstOrNull { it.id == selId }
    }

    BackHandler(enabled = showHeaderFooterBar && (selectedBlock != null || selectedObject != null || selectedImageOverlay != null)) {
        if (isInlineEditing && selectedBlock != null) {
            viewModel.restoreUneditedPageBitmap(selectedBlock.pageIndex, selectedBlock)
        }
        isInlineEditing = false
        isMoveMode = false
        isObjectMoveMode = false
        isImageMoveMode = false
        viewModel.awaitPendingHeaderFooterSync {
            viewModel.selectTextBlock(null)
            viewModel.selectGraphicObject(null)
            viewModel.selectImageOverlay(null)
            hfTargetPages = null
        }
    }

    Scaffold(
        containerColor = CanvasDarkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BarDarkBg,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    if (selectedImageOverlay != null) {
                        IconButton(onClick = {
                            isImageMoveMode = false
                            if (showHeaderFooterBar) {
                                viewModel.awaitPendingHeaderFooterSync {
                                    viewModel.selectImageOverlay(null)
                                    hfTargetPages = null
                                }
                            } else {
                                viewModel.selectImageOverlay(null)
                            }
                        }) {
                            Icon(
                                if (showHeaderFooterBar) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Check,
                                contentDescription = if (showHeaderFooterBar) "Back to Header & Footer" else "Done Edit Picture",
                                tint = if (showHeaderFooterBar) Color.White else ActiveAccent
                            )
                        }
                    } else if (showFillSignSheet) {
                        IconButton(onClick = {
                            isSignEraser = false
                            showFillSignSheet = false
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Fill & Sign", tint = ActiveAccent)
                        }
                    } else if (showHeaderFooterBar) {
                        val hasSubSelection = selectedBlock != null || selectedObject != null
                        IconButton(onClick = {
                            if (hasSubSelection) {
                                if (isInlineEditing && selectedBlock != null) {
                                    viewModel.restoreUneditedPageBitmap(selectedBlock.pageIndex, selectedBlock)
                                }
                                isInlineEditing = false
                                isMoveMode = false
                                isObjectMoveMode = false
                                viewModel.awaitPendingHeaderFooterSync {
                                    viewModel.selectTextBlock(null)
                                    viewModel.selectGraphicObject(null)
                                    hfTargetPages = null
                                }
                            } else {
                                showHfMarginBar = false
                                pendingHfAddTextZone = null
                                pendingHfAddImageZone = null
                                hfTargetPages = null
                                isNumMoveMode = false
                                if (hfActiveZone != null) {
                                    hfActiveZone = null
                                } else {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                    showHeaderFooterBar = false
                                }
                            }
                        }) {
                            val showBack = hasSubSelection || hfActiveZone != null
                            Icon(
                                if (showBack) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Check,
                                contentDescription = if (showBack) "Back to Header & Footer" else "Done Header & Footer",
                                tint = if (showBack) Color.White else ActiveAccent
                            )
                        }
                    } else if (state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT) {
                        IconButton(onClick = {
                            if (isInlineEditing && selectedBlock != null) {
                                viewModel.restoreUneditedPageBitmap(selectedBlock.pageIndex, selectedBlock)
                            }
                            isInlineEditing = false
                            isMultiSelectMode = false
                            multiSelectedBlockIds = emptySet()
                            viewModel.selectTextBlock(null)
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Edit PDF", tint = ActiveAccent)
                        }
                    } else if (state.activeTool == AnnotationTool.EDIT_OBJECTS || (showHeaderFooterBar && selectedObject != null)) {
                        IconButton(onClick = {
                            isObjectMoveMode = false
                            isObjectMultiSelectMode = false
                            multiSelectedObjectIds = emptySet()
                            viewModel.selectGraphicObject(null)
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Edit Objects", tint = ActiveAccent)
                        }
                    } else if (state.activeTool == AnnotationTool.EDIT_TABLES) {
                        IconButton(onClick = {
                            editingTable = null
                            movingTable = null
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Edit Tables", tint = ActiveAccent)
                        }
                    } else if (state.activeTool == AnnotationTool.INK) {
                        IconButton(onClick = {
                            isDrawEraser = false
                            showDrawColorSheet = false
                            showDrawThicknessSheet = false
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Draw", tint = ActiveAccent)
                        }
                    } else if (isMarkupTool) {
                        IconButton(onClick = {
                            isMarkupEraser = false
                            showDrawColorSheet = false
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Markup", tint = ActiveAccent)
                        }
                    } else if (showWatermarkMode) {
                        IconButton(onClick = {
                            if (watermarkAddingOrEditing) {
                                val resolvedPages = resolveWatermarkTargetPages(
                                    scope = watermarkConfig.pageScope,
                                    customText = watermarkConfig.customPagesText,
                                    currentPage = state.currentPage,
                                    pageCount = state.pageCount
                                )
                                viewModel.stageWatermarkOverlay(watermarkConfig.copy(targetPages = resolvedPages))
                            }
                            showWatermarkMode = false
                            watermarkAddingOrEditing = false
                            watermarkInlineEditing = false
                            isWatermarkMoveMode = false
                            watermarkSubPanel = null
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Watermark", tint = ActiveAccent)
                        }
                    } else if (showLinkMode) {
                        IconButton(onClick = {
                            if (linkAddingOrEditing) {
                                val resolvedLinkPages = resolveWatermarkTargetPages(
                                    scope = linkDraft.pageScope,
                                    customText = linkDraft.customPagesText,
                                    currentPage = state.currentPage,
                                    pageCount = state.pageCount
                                )
                                viewModel.stageLinkOverlay(linkDraft, state.currentPage, resolvedLinkPages)
                            }
                            showLinkMode = false
                            linkAddingOrEditing = false
                            linkSubPanel = null
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Links", tint = ActiveAccent)
                        }
                    } else if (state.activeTool == AnnotationTool.REDACT) {
                        IconButton(onClick = { viewModel.setTool(AnnotationTool.NONE) }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Redact", tint = ActiveAccent)
                        }
                    } else if (state.activeTool == AnnotationTool.STICKY_NOTE) {
                        IconButton(onClick = {
                            isNoteEraser = false
                            showDrawColorSheet = false
                            viewModel.setTool(AnnotationTool.NONE)
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Note", tint = ActiveAccent)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(Color.White.copy(alpha = 0.18f))
                            )
                        }
                    }
                },
                title = {
                    val isEditBar = selectedImageOverlay != null ||
                        showFillSignSheet ||
                        showHeaderFooterBar ||
                        showWatermarkMode ||
                        showLinkMode ||
                        isMarkupTool ||
                        state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT ||
                        state.activeTool == AnnotationTool.EDIT_OBJECTS ||
                        state.activeTool == AnnotationTool.EDIT_TABLES ||
                        state.activeTool == AnnotationTool.INK ||
                        state.activeTool == AnnotationTool.REDACT ||
                        state.activeTool == AnnotationTool.STICKY_NOTE
                    Text(
                        text = when {
                            selectedImageOverlay != null -> if (selectedImageOverlay.isSignature) "Edit Signature" else "Edit Picture"
                            showFillSignSheet -> if (isSignEraser) "Erase Signature" else "Fill & Sign"
                            showHeaderFooterBar -> when {
                                selectedBlock != null -> "Edit Text"
                                selectedObject != null -> if (selectedObject.label == "Picture") "Edit Image" else "Edit Object"
                                hfActiveZone == "HEADER" -> "Edit Header"
                                hfActiveZone == "FOOTER" -> "Edit Footer"
                                hfActiveZone == "NUMBERS" -> {
                                    val nCnt = state.detectedPageNumberBlocks.size
                                    if (nCnt > 0) "Page Numbers ($nCnt)" else "Page Numbers"
                                }
                                else -> "Header & Footer"
                            }
                            isMarkupTool -> "Markup"
                            showWatermarkMode -> "Watermark"
                            showLinkMode -> "Edit Links"
                            state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT -> "Edit Text"
                            state.activeTool == AnnotationTool.EDIT_OBJECTS -> "Edit Objects"
                            state.activeTool == AnnotationTool.EDIT_TABLES -> "Edit Tables"
                            state.activeTool == AnnotationTool.INK -> "Draw"
                            state.activeTool == AnnotationTool.REDACT -> "Redact Sensitive"
                            state.activeTool == AnnotationTool.STICKY_NOTE -> "Note"
                            else -> state.fileName.ifBlank { "" }
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = if (isEditBar) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                },
                actions = {
                    val isEditBar = selectedImageOverlay != null ||
                        showFillSignSheet ||
                        showHeaderFooterBar ||
                        showWatermarkMode ||
                        showLinkMode ||
                        isMarkupTool ||
                        state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT ||
                        state.activeTool == AnnotationTool.EDIT_OBJECTS ||
                        state.activeTool == AnnotationTool.EDIT_TABLES ||
                        state.activeTool == AnnotationTool.INK ||
                        state.activeTool == AnnotationTool.REDACT ||
                        state.activeTool == AnnotationTool.STICKY_NOTE
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = state.canUndo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (state.canUndo) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = state.canRedo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (state.canRedo) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                    }
                    if (state.canUndo && !isEditBar) {
                        IconButton(onClick = { viewModel.saveChanges() }) {
                            Icon(Icons.Default.Save, contentDescription = "Save", tint = ActiveAccent)
                        }
                    }
                    if (!isEditBar) {
                        IconButton(onClick = { showAnnotationsSheet = true }) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Annotations", tint = Color.White)
                        }
                        IconButton(onClick = {
                            showViewSettingsInSheet = false
                            showThreeDotSheet = true
                        }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT || (showHeaderFooterBar && selectedBlock != null)) {
                if (selectedBlock != null && isMoveMode) {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (isMultiSelectMode && multiSelectedBlockIds.size > 1) {
                                    "Drag to move (${multiSelectedBlockIds.size} boxes)"
                                } else {
                                    "Drag box to move (size locked)"
                                },
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            IconButton(onClick = { isMoveMode = false }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Move", tint = ActiveAccent)
                            }
                        }
                    }
                } else if (selectedBlock != null && isMultiSelectMode) {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${multiSelectedBlockIds.size.coerceAtLeast(1)} selected",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = {
                                        activeParaIndex = -1
                                        showFormatTextSheet = true
                                    }
                                ) {
                                    Text("Format", color = Color.White, fontSize = 13.sp)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = {
                                        isInlineEditing = false
                                        isMoveMode = true
                                    }
                                ) {
                                    Text("Move", color = Color.White, fontSize = 13.sp)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = {
                                    val targets = state.textBlocksByPage.values.flatten()
                                        .filter { it.id in multiSelectedBlockIds }
                                        .ifEmpty { listOf(selectedBlock) }
                                    targets.forEach { blk ->
                                        val ex = state.overlays
                                            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                                            .lastOrNull { it.blockId == blk.id }
                                        viewModel.upsertTextBlockEdit(
                                            block = blk,
                                            targetRect = ex?.targetRect ?: blk.rect,
                                            newText = "",
                                            fontName = ex?.fontName ?: "Times New Roman",
                                            fontSizePt = ex?.fontSizePt ?: blk.fontSizePt,
                                            isBold = ex?.isBold ?: false,
                                            isItalic = ex?.isItalic ?: false,
                                            isUnderline = ex?.isUnderline ?: false,
                                            alignment = ex?.alignment ?: PdfTextAlign.LEFT,
                                            lineSpacing = ex?.lineSpacing ?: 0f,
                                            colorArgb = ex?.colorArgb ?: 0xFF000000.toInt(),
                                            paragraphs = emptyList()
                                        )
                                    }
                                    isMultiSelectMode = false
                                    multiSelectedBlockIds = emptySet()
                                    viewModel.selectTextBlock(null)
                                }) {
                                    Text("Delete", color = Color(0xFFF87171), fontSize = 13.sp)
                                }
                                IconButton(onClick = {
                                    isMultiSelectMode = false
                                    multiSelectedBlockIds = emptySet()
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Select", tint = ActiveAccent)
                                }
                            }
                        }
                    }
                } else if (selectedBlock != null && isInlineEditing) {
                    val selExisting = state.overlays
                        .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .lastOrNull { it.blockId == selectedBlock.id }
                    val selParas = (selExisting?.paragraphs?.takeIf { it.isNotEmpty() } ?: selectedBlock.initialParagraphs)
                    val selBaseStyle = selParas.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = selectedBlock.fontSizePt)
                    val activeSelRuns = when {
                        inlineTextSelection.length > 0 && selParas.isNotEmpty() ->
                            RichTextOps.runsInRange(selParas, inlineTextSelection.start, inlineTextSelection.end)
                                .ifEmpty { listOf(StyledRun("", RichTextOps.styleAtOffset(selParas, minOf(inlineTextSelection.start, inlineTextSelection.end), selBaseStyle))) }
                        hasPointerPlaced && selParas.isNotEmpty() ->
                            listOf(StyledRun("", RichTextOps.styleAtOffset(selParas, inlineTextSelection.start, selBaseStyle)))
                        else -> selParas.flatMap { it.effectiveRuns() }
                    }
                    val selStyle = if (activeSelRuns.size == 1) {
                        activeSelRuns.first().style
                    } else {
                        val mixedFonts = activeSelRuns.map { it.style.fontName }.distinct().size > 1
                        val mixedSizes = activeSelRuns.map { it.style.fontSizePt }.distinct().size > 1
                        val mixedColors = activeSelRuns.map { it.style.colorArgb }.distinct().size > 1
                        val firstRunSt = activeSelRuns.firstOrNull()?.style ?: selBaseStyle
                        firstRunSt.copy(
                            fontName = if (mixedFonts) "Mixed" else firstRunSt.fontName,
                            fontSizePt = if (mixedSizes) 0f else firstRunSt.fontSizePt,
                            colorArgb = if (mixedColors) 0 else firstRunSt.colorArgb,
                            isBold = activeSelRuns.isNotEmpty() && activeSelRuns.all { it.style.isBold },
                            isItalic = activeSelRuns.isNotEmpty() && activeSelRuns.all { it.style.isItalic },
                            isUnderline = activeSelRuns.isNotEmpty() && activeSelRuns.all { it.style.isUnderline }
                        )
                    }
                    fun toggleQuickStyle(transform: (ParagraphStyle) -> ParagraphStyle) {
                        val targets = if (multiSelectedBlockIds.size > 1) {
                            state.textBlocksByPage.values.flatten().filter { it.id in multiSelectedBlockIds }
                        } else listOf(selectedBlock)
                        targets.forEach { b ->
                            val bEx = state.overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>().lastOrNull { it.blockId == b.id }
                            val bRect = bEx?.targetRect ?: b.rect
                            val bParas = (bEx?.paragraphs?.takeIf { it.isNotEmpty() } ?: b.initialParagraphs)
                                .ifEmpty { b.text.lines().map { StyledParagraph(it, ParagraphStyle(fontSizePt = b.fontSizePt)) } }
                            val updated = if (targets.size == 1 && inlineTextSelection.length > 0) {
                                RichTextOps.applyStyleToSelection(
                                    paragraphs = bParas,
                                    selStart = inlineTextSelection.start,
                                    selEnd = inlineTextSelection.end,
                                    fallback = selBaseStyle,
                                    transform = transform
                                )
                            } else if (targets.size == 1 && hasPointerPlaced) {
                                val fullText = bParas.joinToString("\n") { it.text }
                                val (wStart, wEnd) = RichTextOps.wordRangeAt(fullText, inlineTextSelection.start)
                                if (wEnd > wStart) {
                                    RichTextOps.applyStyleToSelection(
                                        paragraphs = bParas,
                                        selStart = wStart,
                                        selEnd = wEnd,
                                        fallback = selBaseStyle,
                                        transform = transform
                                    )
                                } else {
                                    bParas
                                }
                            } else {
                                bParas.map { p ->
                                    val newRuns = p.effectiveRuns().map { r -> r.copy(style = transform(r.style)) }
                                    p.copy(style = transform(p.style), runs = newRuns)
                                }
                            }
                            val first = updated.firstOrNull()?.style ?: ParagraphStyle()
                            viewModel.prepareInlineEdit(b)
                            viewModel.upsertTextBlockEdit(
                                block = b,
                                targetRect = bRect,
                                newText = updated.joinToString("\n") { it.text },
                                fontName = first.fontName,
                                fontSizePt = first.fontSizePt,
                                isBold = first.isBold,
                                isItalic = first.isItalic,
                                isUnderline = first.isUnderline,
                                alignment = first.alignment,
                                lineSpacing = first.lineSpacing,
                                colorArgb = first.colorArgb,
                                paragraphs = updated
                            )
                        }
                    }
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .navigationBarsPadding()
                    ) {
                        val focusManager = LocalFocusManager.current
                        val keyboardController = LocalSoftwareKeyboardController.current
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = {
                                        showInlineFormatTray = !showInlineFormatTray
                                        if (showInlineFormatTray) {
                                            keyboardController?.hide()
                                        } else {
                                            keyboardController?.show()
                                        }
                                    }
                                ) {
                                    val pillColors = activeSelRuns.map { it.style.colorArgb }.distinct()
                                    if (pillColors.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.sweepGradient(
                                                        pillColors.map { Color(it) }
                                                    )
                                                )
                                                .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(selStyle.colorArgb))
                                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                        )
                                    }
                                    Spacer(Modifier.width(5.dp))
                                    val pillSize = if (selStyle.fontSizePt > 0f) {
                                        String.format(java.util.Locale.US, "%.2f", selStyle.fontSizePt)
                                            .trimEnd('0')
                                            .trimEnd('.') + "pt"
                                    } else ""
                                    val pillLabel = listOfNotNull(
                                        selStyle.fontName.substringBefore(' ').takeIf { it.isNotBlank() },
                                        pillSize.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ")
                                    Text(
                                        pillLabel.ifBlank { "Format" },
                                        color = if (showInlineFormatTray) ActiveAccent else Color.White,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.2f)))
                                IconButton(onClick = { toggleQuickStyle { it.copy(isBold = !it.isBold) } }) {
                                    Icon(Icons.Default.FormatBold, "Bold", tint = if (selStyle.isBold) ActiveAccent else Color.White)
                                }
                                IconButton(onClick = { toggleQuickStyle { it.copy(isItalic = !it.isItalic) } }) {
                                    Icon(Icons.Default.FormatItalic, "Italic", tint = if (selStyle.isItalic) ActiveAccent else Color.White)
                                }
                                IconButton(onClick = { toggleQuickStyle { it.copy(isUnderline = !it.isUnderline) } }) {
                                    Icon(Icons.Default.FormatUnderlined, "Underline", tint = if (selStyle.isUnderline) ActiveAccent else Color.White)
                                }
                                Text(
                                    text = "A+",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { toggleQuickStyle { it.copy(fontSizePt = (it.fontSizePt + 0.5f).coerceIn(4f, 144f)) } }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = "A-",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { toggleQuickStyle { it.copy(fontSizePt = (it.fontSizePt - 0.5f).coerceIn(4f, 144f)) } }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.2f)))
                                IconButton(onClick = {
                                    if (isInlineEditing) {
                                        viewModel.restoreUneditedPageBitmap(selectedBlock.pageIndex, selectedBlock)
                                    }
                                    showInlineFormatTray = false
                                    isInlineEditing = false
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done", tint = ActiveAccent)
                                }
                            }
                            if (showInlineFormatTray) {
                                PdfViewerFormatTextSheet(
                                    showFormatTextSheet = true,
                                    state = state,
                                    multiSelectedBlockIds = multiSelectedBlockIds,
                                    activeParaIndex = activeParaIndex,
                                    inlineTextSelection = inlineTextSelection,
                                    hasPointerPlaced = hasPointerPlaced,
                                    isInlineDocked = true,
                                    onBackToKeyboard = {
                                        showInlineFormatTray = false
                                        keyboardController?.show()
                                    },
                                    onActiveParaIndexChange = { activeParaIndex = it },
                                    viewModel = viewModel,
                                    onDismiss = { showInlineFormatTray = false }
                                )
                            }
                        }
                    }
                } else if (selectedBlock != null) {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                onClick = {
                                    isMoveMode = false
                                    showInlineFormatTray = false
                                    pendingDoubleTapPosNorm = null
                                    viewModel.prepareInlineEdit(selectedBlock)
                                    isInlineEditing = true
                                }
                            ) {
                                Text("Edit", color = Color.White, fontSize = 13.sp)
                            }
                            Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                onClick = {
                                    isInlineEditing = false
                                    showInlineFormatTray = false
                                    isMultiSelectMode = false
                                    multiSelectedBlockIds = emptySet()
                                    isMoveMode = true
                                }
                            ) {
                                Text("Move", color = Color.White, fontSize = 13.sp)
                            }
                            Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                onClick = {
                                    isMoveMode = false
                                    isInlineEditing = false
                                    isMultiSelectMode = true
                                    multiSelectedBlockIds = setOf(selectedBlock.id)
                                }
                            ) {
                                Text("Select", color = Color.White, fontSize = 13.sp)
                            }
                            Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                onClick = {
                                    isMoveMode = false
                                    isInlineEditing = false
                                    val existing = state.overlays
                                        .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                                        .lastOrNull { it.blockId == selectedBlock.id }
                                    viewModel.upsertTextBlockEdit(
                                        block = selectedBlock,
                                        targetRect = existing?.targetRect ?: selectedBlock.rect,
                                        newText = "",
                                        fontName = existing?.fontName ?: "Times New Roman",
                                        fontSizePt = existing?.fontSizePt ?: selectedBlock.fontSizePt,
                                        isBold = existing?.isBold ?: false,
                                        isItalic = existing?.isItalic ?: false,
                                        isUnderline = existing?.isUnderline ?: false,
                                        alignment = existing?.alignment ?: PdfTextAlign.LEFT,
                                        lineSpacing = existing?.lineSpacing ?: 0f,
                                        colorArgb = existing?.colorArgb ?: 0xFF000000.toInt(),
                                        paragraphs = emptyList()
                                    )
                                    viewModel.selectTextBlock(null)
                                }
                            ) {
                                Text("Delete", color = Color(0xFFF87171), fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else if (selectedImageOverlay != null) {
                if (isImageMoveMode) {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Drag image to move (size locked)",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            IconButton(onClick = { isImageMoveMode = false }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Move", tint = ActiveAccent)
                            }
                        }
                    }
                } else {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { isImageMoveMode = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.OpenWith, "Move", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Move", color = Color.White, fontSize = 11.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.rotateImageOverlay(selectedImageOverlay.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.RotateRight, "Rotate", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Rotate", color = Color.White, fontSize = 11.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { croppingImageOverlay = selectedImageOverlay }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Crop, "Crop", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Crop", color = Color.White, fontSize = 11.sp)
                            }
                            if (!showHeaderFooterBar) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            pendingIsSignature = selectedImageOverlay.isSignature
                                            pendingImagePath = selectedImageOverlay.imagePath
                                            viewModel.selectImageOverlay(null)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, "Place Again", tint = ActiveAccent, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text("Place Again", color = ActiveAccent, fontSize = 11.sp)
                                }
                            }
                            if (state.pageCount > 1 && selectedImageOverlay.isSignature) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.placeSignatureOnAllPages(selectedImageOverlay.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.SelectAll, "Sign All", tint = Color.White, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text("Sign All", color = Color.White, fontSize = 11.sp)
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        isImageMoveMode = false
                                        viewModel.deleteImageOverlay(selectedImageOverlay.id)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Delete, "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Delete", color = Color(0xFFEF4444), fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (pendingImagePath != null || pendingTableInsert != null || pendingStampInsert != null || state.activeTool == AnnotationTool.TEXT_BOX) {
                val promptMsg = when {
                    pendingImagePath != null -> "Tap anywhere on a page to place image/sign"
                    pendingTableInsert != null -> "Tap anywhere on a page to place table"
                    pendingStampInsert != null -> "Tap anywhere on a page to place stamp"
                    else -> "Tap anywhere on a page to place text"
                }
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            promptMsg,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                        TextButton(onClick = {
                            pendingImagePath = null
                            pendingTableInsert = null
                            pendingStampInsert = null
                            if (state.activeTool == AnnotationTool.TEXT_BOX) {
                                viewModel.setTool(AnnotationTool.NONE)
                            }
                        }) {
                            Text("Cancel", color = ActiveAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (state.activeTool == AnnotationTool.STICKY_NOTE) {
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (isNoteEraser) "Tap note to erase" else "Tap page to add or edit note",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable { showDrawColorSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .background(Color(state.activeColorArgb), CircleShape)
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                )
                            }
                            IconButton(onClick = { isNoteEraser = !isNoteEraser }) {
                                Icon(
                                    Icons.Default.AutoFixNormal,
                                    "Erase Note",
                                    tint = if (isNoteEraser) ActiveAccent else Color.White
                                )
                            }
                        }
                    }
                }
            } else if (state.activeTool == AnnotationTool.EDIT_TABLES) {
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    val activeMoveTbl = movingTable
                    if (activeMoveTbl != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Drag table or corners",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                            Row {
                                TextButton(onClick = {
                                    editingTable = activeMoveTbl
                                    movingTable = null
                                }) {
                                    Text("Edit Cells", color = ActiveAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { movingTable = null }) {
                                    Text("Done", color = Color.White, fontSize = 13.sp)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Tap any created table or + Add table",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp
                            )
                            TextButton(onClick = { showInsertTableDialog = true }) {
                                Text("+ Add table", color = ActiveAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (state.activeTool == AnnotationTool.INK) {
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple("PEN", "Pen", Icons.Default.Draw),
                                Triple("HIGHLIGHT", "Marker", Icons.Default.Highlight),
                                Triple("LINE", "Line", Icons.Default.HorizontalRule),
                                Triple("RECT", "Box", Icons.Default.CropSquare),
                                Triple("CIRCLE", "Circle", Icons.Default.RadioButtonUnchecked)
                            ).forEach { (key, label, modeIcon) ->
                                val active = !isDrawEraser && drawMode == key
                                val tint = if (active) ActiveAccent else Color.White.copy(alpha = 0.85f)
                                Surface(
                                    color = if (active) ActiveAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.clickable {
                                        isDrawEraser = false
                                        drawMode = key
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Icon(modeIcon, label, tint = tint, modifier = Modifier.size(14.dp))
                                        Text(label, color = tint, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeDrawIcon = when (drawMode) {
                                "HIGHLIGHT" -> Icons.Default.Highlight
                                "LINE" -> Icons.Default.HorizontalRule
                                "RECT" -> Icons.Default.CropSquare
                                "CIRCLE" -> Icons.Default.RadioButtonUnchecked
                                else -> Icons.Default.Draw
                            }
                            IconButton(onClick = { isDrawEraser = false }) {
                                Icon(
                                    activeDrawIcon,
                                    "Draw",
                                    tint = if (!isDrawEraser) ActiveAccent else Color.White
                                )
                            }
                            IconButton(onClick = { showDrawThicknessSheet = true }) {
                                Icon(Icons.Default.LineWeight, "Thickness", tint = Color.White)
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable { showDrawColorSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(Color(state.activeColorArgb), CircleShape)
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                )
                            }
                            IconButton(onClick = { isDrawEraser = !isDrawEraser }) {
                                Icon(
                                    Icons.Default.AutoFixNormal,
                                    "Eraser",
                                    tint = if (isDrawEraser) ActiveAccent else Color.White
                                )
                            }
                            IconButton(onClick = { viewModel.clearDrawingsOnPage(state.currentPage) }) {
                                Icon(Icons.Default.Delete, "Clear page drawings", tint = Color(0xFFEF4444))
                            }
                        }
                    }
                }
            } else if (isMarkupTool) {
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            isMarkupEraser = false
                            viewModel.setTool(AnnotationTool.HIGHLIGHT)
                        }) {
                            Icon(
                                Icons.Default.Highlight,
                                "Highlight",
                                tint = if (!isMarkupEraser && state.activeTool == AnnotationTool.HIGHLIGHT) ActiveAccent else Color.White
                            )
                        }
                        IconButton(onClick = {
                            isMarkupEraser = false
                            viewModel.setTool(AnnotationTool.UNDERLINE)
                        }) {
                            Icon(
                                Icons.Default.FormatUnderlined,
                                "Underline",
                                tint = if (!isMarkupEraser && state.activeTool == AnnotationTool.UNDERLINE) ActiveAccent else Color.White
                            )
                        }
                        IconButton(onClick = {
                            isMarkupEraser = false
                            viewModel.setTool(AnnotationTool.STRIKETHROUGH)
                        }) {
                            Icon(
                                Icons.Default.FormatStrikethrough,
                                "Strikethrough",
                                tint = if (!isMarkupEraser && state.activeTool == AnnotationTool.STRIKETHROUGH) ActiveAccent else Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { showDrawColorSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(Color(state.activeColorArgb), CircleShape)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                        IconButton(onClick = { isMarkupEraser = !isMarkupEraser }) {
                            Icon(
                                Icons.Default.AutoFixNormal,
                                "Erase Markup",
                                tint = if (isMarkupEraser) ActiveAccent else Color.White
                            )
                        }
                    }
                }
            } else if (state.activeTool == AnnotationTool.EDIT_OBJECTS || (showHeaderFooterBar && selectedObject != null)) {
                if (selectedObject != null && isObjectMoveMode) {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (isObjectMultiSelectMode && multiSelectedObjectIds.size > 1) {
                                    "Drag to move (${multiSelectedObjectIds.size} objects)"
                                } else {
                                    "Drag object to move (size locked)"
                                },
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            IconButton(onClick = { isObjectMoveMode = false }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Move", tint = ActiveAccent)
                            }
                        }
                    }
                } else if (selectedObject != null && isObjectMultiSelectMode) {
                    val selectedObjs = state.graphicObjectsByPage.values.flatten()
                        .filter { it.id in multiSelectedObjectIds }
                        .ifEmpty { listOf(selectedObject) }
                    val firstOv = state.overlays
                        .filterIsInstance<PdfOverlay.MoveGraphicObject>()
                        .lastOrNull { it.objectId == selectedObjs.first().id }
                    val isBehind = firstOv?.isBehindText ?: false
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${selectedObjs.size} sel",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { isObjectMoveMode = true }
                                ) {
                                    Text("Move", color = Color.White, fontSize = 12.sp)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { copiedGraphicObjs = selectedObjs }
                                ) {
                                    Text("Copy", color = Color.White, fontSize = 12.sp)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { viewModel.toggleGraphicObjectsOrder(selectedObjs) }
                                ) {
                                    Text(if (isBehind) "Behind ✓" else "Above ✓", color = ActiveAccent, fontSize = 12.sp)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = {
                                        viewModel.deleteGraphicObjects(selectedObjs)
                                        isObjectMultiSelectMode = false
                                        multiSelectedObjectIds = emptySet()
                                    }
                                ) {
                                    Text("Delete", color = Color(0xFFF87171), fontSize = 12.sp)
                                }
                                IconButton(onClick = {
                                    isObjectMultiSelectMode = false
                                    multiSelectedObjectIds = emptySet()
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Select", tint = ActiveAccent)
                                }
                            }
                        }
                    }
                } else if (selectedObject != null) {
                    val objOverlay = state.overlays
                        .filterIsInstance<PdfOverlay.MoveGraphicObject>()
                        .lastOrNull { it.objectId == selectedObject.id }
                    val isBehind = objOverlay?.isBehindText
                        ?: state.textBlocksByPage[selectedObject.pageIndex].orEmpty().any {
                            RectF.intersects(it.rect, selectedObject.rect)
                        }
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                onClick = { isObjectMoveMode = true }
                            ) {
                                Text("Move", color = Color.White, fontSize = 12.sp)
                            }
                            if (!showHeaderFooterBar) {
                                Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                    onClick = { copiedGraphicObjs = listOf(selectedObject) }
                                ) {
                                    Text("Copy", color = Color.White, fontSize = 12.sp)
                                }
                                if (copiedGraphicObjs.isNotEmpty()) {
                                    Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
                                    TextButton(
                                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                        onClick = {
                                            viewModel.pasteGraphicObjects(copiedGraphicObjs, state.currentPage)
                                        }
                                    ) {
                                        Text("Paste", color = ActiveAccent, fontSize = 12.sp)
                                    }
                                }
                            }
                            Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                onClick = {
                                    isObjectMoveMode = false
                                    isObjectMultiSelectMode = true
                                    multiSelectedObjectIds = setOf(selectedObject.id)
                                }
                            ) {
                                Text("Select", color = Color.White, fontSize = 12.sp)
                            }
                            Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                onClick = { viewModel.toggleGraphicObjectOrder(selectedObject) }
                            ) {
                                Text(
                                    if (isBehind) "Behind ✓" else "Above ✓",
                                    color = ActiveAccent,
                                    fontSize = 12.sp
                                )
                            }
                            Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                onClick = {
                                    isObjectMoveMode = false
                                    if (showHeaderFooterBar) {
                                        viewModel.syncHeaderFooterGraphicObjectAcrossPages(selectedObject, selectedObject.rect, isDeleted = true, targetPages = hfTargetPages)
                                    }
                                    viewModel.deleteGraphicObject(selectedObject)
                                }
                            ) {
                                Text("Delete", color = Color(0xFFF87171), fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    Surface(
                        color = BarDarkBg,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Tap any box, line, or picture to edit",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp
                            )
                            if (copiedGraphicObjs.isNotEmpty()) {
                                TextButton(onClick = {
                                    viewModel.pasteGraphicObjects(copiedGraphicObjs, state.currentPage)
                                }) {
                                    Text("Paste", color = ActiveAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (showFillSignSheet) {
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    isSignEraser = false
                                    showFormsDialog = true
                                }
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CheckBox, "Fill", tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (state.formFields.isNotEmpty()) "Fill (${state.formFields.size})" else "Fill",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    isSignEraser = false
                                    showSignatureDialog = true
                                }
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Draw, "Sign", tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("Sign", color = Color.White, fontSize = 12.sp)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = !isSignEraser
                                    isSignEraser = next
                                    if (next) viewModel.loadGraphicObjects(state.currentPage)
                                }
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoFixNormal,
                                "Erase Sign",
                                tint = if (isSignEraser) ActiveAccent else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Eraser",
                                color = if (isSignEraser) ActiveAccent else Color.White,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else if (showHeaderFooterBar) {
                val det = detectedHeaderFooter ?: com.propdf.editor.domain.DetectedHeaderFooter()
                val activeIsFooter = hfActiveZone == "FOOTER"
                Surface(
                    color = BarDarkBg,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    if (showHfMarginBar) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (activeIsFooter) "Footer Margin (${((1f - effectiveFooterTop) * 100).toInt()}%)"
                                    else "Header Margin (${(effectiveHeaderBottom * 100).toInt()}%)",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                IconButton(onClick = { showHfMarginBar = false }) {
                                    Icon(Icons.Default.Check, "Done Margin", tint = ActiveAccent)
                                }
                            }
                            Slider(
                                value = if (activeIsFooter) (1f - effectiveFooterTop) else effectiveHeaderBottom,
                                onValueChange = { v ->
                                    if (activeIsFooter) {
                                        hfFooterMarginOverride = (1f - v).coerceIn(0.74f, 0.95f)
                                    } else {
                                        hfHeaderMarginOverride = v.coerceIn(0.05f, 0.26f)
                                    }
                                },
                                valueRange = 0.05f..0.24f
                            )
                        }
                    } else if (hfActiveZone == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { focusHeaderFooterZone(true) }
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Description, "Header", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Header", color = Color.White, fontSize = 12.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { focusHeaderFooterZone(false) }
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.FormatAlignJustify, "Footer", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Footer", color = Color.White, fontSize = 12.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        hfTargetPages = null
                                        hfActiveZone = "NUMBERS"
                                        viewModel.scanAllPageNumbers { fmt, inHeader, align, _ ->
                                            hfNumFormat = fmt
                                            hfNumInHeader = inHeader
                                            hfNumAlign = align
                                        }
                                    }
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.FormatListNumbered, "Numbers", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Numbers", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    } else if (hfActiveZone == "NUMBERS") {
                        if (isNumMoveMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Drag page number box to move",
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                                IconButton(onClick = { isNumMoveMode = false }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Done Move", tint = ActiveAccent)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showHfNumFormatMenu = true }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.FormatListNumbered, "Format", tint = ActiveAccent, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.height(3.dp))
                                        Text(hfNumFormat.label, color = ActiveAccent, fontSize = 10.sp, maxLines = 1)
                                    }
                                    DropdownMenu(
                                        expanded = showHfNumFormatMenu,
                                        onDismissRequest = { showHfNumFormatMenu = false }
                                    ) {
                                        com.propdf.editor.domain.PageNumberFormat.entries
                                            .filter { it != com.propdf.editor.domain.PageNumberFormat.NONE }
                                            .forEach { fmt ->
                                                DropdownMenuItem(
                                                    text = { Text(fmt.label) },
                                                    onClick = {
                                                        hfNumFormat = fmt
                                                        showHfNumFormatMenu = false
                                                        viewModel.applyLivePageNumbers(fmt, hfNumInHeader, hfNumAlign, hfNumStart, hfTargetPages)
                                                    }
                                                )
                                            }
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showHfNumPositionDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.FormatAlignCenter, "Position", tint = Color.White, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.height(3.dp))
                                    val posText = "${if (hfNumInHeader) "Top" else "Bot"} ${hfNumAlign.name.first()}"
                                    Text(posText, color = Color.White, fontSize = 10.sp, maxLines = 1)
                                }
                                if (state.detectedPageNumberBlocks.isNotEmpty()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { isNumMoveMode = true }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.OpenWith, "Move", tint = Color.White, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.height(3.dp))
                                        Text("Move", color = Color.White, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showHfNumStartDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Edit, "Start #", tint = if (hfNumStart != 1) ActiveAccent else Color.White, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.height(3.dp))
                                    Text("Start #$hfNumStart", color = if (hfNumStart != 1) ActiveAccent else Color.White, fontSize = 10.sp, maxLines = 1)
                                }
                                val customCount = hfTargetPages?.size
                                val pagesLabel = if (customCount == null) "All" else "Pages ($customCount)"
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showHfCustomPagesDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Bookmark, "Pages", tint = if (customCount != null) ActiveAccent else Color.White, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.height(3.dp))
                                    Text(pagesLabel, color = if (customCount != null) ActiveAccent else Color.White, fontSize = 10.sp, maxLines = 1)
                                }
                                if (state.detectedPageNumberBlocks.isNotEmpty()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                viewModel.removePageNumbersOnly(hfTargetPages)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Remove", tint = Color(0xFFEF4444), modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.height(3.dp))
                                        Text("Remove", color = Color(0xFFEF4444), fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    } else {
                        val zoneLabel = if (activeIsFooter) "Footer" else "Header"
                        val hasZoneContent = if (activeIsFooter) det.hasFooter else det.hasHeader
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        pendingHfAddTextZone = hfActiveZone ?: "HEADER"
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.TextFields, "Add text", tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(3.dp))
                                Text("Add text", color = Color.White, fontSize = 11.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        pendingHfAddImageZone = hfActiveZone ?: "HEADER"
                                        imagePicker.launch("image/*")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Image, "Add image", tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(3.dp))
                                Text("Image", color = Color.White, fontSize = 11.sp)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showHfMarginBar = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.LineWeight, "Margin", tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(3.dp))
                                Text("Margin", color = Color.White, fontSize = 11.sp)
                            }
                            val customCount = hfTargetPages?.size
                            val pagesLabel = if (customCount == null) "All pages" else "Pages ($customCount)"
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showHfCustomPagesDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Bookmark, "Custom Pages", tint = if (customCount != null) ActiveAccent else Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(3.dp))
                                Text(pagesLabel, color = if (customCount != null) ActiveAccent else Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (showWatermarkMode) {
                val resolvedPages = remember(watermarkConfig.pageScope, watermarkConfig.customPagesText, state.currentPage, state.pageCount) {
                    resolveWatermarkTargetPages(
                        scope = watermarkConfig.pageScope,
                        customText = watermarkConfig.customPagesText,
                        currentPage = state.currentPage,
                        pageCount = state.pageCount
                    )
                }
                WatermarkBottomPanel(
                    config = watermarkConfig,
                    detectedWatermark = state.detectedWatermark,
                    isDetecting = state.isDetectingWatermark,
                    isAddingOrEditing = watermarkAddingOrEditing,
                    isMoveMode = isWatermarkMoveMode,
                    activeSubPanel = watermarkSubPanel,
                    pageCount = state.pageCount,
                    currentPage = state.currentPage,
                    resolvedPageCount = resolvedPages?.size ?: state.pageCount,
                    onStartAddOrEdit = {
                        watermarkAddingOrEditing = true
                        watermarkSubPanel = "TEXT"
                    },
                    onToggleMove = {
                        watermarkAddingOrEditing = true
                        isWatermarkMoveMode = !isWatermarkMoveMode
                        if (isWatermarkMoveMode) watermarkSubPanel = null
                    },
                    onToggleSubPanel = { panel ->
                        watermarkAddingOrEditing = true
                        watermarkSubPanel = if (watermarkSubPanel == panel) null else panel
                        if (watermarkSubPanel != null) isWatermarkMoveMode = false
                    },
                    onConfigChange = {
                        watermarkAddingOrEditing = true
                        watermarkConfig = it
                    },
                    onPickImage = { watermarkImageLauncher.launch("image/*") },
                    onRemove = { targetPages ->
                        viewModel.stageWatermarkOverlay(watermarkConfig.copy(targetPages = targetPages), isDeleted = true)
                        showWatermarkMode = false
                        watermarkAddingOrEditing = false
                        watermarkInlineEditing = false
                        isWatermarkMoveMode = false
                        watermarkSubPanel = null
                    },
                    onCancel = {
                        showWatermarkMode = false
                        watermarkInlineEditing = false
                        isWatermarkMoveMode = false
                        watermarkSubPanel = null
                    },
                    onApply = {
                        viewModel.stageWatermarkOverlay(watermarkConfig.copy(targetPages = resolvedPages))
                        showWatermarkMode = false
                        watermarkAddingOrEditing = false
                        watermarkInlineEditing = false
                        isWatermarkMoveMode = false
                        watermarkSubPanel = null
                    }
                )
            } else if (showLinkMode) {
                val baseLinks = state.linksByPage[state.currentPage].orEmpty()
                val linkOvMap = state.overlays
                    .filterIsInstance<PdfOverlay.LinkOverlay>()
                    .filter { it.pageIndex == state.currentPage }
                    .associateBy { it.id }
                val pageLinks = remember(baseLinks, linkOvMap) {
                    buildList {
                        baseLinks.forEach { base ->
                            val ov = linkOvMap[base.id]
                            if (ov == null) add(base)
                            else if (!ov.isDeleted) add(ov.link)
                        }
                        linkOvMap.values
                            .filter { !it.isDeleted && baseLinks.none { b -> b.id == it.id } }
                            .forEach { add(it.link) }
                    }
                }
                val resolvedLinkPages = remember(linkDraft.pageScope, linkDraft.customPagesText, state.currentPage, state.pageCount) {
                    resolveWatermarkTargetPages(
                        scope = linkDraft.pageScope,
                        customText = linkDraft.customPagesText,
                        currentPage = state.currentPage,
                        pageCount = state.pageCount
                    )
                }
                LinkBottomPanel(
                    draft = linkDraft,
                    pageLinks = pageLinks,
                    isLoading = state.isLoadingLinks,
                    isAddingOrEditing = linkAddingOrEditing,
                    isMoveMode = isLinkMoveMode,
                    activeSubPanel = linkSubPanel,
                    pageCount = state.pageCount,
                    currentPage = state.currentPage,
                    resolvedPageCount = resolvedLinkPages?.size ?: state.pageCount,
                    onStartAdd = {
                        linkDraft = LinkDraftConfig(targetPage = state.currentPage)
                        linkAddingOrEditing = true
                        linkSubPanel = null
                        showLinkTargetDialog = true
                    },
                    onEditTarget = { showLinkTargetDialog = true },
                    onToggleMove = {
                        isLinkMoveMode = !isLinkMoveMode
                        if (isLinkMoveMode) linkSubPanel = null
                    },
                    onToggleSubPanel = { panel ->
                        linkSubPanel = if (linkSubPanel == panel) null else panel
                        if (linkSubPanel != null) isLinkMoveMode = false
                    },
                    onDraftChange = { linkDraft = it },
                    onRemoveSelected = { targetPages ->
                        val existing = pageLinks.firstOrNull { it.id == linkDraft.editingLinkId }
                        val rmDraft = if (existing != null) {
                            linkDraft.copy(editingLinkId = existing.id, originalRect = existing.rect)
                        } else linkDraft
                        viewModel.stageLinkOverlay(rmDraft, state.currentPage, targetPages, isDeleted = true)
                        linkAddingOrEditing = false
                        linkSubPanel = null
                    },
                    onCancel = {
                        showLinkMode = false
                        linkAddingOrEditing = false
                        linkSubPanel = null
                    },
                    onApply = {
                        viewModel.stageLinkOverlay(linkDraft, state.currentPage, resolvedLinkPages)
                        showLinkMode = false
                        linkAddingOrEditing = false
                        linkSubPanel = null
                    }
                )
            } else if (state.activeTool == AnnotationTool.REDACT) {
                val stagedCount = state.overlays.count { it is PdfOverlay.BoxAnnotation && it.type == AnnotationTool.REDACT }
                RedactBottomPanel(
                    stagedCount = stagedCount,
                    sensitiveMatches = state.sensitiveMatches,
                    onDetect = { viewModel.scanSensitiveInfo() },
                    onStageMatch = { viewModel.stageSensitiveRedaction(it) },
                    onStageAll = { viewModel.stageAllSensitiveRedactions() },
                    onJumpToMatch = { m -> scope.launch { listState.animateScrollToItem(m.pageIndex) } },
                    onUndo = { viewModel.undo() },
                    onApplyPermanent = { showConfirmRedactDialog = true }
                )
            } else {
                AdobeStyleBottomBar(
                    activeTool = state.activeTool,
                    onEditPdf = { showEditSheet = true },
                    onHighlight = {
                        isMarkupEraser = false
                        viewModel.setTool(AnnotationTool.HIGHLIGHT)
                    },
                    onDraw = {
                        viewModel.setTool(
                            if (state.activeTool == AnnotationTool.INK) AnnotationTool.NONE
                            else AnnotationTool.INK
                        )
                    },
                    onComment = {
                        viewModel.setTool(
                            if (state.activeTool == AnnotationTool.STICKY_NOTE) AnnotationTool.NONE
                            else AnnotationTool.STICKY_NOTE
                        )
                    },
                    onFillSign = { showFillSignSheet = true },
                    onExportPdf = { showExportSheet = true },
                    onMoreTools = { showMoreToolsSheet = true }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(CanvasDarkBg)
        ) {
            if (state.isBusy && state.busyMessage == null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = ActiveAccent
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = state.busyMessage != null,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.92f),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BarDarkBg,
                        tonalElevation = 12.dp
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = ActiveAccent,
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = state.busyMessage ?: "Applying changes...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            val isPageScrollLocked = state.activeTool != AnnotationTool.NONE ||
                selectedImageOverlay != null ||
                isInlineEditing ||
                (showWatermarkMode && isWatermarkMoveMode) ||
                (showLinkMode && isLinkMoveMode)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(isPageScrollLocked) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.count { it.pressed }
                                if (pressed == 0) break
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (pressed >= 2) {
                                    val newScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                    zoomScale = newScale
                                    panOffset = clampPan(panOffset + pan, newScale)
                                    event.changes.forEach { it.consume() }
                                } else if (zoomScale > 1.01f && !isPageScrollLocked) {
                                    if (pan != Offset.Zero) {
                                        panOffset = clampPan(panOffset + pan, zoomScale)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                    .let { mod ->
                        if (state.activeTool == AnnotationTool.NONE) {
                            mod.pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.2f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        } else {
                                            zoomScale = 2.5f
                                        }
                                    }
                                )
                            }
                        } else mod
                    }
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            ) {
                when (state.viewMode) {
                    PdfViewMode.CONTINUOUS -> {
                        LaunchedEffect(listState) {
                            snapshotFlow {
                                val layoutInfo = listState.layoutInfo
                                val vpStart = layoutInfo.viewportStartOffset
                                val vpEnd = layoutInfo.viewportEndOffset
                                layoutInfo.visibleItemsInfo.maxByOrNull { item ->
                                    val visibleTop = maxOf(item.offset, vpStart)
                                    val visibleBottom = minOf(item.offset + item.size, vpEnd)
                                    (visibleBottom - visibleTop).coerceAtLeast(0)
                                }?.index
                            }.collect { bestIndex ->
                                if (bestIndex != null) {
                                    viewModel.setCurrentPage(bestIndex)
                                }
                            }
                        }

                        LazyColumn(
                            state = listState,
                            userScrollEnabled = (zoomScale <= 1.01f && !isPageScrollLocked),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        items(state.pageCount) { pageIdx ->
                            LaunchedEffect(pageIdx, state.reloadVersion) {
                                viewModel.requestPageBitmap(pageIdx)
                            }
                            LaunchedEffect(pageIdx, state.activeTool, showHeaderFooterBar, state.reloadVersion) {
                                if (state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT) {
                                    viewModel.loadTextBlocks(pageIdx)
                                } else if (state.activeTool == AnnotationTool.EDIT_OBJECTS || showHeaderFooterBar) {
                                    viewModel.loadGraphicObjects(pageIdx)
                                    viewModel.loadTextBlocks(pageIdx)
                                } else if (state.activeTool == AnnotationTool.EDIT_TABLES) {
                                    viewModel.loadTextBlocks(pageIdx)
                                } else if (state.activeTool in listOf(
                                        AnnotationTool.INK,
                                        AnnotationTool.HIGHLIGHT,
                                        AnnotationTool.UNDERLINE,
                                        AnnotationTool.STRIKETHROUGH,
                                        AnnotationTool.RECTANGLE,
                                        AnnotationTool.CIRCLE,
                                        AnnotationTool.ARROW,
                                        AnnotationTool.STICKY_NOTE
                                    )
                                ) {
                                    viewModel.loadPageAnnotations(pageIdx)
                                }
                            }
                            PdfPageCanvasItem(
                                pageIndex = pageIdx,
                                bitmap = state.pageBitmaps[pageIdx],
                                nightMode = state.nightMode,
                                zoomScale = zoomScale,
                                activeTool = state.activeTool,
                                activeColorArgb = state.activeColorArgb,
                                overlays = state.overlays.filter {
                                    it.pageIndex == pageIdx ||
                                        (it is PdfOverlay.WatermarkOverlay && (it.config.targetPages == null || it.config.targetPages.contains(pageIdx)))
                                },
                                textBlocks = state.textBlocksByPage[pageIdx].orEmpty(),
                                selectedBlockId = state.selectedBlockId,
                                multiSelectedBlockIds = multiSelectedBlockIds,
                                graphicObjects = state.graphicObjectsByPage[pageIdx].orEmpty(),
                                selectedObjectId = state.selectedObjectId,
                                multiSelectedObjectIds = multiSelectedObjectIds,
                                isInlineEditing = isInlineEditing,
                                isMoveMode = isMoveMode,
                                isObjectMoveMode = isObjectMoveMode,
                                isImageMoveMode = isImageMoveMode,
                                detectedTables = if (state.activeTool == AnnotationTool.EDIT_TABLES) viewModel.detectTablesOnPage(pageIdx) else emptyList(),
                                movingTableId = movingTable?.takeIf { it.pageIndex == pageIdx }?.id,
                                selectedImageOverlayId = state.selectedImageOverlayId,
                                isTapPlacementActive = pendingImagePath != null || pendingTableInsert != null || pendingStampInsert != null || pendingHfAddTextZone != null,
                                onTapTable = { tbl -> editingTable = tbl },
                                onMoveOrResizeTable = { tbl, newRect ->
                                    viewModel.moveOrResizeTable(tbl, newRect)
                                    movingTable = tbl.copy(rect = newRect)
                                },
                                onSelectImageOverlay = { viewModel.selectImageOverlay(it) },
                                onMoveOrResizeImageOverlay = { id, newRect, push ->
                                    viewModel.moveOrResizeImageOverlay(id, newRect, push)
                                },
                                isHeaderFooterMode = showHeaderFooterBar,
                                isHfPageIncluded = !showHeaderFooterBar || hfTargetPages == null || hfTargetPages!!.contains(pageIdx),
                                hfActiveZone = hfActiveZone,
                                detectedPageNumberRect = if (showHeaderFooterBar && hfActiveZone == "NUMBERS") state.detectedPageNumberBlocks[pageIdx]?.rect else null,
                                isNumMoveMode = isNumMoveMode,
                                onMovePageNumberRect = { newRect ->
                                    hfNumInHeader = newRect.centerY() <= 0.5f
                                    hfNumAlign = when {
                                        newRect.centerX() < 0.34f -> com.propdf.editor.domain.HFAlign.LEFT
                                        newRect.centerX() > 0.66f -> com.propdf.editor.domain.HFAlign.RIGHT
                                        else -> com.propdf.editor.domain.HFAlign.CENTER
                                    }
                                    viewModel.moveLivePageNumbersRect(newRect, hfNumFormat, hfNumStart, hfTargetPages)
                                },
                                headerBottomNorm = effectiveHeaderBottom,
                                footerTopNorm = effectiveFooterTop,
                                onTapHeaderFooterZone = { isHeader ->
                                    focusHeaderFooterZone(isHeader)
                                },
                                watermarkPreviewConfig = if (showWatermarkMode && watermarkAddingOrEditing) watermarkConfig else null,
                                isWatermarkPageIncluded = !showWatermarkMode || resolveWatermarkTargetPages(
                                    watermarkConfig.pageScope,
                                    watermarkConfig.customPagesText,
                                    state.currentPage,
                                    state.pageCount
                                )?.contains(pageIdx) != false,
                                isWatermarkMoveMode = showWatermarkMode && isWatermarkMoveMode,
                                watermarkInlineEditing = showWatermarkMode && watermarkInlineEditing && pageIdx == state.currentPage,
                                onWatermarkDrag = { nx, ny ->
                                    watermarkConfig = watermarkConfig.copy(
                                        xNorm = nx.coerceIn(0.04f, 0.96f),
                                        yNorm = ny.coerceIn(0.04f, 0.96f),
                                        positionPreset = WatermarkPositionPreset.CUSTOM
                                    )
                                },
                                onWatermarkRotate = { deg ->
                                    watermarkConfig = watermarkConfig.copy(rotationDegrees = deg.coerceIn(-180f, 180f))
                                },
                                onWatermarkScale = { factor ->
                                    watermarkConfig = if (watermarkConfig.imageUri != null) {
                                        watermarkConfig.copy(imageScale = (watermarkConfig.imageScale * factor).coerceIn(0.08f, 0.9f))
                                    } else {
                                        watermarkConfig.copy(fontSize = (watermarkConfig.fontSize * factor).coerceIn(12f, 144f))
                                    }
                                },
                                onWatermarkInlineTap = {
                                    watermarkInlineEditing = !watermarkInlineEditing
                                },
                                onWatermarkInlineTextChange = { txt ->
                                    watermarkConfig = watermarkConfig.copy(text = txt)
                                },
                                pageLinks = state.linksByPage[pageIdx].orEmpty(),
                                isLinkMode = showLinkMode,
                                activeLinkDraft = if (showLinkMode && linkAddingOrEditing && pageIdx == state.currentPage) linkDraft else null,
                                onSelectExistingLink = { lnk ->
                                    linkDraft = LinkDraftConfig(
                                        editingLinkId = lnk.id,
                                        originalRect = RectF(lnk.rect),
                                        rect = RectF(lnk.rect),
                                        targetType = lnk.targetType,
                                        url = lnk.url.ifBlank { "https://" },
                                        targetPage = lnk.targetPage,
                                        labelText = lnk.labelText,
                                        style = lnk.style,
                                        colorArgb = lnk.colorArgb
                                    )
                                    linkAddingOrEditing = true
                                    linkSubPanel = null
                                },
                                onLinkRectChange = { newRect ->
                                    linkDraft = linkDraft.copy(rect = newRect)
                                },
                                onTapLink = { lnk ->
                                    if (lnk.targetType == PdfLinkTargetType.URL && lnk.url.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lnk.url)))
                                        }
                                    } else if (lnk.targetType == PdfLinkTargetType.PAGE && lnk.targetPage in 0 until state.pageCount) {
                                        scope.launch { listState.animateScrollToItem(lnk.targetPage) }
                                    }
                                },
                                drawStrokeWidthNorm = drawThicknessNorm,
                                isDrawEraser = isDrawEraser || (isMarkupTool && isMarkupEraser) || (state.activeTool == AnnotationTool.STICKY_NOTE && isNoteEraser) || (showFillSignSheet && isSignEraser),
                                drawMode = drawMode,
                                onEraseAt = { x, y ->
                                    when {
                                        showFillSignSheet && isSignEraser -> viewModel.eraseSignatureAt(pageIdx, x, y)
                                        isMarkupTool -> viewModel.eraseMarkupsAt(pageIdx, x, y)
                                        state.activeTool == AnnotationTool.STICKY_NOTE -> viewModel.eraseNotesAt(pageIdx, x, y)
                                        else -> viewModel.eraseDrawingsAt(pageIdx, x, y)
                                    }
                                },
                                onTapNoteOverlay = { note -> editingNoteOverlay = note },
                                onAddOverlay = { viewModel.addOverlay(it) },
                                onTapText = { xNorm, yNorm ->
                                    handlePageTapPlacement(pageIdx, xNorm, yNorm)
                                },
                                onSelectTextBlock = { block ->
                                    if (isMoveMode && isMultiSelectMode) {
                                        // Keep multi-selection intact while moving
                                    } else if (isMultiSelectMode && block != null) {
                                        isInlineEditing = false
                                        val cur = multiSelectedBlockIds.ifEmpty {
                                            listOfNotNull(state.selectedBlockId).toSet()
                                        }
                                        multiSelectedBlockIds = if (block.id in cur && cur.size > 1) {
                                            cur - block.id
                                        } else {
                                            cur + block.id
                                        }
                                        if (state.selectedBlockId == null) {
                                            viewModel.selectTextBlock(block.id)
                                        }
                                    } else {
                                        if (block?.id != state.selectedBlockId) {
                                            isMoveMode = false
                                            showInlineFormatTray = false
                                            inlineTextSelection = TextRange.Zero
                                            hasPointerPlaced = false
                                            if (isInlineEditing && state.selectedBlockId != null) {
                                                val prevBlock = state.textBlocksByPage[pageIdx]
                                                    ?.firstOrNull { it.id == state.selectedBlockId }
                                                viewModel.restoreUneditedPageBitmap(pageIdx, prevBlock)
                                            }
                                            isInlineEditing = false
                                        }
                                        if (block == null) {
                                            isMultiSelectMode = false
                                            multiSelectedBlockIds = emptySet()
                                        }
                                        viewModel.selectTextBlock(block?.id)
                                    }
                                },
                                onSelectGraphicObject = { obj ->
                                    if (isObjectMoveMode && isObjectMultiSelectMode) {
                                        // Keep multi-selection intact while moving
                                    } else if (isObjectMultiSelectMode && obj != null) {
                                        val cur = multiSelectedObjectIds.ifEmpty {
                                            listOfNotNull(state.selectedObjectId).toSet()
                                        }
                                        multiSelectedObjectIds = if (obj.id in cur && cur.size > 1) {
                                            cur - obj.id
                                        } else {
                                            cur + obj.id
                                        }
                                        if (state.selectedObjectId == null) {
                                            viewModel.selectGraphicObject(obj.id)
                                        }
                                    } else {
                                        if (obj == null || obj.id != state.selectedObjectId) {
                                            isObjectMoveMode = false
                                        }
                                        if (obj == null) {
                                            isObjectMultiSelectMode = false
                                            multiSelectedObjectIds = emptySet()
                                        }
                                        viewModel.selectGraphicObject(obj?.id)
                                    }
                                },
                                onMoveOrResizeObject = { obj, newRect, pushUndo ->
                                    viewModel.upsertGraphicObjectMove(obj, newRect, pushUndo)
                                    if (showHeaderFooterBar && pushUndo) {
                                        viewModel.syncHeaderFooterGraphicObjectAcrossPages(obj, newRect, isDeleted = false, targetPages = hfTargetPages)
                                    }
                                },
                                onDoubleTapTextBlock = { block, xNorm, yNorm ->
                                    showInlineFormatTray = false
                                    pendingDoubleTapPosNorm = xNorm to yNorm
                                    viewModel.selectTextBlock(block.id)
                                    viewModel.prepareInlineEdit(block)
                                    isInlineEditing = true
                                },
                                pendingDoubleTapPosNorm = pendingDoubleTapPosNorm,
                                onConsumeDoubleTapPos = { pendingDoubleTapPosNorm = null },
                                onInlineTextChange = { block, newText ->
                                    handleInlineTextChange(block, newText)
                                },
                                onInlineSelectionChange = { sel ->
                                    inlineTextSelection = sel
                                    hasPointerPlaced = true
                                },
                                onMoveOrResizeBlock = { block, newRect, pushUndo ->
                                    handleMoveOrResizeBlock(block, newRect, pushUndo)
                                },
                                onDrawNote = { rect ->
                                    pendingNoteTap = pageIdx to rect
                                }
                            )
                        }
                    }
                }

                PdfViewMode.SINGLE_PAGE -> {
                    val pagerState = rememberPagerState(
                        initialPage = state.currentPage.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)),
                        pageCount = { state.pageCount.coerceAtLeast(1) }
                    )
                    LaunchedEffect(pagerState.currentPage) {
                        viewModel.setCurrentPage(pagerState.currentPage)
                    }
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = (zoomScale <= 1.01f && !isPageScrollLocked),
                        modifier = Modifier.fillMaxSize()
                    ) { pageIdx ->
                        LaunchedEffect(pageIdx, state.reloadVersion) {
                            viewModel.requestPageBitmap(pageIdx)
                        }
                        LaunchedEffect(pageIdx, state.activeTool, showHeaderFooterBar, state.reloadVersion) {
                            if (state.activeTool == AnnotationTool.EDIT_EXISTING_TEXT) {
                                viewModel.loadTextBlocks(pageIdx)
                            } else if (state.activeTool == AnnotationTool.EDIT_OBJECTS || showHeaderFooterBar) {
                                viewModel.loadGraphicObjects(pageIdx)
                                viewModel.loadTextBlocks(pageIdx)
                            } else if (state.activeTool == AnnotationTool.EDIT_TABLES) {
                                viewModel.loadTextBlocks(pageIdx)
                            } else if (state.activeTool in listOf(
                                    AnnotationTool.INK,
                                    AnnotationTool.HIGHLIGHT,
                                    AnnotationTool.UNDERLINE,
                                    AnnotationTool.STRIKETHROUGH,
                                    AnnotationTool.RECTANGLE,
                                    AnnotationTool.CIRCLE,
                                    AnnotationTool.ARROW,
                                    AnnotationTool.STICKY_NOTE
                                )
                            ) {
                                viewModel.loadPageAnnotations(pageIdx)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfPageCanvasItem(
                                pageIndex = pageIdx,
                                bitmap = state.pageBitmaps[pageIdx],
                                nightMode = state.nightMode,
                                zoomScale = zoomScale,
                                activeTool = state.activeTool,
                                activeColorArgb = state.activeColorArgb,
                                overlays = state.overlays.filter {
                                    it.pageIndex == pageIdx ||
                                        (it is PdfOverlay.WatermarkOverlay && (it.config.targetPages == null || it.config.targetPages.contains(pageIdx)))
                                },
                                textBlocks = state.textBlocksByPage[pageIdx].orEmpty(),
                                selectedBlockId = state.selectedBlockId,
                                multiSelectedBlockIds = multiSelectedBlockIds,
                                graphicObjects = state.graphicObjectsByPage[pageIdx].orEmpty(),
                                selectedObjectId = state.selectedObjectId,
                                multiSelectedObjectIds = multiSelectedObjectIds,
                                isInlineEditing = isInlineEditing,
                                isMoveMode = isMoveMode,
                                isObjectMoveMode = isObjectMoveMode,
                                isImageMoveMode = isImageMoveMode,
                                detectedTables = if (state.activeTool == AnnotationTool.EDIT_TABLES) viewModel.detectTablesOnPage(pageIdx) else emptyList(),
                                movingTableId = movingTable?.takeIf { it.pageIndex == pageIdx }?.id,
                                selectedImageOverlayId = state.selectedImageOverlayId,
                                isTapPlacementActive = pendingImagePath != null || pendingTableInsert != null || pendingStampInsert != null || pendingHfAddTextZone != null,
                                onTapTable = { tbl -> editingTable = tbl },
                                onMoveOrResizeTable = { tbl, newRect ->
                                    viewModel.moveOrResizeTable(tbl, newRect)
                                    movingTable = tbl.copy(rect = newRect)
                                },
                                onSelectImageOverlay = { viewModel.selectImageOverlay(it) },
                                onMoveOrResizeImageOverlay = { id, newRect, push ->
                                    viewModel.moveOrResizeImageOverlay(id, newRect, push)
                                },
                                isHeaderFooterMode = showHeaderFooterBar,
                                isHfPageIncluded = !showHeaderFooterBar || hfTargetPages == null || hfTargetPages!!.contains(pageIdx),
                                hfActiveZone = hfActiveZone,
                                detectedPageNumberRect = if (showHeaderFooterBar && hfActiveZone == "NUMBERS") state.detectedPageNumberBlocks[pageIdx]?.rect else null,
                                isNumMoveMode = isNumMoveMode,
                                onMovePageNumberRect = { newRect ->
                                    hfNumInHeader = newRect.centerY() <= 0.5f
                                    hfNumAlign = when {
                                        newRect.centerX() < 0.34f -> com.propdf.editor.domain.HFAlign.LEFT
                                        newRect.centerX() > 0.66f -> com.propdf.editor.domain.HFAlign.RIGHT
                                        else -> com.propdf.editor.domain.HFAlign.CENTER
                                    }
                                    viewModel.moveLivePageNumbersRect(newRect, hfNumFormat, hfNumStart, hfTargetPages)
                                },
                                headerBottomNorm = effectiveHeaderBottom,
                                footerTopNorm = effectiveFooterTop,
                                onTapHeaderFooterZone = { isHeader ->
                                    focusHeaderFooterZone(isHeader)
                                },
                                watermarkPreviewConfig = if (showWatermarkMode && watermarkAddingOrEditing) watermarkConfig else null,
                                isWatermarkPageIncluded = !showWatermarkMode || resolveWatermarkTargetPages(
                                    watermarkConfig.pageScope,
                                    watermarkConfig.customPagesText,
                                    state.currentPage,
                                    state.pageCount
                                )?.contains(pageIdx) != false,
                                isWatermarkMoveMode = showWatermarkMode && isWatermarkMoveMode,
                                watermarkInlineEditing = showWatermarkMode && watermarkInlineEditing && pageIdx == state.currentPage,
                                onWatermarkDrag = { nx, ny ->
                                    watermarkConfig = watermarkConfig.copy(
                                        xNorm = nx.coerceIn(0.04f, 0.96f),
                                        yNorm = ny.coerceIn(0.04f, 0.96f),
                                        positionPreset = WatermarkPositionPreset.CUSTOM
                                    )
                                },
                                onWatermarkRotate = { deg ->
                                    watermarkConfig = watermarkConfig.copy(rotationDegrees = deg.coerceIn(-180f, 180f))
                                },
                                onWatermarkScale = { factor ->
                                    watermarkConfig = if (watermarkConfig.imageUri != null) {
                                        watermarkConfig.copy(imageScale = (watermarkConfig.imageScale * factor).coerceIn(0.08f, 0.9f))
                                    } else {
                                        watermarkConfig.copy(fontSize = (watermarkConfig.fontSize * factor).coerceIn(12f, 144f))
                                    }
                                },
                                onWatermarkInlineTap = {
                                    watermarkInlineEditing = !watermarkInlineEditing
                                },
                                onWatermarkInlineTextChange = { txt ->
                                    watermarkConfig = watermarkConfig.copy(text = txt)
                                },
                                pageLinks = state.linksByPage[pageIdx].orEmpty(),
                                isLinkMode = showLinkMode,
                                activeLinkDraft = if (showLinkMode && linkAddingOrEditing && pageIdx == state.currentPage) linkDraft else null,
                                onSelectExistingLink = { lnk ->
                                    linkDraft = LinkDraftConfig(
                                        editingLinkId = lnk.id,
                                        originalRect = RectF(lnk.rect),
                                        rect = RectF(lnk.rect),
                                        targetType = lnk.targetType,
                                        url = lnk.url.ifBlank { "https://" },
                                        targetPage = lnk.targetPage,
                                        labelText = lnk.labelText,
                                        style = lnk.style,
                                        colorArgb = lnk.colorArgb
                                    )
                                    linkAddingOrEditing = true
                                    linkSubPanel = null
                                },
                                onLinkRectChange = { newRect ->
                                    linkDraft = linkDraft.copy(rect = newRect)
                                },
                                onTapLink = { lnk ->
                                    if (lnk.targetType == PdfLinkTargetType.URL && lnk.url.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lnk.url)))
                                        }
                                    } else if (lnk.targetType == PdfLinkTargetType.PAGE && lnk.targetPage in 0 until state.pageCount) {
                                        scope.launch { listState.animateScrollToItem(lnk.targetPage) }
                                    }
                                },
                                drawStrokeWidthNorm = drawThicknessNorm,
                                isDrawEraser = isDrawEraser || (isMarkupTool && isMarkupEraser) || (state.activeTool == AnnotationTool.STICKY_NOTE && isNoteEraser) || (showFillSignSheet && isSignEraser),
                                drawMode = drawMode,
                                onEraseAt = { x, y ->
                                    when {
                                        showFillSignSheet && isSignEraser -> viewModel.eraseSignatureAt(pageIdx, x, y)
                                        isMarkupTool -> viewModel.eraseMarkupsAt(pageIdx, x, y)
                                        state.activeTool == AnnotationTool.STICKY_NOTE -> viewModel.eraseNotesAt(pageIdx, x, y)
                                        else -> viewModel.eraseDrawingsAt(pageIdx, x, y)
                                    }
                                },
                                onTapNoteOverlay = { note -> editingNoteOverlay = note },
                                onAddOverlay = { viewModel.addOverlay(it) },
                                onTapText = { xNorm, yNorm ->
                                    handlePageTapPlacement(pageIdx, xNorm, yNorm)
                                },
                                onSelectTextBlock = { block ->
                                    if (isMoveMode && isMultiSelectMode) {
                                        // Keep multi-selection intact while moving
                                    } else if (isMultiSelectMode && block != null) {
                                        isInlineEditing = false
                                        val cur = multiSelectedBlockIds.ifEmpty {
                                            listOfNotNull(state.selectedBlockId).toSet()
                                        }
                                        multiSelectedBlockIds = if (block.id in cur && cur.size > 1) {
                                            cur - block.id
                                        } else {
                                            cur + block.id
                                        }
                                        if (state.selectedBlockId == null) {
                                            viewModel.selectTextBlock(block.id)
                                        }
                                    } else {
                                        if (block?.id != state.selectedBlockId) {
                                            isMoveMode = false
                                            showInlineFormatTray = false
                                            inlineTextSelection = TextRange.Zero
                                            hasPointerPlaced = false
                                            if (isInlineEditing && state.selectedBlockId != null) {
                                                val prevBlock = state.textBlocksByPage[pageIdx]
                                                    ?.firstOrNull { it.id == state.selectedBlockId }
                                                viewModel.restoreUneditedPageBitmap(pageIdx, prevBlock)
                                            }
                                            isInlineEditing = false
                                        }
                                        if (block == null) {
                                            isMultiSelectMode = false
                                            multiSelectedBlockIds = emptySet()
                                        }
                                        viewModel.selectTextBlock(block?.id)
                                    }
                                },
                                onDoubleTapTextBlock = { block, xNorm, yNorm ->
                                    showInlineFormatTray = false
                                    pendingDoubleTapPosNorm = xNorm to yNorm
                                    viewModel.selectTextBlock(block.id)
                                    viewModel.prepareInlineEdit(block)
                                    isInlineEditing = true
                                },
                                pendingDoubleTapPosNorm = pendingDoubleTapPosNorm,
                                onConsumeDoubleTapPos = { pendingDoubleTapPosNorm = null },
                                onInlineTextChange = { block, newText ->
                                    handleInlineTextChange(block, newText)
                                },
                                onInlineSelectionChange = { sel ->
                                    inlineTextSelection = sel
                                    hasPointerPlaced = true
                                },
                                onMoveOrResizeBlock = { block, newRect, pushUndo ->
                                    handleMoveOrResizeBlock(block, newRect, pushUndo)
                                },
                                onDrawNote = { rect ->
                                    pendingNoteTap = pageIdx to rect
                                },
                                onSelectGraphicObject = { obj ->
                                    if (isObjectMoveMode && isObjectMultiSelectMode) {
                                        // Keep multi-selection intact while moving
                                    } else if (isObjectMultiSelectMode && obj != null) {
                                        val cur = multiSelectedObjectIds.ifEmpty {
                                            listOfNotNull(state.selectedObjectId).toSet()
                                        }
                                        multiSelectedObjectIds = if (obj.id in cur && cur.size > 1) {
                                            cur - obj.id
                                        } else {
                                            cur + obj.id
                                        }
                                        if (state.selectedObjectId == null) {
                                            viewModel.selectGraphicObject(obj.id)
                                        }
                                    } else {
                                        if (obj == null || obj.id != state.selectedObjectId) {
                                            isObjectMoveMode = false
                                        }
                                        if (obj == null) {
                                            isObjectMultiSelectMode = false
                                            multiSelectedObjectIds = emptySet()
                                        }
                                        viewModel.selectGraphicObject(obj?.id)
                                    }
                                },
                                onMoveOrResizeObject = { obj, newRect, pushUndo ->
                                    viewModel.upsertGraphicObjectMove(obj, newRect, pushUndo)
                                    if (showHeaderFooterBar && pushUndo) {
                                        viewModel.syncHeaderFooterGraphicObjectAcrossPages(obj, newRect, isDeleted = false, targetPages = hfTargetPages)
                                    }
                                }
                            )
                        }
                    }
                }

                PdfViewMode.READING_MODE -> {
                    val bgColor = if (state.nightMode) Color(0xFF141820) else Color(0xFFFAF8F5)
                    val txtColor = if (state.nightMode) Color(0xFFE5E7EB) else Color(0xFF1F2937)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bgColor)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Page ${state.currentPage + 1} — Reading Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = ActiveAccent
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = state.readingModeText,
                            color = txtColor,
                            fontSize = 16.sp,
                            lineHeight = 26.sp
                        )
                    }
                }
            }
            }

            // Zoom reset pill (shown when zoomed in)
            if (zoomScale > 1.05f) {
                Surface(
                    color = PillDarkBg.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 14.dp, top = 12.dp)
                        .clickable {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        }
                ) {
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", zoomScale)}x  Reset",
                        color = ActiveAccent,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Floating page counter pill (bottom-left)
            if (state.pageCount > 0) {
                Surface(
                    color = PillDarkBg.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 14.dp)
                        .clickable { showJumpPageDialog = true }
                ) {
                    Text(
                        text = "${state.currentPage + 1} / ${state.pageCount}",
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            // Active tool indicator pill when drawing/annotating (hidden when a text box is selected)
            if (state.activeTool != AnnotationTool.NONE && selectedBlock == null) {
                Surface(
                    color = PillDarkBg.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 14.dp)
                        .clickable { viewModel.setTool(AnnotationTool.NONE) }
                ) {
                    Text(
                        text = "${state.activeTool.name.replace('_', ' ')} (tap to exit)",
                        color = ActiveAccent,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }

    // Three-Dot Rich Bottom Sheet (with View Settings sub-sheet)
    if (showThreeDotSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThreeDotSheet = false },
            containerColor = BarDarkBg,
            contentColor = Color.White
        ) {
            if (showViewSettingsInSheet) {
                Column(modifier = Modifier.padding(bottom = 24.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showViewSettingsInSheet = false }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "View settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ViewSettingRow(
                        label = "Continuous",
                        icon = Icons.Default.ViewAgenda,
                        selected = state.viewMode == PdfViewMode.CONTINUOUS,
                        onClick = { viewModel.setViewMode(PdfViewMode.CONTINUOUS) }
                    )
                    ViewSettingRow(
                        label = "Single page",
                        icon = Icons.Default.ViewDay,
                        selected = state.viewMode == PdfViewMode.SINGLE_PAGE,
                        onClick = { viewModel.setViewMode(PdfViewMode.SINGLE_PAGE) }
                    )
                    ViewSettingRow(
                        label = "Reading Mode",
                        icon = Icons.Default.Description,
                        selected = state.viewMode == PdfViewMode.READING_MODE,
                        onClick = { viewModel.setViewMode(PdfViewMode.READING_MODE) }
                    )
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleNightMode() }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(16.dp))
                        Text("Night Mode", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(
                            checked = state.nightMode,
                            onCheckedChange = { viewModel.toggleNightMode() }
                        )
                    }
                }
            } else {
                val sizeKb = (state.fileSizeBytes / 1024).coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    // Header with document title, info, and Star button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.fileName.ifBlank { "Document" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "PDF • ${state.pageCount} pages • ${sizeKb} KB",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                        IconButton(onClick = { viewModel.toggleStar() }) {
                            Icon(
                                imageVector = if (state.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Star",
                                tint = if (state.isStarred) ActiveAccent else Color.White
                            )
                        }
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    SheetActionRow("View settings", Icons.Default.Visibility, showChevron = true) {
                        showViewSettingsInSheet = true
                    }
                    SheetActionRow("Pages", Icons.Default.GridView, showChevron = true) {
                        showThreeDotSheet = false
                        onOpenOrganizer(state.filePath)
                    }
                    SheetActionRow("Bookmarks", Icons.Default.Bookmark, showChevron = true) {
                        showThreeDotSheet = false
                        showOutlineSheet = true
                    }
                    SheetActionRow("Comment List (${state.overlays.size})", Icons.Default.ChatBubbleOutline, showChevron = true) {
                        showThreeDotSheet = false
                        showCommentListDialog = true
                    }
                    SheetActionRow(
                        if (state.isSpeaking) "Stop reading" else "Read aloud",
                        Icons.AutoMirrored.Filled.VolumeUp
                    ) {
                        showThreeDotSheet = false
                        viewModel.toggleReadAloud()
                    }
                    SheetActionRow("Edit PDF", Icons.Default.Edit) {
                        showThreeDotSheet = false
                        showEditSheet = true
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    SheetActionRow("Export as...", Icons.Default.PictureAsPdf) {
                        showThreeDotSheet = false
                        showExportSheet = true
                    }
                    SheetActionRow("Compress PDF", Icons.Default.Compress) {
                        showThreeDotSheet = false
                        showCompressDialog = true
                    }
                    if (!state.isEncrypted) {
                        SheetActionRow("Set password", Icons.Default.Lock) {
                            showThreeDotSheet = false
                            showPasswordDialog = true
                        }
                    } else {
                        SheetActionRow("Unlock PDF", Icons.Default.Lock) {
                            showThreeDotSheet = false
                            showUnlockDialog = true
                        }
                    }
                    SheetActionRow("Watermark", Icons.Default.BrandingWatermark) {
                        showThreeDotSheet = false
                        showHeaderFooterBar = false
                        showLinkMode = false
                        viewModel.setTool(AnnotationTool.NONE)
                        watermarkSubPanel = null
                        watermarkAddingOrEditing = false
                        isWatermarkMoveMode = false
                        watermarkInlineEditing = false
                        showWatermarkMode = true
                        viewModel.detectCurrentWatermark()
                    }
                    SheetActionRow("Links", Icons.Default.Bookmark) {
                        showThreeDotSheet = false
                        showHeaderFooterBar = false
                        showWatermarkMode = false
                        viewModel.setTool(AnnotationTool.NONE)
                        linkSubPanel = null
                        linkAddingOrEditing = false
                        showLinkMode = true
                        viewModel.loadLinks(state.currentPage)
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    SheetActionRow("Save a copy", Icons.Default.SaveAs) {
                        showThreeDotSheet = false
                        saveCopyLauncher.launch(state.fileName.ifBlank { "Document.pdf" })
                    }
                    SheetActionRow("Print", Icons.Default.Print) {
                        showThreeDotSheet = false
                        printPdfFile(context, File(state.filePath))
                    }
                }
            }

        }
    }

    if (showCommentListDialog) {
        AlertDialog(
            onDismissRequest = { showCommentListDialog = false },
            title = { Text("Annotations & Comments (${state.overlays.size})") },
            text = {
                if (state.overlays.isEmpty()) {
                    Text("No unsaved annotations or comments yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(state.overlays) { item ->
                            val desc = when (item) {
                                is PdfOverlay.BoxAnnotation -> "Page ${item.pageIndex + 1}: ${item.type.name} ${item.noteText}"
                                is PdfOverlay.InkStroke -> "Page ${item.pageIndex + 1}: Freehand Drawing"
                                is PdfOverlay.TextOverlay -> "Page ${item.pageIndex + 1}: Text \"${item.text}\""
                                is PdfOverlay.ImageOverlay -> "Page ${item.pageIndex + 1}: Image/Signature"
                                is PdfOverlay.StampOverlay -> "Page ${item.pageIndex + 1}: Stamp ${item.stamp.label}"
                                is PdfOverlay.ReplaceTextBlock -> "Page ${item.pageIndex + 1}: Edited Text"
                                is PdfOverlay.MoveGraphicObject -> "Page ${item.pageIndex + 1}: Edited Object"
                                is PdfOverlay.WatermarkOverlay -> if (item.isDeleted) "Removed Watermark" else "Watermark: ${item.config.text}"
                                is PdfOverlay.LinkOverlay -> "Page ${item.pageIndex + 1}: ${if (item.isDeleted) "Removed Link" else "Link"}"
                                is PdfOverlay.DeleteNativeAnnotation -> "Page ${item.pageIndex + 1}: Removed ${item.kind.name}"
                            }
                            Text(
                                text = desc,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showCommentListDialog = false
                                        scope.launch { listState.animateScrollToItem(item.pageIndex) }
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCommentListDialog = false }) { Text("Close") }
            }
        )
    }

    if (showCompressDialog) {
        var preset by remember { mutableStateOf(CompressionPreset.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showCompressDialog = false },
            title = { Text("Compress PDF") },
            text = {
                Column {
                    CompressionPreset.entries.forEach { p ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { preset = p }
                        ) {
                            RadioButton(selected = preset == p, onClick = { preset = p })
                            Text(p.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCompressDialog = false
                    viewModel.compressCurrentPdf(preset)
                }) { Text("Compress") }
            },
            dismissButton = {
                TextButton(onClick = { showCompressDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPasswordDialog) {
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Set Password (AES-256)") },
            text = {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Password") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPasswordDialog = false
                    viewModel.protectCurrentPdf(pwd)
                }) { Text("Protect") }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Bottom sheets for grouped toolbar actions
    if (showEditSheet) {
        ModalBottomSheet(onDismissRequest = { showEditSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                Text(
                    "Edit PDF",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Edit Existing Text") },
                    supportingContent = { Text("Tap any dashed text box on the page to edit or delete") },
                    leadingContent = { Icon(Icons.Default.Edit, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        viewModel.setTool(AnnotationTool.EDIT_EXISTING_TEXT)
                    }
                )
                ListItem(
                    headlineContent = { Text("Edit Objects (Boxes & Cards)") },
                    supportingContent = { Text("Select, move, or resize background boxes & shapes") },
                    leadingContent = { Icon(Icons.Default.GridView, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        viewModel.setTool(AnnotationTool.EDIT_OBJECTS)
                    }
                )
                ListItem(
                    headlineContent = { Text("Edit Tables") },
                    supportingContent = { Text("Detect & edit table cells or insert a new table") },
                    leadingContent = { Icon(Icons.Default.BorderAll, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        viewModel.setTool(AnnotationTool.EDIT_TABLES)
                    }
                )
                ListItem(
                    headlineContent = { Text("Add Text") },
                    supportingContent = { Text("Tap anywhere on a page to insert text") },
                    leadingContent = { Icon(Icons.Default.TextFields, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        viewModel.setTool(AnnotationTool.TEXT_BOX)
                    }
                )
                ListItem(
                    headlineContent = { Text("Insert Image") },
                    supportingContent = { Text("Add a photo or logo to the current page") },
                    leadingContent = { Icon(Icons.Default.Image, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        imagePicker.launch("image/*")
                    }
                )
                ListItem(
                    headlineContent = { Text("Organize Pages") },
                    supportingContent = { Text("Reorder, rotate, delete, or insert blank pages") },
                    leadingContent = { Icon(Icons.Default.GridView, null) },
                    modifier = Modifier.clickable {
                        showEditSheet = false
                        onOpenOrganizer(state.filePath)
                    }
                )
            }
        }
    }

    if (showInsertTableDialog) {
        var rowsCount by remember { mutableStateOf(3) }
        var colsCount by remember { mutableStateOf(3) }
        var headerColor by remember { mutableStateOf(0xFF0F172A.toInt()) }
        var cellValues by remember {
            mutableStateOf(
                List(6) { r ->
                    List(5) { c -> if (r == 0) "Header ${c + 1}" else "Cell $r.${c + 1}" }
                }
            )
        }
        AlertDialog(
            onDismissRequest = { showInsertTableDialog = false },
            title = { Text("Insert Table") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rows: $rowsCount")
                        Row {
                            TextButton(onClick = { if (rowsCount > 2) rowsCount-- }) { Text("−") }
                            TextButton(onClick = { if (rowsCount < 6) rowsCount++ }) { Text("+") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Columns: $colsCount")
                        Row {
                            TextButton(onClick = { if (colsCount > 2) colsCount-- }) { Text("−") }
                            TextButton(onClick = { if (colsCount < 5) colsCount++ }) { Text("+") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Header:", fontSize = 12.sp)
                        listOf(0xFF0F172A.toInt(), 0xFF1E3A8A.toInt(), 0xFF374151.toInt(), 0xFF065F46.toInt()).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .background(Color(col), CircleShape)
                                    .border(if (headerColor == col) 2.dp else 1.dp, if (headerColor == col) ActiveAccent else Color.Gray, CircleShape)
                                    .clickable { headerColor = col }
                            )
                        }
                    }
                    HorizontalDivider()
                    for (r in 0 until rowsCount) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until colsCount) {
                                OutlinedTextField(
                                    value = cellValues[r][c],
                                    onValueChange = { txt ->
                                        cellValues = cellValues.mapIndexed { ri, row ->
                                            if (ri == r) row.mapIndexed { ci, v -> if (ci == c) txt else v } else row
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    textStyle = TextStyle(fontSize = 11.sp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val data = (0 until rowsCount).map { r -> (0 until colsCount).map { c -> cellValues[r][c] } }
                    pendingTableInsert = data to headerColor
                    showInsertTableDialog = false
                }) { Text("Choose Position") }
            },
            dismissButton = {
                TextButton(onClick = { showInsertTableDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingTable?.let { tbl ->
        var gridTexts by remember(tbl.id) {
            mutableStateOf(
                tbl.rows.map { row ->
                    row.map { blk ->
                        state.overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                            .lastOrNull { it.blockId == blk.id }?.newText ?: blk.text
                    }
                }
            )
        }
        var selectedHeaderBg by remember(tbl.id) { mutableStateOf<Int?>(null) }
        val colCount = gridTexts.firstOrNull()?.size ?: 1
        AlertDialog(
            onDismissRequest = { editingTable = null },
            title = { Text("Edit Table (${gridTexts.size}×$colCount)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rows: ${gridTexts.size}", fontSize = 13.sp)
                        Row {
                            TextButton(
                                onClick = { if (gridTexts.size > 1) gridTexts = gridTexts.dropLast(1) },
                                enabled = gridTexts.size > 1
                            ) { Text("−") }
                            TextButton(
                                onClick = {
                                    if (gridTexts.size < 12) {
                                        gridTexts = gridTexts + listOf(List(colCount) { "" })
                                    }
                                },
                                enabled = gridTexts.size < 12
                            ) { Text("+") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cols: $colCount", fontSize = 13.sp)
                        Row {
                            TextButton(
                                onClick = {
                                    if (colCount > 1) gridTexts = gridTexts.map { it.dropLast(1) }
                                },
                                enabled = colCount > 1
                            ) { Text("−") }
                            TextButton(
                                onClick = {
                                    if (colCount < 6) {
                                        gridTexts = gridTexts.mapIndexed { rIdx, r ->
                                            r + (if (rIdx == 0) "Col ${colCount + 1}" else "")
                                        }
                                    }
                                },
                                enabled = colCount < 6
                            ) { Text("+") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Header bg:", fontSize = 12.sp)
                        listOf(null, 0xFF0F172A.toInt(), 0xFF1E3A8A.toInt(), 0xFF065F46.toInt()).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .background(if (col != null) Color(col) else Color.Transparent, CircleShape)
                                    .border(if (selectedHeaderBg == col) 2.dp else 1.dp, if (selectedHeaderBg == col) ActiveAccent else Color.Gray, CircleShape)
                                    .clickable { selectedHeaderBg = col }
                            )
                        }
                    }
                    HorizontalDivider()
                    val hScroll = rememberScrollState()
                    val useWideCols = colCount > 3
                    Column(
                        modifier = if (useWideCols) Modifier.horizontalScroll(hScroll) else Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gridTexts.forEachIndexed { rIdx, rowVals ->
                            Text(if (rIdx == 0) "Header Row" else "Row $rIdx", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = if (useWideCols) Modifier else Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowVals.forEachIndexed { cIdx, cellVal ->
                                    OutlinedTextField(
                                        value = cellVal,
                                        onValueChange = { txt ->
                                            gridTexts = gridTexts.mapIndexed { ri, r ->
                                                if (ri == rIdx) r.mapIndexed { ci, v -> if (ci == cIdx) txt else v } else r
                                            }
                                        },
                                        modifier = if (useWideCols) Modifier.width(96.dp) else Modifier.weight(1f),
                                        textStyle = TextStyle(fontSize = 11.sp),
                                        maxLines = 3
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        movingTable = tbl
                        editingTable = null
                    }) { Text("Move / Resize") }
                    TextButton(onClick = {
                        viewModel.updateTableCells(tbl, gridTexts, selectedHeaderBg)
                        editingTable = null
                    }) { Text("Apply") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.deleteTable(tbl)
                        editingTable = null
                    }) { Text("Delete", color = Color(0xFFEF4444)) }
                    TextButton(onClick = { editingTable = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showHighlightSheet) {
        ModalBottomSheet(onDismissRequest = { showHighlightSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                Text(
                    "Markup Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Highlight") },
                    leadingContent = { Icon(Icons.Default.Highlight, null) },
                    modifier = Modifier.clickable {
                        showHighlightSheet = false
                        viewModel.setTool(AnnotationTool.HIGHLIGHT)
                    }
                )
                ListItem(
                    headlineContent = { Text("Underline") },
                    leadingContent = { Icon(Icons.Default.BorderColor, null) },
                    modifier = Modifier.clickable {
                        showHighlightSheet = false
                        viewModel.setTool(AnnotationTool.UNDERLINE)
                    }
                )
                ListItem(
                    headlineContent = { Text("Strikethrough") },
                    leadingContent = { Icon(Icons.Default.Edit, null) },
                    modifier = Modifier.clickable {
                        showHighlightSheet = false
                        viewModel.setTool(AnnotationTool.STRIKETHROUGH)
                    }
                )
            }
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(onDismissRequest = { showExportSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                Text(
                    "Export PDF",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Export as Word (.docx)") },
                    leadingContent = { Icon(Icons.Default.Description, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToDocx { out ->
                            pendingViewerExportFiles = listOf(out to "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as PowerPoint (.pptx)") },
                    leadingContent = { Icon(Icons.Default.Image, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToPptx { out ->
                            pendingViewerExportFiles = listOf(out to "application/vnd.openxmlformats-officedocument.presentationml.presentation")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as Excel (.xlsx)") },
                    leadingContent = { Icon(Icons.Default.BorderAll, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToXlsx { out ->
                            pendingViewerExportFiles = listOf(out to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as JPG Images") },
                    leadingContent = { Icon(Icons.Default.Image, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToImages("JPG") { list ->
                            pendingViewerExportFiles = list.map { it to "image/jpeg" }
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as PDF/A") },
                    leadingContent = { Icon(Icons.Default.PictureAsPdf, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToPdfA { out ->
                            pendingViewerExportFiles = listOf(out to "application/pdf")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as HTML (.html)") },
                    leadingContent = { Icon(Icons.Default.Description, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToHtml { out ->
                            pendingViewerExportFiles = listOf(out to "text/html")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Export as Plain Text (.txt)") },
                    leadingContent = { Icon(Icons.Default.TextFields, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        viewModel.exportToText { out ->
                            pendingViewerExportFiles = listOf(out to "text/plain")
                            exportFolderLauncher.launch(null)
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Share PDF") },
                    leadingContent = { Icon(Icons.Default.Share, null) },
                    modifier = Modifier.clickable {
                        showExportSheet = false
                        context.startActivity(
                            Intent.createChooser(
                                fileRepository.createShareIntent(File(state.filePath)),
                                "Share PDF"
                            )
                        )
                    }
                )
            }
        }
    }

    if (showMoreToolsSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreToolsSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                Text(
                    "More Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Comments & Annotations") },
                    supportingContent = { Text("View, filter, jump to, or delete all highlights, notes & drawings") },
                    leadingContent = { Icon(Icons.Default.ChatBubbleOutline, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        showAnnotationsSheet = true
                    }
                )
                ListItem(
                    headlineContent = { Text("Redact Sensitive Info") },
                    supportingContent = { Text("Auto-detect or drag over areas to permanently black out") },
                    leadingContent = { Icon(Icons.Default.VisibilityOff, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        viewModel.setTool(AnnotationTool.REDACT)
                        viewModel.scanSensitiveInfo()
                    }
                )
                ListItem(
                    headlineContent = { Text("Make Editable (OCR)") },
                    supportingContent = { Text("Add editable text layer to scanned PDFs") },
                    leadingContent = { Icon(Icons.Default.TextFields, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        viewModel.runOcrToMakeEditable()
                    }
                )
                ListItem(
                    headlineContent = { Text("Header & Footer") },
                    supportingContent = { Text("Detect, update, remove, or add page numbers") },
                    leadingContent = { Icon(Icons.Default.Description, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        viewModel.detectHeaderFooter { detected ->
                            detectedHeaderFooter = detected
                            showHeaderFooterBar = true
                        }
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Organize Pages") },
                    leadingContent = { Icon(Icons.Default.GridView, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        onOpenOrganizer(state.filePath)
                    }
                )
                ListItem(
                    headlineContent = { Text("Bookmarks / Outline") },
                    leadingContent = { Icon(Icons.Default.Bookmark, null) },
                    modifier = Modifier.clickable {
                        showMoreToolsSheet = false
                        showOutlineSheet = true
                    }
                )
            }
        }
    }

    if (showAnnotationsSheet) {
        LaunchedEffect(showAnnotationsSheet, state.pageCount) {
            viewModel.loadAllPageAnnotationsForRecords()
        }
        val allRecords = remember(state.savedAnnotationsByPage, state.overlays, state.textBlocksByPage) {
            viewModel.buildAnnotationRecords(state)
        }
        var selectedCategory by remember { mutableStateOf<AnnotationRecordCategory?>(null) }
        var searchQuery by remember { mutableStateOf("") }
        var editingNoteRec by remember { mutableStateOf<AnnotationRecord?>(null) }
        val filteredRecords = remember(allRecords, selectedCategory, searchQuery) {
            allRecords.filter { rec ->
                (selectedCategory == null || rec.category == selectedCategory) &&
                    (searchQuery.isBlank() || rec.textSnippet.contains(searchQuery, ignoreCase = true) ||
                        rec.category.label.contains(searchQuery, ignoreCase = true))
            }
        }
        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
        ModalBottomSheet(onDismissRequest = { showAnnotationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Comments & Annotations (${allRecords.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (allRecords.isNotEmpty()) {
                        TextButton(onClick = {
                            val summary = allRecords.joinToString("\n") { r ->
                                "- [Page ${r.pageIndex + 1}] (${r.category.label}): ${r.textSnippet}"
                            }
                            clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(summary))
                            android.widget.Toast.makeText(context, "Copied ${allRecords.size} annotations", android.widget.Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Copy All", fontSize = 12.sp)
                        }
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search annotations & notes...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${allRecords.size})", fontSize = 11.sp) }
                    )
                    AnnotationRecordCategory.entries.forEach { cat ->
                        val cnt = allRecords.count { it.category == cat }
                        if (cnt > 0) {
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text("${cat.label} ($cnt)", fontSize = 11.sp) }
                            )
                        }
                    }
                }
                if (filteredRecords.isEmpty()) {
                    Text(
                        if (allRecords.isEmpty()) "No highlights, notes, or drawings found in this PDF yet."
                        else "No matching annotations.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredRecords, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAnnotationsSheet = false
                                        scope.launch { listState.animateScrollToItem(rec.pageIndex) }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(rec.colorArgb))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Page ${rec.pageIndex + 1} • ${rec.category.label} • ${if (rec.isSavedInPdf) "Saved" else "Unsaved"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = rec.textSnippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (rec.category == AnnotationRecordCategory.NOTE && rec.overlayId != null) {
                                        IconButton(
                                            onClick = { editingNoteRec = rec },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, "Edit note", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteAnnotationRecord(rec) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Delete annotation", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        editingNoteRec?.let { noteRec ->
            var draft by remember(noteRec.id) { mutableStateOf(noteRec.textSnippet) }
            AlertDialog(
                onDismissRequest = { editingNoteRec = null },
                title = { Text("Edit Note (Page ${noteRec.pageIndex + 1})") },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.updateNoteRecordText(noteRec, draft)
                        editingNoteRec = null
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingNoteRec = null }) { Text("Cancel") }
                }
            )
        }
    }

    if (showJumpPageDialog) {
        var pageInput by remember { mutableStateOf("${state.currentPage + 1}") }
        AlertDialog(
            onDismissRequest = { showJumpPageDialog = false },
            title = { Text("Go to Page (1 - ${state.pageCount})") },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it },
                    singleLine = true,
                    label = { Text("Page number") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = (pageInput.toIntOrNull() ?: 1).coerceIn(1, state.pageCount.coerceAtLeast(1)) - 1
                    showJumpPageDialog = false
                    scope.launch { listState.animateScrollToItem(target) }
                }) { Text("Go") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpPageDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showHfCustomPagesDialog) {
        val totalPages = state.pageCount.coerceAtLeast(1)
        var useCustom by remember { mutableStateOf(hfTargetPages != null) }
        var pagesInput by remember {
            mutableStateOf(
                hfTargetPages?.sorted()?.joinToString(", ") { "${it + 1}" }
                    ?: if (totalPages > 1) "1-$totalPages" else "1"
            )
        }
        AlertDialog(
            onDismissRequest = { showHfCustomPagesDialog = false },
            title = { Text("Header/Footer Pages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useCustom,
                            onClick = { useCustom = false },
                            label = { Text("All pages") }
                        )
                        FilterChip(
                            selected = useCustom,
                            onClick = { useCustom = true },
                            label = { Text("Custom pages") }
                        )
                    }
                    if (useCustom) {
                        OutlinedTextField(
                            value = pagesInput,
                            onValueChange = { s ->
                                pagesInput = s.filter { it.isDigit() || it == ',' || it == '-' || it == ' ' }
                            },
                            label = { Text("Pages (e.g. 1, 3-5, 8)") },
                            supportingText = { Text("Total pages: $totalPages") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            if (totalPages > 1) {
                                FilterChip(
                                    selected = false,
                                    onClick = { pagesInput = "2-$totalPages" },
                                    label = { Text("Skip p.1", fontSize = 12.sp) }
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = {
                                    pagesInput = (1..totalPages step 2).joinToString(", ")
                                },
                                label = { Text("Odd", fontSize = 12.sp) }
                            )
                            if (totalPages > 1) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        pagesInput = (2..totalPages step 2).joinToString(", ")
                                    },
                                    label = { Text("Even", fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (!useCustom) {
                        hfTargetPages = null
                    } else {
                        val parsed = mutableSetOf<Int>()
                        pagesInput.split(',').forEach { part ->
                            val trimmed = part.trim()
                            if (trimmed.contains('-')) {
                                val bounds = trimmed.split('-').mapNotNull { it.trim().toIntOrNull() }
                                if (bounds.size == 2) {
                                    val a = bounds[0].coerceIn(1, totalPages)
                                    val b = bounds[1].coerceIn(1, totalPages)
                                    for (p in minOf(a, b)..maxOf(a, b)) parsed.add(p - 1)
                                }
                            } else {
                                trimmed.toIntOrNull()?.let { p ->
                                    if (p in 1..totalPages) parsed.add(p - 1)
                                }
                            }
                        }
                        hfTargetPages = if (parsed.isEmpty()) emptySet() else parsed
                    }
                    showHfCustomPagesDialog = false
                    if (hfActiveZone == "NUMBERS") {
                        viewModel.applyLivePageNumbers(hfNumFormat, hfNumInHeader, hfNumAlign, hfNumStart, hfTargetPages)
                    }
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showHfCustomPagesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showHfNumPositionDialog) {
        AlertDialog(
            onDismissRequest = { showHfNumPositionDialog = false },
            title = { Text("Page Number Position") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = hfNumInHeader,
                            onClick = {
                                hfNumInHeader = true
                                viewModel.applyLivePageNumbers(hfNumFormat, true, hfNumAlign, hfNumStart, hfTargetPages)
                            },
                            label = { Text("Header (Top)") }
                        )
                        FilterChip(
                            selected = !hfNumInHeader,
                            onClick = {
                                hfNumInHeader = false
                                viewModel.applyLivePageNumbers(hfNumFormat, false, hfNumAlign, hfNumStart, hfTargetPages)
                            },
                            label = { Text("Footer (Bottom)") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.propdf.editor.domain.HFAlign.entries.forEach { al ->
                            FilterChip(
                                selected = hfNumAlign == al,
                                onClick = {
                                    hfNumAlign = al
                                    viewModel.applyLivePageNumbers(hfNumFormat, hfNumInHeader, al, hfNumStart, hfTargetPages)
                                },
                                label = { Text(al.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHfNumPositionDialog = false }) { Text("Done") }
            }
        )
    }

    if (showHfNumStartDialog) {
        var startDraft by remember(hfNumStart) { mutableStateOf("$hfNumStart") }
        AlertDialog(
            onDismissRequest = { showHfNumStartDialog = false },
            title = { Text("Start Numbering At") },
            text = {
                OutlinedTextField(
                    value = startDraft,
                    onValueChange = { s -> startDraft = s.filter { it.isDigit() } },
                    label = { Text("Starting page number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = (startDraft.toIntOrNull() ?: 1).coerceAtLeast(1)
                    hfNumStart = v
                    showHfNumStartDialog = false
                    viewModel.applyLivePageNumbers(hfNumFormat, hfNumInHeader, hfNumAlign, v, hfTargetPages)
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showHfNumStartDialog = false }) { Text("Cancel") }
            }
        )
    }

    PdfViewerHeaderFooterDialog(
        showHeaderFooterDialog = showHeaderFooterDialog,
        detectedHeaderFooter = detectedHeaderFooter,
        hfInitialTab = hfInitialTab,
        viewModel = viewModel,
        onDismiss = { showHeaderFooterDialog = false }
    )

    if (showSignatureDialog) {
        SignaturePadDialog(
            savedSignatures = savedSignatures,
            onSelectSaved = { sig ->
                showSignatureDialog = false
                pendingIsSignature = true
                pendingImagePath = sig.imagePath
            },
            onDeleteSaved = { sig ->
                viewModel.deleteSavedSignature(sig)
            },
            onSaveNew = { label, bmp, saveToLibrary ->
                showSignatureDialog = false
                pendingIsSignature = true
                if (saveToLibrary) {
                    viewModel.saveSignatureForPlacement(label, bmp) { savedPath ->
                        pendingImagePath = savedPath
                    }
                } else {
                    val tmpFile = java.io.File(context.cacheDir, "sig_tmp_${System.currentTimeMillis()}.png")
                    java.io.FileOutputStream(tmpFile).use { out ->
                        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    }
                    pendingImagePath = tmpFile.absolutePath
                }
            },
            onDismiss = { showSignatureDialog = false }
        )
    }

    if (showStampDialog) {
        AlertDialog(
            onDismissRequest = { showStampDialog = false },
            title = { Text("Insert Stamp") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StampType.entries.forEach { stamp ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showStampDialog = false
                                    pendingStampInsert = stamp
                                },
                            tonalElevation = 2.dp
                        ) {
                            Text(
                                text = stamp.label,
                                color = Color(stamp.colorHex),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStampDialog = false }) { Text("Close") }
            }
        )
    }

    editingNoteOverlay?.let { note ->
        var editNoteText by remember(note.id) { mutableStateOf(note.noteText) }
        AlertDialog(
            onDismissRequest = { editingNoteOverlay = null },
            title = { Text("Sticky Note") },
            text = {
                OutlinedTextField(
                    value = editNoteText,
                    onValueChange = { editNoteText = it },
                    label = { Text("Comment") },
                    minLines = 2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateNoteOverlay(note.id, editNoteText)
                    editingNoteOverlay = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteOverlayById(note.id)
                        editingNoteOverlay = null
                    }) { Text("Delete", color = Color(0xFFEF4444)) }
                    TextButton(onClick = { editingNoteOverlay = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showDrawColorSheet) {
        val palette = listOf(
            0xFF0000FF.toInt(), 0xFF65A30D.toInt(), 0xFFFACC15.toInt(), 0xFFEA580C.toInt(), 0xFFEF4444.toInt(), 0xFF9333EA.toInt(),
            0xFF22D3EE.toInt(), 0xFFA3E635.toInt(), 0xFFFEF08A.toInt(), 0xFFFDBA74.toInt(), 0xFFF472B6.toInt(), 0xFFE879F9.toInt(),
            0xFFFFFFFF.toInt(), 0xFFD1D5DB.toInt(), 0xFF9CA3AF.toInt(), 0xFF6B7280.toInt(), 0xFF374151.toInt(), 0xFF000000.toInt()
        )
        ModalBottomSheet(onDismissRequest = { showDrawColorSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Drawing color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                palette.chunked(6).forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowColors.forEach { rgb ->
                            val isSelected = (drawBaseColor and 0x00FFFFFF) == (rgb and 0x00FFFFFF)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(rgb))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) ActiveAccent else Color.Gray.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        drawBaseColor = rgb
                                        val alpha = (drawOpacity * 255).toInt().coerceIn(20, 255)
                                        viewModel.setColor((alpha shl 24) or (rgb and 0x00FFFFFF))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    val lum = (0.299f * android.graphics.Color.red(rgb) + 0.587f * android.graphics.Color.green(rgb) + 0.114f * android.graphics.Color.blue(rgb)) / 255f
                                    Icon(Icons.Default.Check, null, tint = if (lum > 0.6f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Text("Opacity (${(drawOpacity * 100).toInt()}%)", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Slider(
                    value = drawOpacity,
                    onValueChange = { op ->
                        drawOpacity = op
                        val alpha = (op * 255).toInt().coerceIn(20, 255)
                        viewModel.setColor((alpha shl 24) or (drawBaseColor and 0x00FFFFFF))
                    },
                    valueRange = 0.15f..1f
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDrawThicknessSheet) {
        ModalBottomSheet(onDismissRequest = { showDrawThicknessSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Stroke thickness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(0.0025f to "Thin", 0.005f to "Medium", 0.010f to "Thick", 0.018f to "Bold").forEach { (wNorm, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(drawThicknessNorm - wNorm) < 0.001f,
                            onClick = { drawThicknessNorm = wNorm },
                            label = { Text(lbl) }
                        )
                    }
                }
                Slider(
                    value = drawThicknessNorm,
                    onValueChange = { drawThicknessNorm = it },
                    valueRange = 0.002f..0.024f
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    croppingImageOverlay?.let { imgOv ->
        val bmp = remember(imgOv.imagePath) {
            runCatching { BitmapFactory.decodeFile(imgOv.imagePath)?.asImageBitmap() }.getOrNull()
        }
        var cropL by remember(imgOv.id) { mutableFloatStateOf(0f) }
        var cropT by remember(imgOv.id) { mutableFloatStateOf(0f) }
        var cropR by remember(imgOv.id) { mutableFloatStateOf(1f) }
        var cropB by remember(imgOv.id) { mutableFloatStateOf(1f) }
        AlertDialog(
            onDismissRequest = { croppingImageOverlay = null },
            title = { Text("Crop Picture") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .background(Color.Black.copy(alpha = 0.08f))
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val iw = size.width
                                val ih = size.height
                                drawImage(bmp, dstOffset = IntOffset.Zero, dstSize = IntSize(iw.toInt().coerceAtLeast(1), ih.toInt().coerceAtLeast(1)))
                                val cl = cropL * iw
                                val ct = cropT * ih
                                val cr = cropR * iw
                                val cb = cropB * ih
                                drawRect(Color.Black.copy(alpha = 0.45f), Offset(0f, 0f), Size(iw, ct))
                                drawRect(Color.Black.copy(alpha = 0.45f), Offset(0f, cb), Size(iw, ih - cb))
                                drawRect(Color.Black.copy(alpha = 0.45f), Offset(0f, ct), Size(cl, cb - ct))
                                drawRect(Color.Black.copy(alpha = 0.45f), Offset(cr, ct), Size(iw - cr, cb - ct))
                                drawRect(Color(0xFF2563EB), Offset(cl, ct), Size(cr - cl, cb - ct), style = Stroke(width = 3f))
                            }
                        }
                    }
                    Text("Left / Right", fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = cropL, onValueChange = { cropL = it.coerceAtMost(cropR - 0.1f) }, modifier = Modifier.weight(1f))
                        Slider(value = cropR, onValueChange = { cropR = it.coerceAtLeast(cropL + 0.1f) }, modifier = Modifier.weight(1f))
                    }
                    Text("Top / Bottom", fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = cropT, onValueChange = { cropT = it.coerceAtMost(cropB - 0.1f) }, modifier = Modifier.weight(1f))
                        Slider(value = cropB, onValueChange = { cropB = it.coerceAtLeast(cropT + 0.1f) }, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cropImageOverlay(imgOv.id, cropL, cropT, cropR, cropB)
                    croppingImageOverlay = null
                }) { Text("Crop") }
            },
            dismissButton = {
                TextButton(onClick = { croppingImageOverlay = null }) { Text("Cancel") }
            }
        )
    }

    pendingTextTap?.let { (pageIdx, xNorm, yNorm) ->
        var textInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextTap = null },
            title = { Text("Insert Text") },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("Text content") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addTextOverlay(pageIdx, xNorm, yNorm, textInput)
                    pendingTextTap = null
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextTap = null }) { Text("Cancel") }
            }
        )
    }

    editingTextBlock?.let { block ->
        val existing = state.overlays
            .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .lastOrNull { it.blockId == block.id }
        val baseParagraphs = (existing?.paragraphs?.takeIf { it.isNotEmpty() } ?: block.initialParagraphs)
            .ifEmpty {
                block.text.lines().map {
                    StyledParagraph(it, ParagraphStyle(fontSizePt = block.fontSizePt))
                }
            }
        var paraList by remember(block.id, existing) { mutableStateOf(baseParagraphs) }
        val targetRect = existing?.targetRect ?: block.rect
        val lineSpacing = existing?.lineSpacing ?: 1.25f

        val displayedText = if (activeParaIndex in paraList.indices) {
            paraList[activeParaIndex].text
        } else {
            paraList.joinToString("\n") { it.text }
        }

        fun updateDisplayedText(newVal: String) {
            paraList = if (activeParaIndex in paraList.indices) {
                paraList.mapIndexed { idx, p ->
                    if (idx == activeParaIndex) p.copy(text = newVal) else p
                }
            } else {
                val lines = newVal.lines()
                lines.mapIndexed { idx, line ->
                    val style = paraList.getOrNull(idx)?.style
                        ?: paraList.lastOrNull()?.style
                        ?: ParagraphStyle(fontSizePt = block.fontSizePt)
                    StyledParagraph(line, style)
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editingTextBlock = null },
            title = { Text("Edit Text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Paragraph selector strip
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = activeParaIndex == -1,
                                onClick = { activeParaIndex = -1 },
                                label = { Text("All") }
                            )
                        }
                        itemsIndexed(paraList) { idx, _ ->
                            FilterChip(
                                selected = activeParaIndex == idx,
                                onClick = { activeParaIndex = idx },
                                label = { Text("P${idx + 1}") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val defStyle = paraList.lastOrNull()?.style ?: ParagraphStyle()
                                    paraList = paraList + StyledParagraph("", defStyle)
                                    activeParaIndex = paraList.lastIndex
                                },
                                label = { Text("+ Para") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val updated = displayedText.lines().joinToString("\n") {
                                if (it.startsWith("• ")) it else "• $it"
                            }
                            updateDisplayedText(updated)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.FormatListBulleted, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Bullets")
                        }
                        TextButton(onClick = {
                            val updated = displayedText.lines().mapIndexed { i, line ->
                                "${i + 1}. ${line.removePrefix("• ")}"
                            }.joinToString("\n")
                            updateDisplayedText(updated)
                        }) {
                            Icon(Icons.Default.FormatListNumbered, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Numbers")
                        }
                    }

                    OutlinedTextField(
                        value = displayedText,
                        onValueChange = { updateDisplayedText(it) },
                        label = {
                            Text(
                                if (activeParaIndex in paraList.indices) "Paragraph ${activeParaIndex + 1}"
                                else "All paragraphs"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val firstStyle = paraList.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = block.fontSizePt)
                    viewModel.upsertTextBlockEdit(
                        block = block,
                        targetRect = targetRect,
                        newText = paraList.joinToString("\n") { it.text },
                        fontName = firstStyle.fontName,
                        fontSizePt = firstStyle.fontSizePt,
                        isBold = firstStyle.isBold,
                        isItalic = firstStyle.isItalic,
                        isUnderline = firstStyle.isUnderline,
                        alignment = firstStyle.alignment,
                        lineSpacing = lineSpacing,
                        colorArgb = firstStyle.colorArgb,
                        paragraphs = paraList
                    )
                    editingTextBlock = null
                }) { Text("Apply") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val firstStyle = paraList.firstOrNull()?.style ?: ParagraphStyle(fontSizePt = block.fontSizePt)
                        viewModel.upsertTextBlockEdit(
                            block = block,
                            targetRect = targetRect,
                            newText = paraList.joinToString("\n") { it.text },
                            fontName = firstStyle.fontName,
                            fontSizePt = firstStyle.fontSizePt,
                            isBold = firstStyle.isBold,
                            isItalic = firstStyle.isItalic,
                            isUnderline = firstStyle.isUnderline,
                            alignment = firstStyle.alignment,
                            lineSpacing = lineSpacing,
                            colorArgb = firstStyle.colorArgb,
                            paragraphs = paraList
                        )
                        editingTextBlock = null
                        showFormatTextSheet = true
                    }) { Text("Format") }
                    TextButton(onClick = { editingTextBlock = null }) { Text("Cancel") }
                }
            }
        )
    }

    PdfViewerFormatTextSheet(
        showFormatTextSheet = showFormatTextSheet,
        state = state,
        multiSelectedBlockIds = multiSelectedBlockIds,
        activeParaIndex = activeParaIndex,
        inlineTextSelection = if (isInlineEditing) inlineTextSelection else TextRange.Zero,
        onActiveParaIndexChange = { activeParaIndex = it },
        viewModel = viewModel,
        onDismiss = { showFormatTextSheet = false }
    )

    pendingNoteTap?.let { (pageIdx, rect) ->
        var noteInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingNoteTap = null },
            title = { Text("Sticky Note") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Comment") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addOverlay(
                        PdfOverlay.BoxAnnotation(
                            id = UUID.randomUUID().toString(),
                            pageIndex = pageIdx,
                            type = AnnotationTool.STICKY_NOTE,
                            rect = rect,
                            colorArgb = state.activeColorArgb,
                            noteText = noteInput
                        )
                    )
                    pendingNoteTap = null
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { pendingNoteTap = null }) { Text("Cancel") }
            }
        )
    }

    if (showFormsDialog) {
        val updates = remember(state.formFields) {
            mutableStateMapOf<String, String>().apply {
                state.formFields.forEach {
                    put(it.fullyQualifiedName, if (it.fieldType == "CheckBox") it.isChecked.toString() else it.value)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showFormsDialog = false },
            title = { Text("PDF Form Fields") },
            text = {
                if (state.formFields.isEmpty()) {
                    Text("No form fields found in this PDF.")
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.formFields) { field ->
                            if (field.fieldType == "CheckBox") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = updates[field.fullyQualifiedName]?.toBoolean() == true,
                                        onCheckedChange = { updates[field.fullyQualifiedName] = it.toString() }
                                    )
                                    Text(field.fullyQualifiedName)
                                }
                            } else {
                                OutlinedTextField(
                                    value = updates[field.fullyQualifiedName] ?: "",
                                    onValueChange = { updates[field.fullyQualifiedName] = it },
                                    label = { Text(field.fullyQualifiedName) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (state.formFields.isNotEmpty()) {
                    TextButton(onClick = {
                        showFormsDialog = false
                        viewModel.saveFormUpdates(updates.toMap())
                    }) { Text("Save Form") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showFormsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSearchSheet) {
        ModalBottomSheet(onDismissRequest = { showSearchSheet = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search in PDF") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { viewModel.search(searchQuery) }) { Text("Find") }
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(state.searchResults) { match ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSearchSheet = false
                                    scope.launch { listState.animateScrollToItem(match.pageIndex) }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    "Page ${match.pageIndex + 1} (${match.matchCountOnPage} matches)",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(match.snippet, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

        }
    }

    PdfViewerExtraDialogs(
        state = state,
        showOutlineSheet = showOutlineSheet,
        onDismissOutline = { showOutlineSheet = false },
        onJumpToPage = { pageIdx -> scope.launch { listState.animateScrollToItem(pageIdx) } },
        onAddBookmark = { title, pageIdx -> viewModel.addBookmark(title, pageIdx) },
        onRenameBookmark = { oldT, pIdx, newT -> viewModel.renameBookmark(oldT, pIdx, newT) },
        onRemoveBookmark = { title, pIdx -> viewModel.removeBookmark(title, pIdx) },
        showUnlockDialog = showUnlockDialog,
        onDismissUnlock = { showUnlockDialog = false },
        onUnlockPdf = { pwd -> viewModel.unlockCurrentPdf(pwd) },
        onBack = onBack,
        showConfirmRedactDialog = showConfirmRedactDialog,
        onDismissConfirmRedact = { showConfirmRedactDialog = false },
        onApplyPermanentRedactions = { viewModel.applyPermanentRedactions() },
        showLinkTargetDialog = showLinkTargetDialog,
        linkDraft = linkDraft,
        onDismissLinkTarget = { showLinkTargetDialog = false },
        onConfirmLinkTarget = { updated ->
            linkDraft = updated
            showLinkTargetDialog = false
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfViewerExtraDialogs(
    state: PdfViewerUiState,
    showOutlineSheet: Boolean,
    onDismissOutline: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onAddBookmark: (String, Int) -> Unit,
    onRenameBookmark: (String, Int, String) -> Unit,
    onRemoveBookmark: (String, Int) -> Unit,
    showUnlockDialog: Boolean,
    onDismissUnlock: () -> Unit,
    onUnlockPdf: (String) -> Unit,
    onBack: () -> Unit,
    showConfirmRedactDialog: Boolean,
    onDismissConfirmRedact: () -> Unit,
    onApplyPermanentRedactions: () -> Unit,
    showLinkTargetDialog: Boolean,
    linkDraft: LinkDraftConfig,
    onDismissLinkTarget: () -> Unit,
    onConfirmLinkTarget: (LinkDraftConfig) -> Unit
) {
    if (showOutlineSheet) {
        var newBmTitle by remember(state.currentPage) { mutableStateOf("Page ${state.currentPage + 1}") }
        var editingBm by remember { mutableStateOf<com.propdf.editor.domain.PdfOutlineItem?>(null) }
        var renameBmText by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = onDismissOutline) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bookmarks / Table of Contents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newBmTitle,
                        onValueChange = { newBmTitle = it },
                        label = { Text("Bookmark title (Page ${state.currentPage + 1})") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.Button(onClick = {
                        onAddBookmark(newBmTitle, state.currentPage)
                    }) {
                        Text("+ Add")
                    }
                }
                if (state.outline.isEmpty()) {
                    Text("No bookmarks found in this PDF.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(state.outline) { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismissOutline()
                                        onJumpToPage(item.pageIndex)
                                    }
                                    .padding(start = (item.level * 16).dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(item.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("p.${item.pageIndex + 1}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                IconButton(
                                    onClick = {
                                        editingBm = item
                                        renameBmText = item.title
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, "Rename", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onRemoveBookmark(item.title, item.pageIndex) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        editingBm?.let { bm ->
            AlertDialog(
                onDismissRequest = { editingBm = null },
                title = { Text("Rename Bookmark") },
                text = {
                    OutlinedTextField(
                        value = renameBmText,
                        onValueChange = { renameBmText = it },
                        label = { Text("Title") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRenameBookmark(bm.title, bm.pageIndex, renameBmText)
                        editingBm = null
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingBm = null }) { Text("Cancel") }
                }
            )
        }
    }

    if (state.isPasswordRequired || showUnlockDialog) {
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                if (!state.isPasswordRequired) onDismissUnlock() else onBack()
            },
            title = { Text(if (state.isPasswordRequired) "PDF is Password Protected" else "Unlock PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter password to unlock and remove protection:")
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text("Password") },
                        singleLine = true
                    )
                    state.passwordError?.let { err ->
                        Text(err, color = Color(0xFFEF4444), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDismissUnlock()
                    onUnlockPdf(pwd)
                }) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (state.isPasswordRequired) onBack() else onDismissUnlock()
                }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmRedactDialog) {
        AlertDialog(
            onDismissRequest = onDismissConfirmRedact,
            title = { Text("Apply Permanent Redaction?") },
            text = { Text("This will permanently black out the selected areas and remove the underlying text so it cannot be recovered.") },
            confirmButton = {
                TextButton(onClick = {
                    onDismissConfirmRedact()
                    onApplyPermanentRedactions()
                }) { Text("Apply Redact", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirmRedact) { Text("Cancel") }
            }
        )
    }

    if (showLinkTargetDialog) {
        var tgtType by remember(linkDraft) { mutableStateOf(linkDraft.targetType) }
        var urlTxt by remember(linkDraft) { mutableStateOf(linkDraft.url) }
        var pgTxt by remember(linkDraft) { mutableStateOf((linkDraft.targetPage + 1).toString()) }
        var lblTxt by remember(linkDraft) { mutableStateOf(linkDraft.labelText) }
        AlertDialog(
            onDismissRequest = onDismissLinkTarget,
            title = { Text(if (linkDraft.editingLinkId != null) "Edit Link" else "Add Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PdfLinkTargetType.entries.forEach { t ->
                            FilterChip(
                                selected = tgtType == t,
                                onClick = { tgtType = t },
                                label = { Text(t.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    if (tgtType == PdfLinkTargetType.URL) {
                        OutlinedTextField(
                            value = urlTxt,
                            onValueChange = { urlTxt = it },
                            label = { Text("URL or mailto:") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = pgTxt,
                            onValueChange = { pgTxt = it },
                            label = { Text("Target Page (1–${state.pageCount})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = lblTxt,
                        onValueChange = { lblTxt = it },
                        label = { Text("Optional label (blank = over existing text)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedPg = pgTxt.toIntOrNull()?.let { (it - 1).coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)) }
                        ?: linkDraft.targetPage
                    onConfirmLinkTarget(
                        linkDraft.copy(
                            targetType = tgtType,
                            url = urlTxt,
                            targetPage = parsedPg,
                            labelText = lblTxt
                        )
                    )
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = onDismissLinkTarget) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PdfViewerHeaderFooterDialog(
    showHeaderFooterDialog: Boolean,
    detectedHeaderFooter: com.propdf.editor.domain.DetectedHeaderFooter?,
    hfInitialTab: Int,
    viewModel: PdfViewerViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (showHeaderFooterDialog) {
        val det = detectedHeaderFooter ?: com.propdf.editor.domain.DetectedHeaderFooter()
        val isHeaderMode = hfInitialTab == 0
        val isFooterMode = hfInitialTab == 1
        val isNumbersMode = hfInitialTab == 2

        var hLeft by remember(det, hfInitialTab) { mutableStateOf(det.headerLeft) }
        var hCenter by remember(det, hfInitialTab) { mutableStateOf(det.headerCenter) }
        var hRight by remember(det, hfInitialTab) { mutableStateOf(det.headerRight) }
        var fLeft by remember(det, hfInitialTab) { mutableStateOf(det.footerLeft) }
        var fCenter by remember(det, hfInitialTab) { mutableStateOf(det.footerCenter) }
        var fRight by remember(det, hfInitialTab) { mutableStateOf(det.footerRight) }
        var numFormat by remember(det, hfInitialTab) { mutableStateOf(if (isNumbersMode && det.detectedNumberFormat == com.propdf.editor.domain.PageNumberFormat.NONE) com.propdf.editor.domain.PageNumberFormat.PLAIN else det.detectedNumberFormat) }
        var numInHeader by remember(det, hfInitialTab) { mutableStateOf(if (isHeaderMode) true else if (isFooterMode) false else det.numberInHeader) }
        var numAlign by remember(det, hfInitialTab) { mutableStateOf(det.numberAlign) }
        var startNumText by remember(det, hfInitialTab) { mutableStateOf("1") }
        var skipFirst by remember(det, hfInitialTab) { mutableStateOf(false) }
        var pageRangeText by remember(det, hfInitialTab) { mutableStateOf("") }
        var marginPt by remember(det, hfInitialTab) { mutableFloatStateOf(24f) }
        var sideMarginPt by remember(det, hfInitialTab) { mutableFloatStateOf(36f) }
        var isBold by remember(det, hfInitialTab) { mutableStateOf(false) }
        var isItalic by remember(det, hfInitialTab) { mutableStateOf(false) }
        var fontSizePt by remember(det, hfInitialTab) { mutableFloatStateOf(10f) }
        var inkColorArgb by remember(det, hfInitialTab) { mutableStateOf(0xFF334155.toInt()) }
        var hexColorInput by remember(det, hfInitialTab) { mutableStateOf("#334155") }
        var showDividerLine by remember(det, hfInitialTab) { mutableStateOf(false) }
        var logoImagePath by remember(det, hfInitialTab) { mutableStateOf<String?>(null) }
        var logoAlign by remember(det, hfInitialTab) { mutableStateOf(com.propdf.editor.domain.HFAlign.LEFT) }
        var logoWidthNorm by remember(det, hfInitialTab) { mutableFloatStateOf(0.12f) }

        val hfLogoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val tmp = File(context.cacheDir, "hf_logo_${System.currentTimeMillis()}.png")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tmp).use { out -> input.copyTo(out) }
                    }
                    logoImagePath = tmp.absolutePath
                }
            }
        }

        val dialogTitle = when {
            isHeaderMode -> "Edit Header"
            isFooterMode -> "Edit Footer"
            else -> "Page Numbers"
        }

        AlertDialog(
            onDismissRequest = { onDismiss() },
            title = { Text(dialogTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val detectedSummary = when {
                        isHeaderMode && det.hasHeader -> buildString {
                            append("Detected existing Header")
                            if (det.headerObjectCount > 0) append(" (+ ${det.headerObjectCount} line/image)")
                        }
                        isFooterMode && det.hasFooter -> buildString {
                            append("Detected existing Footer")
                            if (det.footerObjectCount > 0) append(" (+ ${det.footerObjectCount} line/image)")
                        }
                        isNumbersMode && det.detectedNumberFormat != com.propdf.editor.domain.PageNumberFormat.NONE ->
                            "Detected page numbers (${det.detectedNumberFormat.label})"
                        else -> "No existing ${if (isHeaderMode) "header" else if (isFooterMode) "footer" else "page numbers"} detected"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            detectedSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = if ((isHeaderMode && det.hasHeader) || (isFooterMode && det.hasFooter) || (isNumbersMode && det.detectedNumberFormat != com.propdf.editor.domain.PageNumberFormat.NONE)) ActiveAccent else Color.Gray,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (isHeaderMode) {
                        OutlinedTextField(value = hLeft, onValueChange = { hLeft = it }, label = { Text("Header Left") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = hCenter, onValueChange = { hCenter = it }, label = { Text("Header Center") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = hRight, onValueChange = { hRight = it }, label = { Text("Header Right") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    } else if (isFooterMode) {
                        OutlinedTextField(value = fLeft, onValueChange = { fLeft = it }, label = { Text("Footer Left") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fCenter, onValueChange = { fCenter = it }, label = { Text("Footer Center") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fRight, onValueChange = { fRight = it }, label = { Text("Footer Right") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text("Number Format", style = MaterialTheme.typography.labelMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            com.propdf.editor.domain.PageNumberFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = numFormat == fmt,
                                    onClick = { numFormat = fmt },
                                    label = { Text(fmt.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        if (numFormat != com.propdf.editor.domain.PageNumberFormat.NONE) {
                            Text("Place Number In", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = numInHeader, onClick = { numInHeader = true }, label = { Text("Header", fontSize = 11.sp) })
                                FilterChip(selected = !numInHeader, onClick = { numInHeader = false }, label = { Text("Footer", fontSize = 11.sp) })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                com.propdf.editor.domain.HFAlign.entries.forEach { align ->
                                    FilterChip(
                                        selected = numAlign == align,
                                        onClick = { numAlign = align },
                                        label = { Text(align.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = startNumText,
                                onValueChange = { s -> startNumText = s.filter { it.isDigit() } },
                                label = { Text("Start page number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (isHeaderMode || isFooterMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showDividerLine = !showDividerLine }
                        ) {
                            Checkbox(checked = showDividerLine, onCheckedChange = { showDividerLine = it })
                            Text(
                                if (isHeaderMode) "Add horizontal line under header" else "Add horizontal line above footer",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (logoImagePath != null) "Logo selected" else "Optional Logo / Image",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (logoImagePath != null) {
                                    TextButton(onClick = { logoImagePath = null }) {
                                        Text("Clear", color = Color(0xFFEF4444), fontSize = 12.sp)
                                    }
                                }
                                androidx.compose.material3.OutlinedButton(onClick = { hfLogoPicker.launch("image/*") }) {
                                    Text(if (logoImagePath == null) "Pick Image" else "Change", fontSize = 11.sp)
                                }
                            }
                        }
                        if (logoImagePath != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                com.propdf.editor.domain.HFAlign.entries.forEach { align ->
                                    FilterChip(
                                        selected = logoAlign == align,
                                        onClick = { logoAlign = align },
                                        label = { Text("Logo ${align.label}", fontSize = 10.sp) }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Logo Size", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = logoWidthNorm,
                                    onValueChange = { logoWidthNorm = it },
                                    valueRange = 0.06f..0.26f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { skipFirst = !skipFirst }
                    ) {
                        Checkbox(checked = skipFirst, onCheckedChange = { skipFirst = it })
                        Text("Skip first page (cover page)", style = MaterialTheme.typography.bodySmall)
                    }

                    OutlinedTextField(
                        value = pageRangeText,
                        onValueChange = { pageRangeText = it },
                        label = { Text("Pages (blank = All, or e.g. 2-5, 8)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Style:", style = MaterialTheme.typography.labelSmall)
                        FilterChip(
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            label = { Text("Bold", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
                            label = { Text("Italic", fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 11.sp) }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("${if (isHeaderMode) "Top" else if (isFooterMode) "Bottom" else "Edge"}: ${marginPt.toInt()}pt", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = marginPt,
                            onValueChange = { marginPt = it },
                            valueRange = 14f..56f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Side: ${sideMarginPt.toInt()}pt", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = sideMarginPt,
                            onValueChange = { sideMarginPt = it },
                            valueRange = 16f..72f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Size: ${fontSizePt.toInt()}pt", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = fontSizePt,
                            onValueChange = { fontSizePt = it },
                            valueRange = 8f..16f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Color (All Colors Supported)", style = MaterialTheme.typography.labelSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            0xFF000000.toInt(),
                            0xFF334155.toInt(),
                            0xFF64748B.toInt(),
                            0xFF1E3A8A.toInt(),
                            0xFF2563EB.toInt(),
                            0xFF0284C7.toInt(),
                            0xFF065F46.toInt(),
                            0xFF16A34A.toInt(),
                            0xFFCA8A04.toInt(),
                            0xFFEA580C.toInt(),
                            0xFFDC2626.toInt(),
                            0xFF6D28D9.toInt()
                        ).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(Color(col), CircleShape)
                                    .border(
                                        if (inkColorArgb == col) 2.5.dp else 1.dp,
                                        if (inkColorArgb == col) ActiveAccent else Color.LightGray,
                                        CircleShape
                                    )
                                    .clickable {
                                        inkColorArgb = col
                                        hexColorInput = String.format("#%06X", 0xFFFFFF and col)
                                    }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(Color(inkColorArgb), CircleShape)
                                .border(1.dp, Color.Gray, CircleShape)
                        )
                        OutlinedTextField(
                            value = hexColorInput,
                            onValueChange = { raw ->
                                hexColorInput = raw.take(7)
                                val cleaned = raw.trim().removePrefix("#")
                                if (cleaned.length == 6) {
                                    cleaned.toLongOrNull(16)?.let { rgb ->
                                        inkColorArgb = (0xFF000000L or rgb).toInt()
                                    }
                                }
                            },
                            label = { Text("Custom Hex (#RRGGBB)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDismiss()
                    val applyH = isHeaderMode || (isNumbersMode && numInHeader)
                    val applyF = isFooterMode || (isNumbersMode && !numInHeader)
                    viewModel.applyHeaderFooter(
                        com.propdf.editor.domain.HeaderFooterConfig(
                            applyHeader = applyH,
                            applyFooter = applyF,
                            headerLeft = if (isHeaderMode) hLeft else "",
                            headerCenter = if (isHeaderMode) hCenter else "",
                            headerRight = if (isHeaderMode) hRight else "",
                            footerLeft = if (isFooterMode) fLeft else "",
                            footerCenter = if (isFooterMode) fCenter else "",
                            footerRight = if (isFooterMode) fRight else "",
                            pageNumberFormat = if (isNumbersMode) numFormat else com.propdf.editor.domain.PageNumberFormat.NONE,
                            pageNumberInHeader = numInHeader,
                            pageNumberAlign = numAlign,
                            startNumber = startNumText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            skipFirstPage = skipFirst,
                            pageRange = pageRangeText,
                            marginPt = marginPt,
                            sideMarginPt = sideMarginPt,
                            isBold = isBold,
                            isItalic = isItalic,
                            fontSizePt = fontSizePt,
                            colorArgb = inkColorArgb,
                            showDividerLine = showDividerLine,
                            dividerColorArgb = inkColorArgb,
                            logoImagePath = logoImagePath,
                            logoInHeader = isHeaderMode,
                            logoAlign = logoAlign,
                            logoWidthNorm = logoWidthNorm
                        )
                    )
                }) {
                    Text(
                        if ((isHeaderMode && det.hasHeader) || (isFooterMode && det.hasFooter)) "Update" else "Apply"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onDismiss() }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfViewerFormatTextSheet(
    showFormatTextSheet: Boolean,
    state: PdfViewerUiState,
    multiSelectedBlockIds: Set<String>,
    activeParaIndex: Int,
    inlineTextSelection: TextRange = TextRange.Zero,
    hasPointerPlaced: Boolean = false,
    isInlineDocked: Boolean = false,
    onBackToKeyboard: (() -> Unit)? = null,
    onActiveParaIndexChange: (Int) -> Unit,
    viewModel: PdfViewerViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    if (showFormatTextSheet) {
        val block = state.selectedBlockId?.let { selId ->
            state.textBlocksByPage.values.flatten().firstOrNull { it.id == selId }
        }
        if (block != null) {
            val existing = state.overlays
                .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .lastOrNull { it.blockId == block.id }
            val currentRect = existing?.targetRect ?: block.rect
            val baseParas = (existing?.paragraphs?.takeIf { it.isNotEmpty() } ?: block.initialParagraphs)
                .ifEmpty {
                    block.text.lines().map {
                        StyledParagraph(it, ParagraphStyle(fontSizePt = block.fontSizePt))
                    }
                }
            var paraList by remember(block.id, existing) { mutableStateOf(baseParas) }
            var lineSpacing by remember(block.id, existing) { mutableFloatStateOf(existing?.lineSpacing ?: 1.25f) }

            val multiBlocks = if (multiSelectedBlockIds.size > 1) {
                state.textBlocksByPage.values.flatten().filter { it.id in multiSelectedBlockIds }
            } else {
                listOf(block)
            }
            val isMultiMode = multiBlocks.size > 1
            var activeBoxIdx by remember(block.id, multiSelectedBlockIds) { mutableStateOf(if (isMultiMode) -1 else 0) }

            fun liveParasFor(b: PdfTextBlock): List<StyledParagraph> {
                val bEx = state.overlays
                    .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                    .lastOrNull { it.blockId == b.id }
                return (bEx?.paragraphs?.takeIf { it.isNotEmpty() } ?: b.initialParagraphs)
                    .ifEmpty {
                        b.text.lines().map { StyledParagraph(it, ParagraphStyle(fontSizePt = b.fontSizePt)) }
                    }
            }

            val scopedParagraphs = if (!isMultiMode) {
                if (activeParaIndex in paraList.indices) listOf(paraList[activeParaIndex]) else paraList
            } else if (activeBoxIdx in multiBlocks.indices) {
                val bParas = liveParasFor(multiBlocks[activeBoxIdx])
                if (activeParaIndex in bParas.indices) listOf(bParas[activeParaIndex]) else bParas
            } else {
                multiBlocks.flatMap { liveParasFor(it) }
            }

            val baseTargetStyle = scopedParagraphs.firstOrNull()?.style
                ?: ParagraphStyle(fontSizePt = block.fontSizePt)
            val allScopedRuns = scopedParagraphs.flatMap { it.effectiveRuns() }
            val activeSheetRuns = when {
                !isMultiMode && activeParaIndex == -1 && inlineTextSelection.length > 0 && paraList.isNotEmpty() ->
                    RichTextOps.runsInRange(paraList, inlineTextSelection.start, inlineTextSelection.end)
                        .ifEmpty { listOf(StyledRun("", RichTextOps.styleAtOffset(paraList, minOf(inlineTextSelection.start, inlineTextSelection.end), baseTargetStyle))) }
                !isMultiMode && activeParaIndex == -1 && hasPointerPlaced && paraList.isNotEmpty() ->
                    listOf(StyledRun("", RichTextOps.styleAtOffset(paraList, inlineTextSelection.start, baseTargetStyle)))
                else -> allScopedRuns
            }
            val targetStyle = if (activeSheetRuns.size == 1) {
                activeSheetRuns.first().style
            } else {
                val firstRunSt = activeSheetRuns.firstOrNull()?.style ?: baseTargetStyle
                firstRunSt.copy(
                    isBold = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isBold },
                    isItalic = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isItalic },
                    isUnderline = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isUnderline },
                    isStrikethrough = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isStrikethrough },
                    isSuperscript = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isSuperscript },
                    isSubscript = activeSheetRuns.isNotEmpty() && activeSheetRuns.all { it.style.isSubscript }
                )
            }

            var showFontMenu by remember { mutableStateOf(false) }
            var showSizeMenu by remember { mutableStateOf(false) }
            var showColorRow by remember { mutableStateOf(false) }
            var editingSpecificColorArgb by remember { mutableStateOf<Int?>(null) }
            var showHighlightMenu by remember { mutableStateOf(false) }
            var showCustomHighlightPicker by remember { mutableStateOf(false) }
            var showShadingMenu by remember { mutableStateOf(false) }
            var showCustomFillPicker by remember { mutableStateOf(false) }
            var showBulletMenu by remember { mutableStateOf(false) }
            var showNumberMenu by remember { mutableStateOf(false) }
            var showBorderMenu by remember { mutableStateOf(false) }
            var showCaseMenu by remember { mutableStateOf(false) }
            var showSortMenu by remember { mutableStateOf(false) }
            var showAlignMenu by remember { mutableStateOf(false) }
            var showSpacingMenu by remember { mutableStateOf(false) }
            var showParaSpaceMenu by remember { mutableStateOf(false) }
            var showHScaleMenu by remember { mutableStateOf(false) }
            var showCharSpaceMenu by remember { mutableStateOf(false) }

            val distinctColors = remember(activeSheetRuns) {
                activeSheetRuns.map { it.style.colorArgb }.distinct()
            }
            val distinctFonts = remember(activeSheetRuns) {
                activeSheetRuns.map { it.style.fontName }.distinct()
            }
            val distinctSizes = remember(activeSheetRuns) {
                activeSheetRuns.map { it.style.fontSizePt }.distinct()
            }

            fun applyStyleChange(transform: (ParagraphStyle) -> ParagraphStyle) {
                if (isMultiMode) {
                    multiBlocks.forEachIndexed { bIdx, b ->
                        if (activeBoxIdx == -1 || bIdx == activeBoxIdx) {
                            val bExisting = state.overlays
                                .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                                .lastOrNull { it.blockId == b.id }
                            val bRect = bExisting?.targetRect ?: b.rect
                            val bParas = liveParasFor(b)
                            val updatedBParas = bParas.mapIndexed { pIdx, p ->
                                if (activeParaIndex == -1 || pIdx == activeParaIndex) {
                                    p.copy(style = transform(p.style))
                                } else p
                            }
                            if (b.id == block.id) paraList = updatedBParas
                            val bFirst = updatedBParas.firstOrNull()?.style ?: ParagraphStyle()
                            viewModel.upsertTextBlockEdit(
                                block = b,
                                targetRect = bRect,
                                newText = updatedBParas.joinToString("\n") { it.text },
                                fontName = bFirst.fontName,
                                fontSizePt = bFirst.fontSizePt,
                                isBold = bFirst.isBold,
                                isItalic = bFirst.isItalic,
                                isUnderline = bFirst.isUnderline,
                                alignment = bFirst.alignment,
                                lineSpacing = bFirst.lineSpacing,
                                colorArgb = bFirst.colorArgb,
                                paragraphs = updatedBParas
                            )
                        }
                    }
                    return
                }
                val updatedParas = if (inlineTextSelection.length > 0) {
                    RichTextOps.applyStyleToSelection(
                        paragraphs = paraList,
                        selStart = inlineTextSelection.start,
                        selEnd = inlineTextSelection.end,
                        fallback = paraList.firstOrNull()?.style ?: ParagraphStyle(),
                        transform = transform
                    )
                } else if (hasPointerPlaced) {
                    val fullText = paraList.joinToString("\n") { it.text }
                    val (wStart, wEnd) = RichTextOps.wordRangeAt(fullText, inlineTextSelection.start)
                    if (wEnd > wStart) {
                        RichTextOps.applyStyleToSelection(
                            paragraphs = paraList,
                            selStart = wStart,
                            selEnd = wEnd,
                            fallback = paraList.firstOrNull()?.style ?: ParagraphStyle(),
                            transform = transform
                        )
                    } else {
                        paraList
                    }
                } else {
                    paraList.mapIndexed { idx, p ->
                        if (activeParaIndex == -1 || idx == activeParaIndex) {
                            val newRuns = p.effectiveRuns().map { r -> r.copy(style = transform(r.style)) }
                            p.copy(style = transform(p.style), runs = newRuns)
                        } else p
                    }
                }
                paraList = updatedParas
                val first = updatedParas.firstOrNull()?.style ?: ParagraphStyle()
                viewModel.upsertTextBlockEdit(
                    block = block,
                    targetRect = currentRect,
                    newText = updatedParas.joinToString("\n") { it.text },
                    fontName = first.fontName,
                    fontSizePt = first.fontSizePt,
                    isBold = first.isBold,
                    isItalic = first.isItalic,
                    isUnderline = first.isUnderline,
                    alignment = first.alignment,
                    lineSpacing = first.lineSpacing,
                    colorArgb = first.colorArgb,
                    paragraphs = updatedParas
                )
            }

            fun applyTextTransform(transform: (String) -> String) {
                if (isMultiMode) {
                    multiBlocks.forEachIndexed { bIdx, b ->
                        if (activeBoxIdx == -1 || bIdx == activeBoxIdx) {
                            val bExisting = state.overlays
                                .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                                .lastOrNull { it.blockId == b.id }
                            val bRect = bExisting?.targetRect ?: b.rect
                            val bParas = liveParasFor(b)
                            val updatedBParas = bParas.mapIndexed { pIdx, p ->
                                if (activeParaIndex == -1 || pIdx == activeParaIndex) {
                                    p.copy(text = transform(p.text))
                                } else p
                            }
                            if (b.id == block.id) paraList = updatedBParas
                            val bFirst = updatedBParas.firstOrNull()?.style ?: ParagraphStyle()
                            viewModel.upsertTextBlockEdit(
                                block = b,
                                targetRect = bRect,
                                newText = updatedBParas.joinToString("\n") { it.text },
                                fontName = bFirst.fontName,
                                fontSizePt = bFirst.fontSizePt,
                                isBold = bFirst.isBold,
                                isItalic = bFirst.isItalic,
                                isUnderline = bFirst.isUnderline,
                                alignment = bFirst.alignment,
                                lineSpacing = bFirst.lineSpacing,
                                colorArgb = bFirst.colorArgb,
                                paragraphs = updatedBParas
                            )
                        }
                    }
                    return
                }
                val updatedParas = paraList.mapIndexed { idx, p ->
                    if (activeParaIndex == -1 || idx == activeParaIndex) {
                        p.copy(text = transform(p.text))
                    } else p
                }
                paraList = updatedParas
                val first = updatedParas.firstOrNull()?.style ?: ParagraphStyle()
                viewModel.upsertTextBlockEdit(
                    block = block,
                    targetRect = currentRect,
                    newText = updatedParas.joinToString("\n") { it.text },
                    fontName = first.fontName,
                    fontSizePt = first.fontSizePt,
                    isBold = first.isBold,
                    isItalic = first.isItalic,
                    isUnderline = first.isUnderline,
                    alignment = first.alignment,
                    lineSpacing = first.lineSpacing,
                    colorArgb = first.colorArgb,
                    paragraphs = updatedParas
                )
            }

            val formatContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isInlineDocked) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = if (isInlineDocked) 16.dp else 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (isMultiMode) "FORMAT TEXT (${multiBlocks.size} boxes)" else "FORMAT TEXT",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold
                        )
                        if (onBackToKeyboard != null) {
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                onClick = onBackToKeyboard
                            ) {
                                Text("Keyboard", color = ActiveAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (targetStyle.detectedFontName.isNotBlank()) {
                        val detSize = String.format(java.util.Locale.US, "%.2f", targetStyle.fontSizePt)
                            .trimEnd('0')
                            .trimEnd('.')
                        Text(
                            text = "Detected: ${targetStyle.detectedFontName} ($detSize pt)",
                            color = ActiveAccent,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Row 1: Full-width underlined Font Family searchable picker
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFontMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (distinctFonts.size > 1) {
                                    "Mixed (${distinctFonts.size} fonts)"
                                } else {
                                    targetStyle.fontName
                                },
                                color = Color.White,
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.8f))
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
                    }

                    if (showFontMenu) {
                        var fontSearch by remember { mutableStateOf("") }
                        val allFonts = remember(targetStyle.detectedFontName) {
                            FontCatalog.getAllFonts(targetStyle.detectedFontName)
                        }
                        val filteredFonts = remember(fontSearch, allFonts) {
                            if (fontSearch.isBlank()) allFonts
                            else allFonts.filter { it.contains(fontSearch, ignoreCase = true) }
                        }
                        AlertDialog(
                            onDismissRequest = { showFontMenu = false },
                            title = { Text("Select Font (${allFonts.size} available)") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = fontSearch,
                                        onValueChange = { fontSearch = it },
                                        placeholder = { Text("Search fonts (e.g. Calibri, Georgia...)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LazyColumn(modifier = Modifier.height(300.dp)) {
                                        items(filteredFonts) { fname ->
                                            val previewFont = remember(fname) {
                                                val assetPath = FontCatalog.findBundledAssetFont(fname)
                                                val tf = if (assetPath != null) {
                                                    runCatching { android.graphics.Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
                                                } else {
                                                    FontCatalog.findSystemFontFile(fname)?.let { f ->
                                                        runCatching { android.graphics.Typeface.createFromFile(f) }.getOrNull()
                                                    }
                                                }
                                                if (tf != null) {
                                                    FontFamily(tf)
                                                } else {
                                                    val lf = fname.lowercase()
                                                    when {
                                                        lf.contains("times") || lf.contains("georgia") ||
                                                            lf.contains("garamond") || lf.contains("cambria") ||
                                                            lf.contains("palatino") || lf.contains("serif") -> FontFamily.Serif
                                                        lf.contains("courier") || lf.contains("consolas") ||
                                                            lf.contains("mono") || lf.contains("fira") -> FontFamily.Monospace
                                                        else -> FontFamily.SansSerif
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        showFontMenu = false
                                                        applyStyleChange { it.copy(fontName = fname) }
                                                    }
                                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val isFontSelected = distinctFonts.size == 1 && fname == targetStyle.fontName
                                                Text(
                                                    text = fname,
                                                    fontFamily = previewFont,
                                                    modifier = Modifier.weight(1f),
                                                    fontWeight = if (isFontSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (isFontSelected) {
                                                    Icon(Icons.Default.Check, null, tint = ActiveAccent)
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showFontMenu = false }) { Text("Close") }
                            }
                        )
                    }

                    // Row 2: Size + A+/A- + Aa (Case) + Color + Highlight + Align (incl. Justify)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(modifier = Modifier.width(68.dp)) {
                            Column(modifier = Modifier.clickable { showSizeMenu = true }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sizeLabel = if (distinctSizes.size > 1) {
                                        ""
                                    } else {
                                        String.format(java.util.Locale.US, "%.2f", targetStyle.fontSizePt)
                                            .trimEnd('0')
                                            .trimEnd('.')
                                    }
                                    Text(
                                        text = sizeLabel,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.8f))
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
                            }
                            if (showSizeMenu) {
                                var sizeDraft by remember(targetStyle.fontSizePt) {
                                    mutableStateOf(
                                        String.format(java.util.Locale.US, "%.2f", targetStyle.fontSizePt)
                                            .trimEnd('0')
                                            .trimEnd('.')
                                    )
                                }
                                AlertDialog(
                                    onDismissRequest = { showSizeMenu = false },
                                    title = { Text("Font Size (pt)") },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = sizeDraft,
                                                onValueChange = { sizeDraft = it },
                                                label = { Text("Enter any size (4 - 144 pt)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(listOf(8f, 9f, 10f, 11f, 12f, 14f, 16f, 18f, 20f, 24f, 28f, 36f, 48f, 72f)) { sz ->
                                                    FilterChip(
                                                        selected = kotlin.math.abs(targetStyle.fontSizePt - sz) < 0.2f,
                                                        onClick = {
                                                            showSizeMenu = false
                                                            applyStyleChange { it.copy(fontSizePt = sz) }
                                                        },
                                                        label = { Text("${sz.toInt()}") }
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            val parsed = sizeDraft.toFloatOrNull()?.coerceIn(4f, 144f)
                                            if (parsed != null) {
                                                applyStyleChange { it.copy(fontSizePt = parsed) }
                                            }
                                            showSizeMenu = false
                                        }) { Text("Apply") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showSizeMenu = false }) { Text("Cancel") }
                                    }
                                )
                            }
                        }

                        Text(
                            text = "A+",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { applyStyleChange { it.copy(fontSizePt = (it.fontSizePt + 0.5f).coerceIn(4f, 144f)) } }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "A-",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { applyStyleChange { it.copy(fontSizePt = (it.fontSizePt - 0.5f).coerceIn(4f, 144f)) } }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )

                        Box {
                            Text(
                                text = "Aa",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showCaseMenu = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            DropdownMenu(expanded = showCaseMenu, onDismissRequest = { showCaseMenu = false }) {
                                DropdownMenuItem(text = { Text("Sentence case") }, onClick = {
                                    showCaseMenu = false
                                    applyTextTransform { s ->
                                        val lower = s.lowercase()
                                        val firstIdx = lower.indexOfFirst { it.isLetter() }
                                        if (firstIdx >= 0) lower.replaceRange(firstIdx, firstIdx + 1, lower[firstIdx].uppercaseChar().toString())
                                        else lower
                                    }
                                })
                                DropdownMenuItem(text = { Text("lowercase") }, onClick = {
                                    showCaseMenu = false
                                    applyTextTransform { it.lowercase() }
                                })
                                DropdownMenuItem(text = { Text("UPPERCASE") }, onClick = {
                                    showCaseMenu = false
                                    applyTextTransform { it.uppercase() }
                                })
                                DropdownMenuItem(text = { Text("Title Case") }, onClick = {
                                    showCaseMenu = false
                                    applyTextTransform { s ->
                                        s.split(" ").joinToString(" ") { w ->
                                            w.lowercase().replaceFirstChar { ch -> ch.uppercaseChar() }
                                        }
                                    }
                                })
                            }
                        }

                        // Text color swatch
                        if (distinctColors.size > 1) {
                            Column(
                                modifier = Modifier
                                    .size(24.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.8f))
                                    .clickable {
                                        editingSpecificColorArgb = null
                                        showColorRow = !showColorRow
                                    }
                            ) {
                                Row(Modifier.weight(1f).fillMaxWidth()) {
                                    Box(Modifier.weight(1f).fillMaxSize().background(Color(distinctColors[0])))
                                    Box(Modifier.weight(1f).fillMaxSize().background(Color(distinctColors.getOrElse(1) { distinctColors[0] })))
                                }
                                Row(Modifier.weight(1f).fillMaxWidth()) {
                                    Box(Modifier.weight(1f).fillMaxSize().background(Color(distinctColors.getOrElse(2) { distinctColors[0] })))
                                    Box(Modifier.weight(1f).fillMaxSize().background(Color(distinctColors.getOrElse(3) { distinctColors.last() })))
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(Color(targetStyle.colorArgb))
                                    .border(1.dp, Color.White.copy(alpha = 0.8f))
                                    .clickable {
                                        editingSpecificColorArgb = null
                                        showColorRow = !showColorRow
                                    }
                            )
                        }

                        // Text highlight swatch
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(if (targetStyle.highlightColorArgb != 0) Color(targetStyle.highlightColorArgb) else Color.Transparent)
                                    .border(1.dp, Color(0xFFFACC15)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("ab", color = if (targetStyle.highlightColorArgb != 0) Color.Black else Color(0xFFFACC15), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { showHighlightMenu = true }
                            )
                            DropdownMenu(expanded = showHighlightMenu, onDismissRequest = { showHighlightMenu = false }) {
                                listOf(
                                    "None" to 0,
                                    "Yellow" to 0xFFFFFF00.toInt(),
                                    "Green" to 0xFF86EFAC.toInt(),
                                    "Cyan" to 0xFF67E8F9.toInt(),
                                    "Pink" to 0xFFF9A8D4.toInt(),
                                    "Orange" to 0xFFFDBA74.toInt()
                                ).forEach { (label, argb) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            showHighlightMenu = false
                                            applyStyleChange { it.copy(highlightColorArgb = argb) }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Custom Color...") },
                                    onClick = {
                                        showHighlightMenu = false
                                        showCustomHighlightPicker = true
                                    }
                                )
                            }
                        }

                        Box {
                            val alignIcon = when (targetStyle.alignment) {
                                PdfTextAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                PdfTextAlign.CENTER -> Icons.Default.FormatAlignCenter
                                PdfTextAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                                PdfTextAlign.JUSTIFY -> Icons.Default.FormatAlignJustify
                            }
                            IconButton(onClick = { showAlignMenu = true }, modifier = Modifier.size(32.dp)) {
                                Icon(alignIcon, "Align", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = showAlignMenu, onDismissRequest = { showAlignMenu = false }) {
                                DropdownMenuItem(text = { Text("Align Left") }, onClick = {
                                    showAlignMenu = false; applyStyleChange { it.copy(alignment = PdfTextAlign.LEFT) }
                                })
                                DropdownMenuItem(text = { Text("Align Center") }, onClick = {
                                    showAlignMenu = false; applyStyleChange { it.copy(alignment = PdfTextAlign.CENTER) }
                                })
                                DropdownMenuItem(text = { Text("Align Right") }, onClick = {
                                    showAlignMenu = false; applyStyleChange { it.copy(alignment = PdfTextAlign.RIGHT) }
                                })
                                DropdownMenuItem(text = { Text("Justify") }, onClick = {
                                    showAlignMenu = false; applyStyleChange { it.copy(alignment = PdfTextAlign.JUSTIFY) }
                                })
                            }
                        }
                    }

                    if (showColorRow) {
                        ColorPickerDialog(
                            initialColorArgb = editingSpecificColorArgb ?: targetStyle.colorArgb,
                            onColorSelected = { pickedColor ->
                                val oldColor = editingSpecificColorArgb
                                editingSpecificColorArgb = null
                                showColorRow = false
                                if (oldColor != null) {
                                    applyStyleChange { st ->
                                        if (st.colorArgb == oldColor) st.copy(colorArgb = pickedColor) else st
                                    }
                                } else {
                                    applyStyleChange { it.copy(colorArgb = pickedColor) }
                                }
                            },
                            onDismiss = {
                                editingSpecificColorArgb = null
                                showColorRow = false
                            }
                        )
                    }

                    // Row 3: B | I | U | S | Clear Formatting
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FormatToggleChip(Icons.Default.FormatBold, targetStyle.isBold) {
                                applyStyleChange { it.copy(isBold = !it.isBold) }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.Default.FormatItalic, targetStyle.isItalic) {
                                applyStyleChange { it.copy(isItalic = !it.isItalic) }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.Default.FormatUnderlined, targetStyle.isUnderline) {
                                applyStyleChange { it.copy(isUnderline = !it.isUnderline) }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.Default.FormatStrikethrough, targetStyle.isStrikethrough) {
                                applyStyleChange { it.copy(isStrikethrough = !it.isStrikethrough) }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.Default.FormatClear, false) {
                                applyStyleChange {
                                    it.copy(
                                        isBold = false,
                                        isItalic = false,
                                        isUnderline = false,
                                        isStrikethrough = false,
                                        isSuperscript = false,
                                        isSubscript = false,
                                        highlightColorArgb = 0,
                                        shadingColorArgb = 0,
                                        hasBorder = false,
                                        indentPt = 0f,
                                        colorArgb = 0xFF000000.toInt()
                                    )
                                }
                            }
                        }
                    }

                    // Row 3b: Bullets Dropdown | Numbers Dropdown | Indent- | Indent+ | Sort | Shading (incl. Custom) | Border Dropdown
                    val listPrefixRegex = Regex("^([•◦▪➢✓–\\-*]|\\d+[.)]|[a-zA-Z][.)]|[ivxlcdmIVXLCDM]+[.)])\\s+")
                    fun toRoman(num: Int): String {
                        val vals = listOf(1000 to "m", 900 to "cm", 500 to "d", 400 to "cd", 100 to "c", 90 to "xc", 50 to "l", 40 to "xl", 10 to "x", 9 to "ix", 5 to "v", 4 to "iv", 1 to "i")
                        var n = num
                        val sb = StringBuilder()
                        for ((v, sym) in vals) {
                            while (n >= v) { sb.append(sym); n -= v }
                        }
                        return sb.toString()
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Box {
                                FormatToggleChip(Icons.AutoMirrored.Filled.FormatListBulleted, false) {
                                    showBulletMenu = true
                                }
                                DropdownMenu(expanded = showBulletMenu, onDismissRequest = { showBulletMenu = false }) {
                                    DropdownMenuItem(text = { Text("None (Remove)") }, onClick = {
                                        showBulletMenu = false
                                        applyTextTransform { it.replace(listPrefixRegex, "") }
                                    })
                                    listOf(
                                        "•  Solid Dot" to "• ",
                                        "◦  Hollow Circle" to "◦ ",
                                        "▪  Square" to "▪ ",
                                        "➢  Arrow" to "➢ ",
                                        "✓  Checkmark" to "✓ ",
                                        "–  Dash" to "– "
                                    ).forEach { (label, prefix) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            showBulletMenu = false
                                            applyTextTransform { t -> prefix + t.replace(listPrefixRegex, "") }
                                        })
                                    }
                                }
                            }
                        }
                        item {
                            Box {
                                FormatToggleChip(Icons.Default.FormatListNumbered, false) {
                                    showNumberMenu = true
                                }
                                DropdownMenu(expanded = showNumberMenu, onDismissRequest = { showNumberMenu = false }) {
                                    DropdownMenuItem(text = { Text("None (Remove)") }, onClick = {
                                        showNumberMenu = false
                                        applyTextTransform { it.replace(listPrefixRegex, "") }
                                    })
                                    listOf(
                                        "1. 2. 3." to "DOT",
                                        "1) 2) 3)" to "PAREN",
                                        "a. b. c." to "LOWER_ALPHA",
                                        "A. B. C." to "UPPER_ALPHA",
                                        "i. ii. iii." to "ROMAN"
                                    ).forEach { (label, kind) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            showNumberMenu = false
                                            var n = 1
                                            paraList = paraList.mapIndexed { idx, p ->
                                                if (activeParaIndex == -1 || idx == activeParaIndex) {
                                                    val clean = p.text.replace(listPrefixRegex, "")
                                                    val numStr = when (kind) {
                                                        "PAREN" -> "${n++}) "
                                                        "LOWER_ALPHA" -> "${'a' + ((n++ - 1) % 26)}. "
                                                        "UPPER_ALPHA" -> "${'A' + ((n++ - 1) % 26)}. "
                                                        "ROMAN" -> "${toRoman(n++)}. "
                                                        else -> "${n++}. "
                                                    }
                                                    p.copy(text = numStr + clean)
                                                } else p
                                            }
                                            applyStyleChange { it }
                                        })
                                    }
                                }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.AutoMirrored.Filled.FormatIndentDecrease, false) {
                                applyStyleChange { it.copy(indentPt = (it.indentPt - 12f).coerceAtLeast(0f)) }
                            }
                        }
                        item {
                            FormatToggleChip(Icons.AutoMirrored.Filled.FormatIndentIncrease, targetStyle.indentPt > 0f) {
                                applyStyleChange { it.copy(indentPt = (it.indentPt + 12f).coerceAtMost(120f)) }
                            }
                        }
                        item {
                            Box {
                                FormatToggleChip(Icons.Default.SortByAlpha, false) {
                                    showSortMenu = true
                                }
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    DropdownMenuItem(text = { Text("Sort A → Z") }, onClick = {
                                        showSortMenu = false
                                        paraList = paraList.sortedBy { it.text.lowercase() }
                                        applyStyleChange { it }
                                    })
                                    DropdownMenuItem(text = { Text("Sort Z → A") }, onClick = {
                                        showSortMenu = false
                                        paraList = paraList.sortedByDescending { it.text.lowercase() }
                                        applyStyleChange { it }
                                    })
                                }
                            }
                        }
                        item {
                            Box {
                                FormatToggleChip(Icons.Default.FormatColorFill, targetStyle.shadingColorArgb != 0) {
                                    showShadingMenu = true
                                }
                                DropdownMenu(expanded = showShadingMenu, onDismissRequest = { showShadingMenu = false }) {
                                    listOf(
                                        "No Shading" to 0,
                                        "Light Blue" to 0xFFEFF6FF.toInt(),
                                        "Light Gray" to 0xFFF3F4F6.toInt(),
                                        "Light Yellow" to 0xFFFEF9C3.toInt(),
                                        "Light Green" to 0xFFDCFCE7.toInt()
                                    ).forEach { (label, argb) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                showShadingMenu = false
                                                applyStyleChange { it.copy(shadingColorArgb = argb) }
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Custom Color...") },
                                        onClick = {
                                            showShadingMenu = false
                                            showCustomFillPicker = true
                                        }
                                    )
                                }
                            }
                        }
                        item {
                            Box {
                                FormatToggleChip(Icons.Default.BorderAll, targetStyle.hasBorder || targetStyle.borderStyle != "NONE") {
                                    showBorderMenu = true
                                }
                                DropdownMenu(expanded = showBorderMenu, onDismissRequest = { showBorderMenu = false }) {
                                    listOf(
                                        "No Border" to "NONE",
                                        "Box Border" to "BOX",
                                        "Bottom Border" to "BOTTOM",
                                        "Top Border" to "TOP",
                                        "Left Border" to "LEFT",
                                        "Right Border" to "RIGHT",
                                        "Thick Box Border" to "THICK"
                                    ).forEach { (label, bStyle) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                showBorderMenu = false
                                                applyStyleChange { it.copy(hasBorder = bStyle != "NONE", borderStyle = bStyle) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showCustomFillPicker) {
                        ColorPickerDialog(
                            initialColorArgb = if (targetStyle.shadingColorArgb != 0) targetStyle.shadingColorArgb else 0xFFEFF6FF.toInt(),
                            onColorSelected = { pickedColor ->
                                showCustomFillPicker = false
                                applyStyleChange { it.copy(shadingColorArgb = pickedColor) }
                            },
                            onDismiss = { showCustomFillPicker = false }
                        )
                    }
                    if (showCustomHighlightPicker) {
                        ColorPickerDialog(
                            initialColorArgb = if (targetStyle.highlightColorArgb != 0) targetStyle.highlightColorArgb else 0xFFFFFF00.toInt(),
                            onColorSelected = { pickedColor ->
                                showCustomHighlightPicker = false
                                applyStyleChange { it.copy(highlightColorArgb = pickedColor) }
                            },
                            onDismiss = { showCustomHighlightPicker = false }
                        )
                    }

                    // Row 4: Line Spacing & Paragraph Spacing
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val lineLabel = String.format(java.util.Locale.US, "%.2f", targetStyle.lineSpacing)
                                .trimEnd('0')
                                .trimEnd('.')
                            UnderlinedMetricDropdown(
                                label = "Line",
                                valueText = lineLabel,
                                onClick = { showSpacingMenu = true }
                            )
                            if (showSpacingMenu) {
                                NumericMetricInputDialog(
                                    title = "Line Spacing",
                                    inputLabel = "Enter value (0 = normal, or 0.5 - 3.0)",
                                    currentValue = targetStyle.lineSpacing,
                                    presets = listOf(0f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f),
                                    isInteger = false,
                                    minVal = 0f,
                                    maxVal = 3.0f,
                                    onApply = { v -> applyStyleChange { it.copy(lineSpacing = v) } },
                                    onDismiss = { showSpacingMenu = false }
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            val paraLabel = String.format(java.util.Locale.US, "%.2f", targetStyle.paragraphSpacingPt)
                                .trimEnd('0')
                                .trimEnd('.')
                            UnderlinedMetricDropdown(
                                label = "Para",
                                valueText = paraLabel,
                                onClick = { showParaSpaceMenu = true }
                            )
                            if (showParaSpaceMenu) {
                                NumericMetricInputDialog(
                                    title = "Paragraph Spacing (pt)",
                                    inputLabel = "Enter spacing (0 - 72 pt)",
                                    currentValue = targetStyle.paragraphSpacingPt,
                                    presets = listOf(0f, 0.5f, 1f, 1.2f, 2.88f, 4f, 6f, 8f, 12f),
                                    isInteger = false,
                                    minVal = 0f,
                                    maxVal = 72f,
                                    onApply = { v -> applyStyleChange { it.copy(paragraphSpacingPt = v) } },
                                    onDismiss = { showParaSpaceMenu = false }
                                )
                            }
                        }
                    }

                    // Row 5: Horizontal Scale (%) & Character Spacing (VA)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val scaleLabel = String.format(java.util.Locale.US, "%.1f", targetStyle.horizontalScalePct)
                                .trimEnd('0')
                                .trimEnd('.')
                            UnderlinedMetricDropdown(
                                label = "Scale",
                                valueText = scaleLabel,
                                onClick = { showHScaleMenu = true }
                            )
                            if (showHScaleMenu) {
                                NumericMetricInputDialog(
                                    title = "Horizontal Scale (%)",
                                    inputLabel = "Enter scale (50 - 200%)",
                                    currentValue = targetStyle.horizontalScalePct,
                                    presets = listOf(80f, 90f, 100f, 110f, 120f),
                                    isInteger = true,
                                    minVal = 50f,
                                    maxVal = 200f,
                                    onApply = { v -> applyStyleChange { it.copy(horizontalScalePct = v) } },
                                    onDismiss = { showHScaleMenu = false }
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            val vaLabel = String.format(java.util.Locale.US, "%.2f", targetStyle.charSpacing)
                                .trimEnd('0')
                                .trimEnd('.')
                            UnderlinedMetricDropdown(
                                label = "VA",
                                valueText = vaLabel,
                                onClick = { showCharSpaceMenu = true }
                            )
                            if (showCharSpaceMenu) {
                                NumericMetricInputDialog(
                                    title = "Character Spacing (VA)",
                                    inputLabel = "Enter spacing (-5 to 20)",
                                    currentValue = targetStyle.charSpacing,
                                    presets = listOf(-1f, 0f, 1f, 2f, 4f),
                                    isInteger = false,
                                    minVal = -5f,
                                    maxVal = 20f,
                                    onApply = { v -> applyStyleChange { it.copy(charSpacing = v) } },
                                    onDismiss = { showCharSpaceMenu = false }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                }
            }
            if (isInlineDocked) {
                Surface(
                    color = Color(0xFF1E222B),
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                ) {
                    formatContent()
                }
            } else {
                ModalBottomSheet(
                    onDismissRequest = { onDismiss() },
                    containerColor = Color(0xFF262626),
                    contentColor = Color.White
                ) {
                    formatContent()
                }
            }
        }
    }
}


@Composable
private fun ViewSettingRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) ActiveAccent else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(16.dp))
        Text(label, color = tint, modifier = Modifier.weight(1f), fontSize = 15.sp)
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = "Selected", tint = ActiveAccent)
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    icon: ImageVector,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, modifier = Modifier.weight(1f), fontSize = 15.sp)
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun AdobeStyleBottomBar(
    activeTool: AnnotationTool,
    onEditPdf: () -> Unit,
    onHighlight: () -> Unit,
    onDraw: () -> Unit,
    onComment: () -> Unit,
    onFillSign: () -> Unit,
    onExportPdf: () -> Unit,
    onMoreTools: () -> Unit
) {
    Surface(color = BarDarkBg) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top
        ) {
            BottomBarItem(
                label = "Edit",
                icon = Icons.Default.Edit,
                selected = activeTool == AnnotationTool.TEXT_BOX ||
                    activeTool == AnnotationTool.EDIT_EXISTING_TEXT,
                onClick = onEditPdf
            )
            BottomBarItem(
                label = "Markup",
                icon = Icons.Default.Highlight,
                selected = activeTool == AnnotationTool.HIGHLIGHT ||
                    activeTool == AnnotationTool.UNDERLINE ||
                    activeTool == AnnotationTool.STRIKETHROUGH,
                onClick = onHighlight
            )
            BottomBarItem(
                label = "Draw",
                icon = Icons.Default.Brush,
                selected = activeTool == AnnotationTool.INK,
                onClick = onDraw
            )
            BottomBarItem(
                label = "Note",
                icon = Icons.Default.ChatBubbleOutline,
                selected = activeTool == AnnotationTool.STICKY_NOTE,
                onClick = onComment
            )
            BottomBarItem(
                label = "Fill & Sign",
                icon = Icons.Default.Draw,
                selected = false,
                onClick = onFillSign
            )
            BottomBarItem(
                label = "Export",
                icon = Icons.Default.PictureAsPdf,
                selected = false,
                onClick = onExportPdf
            )
            BottomBarItem(
                label = "More",
                icon = Icons.Outlined.Apps,
                selected = false,
                onClick = onMoreTools
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) ActiveAccent else Color.White.copy(alpha = 0.92f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun UnderlinedMetricDropdown(
    label: String,
    valueText: String,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = valueText,
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.8f))
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
    }
}

@Composable
private fun NumericMetricInputDialog(
    title: String,
    inputLabel: String,
    currentValue: Float,
    presets: List<Float>,
    isInteger: Boolean,
    minVal: Float,
    maxVal: Float,
    onApply: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val formatVal: (Float) -> String = { v ->
        if (isInteger) "${v.toInt()}"
        else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    }
    var draft by remember(currentValue) { mutableStateOf(formatVal(currentValue)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(inputLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        FilterChip(
                            selected = kotlin.math.abs(currentValue - preset) < 0.05f,
                            onClick = {
                                onApply(preset)
                                onDismiss()
                            },
                            label = { Text(formatVal(preset)) }
                        )
                    }
                }
            }

        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = draft.toFloatOrNull()?.coerceIn(minVal, maxVal)
                if (parsed != null) {
                    onApply(parsed)
                }
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FormatToggleChip(
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ActiveAccent else PillDarkBg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .size(38.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.Black else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private enum class DragMode {
    NONE, MOVE, TL, TC, TR, ML, MR, BL, BC, BR
}

@Composable
private fun PdfPageCanvasItem(
    pageIndex: Int,
    bitmap: Bitmap?,
    nightMode: Boolean,
    zoomScale: Float = 1f,
    activeTool: AnnotationTool,
    activeColorArgb: Int,
    overlays: List<PdfOverlay>,
    textBlocks: List<PdfTextBlock>,
    selectedBlockId: String?,
    multiSelectedBlockIds: Set<String> = emptySet(),
    graphicObjects: List<PdfGraphicObject>,
    selectedObjectId: String?,
    multiSelectedObjectIds: Set<String> = emptySet(),
    isInlineEditing: Boolean,
    isMoveMode: Boolean = false,
    isObjectMoveMode: Boolean = false,
    isImageMoveMode: Boolean = false,
    detectedTables: List<PdfDetectedTable> = emptyList(),
    movingTableId: String? = null,
    selectedImageOverlayId: String? = null,
    isTapPlacementActive: Boolean = false,
    isHeaderFooterMode: Boolean = false,
    isHfPageIncluded: Boolean = true,
    hfActiveZone: String? = null,
    detectedPageNumberRect: RectF? = null,
    isNumMoveMode: Boolean = false,
    onMovePageNumberRect: (RectF) -> Unit = {},
    headerBottomNorm: Float = 0.11f,
    footerTopNorm: Float = 0.89f,
    onTapHeaderFooterZone: (Boolean) -> Unit = {},
    watermarkPreviewConfig: WatermarkConfig? = null,
    isWatermarkPageIncluded: Boolean = true,
    isWatermarkMoveMode: Boolean = false,
    watermarkInlineEditing: Boolean = false,
    onWatermarkDrag: (Float, Float) -> Unit = { _, _ -> },
    onWatermarkRotate: (Float) -> Unit = {},
    onWatermarkScale: (Float) -> Unit = {},
    onWatermarkInlineTap: () -> Unit = {},
    onWatermarkInlineTextChange: (String) -> Unit = {},
    pageLinks: List<PdfLinkAnnotation> = emptyList(),
    isLinkMode: Boolean = false,
    activeLinkDraft: LinkDraftConfig? = null,
    onSelectExistingLink: (PdfLinkAnnotation) -> Unit = {},
    onLinkRectChange: (RectF) -> Unit = {},
    onTapLink: (PdfLinkAnnotation) -> Unit = {},
    onTapTable: (PdfDetectedTable) -> Unit = {},
    onMoveOrResizeTable: (PdfDetectedTable, RectF) -> Unit = { _, _ -> },
    onSelectImageOverlay: (String?) -> Unit = {},
    onMoveOrResizeImageOverlay: (String, RectF, Boolean) -> Unit = { _, _, _ -> },
    drawStrokeWidthNorm: Float = 0.005f,
    isDrawEraser: Boolean = false,
    drawMode: String = "PEN",
    onEraseAt: (Float, Float) -> Unit = { _, _ -> },
    onTapNoteOverlay: (PdfOverlay.BoxAnnotation) -> Unit = {},
    onAddOverlay: (PdfOverlay) -> Unit,
    onTapText: (Float, Float) -> Unit,
    onSelectTextBlock: (PdfTextBlock?) -> Unit,
    onDoubleTapTextBlock: (PdfTextBlock, Float, Float) -> Unit,
    pendingDoubleTapPosNorm: Pair<Float, Float>? = null,
    onConsumeDoubleTapPos: () -> Unit = {},
    onInlineTextChange: (PdfTextBlock, String) -> Unit,
    onInlineSelectionChange: (TextRange) -> Unit = {},
    onMoveOrResizeBlock: (PdfTextBlock, RectF, Boolean) -> Unit,
    onSelectGraphicObject: (PdfGraphicObject?) -> Unit,
    onMoveOrResizeObject: (PdfGraphicObject, RectF, Boolean) -> Unit,
    onDrawNote: (RectF) -> Unit
) {
    val pageContext = LocalContext.current
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var dragPoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var dragStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dragEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    var activeDragMode by remember { mutableStateOf(DragMode.NONE) }
    var activeDragBlock by remember { mutableStateOf<PdfTextBlock?>(null) }
    var activeDragObj by remember { mutableStateOf<PdfGraphicObject?>(null) }
    var activeDragTable by remember { mutableStateOf<PdfDetectedTable?>(null) }
    var activeDragImageId by remember { mutableStateOf<String?>(null) }
    var activeDragNumRect by remember { mutableStateOf<RectF?>(null) }
    var dragInitialRect by remember { mutableStateOf<RectF?>(null) }
    var dragCurrentRect by remember { mutableStateOf<RectF?>(null) }
    var dragGroupOffset by remember { mutableStateOf<Offset?>(null) }
    var dragGroupBounds by remember { mutableStateOf<RectF?>(null) }
    var pushedDragUndo by remember { mutableStateOf(false) }

    val aspect = if (bitmap != null && bitmap.height > 0) bitmap.width.toFloat() / bitmap.height else 0.707f
    val invertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val currentTextBlocks by rememberUpdatedState(textBlocks)
    val currentOverlays by rememberUpdatedState(overlays)
    val currentIsHfPageIncluded by rememberUpdatedState(isHfPageIncluded)
    val currentGraphicObjects by rememberUpdatedState(graphicObjects)
    val currentSelectedObjectId by rememberUpdatedState(selectedObjectId)
    val currentMultiSelectedObjIds by rememberUpdatedState(multiSelectedObjectIds)
    val currentOnSelectGraphicObject by rememberUpdatedState(onSelectGraphicObject)
    val currentOnMoveOrResizeObject by rememberUpdatedState(onMoveOrResizeObject)
    val currentSelectedBlockId by rememberUpdatedState(selectedBlockId)

    fun isObjectDeleted(obj: PdfGraphicObject): Boolean {
        val edited = currentOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
        return edited?.isDeleted == true
    }

    fun baseObjRectFor(obj: PdfGraphicObject): RectF {
        val edited = currentOverlays.filterIsInstance<PdfOverlay.MoveGraphicObject>()
            .lastOrNull { it.objectId == obj.id }
        return edited?.targetRect ?: obj.rect
    }

    fun effectiveObjRectFor(obj: PdfGraphicObject): RectF {
        val gOff = dragGroupOffset
        if (gOff != null && activeDragObj != null && obj.id in currentMultiSelectedObjIds) {
            val base = baseObjRectFor(obj)
            return RectF(base.left + gOff.x, base.top + gOff.y, base.right + gOff.x, base.bottom + gOff.y)
        }
        if (activeDragObj?.id == obj.id && dragCurrentRect != null) {
            return dragCurrentRect!!
        }
        return baseObjRectFor(obj)
    }
    val currentMultiSelectedIds by rememberUpdatedState(multiSelectedBlockIds)
    val currentIsMoveMode by rememberUpdatedState(isMoveMode)
    val currentIsObjectMoveMode by rememberUpdatedState(isObjectMoveMode)
    val currentIsImageMoveMode by rememberUpdatedState(isImageMoveMode)
    val currentIsNumMoveMode by rememberUpdatedState(isNumMoveMode)
    val currentDetectedPageNumberRect by rememberUpdatedState(detectedPageNumberRect)
    val currentOnMovePageNumberRect by rememberUpdatedState(onMovePageNumberRect)
    val currentDetectedTables by rememberUpdatedState(detectedTables)
    val currentMovingTableId by rememberUpdatedState(movingTableId)
    val currentOnTapTable by rememberUpdatedState(onTapTable)
    val currentOnMoveOrResizeTable by rememberUpdatedState(onMoveOrResizeTable)
    val currentSelectedImageId by rememberUpdatedState(selectedImageOverlayId)
    val currentOnSelectImageOverlay by rememberUpdatedState(onSelectImageOverlay)
    val currentOnMoveOrResizeImageOverlay by rememberUpdatedState(onMoveOrResizeImageOverlay)
    val currentOnSelectTextBlock by rememberUpdatedState(onSelectTextBlock)
    val currentOnDoubleTapTextBlock by rememberUpdatedState(onDoubleTapTextBlock)
    val currentOnMoveOrResizeBlock by rememberUpdatedState(onMoveOrResizeBlock)
    val pageDensity = LocalDensity.current
    val pageHaptic = LocalHapticFeedback.current

    fun isBlockDeleted(block: PdfTextBlock): Boolean {
        val edited = currentOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .lastOrNull { it.blockId == block.id }
        return edited != null && edited.newText.isEmpty() && edited.paragraphs.isEmpty()
    }

    fun baseRectFor(block: PdfTextBlock): RectF {
        val edited = currentOverlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
            .lastOrNull { it.blockId == block.id }
        return edited?.targetRect ?: block.rect
    }

    fun effectiveRectFor(block: PdfTextBlock): RectF {
        val gOff = dragGroupOffset
        if (gOff != null && block.id in currentMultiSelectedIds) {
            val base = baseRectFor(block)
            return RectF(base.left + gOff.x, base.top + gOff.y, base.right + gOff.x, base.bottom + gOff.y)
        }
        if (activeDragBlock?.id == block.id && dragCurrentRect != null) {
            return dragCurrentRect!!
        }
        return baseRectFor(block)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clipToBounds()
            .background(Color.White)
            .onSizeChanged { boxSize = it }
            .let { mod ->
                if (isTapPlacementActive) {
                    mod.pointerInput(isTapPlacementActive) {
                        detectTapGestures { offset ->
                            val x = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 0.95f)
                            val y = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0.04f, 0.95f)
                            onTapText(x, y)
                        }
                    }
                } else if (currentSelectedImageId != null) {
                    mod
                        .pointerInput(currentSelectedImageId) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val hitImg = currentOverlays.filterIsInstance<PdfOverlay.ImageOverlay>()
                                    .lastOrNull { nx in it.rect.left..it.rect.right && ny in it.rect.top..it.rect.bottom }
                                currentOnSelectImageOverlay(hitImg?.id)
                            }
                        }
                        .pointerInput(currentSelectedImageId) {
                            val handleHitPx = with(pageDensity) { 26.dp.toPx() }
                            detectDragGestures(
                                onDragStart = { start ->
                                    val img = currentOverlays.filterIsInstance<PdfOverlay.ImageOverlay>()
                                        .firstOrNull { it.id == currentSelectedImageId } ?: return@detectDragGestures
                                    val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                    val bhPx = boxSize.height.coerceAtLeast(1).toFloat()
                                    val r = img.rect
                                    val leftPx = r.left * bwPx
                                    val topPx = r.top * bhPx
                                    val rightPx = r.right * bwPx
                                    val bottomPx = r.bottom * bhPx
                                    val corners = listOf(
                                        DragMode.TL to Offset(leftPx, topPx),
                                        DragMode.TR to Offset(rightPx, topPx),
                                        DragMode.BL to Offset(leftPx, bottomPx),
                                        DragMode.BR to Offset(rightPx, bottomPx)
                                    )
                                    val nearest = corners.minByOrNull { (_, pt) -> kotlin.math.hypot(start.x - pt.x, start.y - pt.y) }
                                    val nearestDist = nearest?.let { (_, pt) -> kotlin.math.hypot(start.x - pt.x, start.y - pt.y) } ?: Float.MAX_VALUE
                                    val moveMargin = if (currentIsImageMoveMode) 28f else 16f
                                    val mode = when {
                                        !currentIsImageMoveMode && nearest != null && nearestDist <= handleHitPx -> nearest.first
                                        start.x in (leftPx - moveMargin)..(rightPx + moveMargin) && start.y in (topPx - moveMargin)..(bottomPx + moveMargin) -> DragMode.MOVE
                                        else -> DragMode.NONE
                                    }
                                    if (mode != DragMode.NONE) {
                                        activeDragMode = mode
                                        activeDragImageId = img.id
                                        dragInitialRect = RectF(r)
                                        dragCurrentRect = RectF(r)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val cur = dragCurrentRect ?: return@detectDragGestures
                                    if (activeDragImageId == null || activeDragMode == DragMode.NONE) return@detectDragGestures
                                    change.consume()
                                    val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                    val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                    val minS = 0.05f
                                    val next = RectF(cur)
                                    when (activeDragMode) {
                                        DragMode.MOVE -> {
                                            val w = cur.width()
                                            val h = cur.height()
                                            val nl = (cur.left + dx).coerceIn(0f, 1f - w)
                                            val nt = (cur.top + dy).coerceIn(0f, 1f - h)
                                            next.set(nl, nt, nl + w, nt + h)
                                        }
                                        DragMode.TL -> {
                                            next.left = (cur.left + dx).coerceIn(0f, cur.right - minS)
                                            next.top = (cur.top + dy).coerceIn(0f, cur.bottom - minS)
                                        }
                                        DragMode.TR -> {
                                            next.right = (cur.right + dx).coerceIn(cur.left + minS, 1f)
                                            next.top = (cur.top + dy).coerceIn(0f, cur.bottom - minS)
                                        }
                                        DragMode.BL -> {
                                            next.left = (cur.left + dx).coerceIn(0f, cur.right - minS)
                                            next.bottom = (cur.bottom + dy).coerceIn(cur.top + minS, 1f)
                                        }
                                        DragMode.BR -> {
                                            next.right = (cur.right + dx).coerceIn(cur.left + minS, 1f)
                                            next.bottom = (cur.bottom + dy).coerceIn(cur.top + minS, 1f)
                                        }
                                        else -> {}
                                    }
                                    dragCurrentRect = next
                                },
                                onDragCancel = {
                                    activeDragMode = DragMode.NONE
                                    activeDragImageId = null
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                },
                                onDragEnd = {
                                    val imgId = activeDragImageId
                                    val finalRect = dragCurrentRect
                                    if (imgId != null && finalRect != null && activeDragMode != DragMode.NONE) {
                                        currentOnMoveOrResizeImageOverlay(imgId, RectF(finalRect), true)
                                    }
                                    activeDragMode = DragMode.NONE
                                    activeDragImageId = null
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                }
                            )
                        }
                } else if (activeTool == AnnotationTool.EDIT_TABLES) {
                    mod.pointerInput(activeTool, movingTableId) {
                        if (currentMovingTableId != null) {
                            val handleHitPx = with(pageDensity) { 26.dp.toPx() }
                            detectDragGestures(
                                onDragStart = { start ->
                                    val tbl = currentDetectedTables.firstOrNull { it.id == currentMovingTableId } ?: return@detectDragGestures
                                    val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                    val bhPx = boxSize.height.coerceAtLeast(1).toFloat()
                                    val r = tbl.rect
                                    val leftPx = r.left * bwPx
                                    val topPx = r.top * bhPx
                                    val rightPx = r.right * bwPx
                                    val bottomPx = r.bottom * bhPx
                                    val corners = listOf(
                                        DragMode.TL to Offset(leftPx, topPx),
                                        DragMode.TR to Offset(rightPx, topPx),
                                        DragMode.BL to Offset(leftPx, bottomPx),
                                        DragMode.BR to Offset(rightPx, bottomPx)
                                    )
                                    val nearest = corners.minByOrNull { (_, pt) -> kotlin.math.hypot(start.x - pt.x, start.y - pt.y) }
                                    val nearestDist = nearest?.let { (_, pt) -> kotlin.math.hypot(start.x - pt.x, start.y - pt.y) } ?: Float.MAX_VALUE
                                    val moveMargin = if (currentIsImageMoveMode) 28f else 16f
                                    val mode = when {
                                        !currentIsImageMoveMode && nearest != null && nearestDist <= handleHitPx -> nearest.first
                                        start.x in (leftPx - moveMargin)..(rightPx + moveMargin) && start.y in (topPx - moveMargin)..(bottomPx + moveMargin) -> DragMode.MOVE
                                        else -> DragMode.NONE
                                    }
                                    if (mode != DragMode.NONE) {
                                        activeDragMode = mode
                                        activeDragTable = tbl
                                        dragInitialRect = RectF(r)
                                        dragCurrentRect = RectF(r)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val cur = dragCurrentRect ?: return@detectDragGestures
                                    if (activeDragTable == null || activeDragMode == DragMode.NONE) return@detectDragGestures
                                    change.consume()
                                    val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                    val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                    val minW = 0.15f
                                    val minH = 0.06f
                                    val next = RectF(cur)
                                    when (activeDragMode) {
                                        DragMode.MOVE -> {
                                            val w = cur.width()
                                            val h = cur.height()
                                            val nl = (cur.left + dx).coerceIn(0f, 1f - w)
                                            val nt = (cur.top + dy).coerceIn(0f, 1f - h)
                                            next.set(nl, nt, nl + w, nt + h)
                                        }
                                        DragMode.TL -> {
                                            next.left = (cur.left + dx).coerceIn(0f, cur.right - minW)
                                            next.top = (cur.top + dy).coerceIn(0f, cur.bottom - minH)
                                        }
                                        DragMode.TR -> {
                                            next.right = (cur.right + dx).coerceIn(cur.left + minW, 1f)
                                            next.top = (cur.top + dy).coerceIn(0f, cur.bottom - minH)
                                        }
                                        DragMode.BL -> {
                                            next.left = (cur.left + dx).coerceIn(0f, cur.right - minW)
                                            next.bottom = (cur.bottom + dy).coerceIn(cur.top + minH, 1f)
                                        }
                                        DragMode.BR -> {
                                            next.right = (cur.right + dx).coerceIn(cur.left + minW, 1f)
                                            next.bottom = (cur.bottom + dy).coerceIn(cur.top + minH, 1f)
                                        }
                                        else -> {}
                                    }
                                    dragCurrentRect = next
                                },
                                onDragCancel = {
                                    activeDragMode = DragMode.NONE
                                    activeDragTable = null
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                },
                                onDragEnd = {
                                    val tbl = activeDragTable
                                    val finalRect = dragCurrentRect
                                    if (tbl != null && finalRect != null && activeDragMode != DragMode.NONE) {
                                        currentOnMoveOrResizeTable(tbl, RectF(finalRect))
                                    }
                                    activeDragMode = DragMode.NONE
                                    activeDragTable = null
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                }
                            )
                        } else {
                            detectTapGestures { offset ->
                                val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val hit = currentDetectedTables.firstOrNull { tbl ->
                                    nx in tbl.rect.left..tbl.rect.right && ny in tbl.rect.top..tbl.rect.bottom
                                }
                                if (hit != null) currentOnTapTable(hit)
                            }
                        }
                    }
                } else if (activeTool == AnnotationTool.EDIT_OBJECTS || (isHeaderFooterMode && selectedObjectId != null)) {
                    mod
                        .pointerInput(activeTool) {
                            val tapMarginPx = with(pageDensity) { 12.dp.toPx() }
                            detectTapGestures { offset ->
                                val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                val bhPx = boxSize.height.coerceAtLeast(1).toFloat()
                                val hit = currentGraphicObjects.filter { obj ->
                                    if (isObjectDeleted(obj)) return@filter false
                                    val r = effectiveObjRectFor(obj)
                                    offset.x in (r.left * bwPx - tapMarginPx)..(r.right * bwPx + tapMarginPx) &&
                                        offset.y in (r.top * bhPx - tapMarginPx)..(r.bottom * bhPx + tapMarginPx)
                                }.minByOrNull { obj ->
                                    val r = effectiveObjRectFor(obj)
                                    r.width() * r.height()
                                }
                                currentOnSelectGraphicObject(hit)
                            }
                        }
                        .pointerInput(activeTool) {
                            val handleHitRadiusPx = with(pageDensity) { 26.dp.toPx() }
                            val moveMarginPx = with(pageDensity) { 14.dp.toPx() }
                            val moveModeMarginPx = with(pageDensity) { 28.dp.toPx() }
                            detectDragGestures(
                                onDragStart = { start ->
                                    val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                    val bhPx = boxSize.height.coerceAtLeast(1).toFloat()
                                    if (currentIsObjectMoveMode && currentMultiSelectedObjIds.size > 1) {
                                        val groupObjs = currentGraphicObjects.filter {
                                            it.id in currentMultiSelectedObjIds && !isObjectDeleted(it)
                                        }
                                        val touched = groupObjs.firstOrNull { obj ->
                                            val r = baseObjRectFor(obj)
                                            start.x in (r.left * bwPx - moveModeMarginPx)..(r.right * bwPx + moveModeMarginPx) &&
                                                start.y in (r.top * bhPx - moveModeMarginPx)..(r.bottom * bhPx + moveModeMarginPx)
                                        }
                                        if (touched != null) {
                                            val minL = groupObjs.minOf { baseObjRectFor(it).left }
                                            val minT = groupObjs.minOf { baseObjRectFor(it).top }
                                            val maxR = groupObjs.maxOf { baseObjRectFor(it).right }
                                            val maxB = groupObjs.maxOf { baseObjRectFor(it).bottom }
                                            activeDragMode = DragMode.MOVE
                                            activeDragObj = touched
                                            dragGroupBounds = RectF(minL, minT, maxR, maxB)
                                            dragGroupOffset = Offset.Zero
                                            dragCurrentRect = null
                                            pushedDragUndo = false
                                        }
                                        return@detectDragGestures
                                    }
                                    val sel = currentGraphicObjects.firstOrNull { it.id == currentSelectedObjectId && !isObjectDeleted(it) }
                                        ?: return@detectDragGestures
                                    val r = effectiveObjRectFor(sel)
                                    val leftPx = r.left * bwPx
                                    val topPx = r.top * bhPx
                                    val rightPx = r.right * bwPx
                                    val bottomPx = r.bottom * bhPx
                                    val cxPx = (leftPx + rightPx) / 2f
                                    val cyPx = (topPx + bottomPx) / 2f

                                    val handleCandidates = listOf(
                                        DragMode.TL to Offset(leftPx, topPx),
                                        DragMode.TC to Offset(cxPx, topPx),
                                        DragMode.TR to Offset(rightPx, topPx),
                                        DragMode.ML to Offset(leftPx, cyPx),
                                        DragMode.MR to Offset(rightPx, cyPx),
                                        DragMode.BL to Offset(leftPx, bottomPx),
                                        DragMode.BC to Offset(cxPx, bottomPx),
                                        DragMode.BR to Offset(rightPx, bottomPx)
                                    )
                                    val nearestHandle = handleCandidates.minByOrNull { (_, hp) ->
                                        kotlin.math.hypot(start.x - hp.x, start.y - hp.y)
                                    }
                                    val nearestDist = nearestHandle?.let { (_, hp) ->
                                        kotlin.math.hypot(start.x - hp.x, start.y - hp.y)
                                    } ?: Float.MAX_VALUE

                                    val activeMoveMargin = if (currentIsObjectMoveMode) moveModeMarginPx else moveMarginPx
                                    val mode = when {
                                        !currentIsObjectMoveMode && nearestHandle != null && nearestDist <= handleHitRadiusPx -> nearestHandle.first
                                        start.x in (leftPx - activeMoveMargin)..(rightPx + activeMoveMargin) &&
                                            start.y in (topPx - activeMoveMargin)..(bottomPx + activeMoveMargin) -> DragMode.MOVE
                                        else -> DragMode.NONE
                                    }
                                    if (mode != DragMode.NONE) {
                                        activeDragMode = mode
                                        activeDragObj = sel
                                        dragCurrentRect = RectF(r)
                                        pushedDragUndo = false
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    if (activeDragObj == null || activeDragMode == DragMode.NONE) return@detectDragGestures
                                    val gOff = dragGroupOffset
                                    val gBounds = dragGroupBounds
                                    if (gOff != null && gBounds != null) {
                                        change.consume()
                                        val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                        val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                        val nx = (gOff.x + dx).coerceIn(-gBounds.left, 1f - gBounds.right)
                                        val ny = (gOff.y + dy).coerceIn(-gBounds.top, 1f - gBounds.bottom)
                                        dragGroupOffset = Offset(nx, ny)
                                        return@detectDragGestures
                                    }
                                    val cur = dragCurrentRect ?: return@detectDragGestures
                                    change.consume()
                                    val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                    val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                    val minSize = 0.005f
                                    val updated = RectF(cur)
                                    when (activeDragMode) {
                                        DragMode.MOVE -> {
                                            val w = updated.width(); val h = updated.height()
                                            updated.left = (updated.left + dx).coerceIn(0f, 1f - w)
                                            updated.top = (updated.top + dy).coerceIn(0f, 1f - h)
                                            updated.right = updated.left + w; updated.bottom = updated.top + h
                                        }
                                        DragMode.TL -> { updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize); updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize) }
                                        DragMode.TC -> { updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize) }
                                        DragMode.TR -> { updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f); updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize) }
                                        DragMode.ML -> { updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize) }
                                        DragMode.MR -> { updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f) }
                                        DragMode.BL -> { updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize); updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f) }
                                        DragMode.BC -> { updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f) }
                                        DragMode.BR -> { updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f); updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f) }
                                        DragMode.NONE -> Unit
                                    }
                                    dragCurrentRect = updated
                                },
                                onDragEnd = {
                                    val gOff = dragGroupOffset
                                    if (gOff != null && (gOff.x != 0f || gOff.y != 0f)) {
                                        val groupObjs = currentGraphicObjects.filter {
                                            it.id in currentMultiSelectedObjIds && !isObjectDeleted(it)
                                        }
                                        groupObjs.forEachIndexed { idx, obj ->
                                            val base = baseObjRectFor(obj)
                                            val shifted = RectF(
                                                base.left + gOff.x,
                                                base.top + gOff.y,
                                                base.right + gOff.x,
                                                base.bottom + gOff.y
                                            )
                                            currentOnMoveOrResizeObject(obj, shifted, idx == 0)
                                        }
                                    } else {
                                        val obj = activeDragObj
                                        val finalRect = dragCurrentRect
                                        if (obj != null && finalRect != null && activeDragMode != DragMode.NONE) {
                                            currentOnMoveOrResizeObject(obj, RectF(finalRect), true)
                                        }
                                    }
                                    activeDragMode = DragMode.NONE; activeDragObj = null; dragCurrentRect = null; dragGroupOffset = null; dragGroupBounds = null; pushedDragUndo = false
                                },
                                onDragCancel = {
                                    val gOff = dragGroupOffset
                                    if (gOff != null && (gOff.x != 0f || gOff.y != 0f)) {
                                        val groupObjs = currentGraphicObjects.filter {
                                            it.id in currentMultiSelectedObjIds && !isObjectDeleted(it)
                                        }
                                        groupObjs.forEachIndexed { idx, obj ->
                                            val base = baseObjRectFor(obj)
                                            val shifted = RectF(
                                                base.left + gOff.x,
                                                base.top + gOff.y,
                                                base.right + gOff.x,
                                                base.bottom + gOff.y
                                            )
                                            currentOnMoveOrResizeObject(obj, shifted, idx == 0)
                                        }
                                    } else {
                                        val obj = activeDragObj
                                        val finalRect = dragCurrentRect
                                        if (obj != null && finalRect != null && activeDragMode != DragMode.NONE) {
                                            currentOnMoveOrResizeObject(obj, RectF(finalRect), true)
                                        }
                                    }
                                    activeDragMode = DragMode.NONE; activeDragObj = null; dragCurrentRect = null; dragGroupOffset = null; dragGroupBounds = null; pushedDragUndo = false
                                }
                            )
                        }
                } else if (activeTool == AnnotationTool.EDIT_EXISTING_TEXT || (isHeaderFooterMode && selectedBlockId != null)) {
                    mod
                        .pointerInput(activeTool) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val hit = currentTextBlocks.filter { b ->
                                        if (isBlockDeleted(b)) return@filter false
                                        val r = effectiveRectFor(b)
                                        nx in r.left..r.right && ny in r.top..r.bottom
                                    }.minByOrNull { b ->
                                        val r = effectiveRectFor(b)
                                        r.width() * r.height()
                                    }
                                    currentOnSelectTextBlock(hit)
                                },
                                onDoubleTap = { offset ->
                                    val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val hit = currentTextBlocks.filter { b ->
                                        if (isBlockDeleted(b)) return@filter false
                                        val r = effectiveRectFor(b)
                                        nx in r.left..r.right && ny in r.top..r.bottom
                                    }.minByOrNull { b ->
                                        val r = effectiveRectFor(b)
                                        r.width() * r.height()
                                    }
                                    if (hit != null) currentOnDoubleTapTextBlock(hit, nx, ny)
                                }
                            )
                        }
                        .pointerInput(activeTool) {
                            val handleHitRadiusPx = with(pageDensity) { 26.dp.toPx() }
                            val moveModeMarginPx = with(pageDensity) { 28.dp.toPx() }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val start = down.position
                                val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                val bhPx = boxSize.height.coerceAtLeast(1).toFloat()

                                var hitGroupBlock: PdfTextBlock? = null
                                var hitGroupBounds: RectF? = null
                                var hitSingleBlock: PdfTextBlock? = null
                                var hitMode = DragMode.NONE
                                var hitRect: RectF? = null

                                if (currentIsMoveMode && currentMultiSelectedIds.size > 1) {
                                    val groupBlocks = currentTextBlocks.filter {
                                        it.id in currentMultiSelectedIds && !isBlockDeleted(it)
                                    }
                                    val touched = groupBlocks.firstOrNull { b ->
                                        val br = baseRectFor(b)
                                        start.x in (br.left * bwPx - moveModeMarginPx)..(br.right * bwPx + moveModeMarginPx) &&
                                            start.y in (br.top * bhPx - moveModeMarginPx)..(br.bottom * bhPx + moveModeMarginPx)
                                    }
                                    if (touched != null) {
                                        hitGroupBlock = touched
                                        hitGroupBounds = RectF(
                                            groupBlocks.minOf { baseRectFor(it).left },
                                            groupBlocks.minOf { baseRectFor(it).top },
                                            groupBlocks.maxOf { baseRectFor(it).right },
                                            groupBlocks.maxOf { baseRectFor(it).bottom }
                                        )
                                        hitMode = DragMode.MOVE
                                    }
                                } else {
                                    val sel = currentTextBlocks.firstOrNull { it.id == currentSelectedBlockId && !isBlockDeleted(it) }
                                    if (sel != null) {
                                        val r = effectiveRectFor(sel)
                                        val leftPx = r.left * bwPx
                                        val topPx = r.top * bhPx
                                        val rightPx = r.right * bwPx
                                        val bottomPx = r.bottom * bhPx
                                        val cxPx = (leftPx + rightPx) / 2f
                                        val cyPx = (topPx + bottomPx) / 2f
                                        val handleCandidates = listOf(
                                            DragMode.TL to Offset(leftPx, topPx),
                                            DragMode.TC to Offset(cxPx, topPx),
                                            DragMode.TR to Offset(rightPx, topPx),
                                            DragMode.ML to Offset(leftPx, cyPx),
                                            DragMode.MR to Offset(rightPx, cyPx),
                                            DragMode.BL to Offset(leftPx, bottomPx),
                                            DragMode.BC to Offset(cxPx, bottomPx),
                                            DragMode.BR to Offset(rightPx, bottomPx)
                                        )
                                        val nearestHandle = handleCandidates.minByOrNull { (_, hp) ->
                                            kotlin.math.hypot(start.x - hp.x, start.y - hp.y)
                                        }
                                        val nearestDist = nearestHandle?.let { (_, hp) ->
                                            kotlin.math.hypot(start.x - hp.x, start.y - hp.y)
                                        } ?: Float.MAX_VALUE
                                        hitMode = when {
                                            !currentIsMoveMode && nearestHandle != null && nearestDist <= handleHitRadiusPx ->
                                                nearestHandle.first
                                            currentIsMoveMode &&
                                                start.x in (leftPx - moveModeMarginPx)..(rightPx + moveModeMarginPx) &&
                                                start.y in (topPx - moveModeMarginPx)..(bottomPx + moveModeMarginPx) ->
                                                DragMode.MOVE
                                            else -> DragMode.NONE
                                        }
                                        if (hitMode != DragMode.NONE) {
                                            hitSingleBlock = sel
                                            hitRect = RectF(r)
                                        }
                                    }
                                }

                                if (hitMode == DragMode.NONE) return@awaitEachGesture

                                var dragStarted = false
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        ch.consume()
                                        dragStarted = true
                                        break
                                    }
                                }
                                if (!dragStarted) return@awaitEachGesture

                                activeDragMode = hitMode
                                if (hitGroupBlock != null && hitGroupBounds != null) {
                                    activeDragBlock = hitGroupBlock
                                    dragGroupBounds = hitGroupBounds
                                    dragGroupOffset = Offset.Zero
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                } else if (hitSingleBlock != null && hitRect != null) {
                                    activeDragBlock = hitSingleBlock
                                    dragInitialRect = RectF(hitRect)
                                    dragCurrentRect = RectF(hitRect)
                                    dragGroupBounds = null
                                    dragGroupOffset = null
                                }
                                pushedDragUndo = false

                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val dragAmount = change.positionChange()
                                        change.consume()
                                        val gOff = dragGroupOffset
                                        val gBounds = dragGroupBounds
                                        if (gOff != null && gBounds != null) {
                                            val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                            val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                            val nx = (gOff.x + dx).coerceIn(-gBounds.left, 1f - gBounds.right)
                                            val ny = (gOff.y + dy).coerceIn(-gBounds.top, 1f - gBounds.bottom)
                                            dragGroupOffset = Offset(nx, ny)
                                        } else {
                                            val cur = dragCurrentRect ?: continue
                                            val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                            val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                            val minSize = 0.025f
                                            val updated = RectF(cur)
                                            when (activeDragMode) {
                                                DragMode.MOVE -> {
                                                    val w = updated.width()
                                                    val h = updated.height()
                                                    updated.left = (updated.left + dx).coerceIn(0f, 1f - w)
                                                    updated.top = (updated.top + dy).coerceIn(0f, 1f - h)
                                                    updated.right = updated.left + w
                                                    updated.bottom = updated.top + h
                                                }
                                                DragMode.TL -> {
                                                    updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize)
                                                    updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize)
                                                }
                                                DragMode.TC -> {
                                                    updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize)
                                                }
                                                DragMode.TR -> {
                                                    updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f)
                                                    updated.top = (updated.top + dy).coerceIn(0f, updated.bottom - minSize)
                                                }
                                                DragMode.ML -> {
                                                    updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize)
                                                }
                                                DragMode.MR -> {
                                                    updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f)
                                                }
                                                DragMode.BL -> {
                                                    updated.left = (updated.left + dx).coerceIn(0f, updated.right - minSize)
                                                    updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f)
                                                }
                                                DragMode.BC -> {
                                                    updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f)
                                                }
                                                DragMode.BR -> {
                                                    updated.right = (updated.right + dx).coerceIn(updated.left + minSize, 1f)
                                                    updated.bottom = (updated.bottom + dy).coerceIn(updated.top + minSize, 1f)
                                                }
                                                DragMode.NONE -> Unit
                                            }
                                            dragCurrentRect = updated
                                        }
                                    }
                                } finally {
                                    val gOff = dragGroupOffset
                                    if (gOff != null && (gOff.x != 0f || gOff.y != 0f)) {
                                        val groupBlocks = currentTextBlocks.filter {
                                            it.id in currentMultiSelectedIds && !isBlockDeleted(it)
                                        }
                                        groupBlocks.forEachIndexed { idx, b ->
                                            val base = baseRectFor(b)
                                            val shifted = RectF(
                                                base.left + gOff.x,
                                                base.top + gOff.y,
                                                base.right + gOff.x,
                                                base.bottom + gOff.y
                                            )
                                            currentOnMoveOrResizeBlock(b, shifted, idx == 0)
                                        }
                                    } else {
                                        val blk = activeDragBlock
                                        val finalRect = dragCurrentRect
                                        if (blk != null && finalRect != null && activeDragMode != DragMode.NONE) {
                                            currentOnMoveOrResizeBlock(blk, RectF(finalRect), true)
                                        }
                                    }
                                    activeDragMode = DragMode.NONE
                                    activeDragBlock = null
                                    dragInitialRect = null
                                    dragCurrentRect = null
                                    dragGroupOffset = null
                                    dragGroupBounds = null
                                    pushedDragUndo = false
                                }
                            }
                        }
                } else if (activeTool == AnnotationTool.TEXT_BOX) {
                    mod.pointerInput(activeTool) {
                        detectTapGestures { offset ->
                            val x = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 0.95f)
                            val y = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                            onTapText(x, y)
                        }
                    }
                } else if (activeTool == AnnotationTool.STICKY_NOTE) {
                    mod.pointerInput(activeTool, isDrawEraser) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 0.95f)
                            val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0.04f, 0.95f)
                            if (isDrawEraser) {
                                onEraseAt(nx, ny)
                            } else {
                                val hitNote = currentOverlays.filterIsInstance<PdfOverlay.BoxAnnotation>()
                                    .lastOrNull { ov ->
                                        ov.type == AnnotationTool.STICKY_NOTE &&
                                            nx in (ov.rect.left - 0.015f)..(ov.rect.right + 0.015f) &&
                                            ny in (ov.rect.top - 0.015f)..(ov.rect.bottom + 0.015f)
                                    }
                                if (hitNote != null) {
                                    onTapNoteOverlay(hitNote)
                                } else {
                                    onDrawNote(
                                        RectF(
                                            nx,
                                            ny,
                                            (nx + 0.045f).coerceAtMost(0.96f),
                                            (ny + 0.045f).coerceAtMost(0.96f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else if (activeTool != AnnotationTool.NONE) {
                    mod.pointerInput(activeTool, activeColorArgb, drawStrokeWidthNorm, isDrawEraser, drawMode) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val nx = (start.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (start.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (activeTool == AnnotationTool.INK) {
                                    if (isDrawEraser) {
                                        onEraseAt(nx, ny)
                                    } else if (drawMode == "PEN" || drawMode == "HIGHLIGHT") {
                                        dragPoints = listOf(nx to ny)
                                    } else {
                                        dragStart = nx to ny
                                        dragEnd = nx to ny
                                    }
                                } else if (isDrawEraser && (activeTool == AnnotationTool.HIGHLIGHT || activeTool == AnnotationTool.UNDERLINE || activeTool == AnnotationTool.STRIKETHROUGH)) {
                                    onEraseAt(nx, ny)
                                } else {
                                    dragStart = nx to ny
                                    dragEnd = nx to ny
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val nx = (change.position.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (change.position.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (activeTool == AnnotationTool.INK) {
                                    if (isDrawEraser) {
                                        onEraseAt(nx, ny)
                                    } else if (drawMode == "PEN" || drawMode == "HIGHLIGHT") {
                                        dragPoints = dragPoints + (nx to ny)
                                    } else {
                                        dragEnd = nx to ny
                                    }
                                } else if (isDrawEraser && (activeTool == AnnotationTool.HIGHLIGHT || activeTool == AnnotationTool.UNDERLINE || activeTool == AnnotationTool.STRIKETHROUGH)) {
                                    onEraseAt(nx, ny)
                                } else {
                                    dragEnd = nx to ny
                                }
                            },
                            onDragEnd = {
                                if (activeTool == AnnotationTool.INK) {
                                    if (!isDrawEraser && (drawMode == "PEN" || drawMode == "HIGHLIGHT") && dragPoints.size > 1) {
                                        val isMarker = drawMode == "HIGHLIGHT"
                                        val col = if (isMarker) (0x66 shl 24) or (activeColorArgb and 0x00FFFFFF) else activeColorArgb
                                        val sw = if (isMarker) (drawStrokeWidthNorm * 2.6f).coerceAtLeast(0.014f) else drawStrokeWidthNorm
                                        onAddOverlay(
                                            PdfOverlay.InkStroke(
                                                id = UUID.randomUUID().toString(),
                                                pageIndex = pageIndex,
                                                points = dragPoints,
                                                colorArgb = col,
                                                strokeWidthNorm = sw,
                                                isHighlighter = isMarker
                                            )
                                        )
                                    } else if (!isDrawEraser && dragStart != null && dragEnd != null) {
                                        val s = dragStart!!
                                        val e = dragEnd!!
                                        val pts = when (drawMode) {
                                            "LINE" -> listOf(s, e)
                                            "RECT" -> listOf(s, e.first to s.second, e, s.first to e.second, s)
                                            "CIRCLE" -> {
                                                val cx = (s.first + e.first) / 2f
                                                val cy = (s.second + e.second) / 2f
                                                val rx = kotlin.math.abs(e.first - s.first) / 2f
                                                val ry = kotlin.math.abs(e.second - s.second) / 2f
                                                (0..24).map { step ->
                                                    val ang = (step / 24.0) * 2.0 * kotlin.math.PI
                                                    (cx + rx * kotlin.math.cos(ang).toFloat()) to (cy + ry * kotlin.math.sin(ang).toFloat())
                                                }
                                            }
                                            else -> emptyList()
                                        }
                                        if (pts.size > 1) {
                                            onAddOverlay(
                                                PdfOverlay.InkStroke(
                                                    id = UUID.randomUUID().toString(),
                                                    pageIndex = pageIndex,
                                                    points = pts,
                                                    colorArgb = activeColorArgb,
                                                    strokeWidthNorm = drawStrokeWidthNorm
                                                )
                                            )
                                        }
                                    }
                                } else if (dragStart != null && dragEnd != null) {
                                    val s = dragStart!!
                                    val e = dragEnd!!
                                    val rect = RectF(
                                        minOf(s.first, e.first),
                                        minOf(s.second, e.second),
                                        maxOf(s.first, e.first),
                                        maxOf(s.second, e.second)
                                    )
                                    if (activeTool == AnnotationTool.STICKY_NOTE) {
                                        onDrawNote(rect)
                                    } else if (activeTool == AnnotationTool.HIGHLIGHT ||
                                        activeTool == AnnotationTool.UNDERLINE ||
                                        activeTool == AnnotationTool.STRIKETHROUGH
                                    ) {
                                        val snapped = computeSnappedMarkupRects(currentTextBlocks, s, e)
                                        for (lineRect in snapped) {
                                            onAddOverlay(
                                                PdfOverlay.BoxAnnotation(
                                                    id = UUID.randomUUID().toString(),
                                                    pageIndex = pageIndex,
                                                    type = activeTool,
                                                    rect = lineRect,
                                                    colorArgb = activeColorArgb
                                                )
                                            )
                                        }
                                    } else {
                                        onAddOverlay(
                                            PdfOverlay.BoxAnnotation(
                                                id = UUID.randomUUID().toString(),
                                                pageIndex = pageIndex,
                                                type = activeTool,
                                                rect = rect,
                                                colorArgb = activeColorArgb
                                            )
                                        )
                                    }
                                }
                                dragPoints = emptyList()
                                dragStart = null
                                dragEnd = null
                            }
                        )
                    }
                } else if (activeTool == AnnotationTool.NONE && isDrawEraser) {
                    mod.pointerInput(isDrawEraser) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onEraseAt(nx, ny)
                        }
                    }
                } else if (activeTool == AnnotationTool.NONE && isHeaderFooterMode && hfActiveZone == "NUMBERS" && isNumMoveMode) {
                    mod.pointerInput(isHeaderFooterMode, hfActiveZone, isNumMoveMode) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val r = currentDetectedPageNumberRect ?: return@detectDragGestures
                                val bwPx = boxSize.width.coerceAtLeast(1).toFloat()
                                val bhPx = boxSize.height.coerceAtLeast(1).toFloat()
                                val pad = 32f
                                if (start.x in (r.left * bwPx - pad)..(r.right * bwPx + pad) &&
                                    start.y in (r.top * bhPx - pad)..(r.bottom * bhPx + pad)
                                ) {
                                    activeDragNumRect = RectF(r)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val cur = activeDragNumRect ?: return@detectDragGestures
                                change.consume()
                                val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                val rw = cur.width()
                                val rh = cur.height()
                                val nl = (cur.left + dx).coerceIn(0.005f, (0.995f - rw).coerceAtLeast(0.005f))
                                val nt = (cur.top + dy).coerceIn(0.002f, (0.998f - rh).coerceAtLeast(0.002f))
                                activeDragNumRect = RectF(nl, nt, nl + rw, nt + rh)
                            },
                            onDragCancel = { activeDragNumRect = null },
                            onDragEnd = {
                                val finalRect = activeDragNumRect
                                activeDragNumRect = null
                                if (finalRect != null) {
                                    currentOnMovePageNumberRect(finalRect)
                                }
                            }
                        )
                    }
                } else if (activeTool == AnnotationTool.NONE && isHeaderFooterMode) {
                    mod.pointerInput(isHeaderFooterMode, hfActiveZone, headerBottomNorm, footerTopNorm) {
                        detectTapGestures { offset ->
                            if (!currentIsHfPageIncluded) return@detectTapGestures
                            val nx = (offset.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (offset.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val allowHeader = hfActiveZone == null || hfActiveZone == "HEADER"
                            val allowFooter = hfActiveZone == null || hfActiveZone == "FOOTER"
                            val inHeader = allowHeader && ny <= headerBottomNorm + 0.02f
                            val inFooter = allowFooter && ny >= footerTopNorm - 0.02f
                            if (inHeader || inFooter) {
                                if (hfActiveZone == null) {
                                    onTapHeaderFooterZone(inHeader)
                                } else {
                                    val hitText = currentTextBlocks.firstOrNull { b ->
                                        if (isBlockDeleted(b)) return@firstOrNull false
                                        val r = effectiveRectFor(b)
                                        val inZone = if (inHeader) r.centerY() <= headerBottomNorm + 0.02f else r.centerY() >= footerTopNorm - 0.02f
                                        inZone && nx in r.left..r.right && ny in r.top..r.bottom
                                    }
                                    if (hitText != null) {
                                        currentOnDoubleTapTextBlock(hitText, nx, ny)
                                    } else {
                                        currentOnSelectTextBlock(null)
                                        val hitImg = currentOverlays.filterIsInstance<PdfOverlay.ImageOverlay>().lastOrNull { img ->
                                            val r = img.rect
                                            val inZone = if (inHeader) r.centerY() <= headerBottomNorm + 0.02f else r.centerY() >= footerTopNorm - 0.02f
                                            img.pageIndex == pageIndex && inZone && nx in r.left..r.right && ny in r.top..r.bottom
                                        }
                                        if (hitImg != null) {
                                            currentOnSelectGraphicObject(null)
                                            currentOnSelectImageOverlay(hitImg.id)
                                        } else {
                                            currentOnSelectImageOverlay(null)
                                            val hitObj = currentGraphicObjects.lastOrNull { o ->
                                                if (isObjectDeleted(o)) return@lastOrNull false
                                                val r = effectiveObjRectFor(o)
                                                val isPageBorder = (r.width() > 0.75f && r.height() > 0.75f) ||
                                                    (r.height() > 0.75f && r.width() < 0.025f) ||
                                                    (r.width() > 0.82f && r.height() < 0.015f && (r.top < 0.035f || r.bottom > 0.965f))
                                                if (isPageBorder) return@lastOrNull false
                                                val inZone = if (inHeader) r.centerY() <= headerBottomNorm + 0.02f else r.centerY() >= footerTopNorm - 0.02f
                                                inZone && nx in r.left..r.right && ny in r.top..r.bottom
                                            }
                                            if (hitObj != null) {
                                                currentOnSelectGraphicObject(hitObj)
                                            } else {
                                                currentOnSelectGraphicObject(null)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else mod
            }
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                colorFilter = if (nightMode) invertFilter else null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Rendering page ${pageIndex + 1}...", color = Color.Gray)
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (overlay in overlays) {
                when (overlay) {
                    is PdfOverlay.InkStroke -> {
                        val c = Color(overlay.colorArgb)
                        for (i in 0 until overlay.points.size - 1) {
                            drawLine(
                                color = c,
                                start = Offset(overlay.points[i].first * w, overlay.points[i].second * h),
                                end = Offset(overlay.points[i + 1].first * w, overlay.points[i + 1].second * h),
                                strokeWidth = overlay.strokeWidthNorm * w,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    is PdfOverlay.BoxAnnotation -> {
                        val r = overlay.rect
                        val c = if (overlay.type == AnnotationTool.REDACT) Color.Black else Color(overlay.colorArgb)
                        val left = r.left * w
                        val top = r.top * h
                        val rw = (r.width() * w).coerceAtLeast(4f)
                        val rh = (r.height() * h).coerceAtLeast(4f)
                        if (overlay.type == AnnotationTool.HIGHLIGHT) {
                            drawRect(c.copy(alpha = c.alpha.coerceAtMost(0.45f)), Offset(left, top), Size(rw, rh))
                        } else if (overlay.type == AnnotationTool.UNDERLINE) {
                            drawLine(c, Offset(left, top + rh), Offset(left + rw, top + rh), strokeWidth = 3.5f)
                        } else if (overlay.type == AnnotationTool.STRIKETHROUGH) {
                            val midY = top + rh / 2f
                            drawLine(c, Offset(left, midY), Offset(left + rw, midY), strokeWidth = 3.5f)
                        } else if (overlay.type == AnnotationTool.STICKY_NOTE) {
                            val badgeW = rw.coerceAtLeast(28f)
                            val badgeH = rh.coerceAtLeast(28f)
                            drawRoundRect(
                                color = c.copy(alpha = 0.85f),
                                topLeft = Offset(left, top),
                                size = Size(badgeW, badgeH),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                            )
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.45f),
                                topLeft = Offset(left, top),
                                size = Size(badgeW, badgeH),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                                style = Stroke(width = 2f)
                            )
                            drawLine(Color.White, Offset(left + badgeW * 0.22f, top + badgeH * 0.36f), Offset(left + badgeW * 0.78f, top + badgeH * 0.36f), strokeWidth = 2.5f)
                            drawLine(Color.White, Offset(left + badgeW * 0.22f, top + badgeH * 0.62f), Offset(left + badgeW * 0.65f, top + badgeH * 0.62f), strokeWidth = 2.5f)
                        } else if (overlay.type == AnnotationTool.REDACT) {
                            drawRect(Color.Black, Offset(left, top), Size(rw, rh))
                        } else {
                            drawRect(c, Offset(left, top), Size(rw, rh), style = Stroke(width = 4f))
                        }
                    }
                    is PdfOverlay.StampOverlay -> {
                        val r = overlay.rect
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(
                                (255 * 0.9f).toInt(),
                                android.graphics.Color.red(overlay.stamp.colorHex.toInt()),
                                android.graphics.Color.green(overlay.stamp.colorHex.toInt()),
                                android.graphics.Color.blue(overlay.stamp.colorHex.toInt())
                            )
                            textSize = (r.height() * h * 0.65f).coerceIn(14f, 44f)
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                            isAntiAlias = true
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            overlay.stamp.label,
                            r.left * w,
                            r.bottom * h - 4f,
                            paint
                        )
                    }
                    is PdfOverlay.ImageOverlay -> {
                        val imgBmp = runCatching {
                            BitmapFactory.decodeFile(overlay.imagePath)?.asImageBitmap()
                        }.getOrNull()
                        val r = if (activeDragImageId == overlay.id && dragCurrentRect != null) dragCurrentRect!! else overlay.rect
                        val left = r.left * w
                        val top = r.top * h
                        val bw = (r.width() * w).coerceAtLeast(12f)
                        val bh = (r.height() * h).coerceAtLeast(12f)
                        if (imgBmp != null) {
                            drawImage(
                                image = imgBmp,
                                dstOffset = IntOffset(left.toInt(), top.toInt()),
                                dstSize = IntSize(bw.toInt().coerceAtLeast(1), bh.toInt().coerceAtLeast(1))
                            )
                        }
                        if (overlay.id == selectedImageOverlayId) {
                            val blue = Color(0xFF2563EB)
                            drawRect(blue, Offset(left, top), Size(bw, bh), style = Stroke(width = 3f))
                            listOf(
                                Offset(left, top),
                                Offset(left + bw, top),
                                Offset(left, top + bh),
                                Offset(left + bw, top + bh)
                            ).forEach { hp ->
                                drawCircle(Color.White, radius = 10f, center = hp)
                                drawCircle(blue, radius = 10f, center = hp, style = Stroke(width = 3f))
                            }
                        }
                    }
                    is PdfOverlay.ReplaceTextBlock -> {
                        val gOff = dragGroupOffset
                        val r = if (gOff != null && overlay.blockId in currentMultiSelectedIds) {
                            RectF(
                                overlay.targetRect.left + gOff.x,
                                overlay.targetRect.top + gOff.y,
                                overlay.targetRect.right + gOff.x,
                                overlay.targetRect.bottom + gOff.y
                            )
                        } else if (activeDragBlock?.id == overlay.blockId && dragCurrentRect != null) {
                            dragCurrentRect!!
                        } else {
                            overlay.targetRect
                        }
                        val left = r.left * w
                        val top = r.top * h
                        val rw = (r.width() * w).coerceAtLeast(24f)

                        if (isInlineEditing && overlay.blockId == selectedBlockId) {
                            // BasicTextField handles live text & blinking cursor transparently on top
                            continue
                        }

                        val parasToDraw = if (overlay.paragraphs.isNotEmpty()) {
                            overlay.paragraphs
                        } else if (overlay.newText.isNotBlank()) {
                            listOf(
                                StyledParagraph(
                                    overlay.newText,
                                    ParagraphStyle(
                                        fontName = overlay.fontName,
                                        fontSizePt = overlay.fontSizePt,
                                        isBold = overlay.isBold,
                                        isItalic = overlay.isItalic,
                                        isUnderline = overlay.isUnderline,
                                        alignment = overlay.alignment,
                                        colorArgb = overlay.colorArgb
                                    )
                                )
                            )
                        } else {
                            emptyList()
                        }

                        val scaleFactor = w / overlay.pageWidthPt.coerceAtLeast(100f)
                        val boxFirstStyle = parasToDraw.firstOrNull()?.style
                        if (boxFirstStyle != null) {
                            val rh = (r.height() * h).coerceAtLeast(14f)
                            if (boxFirstStyle.shadingColorArgb != 0) {
                                drawRect(Color(boxFirstStyle.shadingColorArgb), Offset(left, top), Size(rw, rh))
                            }
                            val effBorder = when {
                                boxFirstStyle.borderStyle != "NONE" -> boxFirstStyle.borderStyle
                                boxFirstStyle.hasBorder -> "BOX"
                                else -> "NONE"
                            }
                            if (effBorder != "NONE") {
                                val strokeW = if (effBorder == "THICK") 4.5f else 2f
                                val bColor = Color(boxFirstStyle.colorArgb)
                                when (effBorder) {
                                    "BOTTOM" -> drawLine(bColor, Offset(left, top + rh), Offset(left + rw, top + rh), strokeWidth = strokeW)
                                    "TOP" -> drawLine(bColor, Offset(left, top), Offset(left + rw, top), strokeWidth = strokeW)
                                    "LEFT" -> drawLine(bColor, Offset(left, top), Offset(left, top + rh), strokeWidth = strokeW)
                                    "RIGHT" -> drawLine(bColor, Offset(left + rw, top), Offset(left + rw, top + rh), strokeWidth = strokeW)
                                    else -> drawRect(bColor, Offset(left, top), Size(rw, rh), style = Stroke(width = strokeW))
                                }
                            }
                        }
                        val layouts = parasToDraw.map { para ->
                            if (para.text.isEmpty()) {
                                null to (para.style.fontSizePt * scaleFactor).coerceAtLeast(10f)
                            } else {
                                val st = para.style
                                val lowerFont = st.fontName.lowercase()
                                val assetPath = FontCatalog.findBundledAssetFont(st.fontName, st.isBold)
                                val sysTtf = FontCatalog.findSystemFontFile(st.fontName)
                                val baseFamily = (if (assetPath != null) {
                                    runCatching { android.graphics.Typeface.createFromAsset(pageContext.assets, assetPath) }.getOrNull()
                                } else null) ?: (if (sysTtf != null) {
                                    runCatching { android.graphics.Typeface.createFromFile(sysTtf) }.getOrNull()
                                } else null) ?: when {
                                    lowerFont.contains("times") || lowerFont.contains("georgia") ||
                                        lowerFont.contains("garamond") || lowerFont.contains("cambria") ||
                                        lowerFont.contains("palatino") || lowerFont.contains("serif") -> android.graphics.Typeface.SERIF
                                    lowerFont.contains("courier") || lowerFont.contains("consolas") ||
                                        lowerFont.contains("mono") || lowerFont.contains("fira") -> android.graphics.Typeface.MONOSPACE
                                    else -> android.graphics.Typeface.SANS_SERIF
                                }
                                val style = when {
                                    st.isBold && st.isItalic -> android.graphics.Typeface.BOLD_ITALIC
                                    st.isBold -> android.graphics.Typeface.BOLD
                                    st.isItalic -> android.graphics.Typeface.ITALIC
                                    else -> android.graphics.Typeface.NORMAL
                                }
                                val effectivePt = if (st.isSuperscript || st.isSubscript) st.fontSizePt * 0.58f else st.fontSizePt
                                val tp = android.text.TextPaint().apply {
                                    color = st.colorArgb
                                    textSize = (effectivePt * scaleFactor).coerceAtLeast(8f)
                                    typeface = android.graphics.Typeface.create(baseFamily, style)
                                    isUnderlineText = st.isUnderline
                                    isStrikeThruText = st.isStrikethrough
                                    textScaleX = (st.horizontalScalePct / 100f).coerceIn(0.5f, 2f)
                                    letterSpacing = (st.charSpacing / 12f).coerceIn(-0.2f, 1f)
                                    isAntiAlias = true
                                }
                                val align = when (st.alignment) {
                                    PdfTextAlign.LEFT, PdfTextAlign.JUSTIFY -> android.text.Layout.Alignment.ALIGN_NORMAL
                                    PdfTextAlign.CENTER -> android.text.Layout.Alignment.ALIGN_CENTER
                                    PdfTextAlign.RIGHT -> android.text.Layout.Alignment.ALIGN_OPPOSITE
                                }
                                val indentPx = (st.indentPt * scaleFactor).coerceAtLeast(0f)
                                val availW = (rw - indentPx).coerceAtLeast(10f)
                                val measuredParaW = tp.measureText(para.text) + 8f
                                val maxPageW = (w - left - indentPx).coerceAtLeast(10f)
                                val layoutWidth = if (st.alignment != PdfTextAlign.JUSTIFY &&
                                    measuredParaW <= maxPageW &&
                                    measuredParaW <= availW * 1.22f
                                ) {
                                    maxOf(availW, measuredParaW).toInt().coerceAtLeast(10)
                                } else {
                                    availW.toInt().coerceAtLeast(10)
                                }
                                val effLineMult = if (st.lineSpacing > 0f) st.lineSpacing.coerceIn(0.5f, 3.0f) else 1.0f
                                val displayText: CharSequence = if (para.runs.size <= 1) {
                                    para.text
                                } else {
                                    android.text.SpannableStringBuilder().apply {
                                        for (run in para.effectiveRuns()) {
                                            val start = length
                                            append(run.text)
                                            val end = length
                                            val rSt = run.style
                                            setSpan(android.text.style.ForegroundColorSpan(rSt.colorArgb), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            if (rSt.highlightColorArgb != 0) {
                                                setSpan(android.text.style.BackgroundColorSpan(rSt.highlightColorArgb), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            }
                                            val styleFlag = when {
                                                rSt.isBold && rSt.isItalic -> android.graphics.Typeface.BOLD_ITALIC
                                                rSt.isBold -> android.graphics.Typeface.BOLD
                                                rSt.isItalic -> android.graphics.Typeface.ITALIC
                                                else -> android.graphics.Typeface.NORMAL
                                            }
                                            if (styleFlag != android.graphics.Typeface.NORMAL) {
                                                setSpan(android.text.style.StyleSpan(styleFlag), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            }
                                            val rFontLower = rSt.fontName.lowercase()
                                            val rAsset = FontCatalog.findBundledAssetFont(rSt.fontName, rSt.isBold)
                                            val rSys = FontCatalog.findSystemFontFile(rSt.fontName)
                                            val rBase = (if (rAsset != null) runCatching { android.graphics.Typeface.createFromAsset(pageContext.assets, rAsset) }.getOrNull() else null)
                                                ?: (if (rSys != null) runCatching { android.graphics.Typeface.createFromFile(rSys) }.getOrNull() else null)
                                                ?: when {
                                                    rFontLower.contains("times") || rFontLower.contains("georgia") ||
                                                        rFontLower.contains("garamond") || rFontLower.contains("cambria") ||
                                                        rFontLower.contains("palatino") || rFontLower.contains("serif") -> android.graphics.Typeface.SERIF
                                                    rFontLower.contains("courier") || rFontLower.contains("consolas") ||
                                                        rFontLower.contains("mono") || rFontLower.contains("fira") -> android.graphics.Typeface.MONOSPACE
                                                    else -> android.graphics.Typeface.SANS_SERIF
                                                }
                                            val rTf = android.graphics.Typeface.create(rBase, styleFlag)
                                            val rEffPt = if (rSt.isSuperscript || rSt.isSubscript) rSt.fontSizePt * 0.58f else rSt.fontSizePt
                                            val rPx = (rEffPt * scaleFactor).coerceAtLeast(8f)
                                            setSpan(
                                                object : android.text.style.MetricAffectingSpan() {
                                                    override fun updateDrawState(ds: android.text.TextPaint) {
                                                        ds.typeface = rTf
                                                        ds.textSize = rPx
                                                    }
                                                    override fun updateMeasureState(ds: android.text.TextPaint) {
                                                        ds.typeface = rTf
                                                        ds.textSize = rPx
                                                    }
                                                },
                                                start,
                                                end,
                                                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                            )
                                            if (rSt.isUnderline) {
                                                setSpan(android.text.style.UnderlineSpan(), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            }
                                            if (rSt.isStrikethrough) {
                                                setSpan(android.text.style.StrikethroughSpan(), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            }
                                            if (rSt.isSuperscript) {
                                                setSpan(android.text.style.SuperscriptSpan(), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                                setSpan(android.text.style.RelativeSizeSpan(0.65f), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            } else if (rSt.isSubscript) {
                                                setSpan(android.text.style.SubscriptSpan(), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                                setSpan(android.text.style.RelativeSizeSpan(0.65f), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                            }
                                        }
                                    }
                                }
                                val fm = tp.fontMetrics
                                val naturalLineH = (fm.descent - fm.ascent).coerceAtLeast(1f)
                                val targetLineH = (tp.textSize * effLineMult).coerceAtLeast(4f)
                                val spacingMult = (targetLineH / naturalLineH).coerceIn(0.65f, 3.0f)
                                val layoutBuilder = android.text.StaticLayout.Builder
                                    .obtain(displayText, 0, displayText.length, tp, layoutWidth)
                                    .setAlignment(align)
                                    .setIncludePad(false)
                                    .setLineSpacing(0f, spacingMult)
                                if (st.alignment == PdfTextAlign.JUSTIFY && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    layoutBuilder.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD)
                                }
                                val layout = layoutBuilder.build()
                                val advanceH = if (layout.lineCount == 1) {
                                    targetLineH
                                } else {
                                    layout.height.toFloat()
                                }.coerceAtLeast(4f)
                                Triple(layout, indentPx, st.highlightColorArgb) to advanceH
                            }
                        }

                        var curY = top
                        for ((pIdx, pair) in layouts.withIndex()) {
                            val (entry, advanceH) = pair
                            if (entry != null) {
                                val (layout, indentPx, hlColor) = entry
                                val paraItem = parasToDraw.getOrNull(pIdx)
                                val pSt = paraItem?.style
                                val availW = (rw - indentPx).coerceAtLeast(10f)
                                val manualJustify = pSt?.alignment == PdfTextAlign.JUSTIFY &&
                                    layout.lineCount == 1 &&
                                    pIdx < layouts.lastIndex &&
                                    paraItem.text.trim().contains(' ')
                                if (hlColor != 0) {
                                    for (li in 0 until layout.lineCount) {
                                        val lLeft = left + indentPx + layout.getLineLeft(li)
                                        val lRight = if (manualJustify) left + rw else left + indentPx + layout.getLineRight(li)
                                        val lTop = curY + layout.getLineTop(li)
                                        val lBot = curY + layout.getLineBottom(li)
                                        if (lRight > lLeft) {
                                            drawRect(Color(hlColor), Offset(lLeft, lTop), Size(lRight - lLeft, lBot - lTop))
                                        }
                                    }
                                }
                                val yShiftPx = when {
                                    pSt?.isSuperscript == true -> -(pSt.fontSizePt * scaleFactor * 0.22f)
                                    pSt?.isSubscript == true -> (pSt.fontSizePt * scaleFactor * 0.40f)
                                    else -> 0f
                                }
                                if (manualJustify && paraItem != null) {
                                    val words = paraItem.text.trim().split(Regex("\\s+"))
                                    val wordsW = words.sumOf { layout.paint.measureText(it).toDouble() }.toFloat()
                                    if (words.size > 1 && wordsW > availW * 0.4f && wordsW < availW * 0.99f) {
                                        val gap = (availW - wordsW) / (words.size - 1)
                                        var wx = left + indentPx
                                        val baselineY = curY + yShiftPx + layout.getLineBaseline(0)
                                        for (wStr in words) {
                                            drawContext.canvas.nativeCanvas.drawText(wStr, wx, baselineY, layout.paint)
                                            wx += layout.paint.measureText(wStr) + gap
                                        }
                                    } else {
                                        drawContext.canvas.nativeCanvas.save()
                                        drawContext.canvas.nativeCanvas.translate(left + indentPx, curY + yShiftPx)
                                        layout.draw(drawContext.canvas.nativeCanvas)
                                        drawContext.canvas.nativeCanvas.restore()
                                    }
                                } else {
                                    drawContext.canvas.nativeCanvas.save()
                                    drawContext.canvas.nativeCanvas.translate(left + indentPx, curY + yShiftPx)
                                    layout.draw(drawContext.canvas.nativeCanvas)
                                    drawContext.canvas.nativeCanvas.restore()
                                }
                            }
                            curY += advanceH
                        }
                    }
                    is PdfOverlay.MoveGraphicObject -> {
                        if (!overlay.isDeleted) {
                            val gOff = dragGroupOffset
                            val r = if (gOff != null && activeDragObj != null && overlay.objectId in currentMultiSelectedObjIds) {
                                RectF(
                                    overlay.targetRect.left + gOff.x,
                                    overlay.targetRect.top + gOff.y,
                                    overlay.targetRect.right + gOff.x,
                                    overlay.targetRect.bottom + gOff.y
                                )
                            } else if (activeDragObj?.id == overlay.objectId && dragCurrentRect != null) {
                                dragCurrentRect!!
                            } else {
                                overlay.targetRect
                            }
                            val left = r.left * w
                            val top = r.top * h
                            val rw = (r.width() * w).coerceAtLeast(8f)
                            val rh = (r.height() * h).coerceAtLeast(6f)
                            val blend = if (overlay.isBehindText) BlendMode.Multiply else BlendMode.SrcOver
                            val snapBmp = overlay.snapshotPath?.let { pathStr ->
                                runCatching { BitmapFactory.decodeFile(pathStr)?.asImageBitmap() }.getOrNull()
                            }
                            if (snapBmp != null) {
                                drawImage(
                                    image = snapBmp,
                                    dstOffset = IntOffset(left.toInt(), top.toInt()),
                                    dstSize = IntSize(rw.toInt().coerceAtLeast(1), rh.toInt().coerceAtLeast(1)),
                                    blendMode = blend
                                )
                            } else {
                                overlay.fillColorArgb?.let { fc ->
                                    drawRect(
                                        color = Color(fc).copy(alpha = if (overlay.isBehindText) 0.9f else 0.95f),
                                        topLeft = Offset(left, top),
                                        size = Size(rw, rh),
                                        blendMode = blend
                                    )
                                }
                                overlay.strokeColorArgb?.let { sc ->
                                    drawRect(
                                        color = Color(sc),
                                        topLeft = Offset(left, top),
                                        size = Size(rw, rh),
                                        style = Stroke(width = 2.5f),
                                        blendMode = blend
                                    )
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            if (activeTool == AnnotationTool.EDIT_TABLES) {
                val tblStroke = Stroke(
                    width = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
                for (tbl in detectedTables) {
                    val isMoving = tbl.id == movingTableId
                    val drawR = if (isMoving && activeDragTable?.id == tbl.id && dragCurrentRect != null) dragCurrentRect!! else tbl.rect
                    val left = drawR.left * w
                    val top = drawR.top * h
                    val bw = (drawR.width() * w).coerceAtLeast(16f)
                    val bh = (drawR.height() * h).coerceAtLeast(16f)
                    if (isMoving) {
                        drawRect(Color(0xFF0D9488).copy(alpha = 0.08f), Offset(left, top), Size(bw, bh))
                        drawRect(Color(0xFF0D9488), Offset(left, top), Size(bw, bh), style = Stroke(width = 3.5f))
                        val handleR = 11f
                        listOf(
                            Offset(left, top),
                            Offset(left + bw, top),
                            Offset(left, top + bh),
                            Offset(left + bw, top + bh)
                        ).forEach { pt ->
                            drawCircle(Color.White, radius = handleR, center = pt)
                            drawCircle(Color(0xFF0D9488), radius = handleR, center = pt, style = Stroke(width = 3.5f))
                        }
                    } else {
                        drawRect(Color(0xFF0D9488), Offset(left, top), Size(bw, bh), style = tblStroke)
                    }
                }
            }

            if (activeTool == AnnotationTool.EDIT_OBJECTS || isHeaderFooterMode) {
                val dashStroke = Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
                for (obj in graphicObjects) {
                    if (isObjectDeleted(obj)) continue
                    val r = effectiveObjRectFor(obj)
                    if (isHeaderFooterMode && !isHfPageIncluded) {
                drawRect(color = Color(0x994B5563), topLeft = Offset.Zero, size = Size(w, h))
                val exclBg = android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(210, 55, 65, 81)
                    isAntiAlias = true
                }
                val exclTxt = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 30f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val label = "Page ${pageIndex + 1} excluded"
                val lw = exclTxt.measureText(label)
                val padX = 18f
                val boxW = lw + padX * 2f
                val boxH = 44f
                val bx = (w - boxW) / 2f
                val by = (h - boxH) / 2f
                drawContext.canvas.nativeCanvas.drawRoundRect(
                    bx, by, bx + boxW, by + boxH, 10f, 10f, exclBg
                )
                drawContext.canvas.nativeCanvas.drawText(
                    label, bx + padX, by + 30f, exclTxt
                )
            } else if (isHeaderFooterMode && hfActiveZone == "NUMBERS") {
                val r = activeDragNumRect ?: detectedPageNumberRect
                if (r != null) {
                    val pad = 6f
                    val nl = (r.left * w - pad).coerceAtLeast(0f)
                    val nt = (r.top * h - pad).coerceAtLeast(0f)
                    val nr = (r.right * w + pad).coerceAtMost(w)
                    val nb = (r.bottom * h + pad).coerceAtMost(h)
                    drawRect(
                        color = Color(0xFF3B82F6),
                        topLeft = Offset(nl, nt),
                        size = Size((nr - nl).coerceAtLeast(8f), (nb - nt).coerceAtLeast(8f)),
                        style = Stroke(
                            width = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    )
                }
            } else if (isHeaderFooterMode) {
                        val isPageBorder = (r.width() > 0.75f && r.height() > 0.75f) ||
                            (r.height() > 0.75f && r.width() < 0.025f) ||
                            (r.width() > 0.82f && r.height() < 0.015f && (r.top < 0.035f || r.bottom > 0.965f))
                        if (isPageBorder) continue
                        if (r.centerY() > headerBottomNorm + 0.02f && r.centerY() < footerTopNorm - 0.02f) continue
                    }
                    val left = r.left * w
                    val top = r.top * h
                    val bw = (r.width() * w).coerceAtLeast(12f)
                    val bh = (r.height() * h).coerceAtLeast(8f)
                    if (obj.id == selectedObjectId) {
                        val blue = Color(0xFF2563EB)
                        drawRect(blue, Offset(left, top), Size(bw, bh), style = Stroke(width = 3f))
                        if (!currentIsObjectMoveMode) {
                            val handles = listOf(
                                Offset(left, top), Offset(left + bw / 2f, top), Offset(left + bw, top),
                                Offset(left, top + bh / 2f), Offset(left + bw, top + bh / 2f),
                                Offset(left, top + bh), Offset(left + bw / 2f, top + bh), Offset(left + bw, top + bh)
                            )
                            for (hp in handles) {
                                drawCircle(Color.White, radius = 10f, center = hp)
                                drawCircle(blue, radius = 10f, center = hp, style = Stroke(width = 3f))
                            }
                        }
                    } else if (obj.id in multiSelectedObjectIds) {
                        drawRect(Color(0xFF2563EB), Offset(left, top), Size(bw, bh), style = Stroke(width = 3f))
                    } else {
                        drawRect(Color(0xFF0284C7).copy(alpha = 0.7f), Offset(left, top), Size(bw, bh), style = dashStroke)
                    }
                }
            }

            // Draw dashed boxes for unselected blocks, solid blue + 8 handles for selected block
            if (activeTool == AnnotationTool.EDIT_EXISTING_TEXT || isHeaderFooterMode) {
                val dashStroke = Stroke(
                    width = 1.8f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                )
                for (block in textBlocks) {
                    if (isBlockDeleted(block)) continue
                    val r = effectiveRectFor(block)
                    if (isHeaderFooterMode && r.centerY() > headerBottomNorm + 0.02f && r.centerY() < footerTopNorm - 0.02f) {
                        continue
                    }
                    val left = r.left * w
                    val top = r.top * h
                    val bw = (r.width() * w).coerceAtLeast(14f)
                    val bh = (r.height() * h).coerceAtLeast(14f)
                    if (block.id == selectedBlockId) {
                        val blue = Color(0xFF2563EB)
                        drawRect(blue, Offset(left, top), Size(bw, bh), style = Stroke(width = 3f))
                        if (!currentIsMoveMode) {
                            val handles = listOf(
                                Offset(left, top),
                                Offset(left + bw / 2f, top),
                                Offset(left + bw, top),
                                Offset(left, top + bh / 2f),
                                Offset(left + bw, top + bh / 2f),
                                Offset(left, top + bh),
                                Offset(left + bw / 2f, top + bh),
                                Offset(left + bw, top + bh)
                            )
                            for (hp in handles) {
                                drawCircle(Color.White, radius = 10f, center = hp)
                                drawCircle(blue, radius = 10f, center = hp, style = Stroke(width = 3f))
                            }
                        }
                    } else if (block.id in multiSelectedBlockIds) {
                        drawRect(Color(0xFF2563EB), Offset(left, top), Size(bw, bh), style = Stroke(width = 3f))
                    } else {
                        drawRect(
                            color = Color(0xFF60A5FA).copy(alpha = 0.7f),
                            topLeft = Offset(left, top),
                            size = Size(bw, bh),
                            style = dashStroke
                        )
                    }
                }
            }

            if (dragPoints.size > 1) {
                val c = Color(activeColorArgb)
                for (i in 0 until dragPoints.size - 1) {
                    drawLine(
                        color = c,
                        start = Offset(dragPoints[i].first * w, dragPoints[i].second * h),
                        end = Offset(dragPoints[i + 1].first * w, dragPoints[i + 1].second * h),
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                }
            }

            if (dragStart != null && dragEnd != null) {
                val s = dragStart!!
                val e = dragEnd!!
                if (activeTool == AnnotationTool.HIGHLIGHT ||
                    activeTool == AnnotationTool.UNDERLINE ||
                    activeTool == AnnotationTool.STRIKETHROUGH
                ) {
                    val liveRects = computeSnappedMarkupRects(textBlocks, s, e)
                    val c = Color(activeColorArgb)
                    val selBlue = Color(0xFF2563EB)
                    for ((idx, lr) in liveRects.withIndex()) {
                        val ll = lr.left * w
                        val lt = lr.top * h
                        val lrw = (lr.width() * w).coerceAtLeast(4f)
                        val lrh = (lr.height() * h).coerceAtLeast(4f)
                        when (activeTool) {
                            AnnotationTool.HIGHLIGHT -> drawRect(c.copy(alpha = c.alpha.coerceAtMost(0.45f)), Offset(ll, lt), Size(lrw, lrh))
                            AnnotationTool.UNDERLINE -> drawLine(c, Offset(ll, lt + lrh), Offset(ll + lrw, lt + lrh), strokeWidth = 3.5f)
                            AnnotationTool.STRIKETHROUGH -> drawLine(c, Offset(ll, lt + lrh / 2f), Offset(ll + lrw, lt + lrh / 2f), strokeWidth = 3.5f)
                            else -> {}
                        }
                        drawRect(selBlue.copy(alpha = 0.65f), Offset(ll, lt), Size(lrw, lrh), style = Stroke(width = 2f))
                        if (idx == 0) {
                            drawCircle(selBlue, radius = 9f, center = Offset(ll, lt + lrh))
                        }
                        if (idx == liveRects.lastIndex) {
                            drawCircle(selBlue, radius = 9f, center = Offset(ll + lrw, lt + lrh))
                        }
                    }
                } else {
                    drawRect(
                        color = if (activeTool == AnnotationTool.REDACT) Color.Black else Color(activeColorArgb).copy(alpha = 0.4f),
                        topLeft = Offset(minOf(s.first, e.first) * w, minOf(s.second, e.second) * h),
                        size = Size(kotlin.math.abs(e.first - s.first) * w, kotlin.math.abs(e.second - s.second) * h)
                    )
                }
            }

            if (isHeaderFooterMode && !isHfPageIncluded) {
                drawRect(color = Color(0x994B5563), topLeft = Offset.Zero, size = Size(w, h))
                val exclBg = android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(210, 55, 65, 81)
                    isAntiAlias = true
                }
                val exclTxt = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 30f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val label = "Page ${pageIndex + 1} excluded"
                val lw = exclTxt.measureText(label)
                val padX = 18f
                val boxW = lw + padX * 2f
                val boxH = 44f
                val bx = (w - boxW) / 2f
                val by = (h - boxH) / 2f
                drawContext.canvas.nativeCanvas.drawRoundRect(
                    bx, by, bx + boxW, by + boxH, 10f, 10f, exclBg
                )
                drawContext.canvas.nativeCanvas.drawText(
                    label, bx + padX, by + 30f, exclTxt
                )
            } else if (isHeaderFooterMode && hfActiveZone == "NUMBERS") {
                val r = activeDragNumRect ?: detectedPageNumberRect
                if (r != null) {
                    val pad = 6f
                    val nl = (r.left * w - pad).coerceAtLeast(0f)
                    val nt = (r.top * h - pad).coerceAtLeast(0f)
                    val nr = (r.right * w + pad).coerceAtMost(w)
                    val nb = (r.bottom * h + pad).coerceAtMost(h)
                    drawRect(
                        color = Color(0xFF3B82F6),
                        topLeft = Offset(nl, nt),
                        size = Size((nr - nl).coerceAtLeast(8f), (nb - nt).coerceAtLeast(8f)),
                        style = Stroke(
                            width = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    )
                }
            } else if (isHeaderFooterMode) {
                val headY = (headerBottomNorm * h).coerceIn(24f, h * 0.35f)
                val footY = (footerTopNorm * h).coerceIn(h * 0.65f, h - 24f)
                when (hfActiveZone) {
                    "HEADER" -> {
                        drawRect(color = Color(0x45000000), topLeft = Offset(0f, headY), size = Size(w, (h - headY).coerceAtLeast(0f)))
                    }
                    "FOOTER" -> {
                        drawRect(color = Color(0x45000000), topLeft = Offset(0f, 0f), size = Size(w, footY.coerceAtLeast(0f)))
                    }
                    else -> {
                        drawRect(color = Color(0x45000000), topLeft = Offset(0f, headY), size = Size(w, (footY - headY).coerceAtLeast(0f)))
                    }
                }
                val hfDash = Stroke(
                    width = 2.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
                if (hfActiveZone == null || hfActiveZone == "HEADER") {
                    drawLine(
                        color = Color(0xFF64748B),
                        start = Offset(0f, headY),
                        end = Offset(w, headY),
                        strokeWidth = hfDash.width,
                        pathEffect = hfDash.pathEffect
                    )
                }
                if (hfActiveZone == null || hfActiveZone == "FOOTER") {
                    drawLine(
                        color = Color(0xFF64748B),
                        start = Offset(0f, footY),
                        end = Offset(w, footY),
                        strokeWidth = hfDash.width,
                        pathEffect = hfDash.pathEffect
                    )
                }
                // Draw "Header" and "Footer" corner tags matching Word
                val tagBg = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#E2E8F0")
                    style = android.graphics.Paint.Style.FILL
                }
                val tagBorder = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#94A3B8")
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2f
                }
                val tagText = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#334155")
                    textSize = (w * 0.022f).coerceIn(18f, 30f)
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val nc = drawContext.canvas.nativeCanvas
                val padX = 14f
                val tagH = tagText.textSize + 14f
                if (hfActiveZone == null || hfActiveZone == "HEADER") {
                    val hTagW = tagText.measureText("Header") + padX * 2f
                    val hRect = android.graphics.RectF(16f, headY + 4f, 16f + hTagW, headY + 4f + tagH)
                    nc.drawRoundRect(hRect, 6f, 6f, tagBg)
                    nc.drawRoundRect(hRect, 6f, 6f, tagBorder)
                    nc.drawText("Header", hRect.left + padX, hRect.bottom - 9f, tagText)
                }

                if (hfActiveZone == null || hfActiveZone == "FOOTER") {
                    val fTagW = tagText.measureText("Footer") + padX * 2f
                    val fRect = android.graphics.RectF(16f, footY - 4f - tagH, 16f + fTagW, footY - 4f)
                    nc.drawRoundRect(fRect, 6f, 6f, tagBg)
                    nc.drawRoundRect(fRect, 6f, 6f, tagBorder)
                    nc.drawText("Footer", fRect.left + padX, fRect.bottom - 9f, tagText)
                }
            }
        }

        // Live inline cursor editor (BasicTextField) inside the selected blue box
        val inlineBlock = if ((activeTool == AnnotationTool.EDIT_EXISTING_TEXT || isHeaderFooterMode) && isInlineEditing && selectedBlockId != null) {
            textBlocks.firstOrNull { it.id == selectedBlockId }
        } else null

        if (inlineBlock != null && boxSize.width > 10 && boxSize.height > 10) {
            val density = LocalDensity.current
            val existing = overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                .lastOrNull { it.blockId == inlineBlock.id }
            val r = existing?.targetRect ?: inlineBlock.rect
            val currentText = existing?.newText ?: inlineBlock.text
            val st = existing?.paragraphs?.firstOrNull()?.style
                ?: inlineBlock.initialParagraphs.firstOrNull()?.style
                ?: ParagraphStyle(fontSizePt = inlineBlock.fontSizePt)

            val leftPx = (r.left * boxSize.width).toInt()
            val topPx = (r.top * boxSize.height).toInt()
            val origWidthDp = with(density) { (inlineBlock.rect.width() * boxSize.width).coerceAtLeast(24f).toDp() }
            val origHeightDp = with(density) { (inlineBlock.rect.height() * boxSize.height).coerceAtLeast(18f).toDp() }
            val widthDp = with(density) { (r.width() * boxSize.width).coerceAtLeast(24f).toDp() }
            val isOriginallyMultiLine = inlineBlock.initialParagraphs.size > 1 || inlineBlock.text.contains('\n')
            val scaleFactor = boxSize.width.toFloat() / inlineBlock.pageWidthPt.coerceAtLeast(100f)
            val effectivePt = if (st.isSuperscript || st.isSubscript) st.fontSizePt * 0.68f else st.fontSizePt
            val fontSizeSp = with(density) {
                ((effectivePt * scaleFactor) / fontScale.coerceAtLeast(0.5f)).coerceAtLeast(4f).toSp()
            }

            val paras = existing?.paragraphs?.takeIf { it.isNotEmpty() }
                ?: inlineBlock.initialParagraphs.takeIf { it.isNotEmpty() }
                ?: currentText.lines().map { StyledParagraph(it, st) }

            fun resolveTypeface(pSt: ParagraphStyle): android.graphics.Typeface {
                val pLower = pSt.fontName.lowercase()
                val pAsset = FontCatalog.findBundledAssetFont(pSt.fontName, pSt.isBold)
                val pSysTtf = FontCatalog.findSystemFontFile(pSt.fontName)
                val baseFamily = (if (pAsset != null) {
                    runCatching { android.graphics.Typeface.createFromAsset(pageContext.assets, pAsset) }.getOrNull()
                } else null) ?: (if (pSysTtf != null) {
                    runCatching { android.graphics.Typeface.createFromFile(pSysTtf) }.getOrNull()
                } else null) ?: when {
                    pLower.contains("times") || pLower.contains("georgia") ||
                        pLower.contains("garamond") || pLower.contains("cambria") ||
                        pLower.contains("palatino") || pLower.contains("serif") -> android.graphics.Typeface.SERIF
                    pLower.contains("courier") || pLower.contains("consolas") ||
                        pLower.contains("mono") || pLower.contains("fira") -> android.graphics.Typeface.MONOSPACE
                    else -> android.graphics.Typeface.SANS_SERIF
                }
                val tfStyle = when {
                    pSt.isBold && pSt.isItalic -> android.graphics.Typeface.BOLD_ITALIC
                    pSt.isBold -> android.graphics.Typeface.BOLD
                    pSt.isItalic -> android.graphics.Typeface.ITALIC
                    else -> android.graphics.Typeface.NORMAL
                }
                return android.graphics.Typeface.create(baseFamily, tfStyle)
            }

            val resolvedTypeface = remember(st.fontName, st.isBold, st.isItalic) { resolveTypeface(st) }
            val composeFont = remember(resolvedTypeface) { FontFamily(resolvedTypeface) }
            val composeAlign = when (st.alignment) {
                PdfTextAlign.LEFT -> TextAlign.Start
                PdfTextAlign.CENTER -> TextAlign.Center
                PdfTextAlign.RIGHT -> TextAlign.End
                PdfTextAlign.JUSTIFY -> TextAlign.Justify
            }

            val annotatedText = remember(paras, scaleFactor, density.fontScale) {
                buildAnnotatedString {
                    paras.forEachIndexed { pIdx, para ->
                        for (run in para.effectiveRuns()) {
                            val pSt = run.style
                            val pEffPt = if (pSt.isSuperscript || pSt.isSubscript) pSt.fontSizePt * 0.58f else pSt.fontSizePt
                            val pFontSizeSp = with(density) {
                                ((pEffPt * scaleFactor) / fontScale.coerceAtLeast(0.5f)).coerceAtLeast(4f).toSp()
                            }
                            val pTf = resolveTypeface(pSt)
                            val pDecorations = buildList {
                                if (pSt.isUnderline) add(TextDecoration.Underline)
                                if (pSt.isStrikethrough) add(TextDecoration.LineThrough)
                            }
                            withStyle(
                                SpanStyle(
                                    color = Color(pSt.colorArgb),
                                    background = if (pSt.highlightColorArgb != 0) Color(pSt.highlightColorArgb) else Color.Unspecified,
                                    fontSize = pFontSizeSp,
                                    fontFamily = FontFamily(pTf),
                                    fontWeight = if (pSt.isBold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (pSt.isItalic) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = if (pDecorations.isNotEmpty()) TextDecoration.combine(pDecorations) else TextDecoration.None,
                                    baselineShift = when {
                                        pSt.isSuperscript -> BaselineShift(0.45f)
                                        pSt.isSubscript -> BaselineShift(-0.35f)
                                        else -> null
                                    },
                                    letterSpacing = if (pSt.charSpacing != 0f) (pSt.charSpacing / 12f).coerceIn(-0.2f, 1f).em else TextUnit.Unspecified
                                )
                            ) {
                                append(run.text)
                            }
                        }
                        if (pIdx < paras.lastIndex) append("\n")
                    }
                }
            }

            var tfv by remember(inlineBlock.id) {
                mutableStateOf(TextFieldValue(annotatedText, TextRange(0, annotatedText.length)))
            }
            if (tfv.annotatedString != annotatedText) {
                tfv = tfv.copy(
                    annotatedString = annotatedText,
                    selection = TextRange(
                        tfv.selection.start.coerceIn(0, annotatedText.length),
                        tfv.selection.end.coerceIn(0, annotatedText.length)
                    )
                )
            }

            val focusRequester = remember(inlineBlock.id) { FocusRequester() }
            LaunchedEffect(inlineBlock.id, isInlineEditing) {
                if (st.alignment != PdfTextAlign.JUSTIFY || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) {
                    runCatching { focusRequester.requestFocus() }
                }
                if (isInlineEditing && pendingDoubleTapPosNorm == null) {
                    val fullRange = TextRange(0, annotatedText.length)
                    tfv = tfv.copy(selection = fullRange)
                    onInlineSelectionChange(fullRange)
                }
            }
            LaunchedEffect(currentText) {
                if (tfv.text != currentText) {
                    tfv = TextFieldValue(annotatedText, TextRange(annotatedText.length))
                }
            }

            val maxAvailDp = with(density) { (0.98f * boxSize.width - leftPx).coerceAtLeast(48f).toDp() }
            val sizeModifier = if (isOriginallyMultiLine) {
                Modifier
                    .width(widthDp.coerceAtMost(maxAvailDp))
                    .heightIn(min = origHeightDp)
            } else {
                Modifier
                    .widthIn(min = origWidthDp.coerceAtMost(maxAvailDp), max = maxAvailDp)
                    .heightIn(min = origHeightDp)
            }
            val selectionColors = TextSelectionColors(
                handleColor = if (zoomScale > 1.05f) Color.Transparent else Color(0xFF2563EB),
                backgroundColor = Color(0xFF2563EB).copy(alpha = 0.25f)
            )
            CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                if (st.alignment == PdfTextAlign.JUSTIFY && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    val curOnTextChange by rememberUpdatedState(onInlineTextChange)
                    val curOnSelChange by rememberUpdatedState(onInlineSelectionChange)
                    val curInlineBlock by rememberUpdatedState(inlineBlock)
                    val curPendingTap by rememberUpdatedState(pendingDoubleTapPosNorm)
                    val curOnConsumeTap by rememberUpdatedState(onConsumeDoubleTapPos)
                    val pxSize = (effectivePt * scaleFactor).coerceAtLeast(8f)
                    val effMult = if (st.lineSpacing > 0f) st.lineSpacing.coerceIn(0.5f, 3.0f) else 1.0f
                    val spannableInline = remember(paras, scaleFactor) {
                        android.text.SpannableStringBuilder().apply {
                            paras.forEachIndexed { pIdx, pItem ->
                                val runsList = pItem.effectiveRuns()
                                for (rItem in runsList) {
                                    val sIdx = length
                                    append(rItem.text)
                                    val eIdx = length
                                    val rSt = rItem.style
                                    setSpan(android.text.style.ForegroundColorSpan(rSt.colorArgb), sIdx, eIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    if (rSt.highlightColorArgb != 0) {
                                        setSpan(android.text.style.BackgroundColorSpan(rSt.highlightColorArgb), sIdx, eIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                    val rTf = resolveTypeface(rSt)
                                    val rEffPt = if (rSt.isSuperscript || rSt.isSubscript) rSt.fontSizePt * 0.58f else rSt.fontSizePt
                                    val rPx = (rEffPt * scaleFactor).coerceAtLeast(8f)
                                    setSpan(
                                        object : android.text.style.MetricAffectingSpan() {
                                            override fun updateDrawState(ds: android.text.TextPaint) {
                                                ds.typeface = rTf
                                                ds.textSize = rPx
                                            }
                                            override fun updateMeasureState(ds: android.text.TextPaint) {
                                                ds.typeface = rTf
                                                ds.textSize = rPx
                                            }
                                        },
                                        sIdx,
                                        eIdx,
                                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                    )
                                    if (rSt.isUnderline) {
                                        setSpan(android.text.style.UnderlineSpan(), sIdx, eIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                    if (rSt.isStrikethrough) {
                                        setSpan(android.text.style.StrikethroughSpan(), sIdx, eIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                }
                                if (pIdx < paras.lastIndex) append("\n")
                            }
                        }
                    }
                    var lastRenderedSpannable by remember(inlineBlock.id) {
                        mutableStateOf<android.text.SpannableStringBuilder?>(null)
                    }
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            var isSyncing = false
                            object : android.widget.EditText(ctx) {
                                override fun onSelectionChanged(selStart: Int, selEnd: Int) {
                                    super.onSelectionChanged(selStart, selEnd)
                                    if (!isSyncing) {
                                        curOnSelChange(TextRange(selStart.coerceAtLeast(0), selEnd.coerceAtLeast(0)))
                                    }
                                }
                            }.apply {
                                background = null
                                setPadding(0, 0, 0, 0)
                                includeFontPadding = false
                                gravity = android.view.Gravity.TOP or android.view.Gravity.START
                                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                                    android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                isSingleLine = false
                                justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
                                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, pxSize)
                                typeface = resolvedTypeface
                                setTextColor(st.colorArgb)
                                val fm = paint.fontMetrics
                                val natH = (fm.descent - fm.ascent).coerceAtLeast(1f)
                                val tgtH = (pxSize * effMult).coerceAtLeast(4f)
                                setLineSpacing(0f, (tgtH / natH).coerceIn(0.65f, 3.0f))
                                isSyncing = true
                                lastRenderedSpannable = spannableInline
                                setText(spannableInline)
                                setSelection(0, text?.length ?: 0)
                                isSyncing = false
                                tag = false
                                addTextChangedListener(object : android.text.TextWatcher {
                                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                    override fun afterTextChanged(s: android.text.Editable?) {
                                        if (tag == true) return
                                        curOnTextChange(curInlineBlock, s?.toString().orEmpty())
                                    }
                                })
                                post {
                                    requestFocus()
                                    val tapPos = curPendingTap
                                    val l = layout
                                    if (tapPos != null && l != null) {
                                        val lx = ((tapPos.first - r.left) * boxSize.width.toFloat()).coerceAtLeast(0f)
                                        val ly = ((tapPos.second - r.top) * boxSize.height.toFloat()).coerceAtLeast(0f)
                                        val line = l.getLineForVertical(ly.toInt())
                                        val off = l.getOffsetForHorizontal(line, lx).coerceIn(0, text?.length ?: 0)
                                        setSelection(off, off)
                                        curOnSelChange(TextRange(off, off))
                                        curOnConsumeTap()
                                    }
                                }
                            }
                        },
                        update = { et ->
                            et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, pxSize)
                            et.typeface = resolvedTypeface
                            et.setTextColor(st.colorArgb)
                            val fm = et.paint.fontMetrics
                            val natH = (fm.descent - fm.ascent).coerceAtLeast(1f)
                            val tgtH = (pxSize * effMult).coerceAtLeast(4f)
                            et.setLineSpacing(0f, (tgtH / natH).coerceIn(0.65f, 3.0f))
                            if (lastRenderedSpannable !== spannableInline) {
                                lastRenderedSpannable = spannableInline
                                val selS = et.selectionStart.coerceIn(0, spannableInline.length)
                                val selE = et.selectionEnd.coerceIn(0, spannableInline.length)
                                et.tag = true
                                et.setText(spannableInline)
                                et.setSelection(selS, selE)
                                et.tag = false
                            }
                        },
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .then(sizeModifier)
                            .background(if (st.shadingColorArgb != 0) Color(st.shadingColorArgb) else Color.Transparent)
                            .then(
                                if (st.hasBorder) Modifier.border(1.dp, Color(st.colorArgb))
                                else Modifier
                            )
                            .padding(start = with(density) { (st.indentPt * scaleFactor).coerceAtLeast(0f).toDp() })
                    )
                } else {
                    BasicTextField(
                    value = tfv,
                    onValueChange = { newTfv ->
                        tfv = newTfv
                        onInlineSelectionChange(newTfv.selection)
                        if (newTfv.text != currentText) {
                            onInlineTextChange(inlineBlock, newTfv.text)
                        }
                    },
                    onTextLayout = { layoutResult ->
                        if (pendingDoubleTapPosNorm != null) {
                            val (tapX, tapY) = pendingDoubleTapPosNorm
                            val localX = ((tapX - r.left) * boxSize.width.toFloat()).coerceAtLeast(0f)
                            val localY = ((tapY - r.top) * boxSize.height.toFloat()).coerceAtLeast(0f)
                            val charOffset = layoutResult.getOffsetForPosition(Offset(localX, localY))
                                .coerceIn(0, tfv.text.length)
                            val newSel = TextRange(charOffset, charOffset)
                            tfv = tfv.copy(selection = newSel)
                            onInlineSelectionChange(newSel)
                            onConsumeDoubleTapPos()
                        }
                        val maxLineRightPx = (0 until layoutResult.lineCount)
                            .maxOfOrNull { layoutResult.getLineRight(it) }
                            ?: layoutResult.size.width.toFloat()
                        val measuredHeightPx = layoutResult.size.height.toFloat()
                        val newRight = if (isOriginallyMultiLine) {
                            r.right
                        } else {
                            (r.left + maxOf(maxLineRightPx / boxSize.width.toFloat(), inlineBlock.rect.width()))
                                .coerceIn(r.left + 0.02f, 0.98f)
                        }
                        val newBottom = (r.top + maxOf(measuredHeightPx / boxSize.height.toFloat(), inlineBlock.rect.height()))
                            .coerceIn(r.top + 0.015f, 0.98f)
                        if (existing != null && currentText != inlineBlock.text &&
                            (kotlin.math.abs(newRight - r.right) > 0.002f ||
                            kotlin.math.abs(newBottom - r.bottom) > 0.002f)
                        ) {
                            onMoveOrResizeBlock(inlineBlock, RectF(r.left, r.top, newRight, newBottom), false)
                        }
                    },
                    textStyle = TextStyle(
                        color = Color(st.colorArgb),
                        fontSize = fontSizeSp,
                        fontFamily = composeFont,
                        fontWeight = if (st.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (st.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = TextDecoration.combine(
                            buildList {
                                if (st.isUnderline) add(TextDecoration.Underline)
                                if (st.isStrikethrough) add(TextDecoration.LineThrough)
                            }
                        ),
                        textAlign = composeAlign,
                        lineHeight = (fontSizeSp.value * (if (st.lineSpacing > 0f) st.lineSpacing.coerceIn(0.5f, 3.0f) else 1.0f)).sp,
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Top,
                            trim = LineHeightStyle.Trim.None
                        ),
                        letterSpacing = if (st.charSpacing != 0f) (st.charSpacing / 12f).coerceIn(-0.2f, 1f).em else TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    cursorBrush = SolidColor(Color.Black),
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .then(sizeModifier)
                        .background(if (st.shadingColorArgb != 0) Color(st.shadingColorArgb) else Color.Transparent)
                        .then(
                            if (st.hasBorder) Modifier.border(1.dp, Color(st.colorArgb))
                            else Modifier
                        )
                        .padding(start = with(density) { (st.indentPt * scaleFactor).coerceAtLeast(0f).toDp() })
                        .focusRequester(focusRequester)
                    )
                }
            }
        }

        // Live interactive Watermark preview & staged WatermarkOverlay
        val stagedWm = overlays
            .filterIsInstance<PdfOverlay.WatermarkOverlay>()
            .lastOrNull { it.config.targetPages == null || it.config.targetPages.contains(pageIndex) }
        val effectiveWm = watermarkPreviewConfig ?: stagedWm?.takeIf { !it.isDeleted }?.config
        val showWmBox = watermarkPreviewConfig != null
        if (effectiveWm != null && boxSize.width > 10 && boxSize.height > 10) {
            if (showWmBox && !isWatermarkPageIncluded) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0x664B5563))
                )
            } else {
                val wm = effectiveWm
                val curWm by rememberUpdatedState(wm)
                val curOnWatermarkDrag by rememberUpdatedState(onWatermarkDrag)
                val curOnWatermarkScale by rememberUpdatedState(onWatermarkScale)
                val density = LocalDensity.current
                val estPageWidthPt = if (bitmap != null && bitmap.width > bitmap.height) {
                    595f * (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1))
                } else 595f
                val scaleFactor = boxSize.width.toFloat() / estPageWidthPt
                val wmFontSp = with(density) { (wm.fontSize * scaleFactor).coerceIn(6f, 260f).toSp() }
                val wmFontFamily = when {
                    wm.fontName.contains("times", true) || wm.fontName.contains("serif", true) -> FontFamily.Serif
                    wm.fontName.contains("courier", true) || wm.fontName.contains("mono", true) -> FontFamily.Monospace
                    else -> FontFamily.SansSerif
                }
                val wmBmp = remember(wm.imageUri) {
                    wm.imageUri?.let { uriStr ->
                        runCatching {
                            pageContext.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                                BitmapFactory.decodeStream(it)?.asImageBitmap()
                            }
                        }.getOrNull()
                    }
                }
                val centers = if (wm.isTiled) {
                    val dx = wm.xNorm - 0.5f
                    val dy = wm.yNorm - 0.5f
                    listOf(0.22f, 0.5f, 0.78f).flatMap { xn -> listOf(0.2f, 0.5f, 0.8f).map { yn -> (xn + dx) to (yn + dy) } }
                } else {
                    listOf(wm.xNorm to wm.yNorm)
                }
                centers.forEachIndexed { cIdx, (cxNorm, cyNorm) ->
                    val isPrimary = showWmBox && (!wm.isTiled || cIdx == 4)
                    val cxPx = cxNorm * boxSize.width
                    val cyPx = cyNorm * boxSize.height
                    val imgW = (boxSize.width * wm.imageScale.coerceIn(0.08f, 0.9f)).toInt().coerceAtLeast(24)
                    var wmBoxSize by remember { mutableStateOf(IntSize.Zero) }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(cxPx.toInt(), cyPx.toInt()) }
                            .size(0.dp)
                            .wrapContentSize(align = Alignment.Center, unbounded = true)
                    ) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (wmBmp != null) {
                                        val imgH = (imgW * wmBmp.height / wmBmp.width.coerceAtLeast(1)).coerceAtLeast(24)
                                        Modifier.size(
                                            with(density) { imgW.toDp() },
                                            with(density) { imgH.toDp() }
                                        )
                                    } else {
                                        Modifier.layout { measurable, _ ->
                                            val placeable = measurable.measure(Constraints())
                                            layout(placeable.width, placeable.height) {
                                                placeable.placeRelative(0, 0)
                                            }
                                        }
                                    }
                                )
                                .onSizeChanged { wmBoxSize = it }
                                .graphicsLayer {
                                    rotationZ = wm.rotationDegrees
                                    alpha = wm.opacity.coerceIn(0.05f, 1f)
                                }
                                .then(
                                    if (isPrimary) {
                                        Modifier
                                            .border(
                                                width = if (isWatermarkMoveMode) 2.dp else 1.dp,
                                                color = if (isWatermarkMoveMode) Color(0xFF2563EB) else Color(0xFF3B82F6).copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .pointerInput(wm.isTiled, isWatermarkMoveMode) {
                                                detectDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    val wCur = curWm ?: return@detectDragGestures
                                                    val rad = Math.toRadians(wCur.rotationDegrees.toDouble())
                                                    val cos = kotlin.math.cos(rad).toFloat()
                                                    val sin = kotlin.math.sin(rad).toFloat()
                                                    val screenDx = dragAmount.x * cos - dragAmount.y * sin
                                                    val screenDy = dragAmount.x * sin + dragAmount.y * cos
                                                    val nx = wCur.xNorm + screenDx / boxSize.width.coerceAtLeast(1)
                                                    val ny = wCur.yNorm + screenDy / boxSize.height.coerceAtLeast(1)
                                                    curOnWatermarkDrag(nx, ny)
                                                }
                                            }
                                        .then(
                                            if (!isWatermarkMoveMode) Modifier.clickable { onWatermarkInlineTap() }
                                            else Modifier
                                        )
                                } else Modifier
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (wmBmp != null) {
                            Image(
                                bitmap = wmBmp,
                                contentDescription = "Watermark Image",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (isPrimary && watermarkInlineEditing) {
                            BasicTextField(
                                value = wm.text,
                                onValueChange = onWatermarkInlineTextChange,
                                textStyle = TextStyle(
                                    color = Color(wm.colorArgb),
                                    fontSize = wmFontSp,
                                    fontFamily = wmFontFamily,
                                    fontWeight = if (wm.isBold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (wm.isItalic) FontStyle.Italic else FontStyle.Normal,
                                    textAlign = TextAlign.Center,
                                    lineHeight = (wmFontSp.value * 1.2f).sp
                                ),
                                cursorBrush = SolidColor(Color(wm.colorArgb)),
                                singleLine = false,
                                maxLines = 6
                            )
                        } else {
                            Text(
                                text = wm.text.ifBlank { "WATERMARK" },
                                color = Color(wm.colorArgb),
                                fontSize = wmFontSp,
                                fontFamily = wmFontFamily,
                                fontWeight = if (wm.isBold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (wm.isItalic) FontStyle.Italic else FontStyle.Normal,
                                textAlign = TextAlign.Center,
                                lineHeight = (wmFontSp.value * 1.2f).sp,
                                softWrap = false,
                                maxLines = 6
                            )
                        }
                        if (isPrimary) {
                            listOf(
                                Alignment.TopStart to (-1f to -1f),
                                Alignment.TopEnd to (1f to -1f),
                                Alignment.BottomStart to (-1f to 1f),
                                Alignment.BottomEnd to (1f to 1f)
                            ).forEach { (align, dir) ->
                                Box(
                                    modifier = Modifier
                                        .align(align)
                                        .size(16.dp)
                                        .padding(2.dp)
                                        .background(ActiveAccent, CircleShape)
                                        .border(1.5.dp, Color.White, CircleShape)
                                        .pointerInput(align) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val outwardPx = dragAmount.x * dir.first + dragAmount.y * dir.second
                                                val refDim = wmBoxSize.width.coerceAtLeast(80).toFloat()
                                                val factor = (1f + outwardPx / refDim).coerceIn(0.85f, 1.15f)
                                                curOnWatermarkScale(factor)
                                            }
                                        }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }

        // Link mode overlays & normal-mode tap-to-open hotspots (merged with undoable LinkOverlays)
        if (boxSize.width > 10 && boxSize.height > 10) {
            val linkOvMap = overlays.filterIsInstance<PdfOverlay.LinkOverlay>().associateBy { it.id }
            val effectiveLinks = buildList {
                pageLinks.forEach { base ->
                    val ov = linkOvMap[base.id]
                    if (ov == null) add(base)
                    else if (!ov.isDeleted) add(ov.link)
                }
                linkOvMap.values.filter { !it.isDeleted && pageLinks.none { b -> b.id == it.id } }.forEach { add(it.link) }
            }

            // Draw staged LinkOverlay visual styling (Underline / Box / Label)
            linkOvMap.values.filter { !it.isDeleted }.forEach { ov ->
                val lnk = ov.link
                if (activeLinkDraft?.editingLinkId != lnk.id) {
                    val lx = (lnk.rect.left * boxSize.width).toInt()
                    val ty = (lnk.rect.top * boxSize.height).toInt()
                    val lw = ((lnk.rect.width() * boxSize.width).toInt()).coerceAtLeast(16)
                    val lh = ((lnk.rect.height() * boxSize.height).toInt()).coerceAtLeast(14)
                    val density = LocalDensity.current
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lx, ty) }
                            .size(with(density) { lw.toDp() }, with(density) { lh.toDp() })
                            .then(
                                if (lnk.style == PdfLinkStyle.BOX) Modifier.border(1.5.dp, Color(lnk.colorArgb))
                                else Modifier
                            ),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (lnk.style == PdfLinkStyle.UNDERLINE) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .background(Color(lnk.colorArgb))
                            )
                        }
                        if (lnk.labelText.isNotBlank()) {
                            Text(
                                text = lnk.labelText,
                                color = Color(lnk.colorArgb),
                                fontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
            }

            if (isLinkMode) {
                effectiveLinks.forEach { lnk ->
                    val isEditingThis = activeLinkDraft?.editingLinkId == lnk.id
                    if (!isEditingThis) {
                        val lx = (lnk.rect.left * boxSize.width).toInt()
                        val ty = (lnk.rect.top * boxSize.height).toInt()
                        val lw = ((lnk.rect.width() * boxSize.width).toInt()).coerceAtLeast(16)
                        val lh = ((lnk.rect.height() * boxSize.height).toInt()).coerceAtLeast(14)
                        val density = LocalDensity.current
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(lx, ty) }
                                .size(with(density) { lw.toDp() }, with(density) { lh.toDp() })
                                .border(1.5.dp, Color(0xFF0284C7), RoundedCornerShape(3.dp))
                                .background(Color(0xFF0284C7).copy(alpha = 0.12f))
                                .clickable { onSelectExistingLink(lnk) }
                        )
                    }
                }
                activeLinkDraft?.let { draft ->
                    val curDraft by rememberUpdatedState(draft)
                    val curOnLinkRectChange by rememberUpdatedState(onLinkRectChange)
                    val r = draft.rect
                    val lx = (r.left * boxSize.width).toInt()
                    val ty = (r.top * boxSize.height).toInt()
                    val lw = ((r.width() * boxSize.width).toInt()).coerceAtLeast(24)
                    val lh = ((r.height() * boxSize.height).toInt()).coerceAtLeast(18)
                    val density = LocalDensity.current
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lx, ty) }
                            .size(with(density) { lw.toDp() }, with(density) { lh.toDp() })
                            .border(2.dp, Color(0xFF2563EB), RoundedCornerShape(3.dp))
                            .background(Color(draft.colorArgb).copy(alpha = 0.15f))
                            .pointerInput(isLinkMode) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val cr = curDraft.rect
                                    val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                    val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                    val rw = cr.width()
                                    val rh = cr.height()
                                    val nl = (cr.left + dx).coerceIn(0.01f, (0.99f - rw).coerceAtLeast(0.01f))
                                    val nt = (cr.top + dy).coerceIn(0.01f, (0.99f - rh).coerceAtLeast(0.01f))
                                    curOnLinkRectChange(RectF(nl, nt, nl + rw, nt + rh))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (draft.labelText.isNotBlank()) {
                            Text(
                                text = draft.labelText,
                                color = Color(draft.colorArgb),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        // 4 corner resize handles (stretch/resize any corner like an object)
                        listOf(
                            Alignment.TopStart to (-1 to -1),
                            Alignment.TopEnd to (1 to -1),
                            Alignment.BottomStart to (-1 to 1),
                            Alignment.BottomEnd to (1 to 1)
                        ).forEach { (align, dir) ->
                            Box(
                                modifier = Modifier
                                    .align(align)
                                    .size(16.dp)
                                    .padding(2.dp)
                                    .background(Color(0xFF2563EB), CircleShape)
                                    .border(1.5.dp, Color.White, CircleShape)
                                    .pointerInput(isLinkMode, align) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val cr = curDraft.rect
                                            val dx = dragAmount.x / boxSize.width.coerceAtLeast(1)
                                            val dy = dragAmount.y / boxSize.height.coerceAtLeast(1)
                                            val nl = if (dir.first < 0) (cr.left + dx).coerceIn(0.01f, cr.right - 0.05f) else cr.left
                                            val nr = if (dir.first > 0) (cr.right + dx).coerceIn(cr.left + 0.05f, 0.99f) else cr.right
                                            val nt = if (dir.second < 0) (cr.top + dy).coerceIn(0.01f, cr.bottom - 0.025f) else cr.top
                                            val nb = if (dir.second > 0) (cr.bottom + dy).coerceIn(cr.top + 0.025f, 0.99f) else cr.bottom
                                            curOnLinkRectChange(RectF(nl, nt, nr, nb))
                                        }
                                    }
                            )
                        }
                    }
                }
            } else if (activeTool == AnnotationTool.NONE && watermarkPreviewConfig == null && !isHeaderFooterMode) {
                effectiveLinks.forEach { lnk ->
                    val lx = (lnk.rect.left * boxSize.width).toInt()
                    val ty = (lnk.rect.top * boxSize.height).toInt()
                    val lw = ((lnk.rect.width() * boxSize.width).toInt()).coerceAtLeast(16)
                    val lh = ((lnk.rect.height() * boxSize.height).toInt()).coerceAtLeast(14)
                    val density = LocalDensity.current
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lx, ty) }
                            .size(with(density) { lw.toDp() }, with(density) { lh.toDp() })
                            .clickable { onTapLink(lnk) }
                    )
                }
            }
        }
    }
}

private fun computeSnappedMarkupRects(
    textBlocks: List<PdfTextBlock>,
    start: Pair<Float, Float>,
    end: Pair<Float, Float>
): List<RectF> {
    val dragL = minOf(start.first, end.first) - 0.03f
    val dragR = maxOf(start.first, end.first) + 0.03f
    val dragT = minOf(start.second, end.second) - 0.03f
    val dragB = maxOf(start.second, end.second) + 0.03f
    val scopedBlocks = textBlocks.filter { blk ->
        blk.rect.right >= dragL && blk.rect.left <= dragR &&
            blk.rect.bottom >= dragT && blk.rect.top <= dragB
    }
    val allChars = scopedBlocks.flatMap { blk ->
        if (blk.charRects.isNotEmpty()) {
            blk.charRects
        } else {
            val lineCount = blk.initialParagraphs.size.coerceAtLeast(blk.text.lines().size).coerceAtLeast(1)
            val lineH = (blk.rect.height() / lineCount).coerceAtLeast(0.008f)
            (0 until lineCount).map { li ->
                val lTop = blk.rect.top + li * lineH
                RectF(blk.rect.left, lTop, blk.rect.right, (lTop + lineH).coerceAtMost(blk.rect.bottom))
            }
        }
    }
    if (allChars.isEmpty()) return emptyList()
    val orderedChars = allChars.sortedWith(compareBy<RectF> { (it.centerY() / 0.015f).toInt() }.thenBy { it.left })

    fun nearestCharIndex(pt: Pair<Float, Float>): Int? {
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        for (i in orderedChars.indices) {
            val c = orderedChars[i]
            val dx = when {
                pt.first < c.left -> c.left - pt.first
                pt.first > c.right -> pt.first - c.right
                else -> 0f
            }
            val dy = when {
                pt.second < c.top -> c.top - pt.second
                pt.second > c.bottom -> pt.second - c.bottom
                else -> 0f
            }
            if (dy <= 0.032f && dx <= 0.045f) {
                val d = dx * dx + dy * dy * 4f
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = i
                }
            }
        }
        return if (bestIdx >= 0) bestIdx else null
    }

    val startIdx = nearestCharIndex(start)
    val endIdx = nearestCharIndex(end)
    if (startIdx == null && endIdx == null) return emptyList()

    val lo = minOf(startIdx ?: endIdx!!, endIdx ?: startIdx!!)
    val hi = maxOf(startIdx ?: endIdx!!, endIdx ?: startIdx!!)
    val selected = orderedChars.subList(lo, hi + 1)
    if (selected.isEmpty()) return emptyList()

    val result = mutableListOf<RectF>()
    var curLine = mutableListOf(selected.first())
    for (i in 1 until selected.size) {
        val c = selected[i]
        if (kotlin.math.abs(c.centerY() - curLine.first().centerY()) < 0.012f) {
            curLine.add(c)
        } else {
            result.add(
                RectF(
                    curLine.minOf { it.left },
                    curLine.minOf { it.top },
                    curLine.maxOf { it.right },
                    curLine.maxOf { it.bottom }
                )
            )
            curLine = mutableListOf(c)
        }
    }
    result.add(
        RectF(
            curLine.minOf { it.left },
            curLine.minOf { it.top },
            curLine.maxOf { it.right },
            curLine.maxOf { it.bottom }
        )
    )
    return result
}

private fun resolveWatermarkTargetPages(
    scope: WatermarkPageScope,
    customText: String,
    currentPage: Int,
    pageCount: Int
): Set<Int>? {
    if (pageCount <= 0) return null
    return when (scope) {
        WatermarkPageScope.ALL -> null
        WatermarkPageScope.CURRENT -> setOf(currentPage.coerceIn(0, pageCount - 1))
        WatermarkPageScope.ODD -> (0 until pageCount).filter { (it + 1) % 2 == 1 }.toSet()
        WatermarkPageScope.EVEN -> (0 until pageCount).filter { (it + 1) % 2 == 0 }.toSet()
        WatermarkPageScope.CUSTOM -> {
            val out = mutableSetOf<Int>()
            customText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
                if (part.contains('-')) {
                    val segs = part.split('-', limit = 2)
                    val s = segs.getOrNull(0)?.trim()?.toIntOrNull()
                    val e = segs.getOrNull(1)?.trim()?.toIntOrNull()
                    if (s != null && e != null) {
                        val lo = minOf(s, e).coerceIn(1, pageCount)
                        val hi = maxOf(s, e).coerceIn(1, pageCount)
                        for (p in lo..hi) out.add(p - 1)
                    }
                } else {
                    val p = part.toIntOrNull()
                    if (p != null && p in 1..pageCount) out.add(p - 1)
                }
            }
            out.ifEmpty { setOf(currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))) }
        }
    }
}

@Composable
private fun CompactBarAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    tint: Color = if (active) ActiveAccent else Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = tint, fontSize = 11.sp, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatermarkBottomPanel(
    config: WatermarkConfig,
    detectedWatermark: com.propdf.editor.domain.DetectedWatermark,
    isDetecting: Boolean,
    isAddingOrEditing: Boolean,
    isMoveMode: Boolean,
    activeSubPanel: String?,
    pageCount: Int,
    currentPage: Int,
    resolvedPageCount: Int,
    onStartAddOrEdit: () -> Unit,
    onToggleMove: () -> Unit,
    onToggleSubPanel: (String) -> Unit,
    onConfigChange: (WatermarkConfig) -> Unit,
    onPickImage: () -> Unit,
    onRemove: (Set<Int>?) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit
) {
    var showRemoveScopeDialog by remember { mutableStateOf(false) }

    Surface(
        color = BarDarkBg,
        tonalElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isMoveMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Drag watermark freely on page", color = ActiveAccent, fontSize = 12.sp)
                    TextButton(onClick = onToggleMove) {
                        Text("Done", color = ActiveAccent, fontSize = 12.sp)
                    }
                }
            } else if (activeSubPanel != null && activeSubPanel != "FORMAT" && (isAddingOrEditing || detectedWatermark.isPresent)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (activeSubPanel) {
                        "TEXT" -> {
                            OutlinedTextField(
                                value = config.text,
                                onValueChange = { onConfigChange(config.copy(text = it, imageUri = null)) },
                                label = { Text("Watermark text") },
                                singleLine = false,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = ActiveAccent,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                    focusedLabelColor = ActiveAccent,
                                    unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                                )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("CONFIDENTIAL", "DRAFT", "COPY", "DO NOT COPY", "APPROVED").forEach { preset ->
                                    FilterChip(
                                        selected = config.text.equals(preset, ignoreCase = true) && config.imageUri == null,
                                        onClick = { onConfigChange(config.copy(text = preset, imageUri = null)) },
                                        label = { Text(preset, fontSize = 11.sp) }
                                    )
                                }
                                FilterChip(
                                    selected = config.imageUri != null,
                                    onClick = onPickImage,
                                    label = { Text("Image", fontSize = 11.sp) }
                                )
                            }
                            if (config.imageUri != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Img ${(config.imageScale * 100).toInt()}%", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(72.dp))
                                    Slider(
                                        value = config.imageScale,
                                        onValueChange = { onConfigChange(config.copy(imageScale = it)) },
                                        valueRange = 0.1f..0.85f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        "ROTATE" -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = config.isTiled,
                                    onClick = { onConfigChange(config.copy(isTiled = !config.isTiled)) },
                                    label = { Text("Tiled", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = config.isBehindContent,
                                    onClick = { onConfigChange(config.copy(isBehindContent = true)) },
                                    label = { Text("Behind", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = !config.isBehindContent,
                                    onClick = { onConfigChange(config.copy(isBehindContent = false)) },
                                    label = { Text("Above", fontSize = 11.sp) }
                                )
                                listOf(0f, 45f, -45f, 90f).forEach { deg ->
                                    FilterChip(
                                        selected = kotlin.math.abs(config.rotationDegrees - deg) < 1f,
                                        onClick = { onConfigChange(config.copy(rotationDegrees = deg)) },
                                        label = { Text("${deg.toInt()}°", fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WatermarkPositionPreset.entries.filter { it != WatermarkPositionPreset.CUSTOM }.forEach { preset ->
                                    FilterChip(
                                        selected = !config.isTiled && config.positionPreset == preset,
                                        onClick = {
                                            onConfigChange(
                                                config.copy(
                                                    positionPreset = preset,
                                                    xNorm = preset.xNorm,
                                                    yNorm = preset.yNorm,
                                                    isTiled = false
                                                )
                                            )
                                        },
                                        label = { Text(preset.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${config.rotationDegrees.toInt()}°", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(42.dp))
                                Slider(
                                    value = config.rotationDegrees,
                                    onValueChange = { onConfigChange(config.copy(rotationDegrees = it)) },
                                    valueRange = -180f..180f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        "PAGES" -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WatermarkPageScope.entries.forEach { sc ->
                                    FilterChip(
                                        selected = config.pageScope == sc,
                                        onClick = { onConfigChange(config.copy(pageScope = sc)) },
                                        label = {
                                            val txt = if (sc == WatermarkPageScope.CURRENT) "Page ${currentPage + 1}" else sc.label
                                            Text(txt, fontSize = 11.sp)
                                        }
                                    )
                                }
                            }
                            if (config.pageScope == WatermarkPageScope.CUSTOM) {
                                OutlinedTextField(
                                    value = config.customPagesText,
                                    onValueChange = { onConfigChange(config.copy(customPagesText = it)) },
                                    label = { Text("Pages (e.g. 1-3, 5 of $pageCount)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = ActiveAccent,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                        focusedLabelColor = ActiveAccent,
                                        unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                                    )
                                )
                            }
                            Text("Target: $resolvedPageCount of $pageCount page(s)", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                        }
                    }
                }
            }

            if (!detectedWatermark.isPresent && !isAddingOrEditing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isDetecting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ActiveAccent
                            )
                            Text("Scanning for watermarks...", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                        }
                    } else {
                        Text("No watermark found", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                    androidx.compose.material3.Button(
                        onClick = onStartAddOrEdit,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = ActiveAccent, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+ Add Watermark", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CompactBarAction(Icons.Default.Edit, "Text", active = activeSubPanel == "TEXT") { onToggleSubPanel("TEXT") }
                    CompactBarAction(Icons.Default.OpenWith, "Move", active = isMoveMode, onClick = onToggleMove)
                    CompactBarAction(Icons.Default.RotateRight, "Layout", active = activeSubPanel == "ROTATE") { onToggleSubPanel("ROTATE") }
                    CompactBarAction(Icons.Default.FormatSize, "Format", active = activeSubPanel == "FORMAT") { onToggleSubPanel("FORMAT") }
                    CompactBarAction(Icons.Default.Bookmark, "Pages", active = activeSubPanel == "PAGES") { onToggleSubPanel("PAGES") }
                    if (detectedWatermark.isPresent) {
                        CompactBarAction(
                            Icons.Default.Delete,
                            "Remove",
                            tint = Color(0xFFF87171),
                            onClick = {
                                if (pageCount > 1) showRemoveScopeDialog = true else onRemove(null)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showRemoveScopeDialog) {
        PageScopeRemoveDialog(
            title = "Remove Watermark",
            pageCount = pageCount,
            currentPage = currentPage,
            initialScope = config.pageScope,
            initialCustomText = config.customPagesText,
            onDismiss = { showRemoveScopeDialog = false },
            onConfirm = { targetPages ->
                showRemoveScopeDialog = false
                onRemove(targetPages)
            }
        )
    }

    if (activeSubPanel == "FORMAT" && (isAddingOrEditing || detectedWatermark.isPresent)) {
        val wmContext = LocalContext.current
        val allFonts = remember { FontCatalog.getAllFonts() }
        var showWmFontMenu by remember { mutableStateOf(false) }
        var showWmSizeMenu by remember { mutableStateOf(false) }
        var showWmColorRow by remember { mutableStateOf(false) }
        var showWmCustomColor by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { onToggleSubPanel("FORMAT") },
            containerColor = Color(0xFF262626),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "FORMAT WATERMARK",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Bold
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showWmFontMenu = true }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = config.fontName,
                            color = Color.White,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.8f))
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
                }

                if (showWmFontMenu) {
                    var fontSearch by remember { mutableStateOf("") }
                    val filteredFonts = remember(fontSearch, allFonts) {
                        if (fontSearch.isBlank()) allFonts
                        else allFonts.filter { it.contains(fontSearch, ignoreCase = true) }
                    }
                    AlertDialog(
                        onDismissRequest = { showWmFontMenu = false },
                        title = { Text("Select Font (${allFonts.size} available)") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = fontSearch,
                                    onValueChange = { fontSearch = it },
                                    placeholder = { Text("Search fonts (e.g. Calibri, Georgia...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyColumn(modifier = Modifier.height(300.dp)) {
                                    items(filteredFonts) { fname ->
                                        val previewFont = remember(fname) {
                                            val assetPath = FontCatalog.findBundledAssetFont(fname)
                                            val tf = if (assetPath != null) {
                                                runCatching { android.graphics.Typeface.createFromAsset(wmContext.assets, assetPath) }.getOrNull()
                                            } else {
                                                FontCatalog.findSystemFontFile(fname)?.let { f ->
                                                    runCatching { android.graphics.Typeface.createFromFile(f) }.getOrNull()
                                                }
                                            }
                                            if (tf != null) {
                                                FontFamily(tf)
                                            } else {
                                                val lf = fname.lowercase()
                                                when {
                                                    lf.contains("times") || lf.contains("georgia") ||
                                                        lf.contains("garamond") || lf.contains("cambria") ||
                                                        lf.contains("palatino") || lf.contains("serif") -> FontFamily.Serif
                                                    lf.contains("courier") || lf.contains("consolas") ||
                                                        lf.contains("mono") || lf.contains("fira") -> FontFamily.Monospace
                                                    else -> FontFamily.SansSerif
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    showWmFontMenu = false
                                                    onConfigChange(config.copy(fontName = fname))
                                                }
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val isSelected = fname.equals(config.fontName, ignoreCase = true)
                                            Text(
                                                text = fname,
                                                fontFamily = previewFont,
                                                modifier = Modifier.weight(1f),
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            if (isSelected) {
                                                Icon(Icons.Default.Check, null, tint = ActiveAccent)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showWmFontMenu = false }) { Text("Close") }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.width(68.dp)) {
                        Column(modifier = Modifier.clickable { showWmSizeMenu = true }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${config.fontSize.toInt()}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.8f))
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
                        }
                        if (showWmSizeMenu) {
                            var sizeDraft by remember(config.fontSize) {
                                mutableStateOf("${config.fontSize.toInt()}")
                            }
                            AlertDialog(
                                onDismissRequest = { showWmSizeMenu = false },
                                title = { Text("Font Size (pt)") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = sizeDraft,
                                            onValueChange = { sizeDraft = it },
                                            label = { Text("Enter size (12 - 144 pt)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(listOf(12f, 16f, 20f, 24f, 32f, 40f, 48f, 60f, 72f, 96f, 120f, 144f)) { sz ->
                                                FilterChip(
                                                    selected = kotlin.math.abs(config.fontSize - sz) < 0.5f,
                                                    onClick = {
                                                        showWmSizeMenu = false
                                                        onConfigChange(config.copy(fontSize = sz))
                                                    },
                                                    label = { Text("${sz.toInt()}") }
                                                )
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        val parsed = sizeDraft.toFloatOrNull()?.coerceIn(12f, 144f)
                                        if (parsed != null) {
                                            onConfigChange(config.copy(fontSize = parsed))
                                        }
                                        showWmSizeMenu = false
                                    }) { Text("Apply") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showWmSizeMenu = false }) { Text("Cancel") }
                                }
                            )
                        }
                    }

                    Text(
                        text = "A+",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                onConfigChange(config.copy(fontSize = (config.fontSize + 2f).coerceIn(12f, 144f)))
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Text(
                        text = "A-",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                onConfigChange(config.copy(fontSize = (config.fontSize - 2f).coerceIn(12f, 144f)))
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )

                    IconButton(
                        onClick = { onConfigChange(config.copy(isBold = !config.isBold)) },
                        modifier = Modifier
                            .size(34.dp)
                            .background(if (config.isBold) ActiveAccent.copy(alpha = 0.25f) else Color.Transparent, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.FormatBold, contentDescription = "Bold", tint = if (config.isBold) ActiveAccent else Color.White)
                    }
                    IconButton(
                        onClick = { onConfigChange(config.copy(isItalic = !config.isItalic)) },
                        modifier = Modifier
                            .size(34.dp)
                            .background(if (config.isItalic) ActiveAccent.copy(alpha = 0.25f) else Color.Transparent, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.FormatItalic, contentDescription = "Italic", tint = if (config.isItalic) ActiveAccent else Color.White)
                    }

                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(config.colorArgb))
                            .border(2.dp, if (showWmColorRow) ActiveAccent else Color.White.copy(alpha = 0.7f), CircleShape)
                            .clickable { showWmColorRow = !showWmColorRow }
                    )
                }

                if (showWmColorRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RICH_PALETTE_COLORS.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(col))
                                    .border(
                                        width = if (config.colorArgb == col) 2.5.dp else 1.dp,
                                        color = if (config.colorArgb == col) ActiveAccent else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { onConfigChange(config.copy(colorArgb = col)) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(1.5.dp, ActiveAccent, CircleShape)
                                .clickable { showWmCustomColor = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (showWmCustomColor) {
                    ColorPickerDialog(
                        initialColorArgb = config.colorArgb,
                        onColorSelected = { col ->
                            onConfigChange(config.copy(colorArgb = col))
                            showWmCustomColor = false
                        },
                        onDismiss = { showWmCustomColor = false }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Opacity ${(config.opacity * 100).toInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, modifier = Modifier.width(84.dp))
                    Slider(
                        value = config.opacity,
                        onValueChange = { onConfigChange(config.copy(opacity = it)) },
                        valueRange = 0.05f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun LinkBottomPanel(
    draft: LinkDraftConfig,
    pageLinks: List<PdfLinkAnnotation>,
    isLoading: Boolean,
    isAddingOrEditing: Boolean,
    isMoveMode: Boolean,
    activeSubPanel: String?,
    pageCount: Int,
    currentPage: Int,
    resolvedPageCount: Int,
    onStartAdd: () -> Unit,
    onEditTarget: () -> Unit,
    onToggleMove: () -> Unit,
    onToggleSubPanel: (String) -> Unit,
    onDraftChange: (LinkDraftConfig) -> Unit,
    onRemoveSelected: (Set<Int>?) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit
) {
    var showRemoveLinkScopeDialog by remember { mutableStateOf(false) }

    Surface(
        color = BarDarkBg,
        tonalElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isAddingOrEditing && isMoveMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Drag link box to move or stretch corners", color = ActiveAccent, fontSize = 12.sp)
                    TextButton(onClick = onToggleMove) {
                        Text("Done", color = ActiveAccent, fontSize = 12.sp)
                    }
                }
            } else if (isAddingOrEditing && activeSubPanel != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (activeSubPanel) {
                        "STYLE" -> {
                            var showLinkCustomColor by remember { mutableStateOf(false) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PdfLinkStyle.entries.forEach { st ->
                                    FilterChip(
                                        selected = draft.style == st,
                                        onClick = { onDraftChange(draft.copy(style = st)) },
                                        label = { Text(st.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RICH_PALETTE_COLORS.forEach { col ->
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(col))
                                            .border(
                                                width = if (draft.colorArgb == col) 2.5.dp else 1.dp,
                                                color = if (draft.colorArgb == col) ActiveAccent else Color.White.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable { onDraftChange(draft.copy(colorArgb = col)) }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .border(1.5.dp, ActiveAccent, CircleShape)
                                        .clickable { showLinkCustomColor = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (showLinkCustomColor) {
                                ColorPickerDialog(
                                    initialColorArgb = draft.colorArgb,
                                    onColorSelected = { col ->
                                        onDraftChange(draft.copy(colorArgb = col))
                                        showLinkCustomColor = false
                                    },
                                    onDismiss = { showLinkCustomColor = false }
                                )
                            }
                        }
                        "PAGES" -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WatermarkPageScope.entries.forEach { sc ->
                                    FilterChip(
                                        selected = draft.pageScope == sc,
                                        onClick = { onDraftChange(draft.copy(pageScope = sc)) },
                                        label = {
                                            val txt = if (sc == WatermarkPageScope.CURRENT) "Page ${currentPage + 1}" else sc.label
                                            Text(txt, fontSize = 11.sp)
                                        }
                                    )
                                }
                            }
                            if (draft.pageScope == WatermarkPageScope.CUSTOM) {
                                OutlinedTextField(
                                    value = draft.customPagesText,
                                    onValueChange = { onDraftChange(draft.copy(customPagesText = it)) },
                                    label = { Text("Pages (e.g. 1-3, 5 of $pageCount)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = ActiveAccent,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                        focusedLabelColor = ActiveAccent,
                                        unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                                    )
                                )
                            }
                            Text("Will apply to $resolvedPageCount of $pageCount page(s)", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                        }
                    }
                }
            }

            if (!isAddingOrEditing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isLoading && pageLinks.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ActiveAccent
                            )
                            Text("Scanning for links...", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                    } else {
                        val statusTxt = if (pageLinks.isEmpty()) {
                            "No links found on page ${currentPage + 1}"
                        } else {
                            "${pageLinks.size} link(s) found — tap box to edit"
                        }
                        Text(statusTxt, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                    androidx.compose.material3.Button(
                        onClick = onStartAdd,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = ActiveAccent, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+ Add Link", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CompactBarAction(Icons.Default.Edit, "Target", onClick = onEditTarget)
                    CompactBarAction(Icons.Default.OpenWith, "Move", active = isMoveMode, onClick = onToggleMove)
                    CompactBarAction(Icons.Default.FormatSize, "Style", active = activeSubPanel == "STYLE") { onToggleSubPanel("STYLE") }
                    CompactBarAction(Icons.Default.Bookmark, "Pages", active = activeSubPanel == "PAGES") { onToggleSubPanel("PAGES") }
                    if (draft.editingLinkId != null) {
                        CompactBarAction(
                            Icons.Default.Delete,
                            "Remove",
                            tint = Color(0xFFF87171),
                            onClick = {
                                if (pageCount > 1) showRemoveLinkScopeDialog = true
                                else onRemoveSelected(setOf(currentPage))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showRemoveLinkScopeDialog) {
        PageScopeRemoveDialog(
            title = "Remove Link",
            pageCount = pageCount,
            currentPage = currentPage,
            initialScope = draft.pageScope,
            initialCustomText = draft.customPagesText,
            onDismiss = { showRemoveLinkScopeDialog = false },
            onConfirm = { targetPages ->
                showRemoveLinkScopeDialog = false
                onRemoveSelected(targetPages)
            }
        )
    }
}

@Composable
private fun PageScopeRemoveDialog(
    title: String,
    pageCount: Int,
    currentPage: Int,
    initialScope: WatermarkPageScope,
    initialCustomText: String,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>?) -> Unit
) {
    var scope by remember(initialScope) { mutableStateOf(initialScope) }
    var customText by remember(initialCustomText) { mutableStateOf(initialCustomText) }
    val resolved = remember(scope, customText, currentPage, pageCount) {
        resolveWatermarkTargetPages(scope, customText, currentPage, pageCount)
    }
    val targetCount = resolved?.size ?: pageCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select which pages to remove from:", fontSize = 13.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WatermarkPageScope.entries.forEach { sc ->
                        FilterChip(
                            selected = scope == sc,
                            onClick = { scope = sc },
                            label = {
                                val txt = if (sc == WatermarkPageScope.CURRENT) "Page ${currentPage + 1}" else sc.label
                                Text(txt, fontSize = 11.sp)
                            }
                        )
                    }
                }
                if (scope == WatermarkPageScope.CUSTOM) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it },
                        label = { Text("Pages (e.g. 1-3, 5 of $pageCount)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("Will remove from $targetCount of $pageCount page(s)", fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(resolved) }) {
                Text("Remove", color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RedactBottomPanel(
    stagedCount: Int,
    sensitiveMatches: List<SensitiveMatch>,
    onDetect: () -> Unit,
    onStageMatch: (SensitiveMatch) -> Unit,
    onStageAll: () -> Unit,
    onJumpToMatch: (SensitiveMatch) -> Unit,
    onUndo: () -> Unit,
    onApplyPermanent: () -> Unit
) {
    Surface(
        color = BarDarkBg,
        tonalElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Drag on page to redact • $stagedCount staged",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onDetect) {
                        Text("Find Sensitive", color = ActiveAccent, fontSize = 12.sp)
                    }
                    if (stagedCount > 0) {
                        androidx.compose.material3.Button(
                            onClick = onApplyPermanent,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Apply Redact", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (sensitiveMatches.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onStageAll,
                        label = { Text("Redact All (${sensitiveMatches.size})", fontSize = 11.sp) }
                    )
                    sensitiveMatches.forEach { m ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                onJumpToMatch(m)
                                onStageMatch(m)
                            },
                            label = { Text("${m.label} (p.${m.pageIndex + 1}): ${m.matchedText}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    }
}
