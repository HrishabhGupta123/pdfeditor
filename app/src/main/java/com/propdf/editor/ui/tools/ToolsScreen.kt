package com.propdf.editor.ui.tools

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.propdf.editor.AppContainer
import com.propdf.editor.domain.CompressionPreset
import com.propdf.editor.domain.WatermarkConfig
import kotlinx.coroutines.launch
import java.io.File

private enum class PendingPdfAction {
    SPLIT, COMPRESS, PROTECT, UNLOCK, OCR, OCR_MAKE_EDITABLE,
    PDF_TO_DOCX, PDF_TO_PPTX, PDF_TO_XLSX, PDF_TO_HTML, PDF_TO_PDFA, PDF_TO_TEXT, PDF_TO_JPG
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    initialSection: String?,
    container: AppContainer,
    onOpenPdf: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isBusy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingPdfAction?>(null) }
    var selectedPdfForDialog by remember { mutableStateOf<File?>(null) }
    var ocrPreviewText by remember { mutableStateOf<String?>(null) }
    var showHtmlDialog by remember { mutableStateOf(false) }

    val mergeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.size < 2) {
            scope.launch { snackbarHostState.showSnackbar("Select at least 2 PDFs to merge") }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isBusy = true
            val files = uris.mapNotNull { uri ->
                container.fileRepository.importUriToWorkspace(uri).getOrNull()?.let { File(it.filePath) }
            }
            val out = container.fileRepository.uniqueFile(
                container.fileRepository.workspaceDir,
                "Merged_${System.currentTimeMillis()}.pdf"
            )
            container.pdfEngine.mergePdfs(files, out)
                .onSuccess {
                    container.fileRepository.registerPdfFile(it, it.name)
                    onOpenPdf(it.absolutePath)
                }
                .onFailure { snackbarHostState.showSnackbar("Merge failed: ${it.message}") }
            isBusy = false
        }
    }

    var pendingExportFiles by remember { mutableStateOf<List<Pair<File, String>>>(emptyList()) }
    val saveFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        val files = pendingExportFiles
        pendingExportFiles = emptyList()
        if (treeUri == null || files.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            container.converterEngine.saveFilesToTreeUri(treeUri, files)
                .onSuccess { count ->
                    snackbarHostState.showSnackbar("Saved $count file(s) to selected folder")
                }
                .onFailure { err ->
                    snackbarHostState.showSnackbar("Folder save failed: ${err.message}")
                }
            isBusy = false
        }
    }

    var pendingToPdfType by remember { mutableStateOf<String?>(null) }
    val toPdfFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val kind = pendingToPdfType
        pendingToPdfType = null
        if (uri == null || kind == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val out = container.fileRepository.uniqueFile(
                container.fileRepository.workspaceDir,
                "${kind}_${System.currentTimeMillis()}.pdf"
            )
            val result = when (kind) {
                "DOCX" -> container.converterEngine.docxToPdf(uri, out)
                "PPTX" -> container.converterEngine.pptxToPdf(uri, out)
                "XLSX" -> {
                    val mime = context.contentResolver.getType(uri) ?: ""
                    val isCsv = mime.contains("csv", ignoreCase = true) || uri.toString().endsWith(".csv", ignoreCase = true)
                    container.converterEngine.xlsxToPdf(uri, out, isCsv = isCsv)
                }
                "TXT" -> container.converterEngine.textToPdf(uri, out)
                "HTML" -> container.converterEngine.htmlUriToPdf(uri, out)
                else -> Result.failure(IllegalArgumentException("Unsupported format"))
            }
            result
                .onSuccess {
                    container.fileRepository.registerPdfFile(it, it.name)
                    onOpenPdf(it.absolutePath)
                }
                .onFailure { snackbarHostState.showSnackbar("Convert to PDF failed: ${it.message}") }
            isBusy = false
        }
    }

    val imagesToPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val out = container.fileRepository.uniqueFile(
                container.fileRepository.workspaceDir,
                "Images_${System.currentTimeMillis()}.pdf"
            )
            container.converterEngine.imagesToPdf(uris, out)
                .onSuccess {
                    container.fileRepository.registerPdfFile(it, it.name)
                    onOpenPdf(it.absolutePath)
                }
                .onFailure { snackbarHostState.showSnackbar("Images to PDF failed: ${it.message}") }
            isBusy = false
        }
    }

    val scanImagesFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val out = container.fileRepository.uniqueFile(
                container.fileRepository.workspaceDir,
                "Scanned_OCR_${System.currentTimeMillis()}.pdf"
            )
            container.ocrEngine.createSearchablePdfFromImages(uris, out)
                .onSuccess {
                    container.fileRepository.registerPdfFile(it, it.name)
                    onOpenPdf(it.absolutePath)
                }
                .onFailure { snackbarHostState.showSnackbar("OCR Scan failed: ${it.message}") }
            isBusy = false
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (pageUris.isNotEmpty()) {
                scope.launch {
                    isBusy = true
                    val out = container.fileRepository.uniqueFile(
                        container.fileRepository.workspaceDir,
                        "Scanned_${System.currentTimeMillis()}.pdf"
                    )
                    container.ocrEngine.createSearchablePdfFromImages(pageUris, out)
                        .onSuccess {
                            container.fileRepository.registerPdfFile(it, it.name)
                            onOpenPdf(it.absolutePath)
                        }
                        .onFailure { snackbarHostState.showSnackbar("Scan OCR error: ${it.message}") }
                    isBusy = false
                }
            }
        }
    }

    val singlePdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || pendingAction == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = container.fileRepository.importUriToWorkspace(uri).getOrNull()
            if (imported == null) {
                snackbarHostState.showSnackbar("Could not open selected PDF")
                return@launch
            }
            val src = File(imported.filePath)
            when (pendingAction) {
                PendingPdfAction.SPLIT,
                PendingPdfAction.COMPRESS,
                PendingPdfAction.PROTECT,
                PendingPdfAction.UNLOCK -> {
                    selectedPdfForDialog = src
                }
                PendingPdfAction.OCR -> {
                    isBusy = true
                    container.ocrEngine.recognizePdfText(src)
                        .onSuccess { ocrPreviewText = it }
                        .onFailure { snackbarHostState.showSnackbar("OCR failed: ${it.message}") }
                    isBusy = false
                    pendingAction = null
                }
                PendingPdfAction.OCR_MAKE_EDITABLE -> {
                    isBusy = true
                    val out = container.fileRepository.uniqueFile(
                        container.fileRepository.workspaceDir,
                        "${src.nameWithoutExtension}_editable.pdf"
                    )
                    container.ocrEngine.makePdfEditableWithOcr(src, out)
                        .onSuccess {
                            container.fileRepository.registerPdfFile(it, it.name)
                            onOpenPdf(it.absolutePath)
                        }
                        .onFailure { snackbarHostState.showSnackbar("Make Editable failed: ${it.message}") }
                    isBusy = false
                    pendingAction = null
                }
                PendingPdfAction.PDF_TO_DOCX,
                PendingPdfAction.PDF_TO_PPTX,
                PendingPdfAction.PDF_TO_XLSX,
                PendingPdfAction.PDF_TO_HTML,
                PendingPdfAction.PDF_TO_PDFA -> {
                    isBusy = true
                    val (ext, mime, label) = when (pendingAction) {
                        PendingPdfAction.PDF_TO_DOCX -> Triple(".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX")
                        PendingPdfAction.PDF_TO_PPTX -> Triple(".pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "PPTX")
                        PendingPdfAction.PDF_TO_XLSX -> Triple(".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "XLSX")
                        PendingPdfAction.PDF_TO_HTML -> Triple(".html", "text/html", "HTML")
                        else -> Triple("_pdfa.pdf", "application/pdf", "PDF/A")
                    }
                    val out = container.fileRepository.uniqueFile(
                        container.fileRepository.workspaceDir,
                        "${src.nameWithoutExtension}$ext"
                    )
                    val res = when (pendingAction) {
                        PendingPdfAction.PDF_TO_DOCX -> container.converterEngine.pdfToDocx(src, out)
                        PendingPdfAction.PDF_TO_PPTX -> container.converterEngine.pdfToPptx(src, out)
                        PendingPdfAction.PDF_TO_XLSX -> container.converterEngine.pdfToXlsx(src, out)
                        PendingPdfAction.PDF_TO_HTML -> container.converterEngine.pdfToHtml(src, out)
                        else -> container.converterEngine.pdfToPdfA(src, out)
                    }
                    res
                        .onSuccess {
                            if (pendingAction == PendingPdfAction.PDF_TO_PDFA) {
                                container.fileRepository.registerPdfFile(it, it.name)
                            }
                            pendingExportFiles = listOf(it to mime)
                            saveFolderLauncher.launch(null)
                        }
                        .onFailure { snackbarHostState.showSnackbar("$label failed: ${it.message}") }
                    isBusy = false
                    pendingAction = null
                }
                PendingPdfAction.PDF_TO_TEXT -> {
                    isBusy = true
                    val out = container.fileRepository.uniqueFile(
                        container.fileRepository.workspaceDir,
                        "${src.nameWithoutExtension}.txt"
                    )
                    container.converterEngine.pdfToText(src, out)
                        .onSuccess { ocrPreviewText = it.readText() }
                        .onFailure { snackbarHostState.showSnackbar("Export failed: ${it.message}") }
                    isBusy = false
                    pendingAction = null
                }
                PendingPdfAction.PDF_TO_JPG -> {
                    isBusy = true
                    val dir = File(container.fileRepository.workspaceDir, "${src.nameWithoutExtension}_jpg")
                    container.converterEngine.pdfToImages(src, dir, "JPG")
                        .onSuccess { list ->
                            pendingExportFiles = list.map { it to "image/jpeg" }
                            saveFolderLauncher.launch(null)
                        }
                        .onFailure { snackbarHostState.showSnackbar("Export failed: ${it.message}") }
                    isBusy = false
                    pendingAction = null
                }
                null -> Unit
            }
        }
    }

    fun launchDocumentScanner() {
        val activity = context as? Activity
        if (activity == null) {
            scanImagesFallbackLauncher.launch("image/*")
            return
        }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                scanImagesFallbackLauncher.launch("image/*")
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ProPDF Tools") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { SectionHeader("Organize & Combine") }
                item {
                    ToolRow("Merge PDFs", "Combine 2 or more PDFs into one", Icons.Default.MergeType) {
                        mergeLauncher.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("Split / Extract Pages", "Extract a page range into a new PDF", Icons.Default.CallSplit) {
                        pendingAction = PendingPdfAction.SPLIT
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }

                item { SectionHeader("Scan & OCR") }
                item {
                    ToolRow("Document Scanner + OCR", "Scan paper docs into searchable PDFs", Icons.Default.DocumentScanner) {
                        launchDocumentScanner()
                    }
                }
                item {
                    ToolRow("OCR Text Recognition", "Extract text from scanned PDFs", Icons.Default.TextSnippet) {
                        pendingAction = PendingPdfAction.OCR
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("Make PDF Editable (OCR)", "Convert scanned PDFs into editable & searchable PDFs", Icons.Default.DocumentScanner) {
                        pendingAction = PendingPdfAction.OCR_MAKE_EDITABLE
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }

                item { SectionHeader("Security & Optimization") }
                item {
                    ToolRow("Compress PDF", "Reduce PDF file size with quality presets", Icons.Default.Compress) {
                        pendingAction = PendingPdfAction.COMPRESS
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("Password Protect (AES-256)", "Encrypt PDF with open/owner password", Icons.Default.Lock) {
                        pendingAction = PendingPdfAction.PROTECT
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("Unlock PDF", "Remove password protection from a PDF", Icons.Default.LockOpen) {
                        pendingAction = PendingPdfAction.UNLOCK
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }

                item { SectionHeader("Convert to PDF") }
                item {
                    ToolRow("JPG / Images to PDF", "Convert photos (auto EXIF orientation) into a PDF", Icons.Default.Image) {
                        imagesToPdfLauncher.launch("image/*")
                    }
                }
                item {
                    ToolRow("Word to PDF (.docx)", "Convert a Word document into a paginated PDF", Icons.Default.TextSnippet) {
                        pendingToPdfType = "DOCX"
                        toPdfFilePicker.launch(arrayOf("*/*"))
                    }
                }
                item {
                    ToolRow("PowerPoint to PDF (.pptx)", "Convert PowerPoint slides into a PDF", Icons.Default.Image) {
                        pendingToPdfType = "PPTX"
                        toPdfFilePicker.launch(arrayOf("*/*"))
                    }
                }
                item {
                    ToolRow("Excel / CSV to PDF (.xlsx, .csv)", "Convert spreadsheets into formatted PDF tables", Icons.Default.TextSnippet) {
                        pendingToPdfType = "XLSX"
                        toPdfFilePicker.launch(arrayOf("*/*"))
                    }
                }
                item {
                    ToolRow("HTML to PDF", "Convert HTML file or pasted HTML into a PDF", Icons.Default.Html) {
                        showHtmlDialog = true
                    }
                }
                item {
                    ToolRow("Text / Markdown to PDF (.txt, .md)", "Convert plain text or Markdown into a PDF", Icons.Default.TextSnippet) {
                        pendingToPdfType = "TXT"
                        toPdfFilePicker.launch(arrayOf("*/*"))
                    }
                }

                item { SectionHeader("Convert from PDF") }
                item {
                    ToolRow("PDF to JPG", "Export every PDF page as JPG images to a folder", Icons.Default.Image) {
                        pendingAction = PendingPdfAction.PDF_TO_JPG
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to Word (.docx)", "Export PDF pages into an editable DOCX file", Icons.Default.TextSnippet) {
                        pendingAction = PendingPdfAction.PDF_TO_DOCX
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to PowerPoint (.pptx)", "Export PDF pages into a PowerPoint presentation", Icons.Default.Image) {
                        pendingAction = PendingPdfAction.PDF_TO_PPTX
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to Excel (.xlsx)", "Export PDF tables/lines into an Excel workbook", Icons.Default.TextSnippet) {
                        pendingAction = PendingPdfAction.PDF_TO_XLSX
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to PDF/A", "Save an archival PDF/A-1b compliant copy", Icons.Default.BrandingWatermark) {
                        pendingAction = PendingPdfAction.PDF_TO_PDFA
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to HTML (.html)", "Export PDF pages as a responsive HTML file", Icons.Default.Html) {
                        pendingAction = PendingPdfAction.PDF_TO_HTML
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
                item {
                    ToolRow("PDF to Plain Text", "Extract all text from a PDF", Icons.Default.TextSnippet) {
                        pendingAction = PendingPdfAction.PDF_TO_TEXT
                        singlePdfPicker.launch(arrayOf("application/pdf"))
                    }
                }
            }
        }
    }

    // Action parameter dialogs
    val targetFile = selectedPdfForDialog
    if (targetFile != null && pendingAction != null) {
        when (pendingAction) {
            PendingPdfAction.SPLIT -> {
                var startStr by remember { mutableStateOf("1") }
                var endStr by remember { mutableStateOf("1") }
                AlertDialog(
                    onDismissRequest = { selectedPdfForDialog = null; pendingAction = null },
                    title = { Text("Split / Extract Pages") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = startStr, onValueChange = { startStr = it }, label = { Text("Start Page (1-based)") })
                            OutlinedTextField(value = endStr, onValueChange = { endStr = it }, label = { Text("End Page (1-based)") })
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val s = startStr.toIntOrNull() ?: 1
                            val e = endStr.toIntOrNull() ?: s
                            selectedPdfForDialog = null; pendingAction = null
                            scope.launch {
                                isBusy = true
                                val out = container.fileRepository.uniqueFile(
                                    container.fileRepository.workspaceDir,
                                    "${targetFile.nameWithoutExtension}_p${s}_${e}.pdf"
                                )
                                container.pdfEngine.splitPdf(targetFile, s, e, out)
                                    .onSuccess {
                                        container.fileRepository.registerPdfFile(it, it.name)
                                        onOpenPdf(it.absolutePath)
                                    }
                                    .onFailure { snackbarHostState.showSnackbar("Split failed: ${it.message}") }
                                isBusy = false
                            }
                        }) { Text("Extract") }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedPdfForDialog = null; pendingAction = null }) { Text("Cancel") }
                    }
                )
            }
            PendingPdfAction.COMPRESS -> {
                var preset by remember { mutableStateOf(CompressionPreset.MEDIUM) }
                AlertDialog(
                    onDismissRequest = { selectedPdfForDialog = null; pendingAction = null },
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
                            selectedPdfForDialog = null; pendingAction = null
                            scope.launch {
                                isBusy = true
                                val out = container.fileRepository.uniqueFile(
                                    container.fileRepository.workspaceDir,
                                    "${targetFile.nameWithoutExtension}_compressed.pdf"
                                )
                                container.securityEngine.compressPdf(targetFile, out, preset)
                                    .onSuccess {
                                        container.fileRepository.registerPdfFile(it, it.name)
                                        onOpenPdf(it.absolutePath)
                                    }
                                    .onFailure { snackbarHostState.showSnackbar("Compress failed: ${it.message}") }
                                isBusy = false
                            }
                        }) { Text("Compress") }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedPdfForDialog = null; pendingAction = null }) { Text("Cancel") }
                    }
                )
            }
            PendingPdfAction.PROTECT -> {
                var pwd by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { selectedPdfForDialog = null; pendingAction = null },
                    title = { Text("Password Protect PDF") },
                    text = {
                        OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Password") })
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            selectedPdfForDialog = null; pendingAction = null
                            scope.launch {
                                isBusy = true
                                val out = container.fileRepository.uniqueFile(
                                    container.fileRepository.workspaceDir,
                                    "${targetFile.nameWithoutExtension}_protected.pdf"
                                )
                                container.securityEngine.protectPdf(targetFile, out, pwd, pwd)
                                    .onSuccess {
                                        container.fileRepository.registerPdfFile(it, it.name)
                                        snackbarHostState.showSnackbar("Protected PDF saved: ${it.name}")
                                    }
                                    .onFailure { snackbarHostState.showSnackbar("Protect failed: ${it.message}") }
                                isBusy = false
                            }
                        }) { Text("Encrypt") }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedPdfForDialog = null; pendingAction = null }) { Text("Cancel") }
                    }
                )
            }
            PendingPdfAction.UNLOCK -> {
                var pwd by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { selectedPdfForDialog = null; pendingAction = null },
                    title = { Text("Unlock PDF") },
                    text = {
                        OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Current Password") })
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            selectedPdfForDialog = null; pendingAction = null
                            scope.launch {
                                isBusy = true
                                val out = container.fileRepository.uniqueFile(
                                    container.fileRepository.workspaceDir,
                                    "${targetFile.nameWithoutExtension}_unlocked.pdf"
                                )
                                container.securityEngine.unlockPdf(targetFile, out, pwd)
                                    .onSuccess {
                                        container.fileRepository.registerPdfFile(it, it.name)
                                        onOpenPdf(it.absolutePath)
                                    }
                                    .onFailure { snackbarHostState.showSnackbar("Unlock failed: ${it.message}") }
                                isBusy = false
                            }
                        }) { Text("Unlock") }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedPdfForDialog = null; pendingAction = null }) { Text("Cancel") }
                    }
                )
            }
            else -> Unit
        }
    }

    ocrPreviewText?.let { text ->
        AlertDialog(
            onDismissRequest = { ocrPreviewText = null },
            title = { Text("Extracted Text") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    item { Text(text.ifBlank { "(No text found)" }) }
                }
            },
            confirmButton = {
                TextButton(onClick = { ocrPreviewText = null }) { Text("Close") }
            }
        )
    }

    if (showHtmlDialog) {
        var html by remember { mutableStateOf("<h1>Document Title</h1><p>Write or paste HTML here.</p>") }
        AlertDialog(
            onDismissRequest = { showHtmlDialog = false },
            title = { Text("HTML to PDF") },
            text = {
                OutlinedTextField(
                    value = html,
                    onValueChange = { html = it },
                    modifier = Modifier.height(200.dp).fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showHtmlDialog = false
                    scope.launch {
                        isBusy = true
                        val out = container.fileRepository.uniqueFile(
                            container.fileRepository.workspaceDir,
                            "Html_${System.currentTimeMillis()}.pdf"
                        )
                        container.converterEngine.htmlToPdf(html, out)
                            .onSuccess {
                                container.fileRepository.registerPdfFile(it, it.name)
                                onOpenPdf(it.absolutePath)
                            }
                            .onFailure { snackbarHostState.showSnackbar("Failed: ${it.message}") }
                        isBusy = false
                    }
                }) { Text("Convert") }
            },
            dismissButton = {
                TextButton(onClick = { showHtmlDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Spacer(Modifier.height(4.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ToolRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
