package com.propdf.editor.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Xml
import com.propdf.editor.data.SettingsStore
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ConverterEngine(
    private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    // =========================================================================
    // CONVERT TO PDF
    // =========================================================================

    suspend fun imagesToPdf(imageUris: List<Uri>, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    for (uri in imageUris) {
                        val rawBmp = context.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it)
                        } ?: continue
                        val bmp = applyExifOrientation(uri, rawBmp)
                        val pw = PDRectangle.A4.width
                        val ph = (pw * bmp.height / bmp.width.coerceAtLeast(1)).coerceAtLeast(100f)
                        val page = PDPage(PDRectangle(pw, ph))
                        doc.addPage(page)
                        val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.9f)
                        PDPageContentStream(doc, page).use { cs ->
                            cs.drawImage(pdImg, 0f, 0f, pw, ph)
                        }
                        bmp.recycle()
                    }
                    doc.save(outputFile)
                }
                outputFile
            }
        }

    suspend fun htmlToPdf(htmlContent: String, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = htmlContent
                    .replace(Regex("<h[1-3][^>]*>", RegexOption.IGNORE_CASE), "\n## ")
                    .replace(Regex("</h[1-6]>", RegexOption.IGNORE_CASE), "\n\n")
                    .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "\n• ")
                    .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("</(p|div|tr)>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("<t[dh][^>]*>", RegexOption.IGNORE_CASE), "  |  ")
                    .replace(Regex("<[^>]+>"), "")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&quot;", "\"")
                    .trim()

                val styledLines = normalized.lines().map { line ->
                    val trimmed = line.trimStart()
                    if (trimmed.startsWith("## ")) {
                        trimmed.removePrefix("## ").trim() to true
                    } else {
                        line to false
                    }
                }
                createPaginatedTextPdf(styledLines, outputFile)
                outputFile
            }
        }

    suspend fun htmlUriToPdf(inputUri: Uri, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val html = context.contentResolver.openInputStream(inputUri)?.bufferedReader()?.use {
                    it.readText()
                } ?: error("Cannot read HTML file")
                htmlToPdf(html, outputFile).getOrThrow()
            }
        }

    suspend fun textToPdf(inputUri: Uri, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(inputUri)?.bufferedReader()?.use {
                    it.readText()
                } ?: error("Cannot read text file")
                val styledLines = raw.lines().map { line ->
                    val t = line.trimStart()
                    if (t.startsWith("#")) {
                        t.trimStart('#').trim() to true
                    } else {
                        line to false
                    }
                }
                createPaginatedTextPdf(styledLines, outputFile)
                outputFile
            }
        }

    suspend fun docxToPdf(inputUri: Uri, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entries = readZipEntries(inputUri)
                val docXml = entries["word/document.xml"] ?: error("Invalid DOCX: missing word/document.xml")
                val blocks = parseDocxBlocks(docXml)
                PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    var page = PDPage(PDRectangle.A4)
                    doc.addPage(page)
                    var cs = PDPageContentStream(doc, page)
                    val marginX = 48f
                    val marginY = 48f
                    val usableW = page.mediaBox.width - marginX * 2f
                    var y = page.mediaBox.height - marginY

                    fun newPage() {
                        cs.close()
                        page = PDPage(PDRectangle.A4)
                        doc.addPage(page)
                        cs = PDPageContentStream(doc, page)
                        y = page.mediaBox.height - marginY
                    }

                    for (blk in blocks) {
                        when (blk) {
                            is DocxBlock.Paragraph -> {
                                val font = if (blk.isBold || blk.isHeading) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                                val size = if (blk.isHeading) 14f else 11f
                                val lineH = size * 1.38f
                                val wrapped = wrapTextLines(blk.text, font, size, usableW)
                                if (wrapped.isEmpty()) {
                                    y -= 8f
                                    continue
                                }
                                for (line in wrapped) {
                                    if (y - lineH < marginY) newPage()
                                    cs.beginText()
                                    cs.setFont(font, size)
                                    cs.newLineAtOffset(marginX, y)
                                    cs.showText(safePdfText(line))
                                    cs.endText()
                                    y -= lineH
                                }
                                y -= 4f
                            }
                            is DocxBlock.Table -> {
                                cs.close()
                                val nextY = drawTableRowsOnDoc(doc, page, blk.rows, y, marginX, marginY)
                                page = doc.getPage(doc.numberOfPages - 1)
                                cs = PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true)
                                y = nextY - 8f
                            }
                        }
                    }
                    cs.close()
                    doc.save(outputFile)
                }
                outputFile
            }
        }

    suspend fun pptxToPdf(inputUri: Uri, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entries = readZipEntries(inputUri)
                val slideRegex = Regex("^ppt/slides/slide(\\d+)\\.xml$")
                val slideKeys = entries.keys
                    .mapNotNull { k -> slideRegex.matchEntire(k)?.groupValues?.get(1)?.toIntOrNull()?.let { k to it } }
                    .sortedBy { it.second }
                    .map { it.first }
                if (slideKeys.isEmpty()) error("Invalid PPTX: no slides found")

                PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    val slideW = 842f
                    val slideH = 474f
                    for (slideKey in slideKeys) {
                        val page = PDPage(PDRectangle(slideW, slideH))
                        doc.addPage(page)
                        val slideFileName = slideKey.substringAfterLast('/')
                        val relsKey = "ppt/slides/_rels/$slideFileName.rels"
                        val imagePaths = entries[relsKey]?.let { parseRelsTargets(it, "ppt/") }.orEmpty()
                        val texts = parsePptxSlideParagraphs(entries[slideKey]!!)

                        PDPageContentStream(doc, page).use { cs ->
                            var textStartY = slideH - 46f
                            val imgKey = imagePaths.firstOrNull { entries.containsKey(it) }
                            if (imgKey != null && texts.isEmpty()) {
                                BitmapFactory.decodeByteArray(entries[imgKey], 0, entries[imgKey]!!.size)?.let { bmp ->
                                    val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.9f)
                                    val scale = minOf((slideW - 40f) / bmp.width.coerceAtLeast(1), (slideH - 40f) / bmp.height.coerceAtLeast(1))
                                    val dw = bmp.width * scale
                                    val dh = bmp.height * scale
                                    cs.drawImage(pdImg, (slideW - dw) / 2f, (slideH - dh) / 2f, dw, dh)
                                    bmp.recycle()
                                }
                            } else {
                                if (imgKey != null) {
                                    BitmapFactory.decodeByteArray(entries[imgKey], 0, entries[imgKey]!!.size)?.let { bmp ->
                                        val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.85f)
                                        val maxW = slideW * 0.36f
                                        val maxH = slideH * 0.52f
                                        val scale = minOf(maxW / bmp.width.coerceAtLeast(1), maxH / bmp.height.coerceAtLeast(1))
                                        val dw = bmp.width * scale
                                        val dh = bmp.height * scale
                                        cs.drawImage(pdImg, slideW - dw - 32f, (slideH - dh) / 2f, dw, dh)
                                        bmp.recycle()
                                    }
                                }
                                val textMaxW = if (imgKey != null) slideW * 0.54f else slideW - 88f
                                texts.forEachIndexed { idx, para ->
                                    val isTitle = idx == 0
                                    val font = if (isTitle) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                                    val size = if (isTitle) 20f else 13f
                                    val lineH = size * 1.4f
                                    val prefix = if (isTitle) "" else "• "
                                    for (line in wrapTextLines(prefix + para, font, size, textMaxW)) {
                                        if (textStartY < 32f) break
                                        cs.beginText()
                                        cs.setFont(font, size)
                                        cs.newLineAtOffset(44f, textStartY)
                                        cs.showText(safePdfText(line))
                                        cs.endText()
                                        textStartY -= lineH
                                    }
                                    textStartY -= if (isTitle) 10f else 5f
                                }
                            }
                        }
                    }
                    doc.save(outputFile)
                }
                outputFile
            }
        }

    suspend fun xlsxToPdf(inputUri: Uri, outputFile: File, isCsv: Boolean = false): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sheets: List<Pair<String, List<List<String>>>> = if (isCsv) {
                    val csvText = context.contentResolver.openInputStream(inputUri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: error("Cannot read CSV file")
                    listOf("Sheet1" to parseCsvRows(csvText))
                } else {
                    val entries = readZipEntries(inputUri)
                    val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseXlsxSharedStrings(it) }.orEmpty()
                    val sheetRegex = Regex("^xl/worksheets/sheet(\\d+)\\.xml$")
                    val sheetKeys = entries.keys
                        .mapNotNull { k -> sheetRegex.matchEntire(k)?.groupValues?.get(1)?.toIntOrNull()?.let { k to it } }
                        .sortedBy { it.second }
                        .map { it.first }
                    if (sheetKeys.isEmpty()) error("Invalid XLSX: no worksheets found")
                    sheetKeys.mapIndexed { idx, k ->
                        "Sheet ${idx + 1}" to parseXlsxSheetRows(entries[k]!!, sharedStrings)
                    }
                }

                PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    for ((sheetName, rows) in sheets) {
                        val page = PDPage(PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)) // Landscape for spreadsheets
                        doc.addPage(page)
                        var y = page.mediaBox.height - 40f
                        PDPageContentStream(doc, page).use { cs ->
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA_BOLD, 13f)
                            cs.newLineAtOffset(40f, y)
                            cs.showText(safePdfText(sheetName))
                            cs.endText()
                        }
                        y -= 22f
                        if (rows.isNotEmpty()) {
                            drawTableRowsOnDoc(doc, page, rows, y, 40f, 36f)
                        }
                    }
                    doc.save(outputFile)
                }
                outputFile
            }
        }

    // =========================================================================
    // CONVERT FROM PDF
    // =========================================================================

    suspend fun pdfToImages(sourceFile: File, outputDir: File, format: String = "JPG"): Result<List<File>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!outputDir.exists()) outputDir.mkdirs()
                val usePng = format.equals("PNG", ignoreCase = true)
                val ext = if (usePng) "png" else "jpg"
                val compressFmt = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (usePng) 100 else 92
                val outputs = mutableListOf<File>()
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    page.width * 2,
                                    page.height * 2,
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val outFile = File(outputDir, "${sourceFile.nameWithoutExtension}_p${i + 1}.$ext")
                                FileOutputStream(outFile).use { out ->
                                    bmp.compress(compressFmt, quality, out)
                                }
                                bmp.recycle()
                                outputs.add(outFile)
                            }
                        }
                    }
                }
                outputs
            }
        }

    suspend fun pdfToText(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    PDFTextStripper().getText(doc)
                }
                outputFile.writeText(text)
                outputFile
            }
        }

    suspend fun pdfToHtml(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pagesHtml = StringBuilder()
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    val stripper = PDFTextStripper()
                    for (p in 1..doc.numberOfPages) {
                        stripper.startPage = p
                        stripper.endPage = p
                        val pageText = stripper.getText(doc).trim()
                        val paras = pageText.lines().joinToString("\n") { line ->
                            if (line.isBlank()) "<br/>" else "<p>${xmlEscape(line)}</p>"
                        }
                        pagesHtml.append(
                            """<section class="page"><h3>Page $p</h3>$paras</section>"""
                        ).append("\n")
                    }
                }
                val html = """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8"/>
                      <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                      <title>${xmlEscape(sourceFile.nameWithoutExtension)}</title>
                      <style>
                        body { font-family: system-ui, sans-serif; max-width: 820px; margin: 24px auto; padding: 0 16px; background: #f8fafc; color: #0f172a; }
                        .page { background: #fff; padding: 24px; margin-bottom: 20px; border-radius: 8px; box-shadow: 0 1px 4px rgba(0,0,0,0.08); }
                        h3 { margin-top: 0; color: #475569; font-size: 13px; border-bottom: 1px solid #e2e8f0; padding-bottom: 6px; }
                        p { margin: 6px 0; line-height: 1.5; }
                      </style>
                    </head>
                    <body>
                    $pagesHtml
                    </body>
                    </html>
                """.trimIndent()
                outputFile.writeText(html)
                outputFile
            }
        }

    /**
     * Converts PDF to a valid OpenXML .docx file on-device (or via companion backend if enabled).
     */
    suspend fun pdfToDocx(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val useBackend = settingsStore.useBackendForHeavyTasks.value
                val backendUrl = settingsStore.backendUrl.value
                if (useBackend && backendUrl.isNotBlank()) {
                    return@runCatching callBackendPdfToDocx(backendUrl, sourceFile, outputFile)
                }

                val pagesBlocks = PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    val count = doc.numberOfPages
                    val engine = PdfEngine(context)
                    val map = engine.extractTextBlocksForPages(sourceFile, (0 until count).toList(), sampleColors = false)
                    (0 until count).map { p -> map[p].orEmpty().sortedWith(compareBy({ it.rect.top }, { it.rect.left })) }
                }
                writeStyledDocxFromBlocks(pagesBlocks, outputFile)
                outputFile
            }
        }

    suspend fun pdfToPptx(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val slideImages = mutableListOf<Pair<Int, Int>>() // width, height per slide
                val mediaBytes = mutableListOf<ByteArray>()
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val targetW = 1280
                                val targetH = (targetW.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val baos = ByteArrayOutputStream()
                                bmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                                bmp.recycle()
                                mediaBytes.add(baos.toByteArray())
                                slideImages.add(targetW to targetH)
                            }
                        }
                    }
                }
                if (mediaBytes.isEmpty()) error("No pages to convert")
                writePptxFromImages(mediaBytes, slideImages, outputFile)
                outputFile
            }
        }

    suspend fun pdfToXlsx(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sheets = mutableListOf<List<List<String>>>()
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    val stripper = PDFTextStripper()
                    for (p in 1..doc.numberOfPages) {
                        stripper.startPage = p
                        stripper.endPage = p
                        val raw = stripper.getText(doc)
                        val rows = raw.lines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { line ->
                                val cols = line.split(Regex("\\t|\\s*\\|\\s*|\\s{2,}"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                cols.ifEmpty { listOf(line) }
                            }
                        sheets.add(rows)
                    }
                }
                writeXlsxFromSheets(sheets, outputFile)
                outputFile
            }
        }

    suspend fun pdfToPdfA(sourceFile: File, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    doc.version = 1.4f
                    val title = xmlEscape(sourceFile.nameWithoutExtension)
                    val xmp = """
                        <?xpacket begin="" id="W5M0MpCehiHzreSzNTczkc9d"?>
                        <x:xmpmeta xmlns:x="adobe:ns:meta/">
                          <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                            <rdf:Description rdf:about="" xmlns:pdfaid="http://www.aiim.org/pdfa/ns/id/">
                              <pdfaid:part>1</pdfaid:part>
                              <pdfaid:conformance>B</pdfaid:conformance>
                            </rdf:Description>
                            <rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
                              <dc:title><rdf:Alt><rdf:li xml:lang="x-default">$title</rdf:li></rdf:Alt></dc:title>
                            </rdf:Description>
                          </rdf:RDF>
                        </x:xmpmeta>
                        <?xpacket end="w"?>
                    """.trimIndent()
                    val metadata = PDMetadata(doc)
                    metadata.importXMPMetadata(xmp.toByteArray(Charsets.UTF_8))
                    doc.documentCatalog.metadata = metadata
                    doc.save(outputFile)
                }
                outputFile
            }
        }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private fun callBackendPdfToDocx(baseUrl: String, sourceFile: File, outputFile: File): File {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                sourceFile.name,
                sourceFile.asRequestBody("application/pdf".toMediaType())
            )
            .build()
        val req = Request.Builder().url("$baseUrl/api/convert/pdf-to-docx").post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Backend conversion failed: HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: error("Empty response from backend")
            outputFile.writeBytes(bytes)
            return outputFile
        }
    }

    private fun applyExifOrientation(uri: Uri, bmp: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bmp
        val m = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (rotated !== bmp) bmp.recycle()
        return rotated
    }

    private fun createPaginatedTextPdf(lines: List<Pair<String, Boolean>>, outputFile: File) {
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            var page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            var cs = PDPageContentStream(doc, page)
            val marginX = 48f
            val marginY = 48f
            val usableW = page.mediaBox.width - marginX * 2f
            var y = page.mediaBox.height - marginY

            for ((rawLine, isHeading) in lines) {
                val font = if (isHeading) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                val size = if (isHeading) 14f else 11f
                val lineH = size * 1.38f
                val wrapped = wrapTextLines(rawLine, font, size, usableW).ifEmpty { listOf("") }
                for (line in wrapped) {
                    if (y - lineH < marginY) {
                        cs.close()
                        page = PDPage(PDRectangle.A4)
                        doc.addPage(page)
                        cs = PDPageContentStream(doc, page)
                        y = page.mediaBox.height - marginY
                    }
                    if (line.isNotEmpty()) {
                        cs.beginText()
                        cs.setFont(font, size)
                        cs.newLineAtOffset(marginX, y)
                        cs.showText(safePdfText(line))
                        cs.endText()
                    }
                    y -= lineH
                }
            }
            cs.close()
            doc.save(outputFile)
        }
    }

    private fun drawTableRowsOnDoc(
        doc: PDDocument,
        startPage: PDPage,
        rows: List<List<String>>,
        startY: Float,
        marginX: Float,
        marginY: Float
    ): Float {
        if (rows.isEmpty()) return startY
        val maxCols = rows.maxOf { it.size }.coerceIn(1, 12)
        var page = startPage
        val tableW = page.mediaBox.width - marginX * 2f
        val colW = tableW / maxCols
        val rowH = 20f
        var y = startY
        var cs = PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true)

        rows.forEachIndexed { rIdx, row ->
            if (y - rowH < marginY) {
                cs.close()
                page = PDPage(page.mediaBox)
                doc.addPage(page)
                cs = PDPageContentStream(doc, page)
                y = page.mediaBox.height - marginY
            }
            val isHeader = rIdx == 0
            if (isHeader) {
                cs.setNonStrokingColor(235, 240, 248)
                cs.addRect(marginX, y - rowH, tableW, rowH)
                cs.fill()
            }
            cs.setStrokingColor(180, 190, 205)
            cs.setLineWidth(0.5f)
            cs.addRect(marginX, y - rowH, tableW, rowH)
            cs.stroke()
            for (c in 0 until maxCols) {
                val cellX = marginX + c * colW
                if (c > 0) {
                    cs.moveTo(cellX, y)
                    cs.lineTo(cellX, y - rowH)
                    cs.stroke()
                }
                val cellText = row.getOrNull(c).orEmpty()
                val font = if (isHeader) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                val clipped = clipTextToWidth(cellText, font, 9f, colW - 8f)
                if (clipped.isNotEmpty()) {
                    cs.setNonStrokingColor(20, 25, 35)
                    cs.beginText()
                    cs.setFont(font, 9f)
                    cs.newLineAtOffset(cellX + 4f, y - 13f)
                    cs.showText(safePdfText(clipped))
                    cs.endText()
                }
            }
            y -= rowH
        }
        cs.close()
        return y
    }

    private fun wrapTextLines(text: String, font: PDType1Font, fontSize: Float, maxWidthPt: Float): List<String> {
        val clean = safePdfText(text).trimEnd()
        if (clean.isEmpty()) return emptyList()
        val words = clean.split(Regex("\\s+"))
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            val w = runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(candidate.length * fontSize * 0.5f)
            if (w <= maxWidthPt || current.isEmpty()) {
                current = StringBuilder(candidate)
            } else {
                out.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }

    private fun clipTextToWidth(text: String, font: PDType1Font, fontSize: Float, maxWidthPt: Float): String {
        var s = safePdfText(text).trim()
        while (s.isNotEmpty()) {
            val w = runCatching { font.getStringWidth(s) / 1000f * fontSize }.getOrDefault(s.length * fontSize * 0.5f)
            if (w <= maxWidthPt) return s
            s = s.dropLast(1)
        }
        return ""
    }

    private fun safePdfText(s: String): String =
        s.replace('\t', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace(Regex("[^\\x20-\\x7E]"), " ")

    private fun xmlEscape(s: String): String {
        val clean = buildString(s.length) {
            for (ch in s) {
                val code = ch.code
                if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                    append(ch)
                }
            }
        }
        return clean.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun readZipEntries(uri: Uri): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        out[entry.name] = zip.readBytes()
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Cannot open file")
        return out
    }

    private sealed class DocxBlock {
        data class Paragraph(val text: String, val isBold: Boolean = false, val isHeading: Boolean = false) : DocxBlock()
        data class Table(val rows: List<List<String>>) : DocxBlock()
    }

    private fun parseDocxBlocks(xmlBytes: ByteArray): List<DocxBlock> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        val blocks = mutableListOf<DocxBlock>()
        var inTable = false
        var tableRows = mutableListOf<MutableList<String>>()
        var currentRow: MutableList<String>? = null
        var inCell = false
        var cellBuf = StringBuilder()
        var inPara = false
        var paraBuf = StringBuilder()
        var paraBold = false
        var paraHeading = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "tbl" -> {
                        inTable = true
                        tableRows = mutableListOf()
                    }
                    "tr" -> if (inTable) currentRow = mutableListOf()
                    "tc" -> if (inTable) {
                        inCell = true
                        cellBuf = StringBuilder()
                    }
                    "p" -> if (!inTable) {
                        inPara = true
                        paraBuf = StringBuilder()
                        paraBold = false
                        paraHeading = false
                    }
                    "pStyle" -> if (inPara) {
                        val v = parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val")
                            ?: ""
                        if (v.contains("Heading", ignoreCase = true) || v.contains("Title", ignoreCase = true)) {
                            paraHeading = true
                        }
                    }
                    "b" -> if (inPara) paraBold = true
                    "t" -> {
                        val txt = parser.nextText()
                        if (inCell) cellBuf.append(txt)
                        else if (inPara) paraBuf.append(txt)
                    }
                    "br" -> if (inPara) paraBuf.append(' ')
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "tc" -> if (inTable && inCell) {
                        currentRow?.add(cellBuf.toString().trim())
                        inCell = false
                    }
                    "tr" -> if (inTable && currentRow != null) {
                        tableRows.add(currentRow)
                        currentRow = null
                    }
                    "tbl" -> if (inTable) {
                        blocks.add(DocxBlock.Table(tableRows))
                        inTable = false
                    }
                    "p" -> if (!inTable && inPara) {
                        blocks.add(DocxBlock.Paragraph(paraBuf.toString(), paraBold, paraHeading))
                        inPara = false
                    }
                }
            }
            event = parser.next()
        }
        return blocks
    }

    private fun parsePptxSlideParagraphs(xmlBytes: ByteArray): List<String> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        val out = mutableListOf<String>()
        var inPara = false
        var buf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "p" -> {
                        inPara = true
                        buf = StringBuilder()
                    }
                    "t" -> if (inPara) buf.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (tag == "p" && inPara) {
                    val s = buf.toString().trim()
                    if (s.isNotEmpty()) out.add(s)
                    inPara = false
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parseRelsTargets(relsBytes: ByteArray, basePrefix: String): List<String> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(relsBytes), "UTF-8")
        }
        val targets = mutableListOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && (parser.name?.substringAfter(':') == "Relationship")) {
                val target = parser.getAttributeValue(null, "Target") ?: ""
                if (target.contains("media/", ignoreCase = true)) {
                    val normalized = if (target.startsWith("../")) {
                        basePrefix + target.removePrefix("../")
                    } else target.trimStart('/')
                    targets.add(normalized)
                }
            }
            event = parser.next()
        }
        return targets
    }

    private fun parseXlsxSharedStrings(xmlBytes: ByteArray): List<String> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        val out = mutableListOf<String>()
        var inSi = false
        var buf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "si" -> {
                        inSi = true
                        buf = StringBuilder()
                    }
                    "t" -> if (inSi) buf.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (tag == "si" && inSi) {
                    out.add(buf.toString())
                    inSi = false
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parseXlsxSheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        val rows = mutableListOf<List<String>>()
        var curRow: MutableList<String>? = null
        var cellType = ""
        var cellVal = StringBuilder()
        var inCell = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "row" -> curRow = mutableListOf()
                    "c" -> {
                        inCell = true
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        val colLetters = ref.takeWhile { it.isLetter() }.uppercase()
                        if (colLetters.isNotEmpty() && curRow != null) {
                            var colIdx = 0
                            for (ch in colLetters) {
                                colIdx = colIdx * 26 + (ch.code - 'A'.code + 1)
                            }
                            colIdx -= 1
                            while (curRow.size < colIdx) curRow.add("")
                        }
                        cellVal = StringBuilder()
                    }
                    "v", "t" -> if (inCell) cellVal.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "c" -> if (inCell) {
                        val raw = cellVal.toString()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                        } else raw
                        curRow?.add(resolved)
                        inCell = false
                    }
                    "row" -> if (curRow != null) {
                        if (curRow.any { it.isNotBlank() }) rows.add(curRow)
                        curRow = null
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun parseCsvRows(csvText: String): List<List<String>> {
        return csvText.lines().filter { it.isNotBlank() }.map { line ->
            val cells = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            for (ch in line) {
                when {
                    ch == '"' -> inQuotes = !inQuotes
                    ch == ',' && !inQuotes -> {
                        cells.add(cur.toString().trim())
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
            }
            cells.add(cur.toString().trim())
            cells
        }
    }

    private fun writeStyledDocxFromBlocks(pagesBlocks: List<List<PdfTextBlock>>, outputFile: File) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()

        val rels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val bodyXml = StringBuilder()
        pagesBlocks.forEachIndexed { idx, blocks ->
            if (idx > 0) {
                bodyXml.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>\n")
            }
            for (blk in blocks) {
                val style = blk.initialParagraphs.firstOrNull()?.style
                val jcVal = when (style?.alignment) {
                    PdfTextAlign.CENTER -> "center"
                    PdfTextAlign.RIGHT -> "right"
                    PdfTextAlign.JUSTIFY -> "both"
                    else -> when {
                        blk.rect.centerX() in 0.38f..0.62f && blk.rect.width() < 0.72f -> "center"
                        blk.rect.left > 0.55f -> "right"
                        else -> "left"
                    }
                }
                val szHalfPt = ((style?.fontSizePt ?: blk.fontSizePt).coerceIn(7f, 36f) * 2f).toInt()
                val boldXml = if (style?.isBold == true) "<w:b/>" else ""
                val italicXml = if (style?.isItalic == true) "<w:i/>" else ""
                val colHex = String.format("%06X", (style?.colorArgb ?: 0xFF000000.toInt()) and 0xFFFFFF)
                val rPr = "<w:rPr>$boldXml$italicXml<w:color w:val=\"$colHex\"/><w:sz w:val=\"$szHalfPt\"/><w:szCs w:val=\"$szHalfPt\"/></w:rPr>"

                val lines = blk.text.lines()
                lines.forEachIndexed { lIdx, line ->
                    val escaped = xmlEscape(line)
                    val afterSpace = if (lIdx == lines.lastIndex) 120 else 20
                    bodyXml.append(
                        "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"$afterSpace\"/><w:jc w:val=\"$jcVal\"/></w:pPr>" +
                            "<w:r>$rPr<w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>\n"
                    )
                }
            }
        }

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>$bodyXml</w:body>
            </w:document>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypes)
            zip.writeEntry("_rels/.rels", rels)
            zip.writeEntry("word/document.xml", documentXml)
        }
    }

    private fun writePptxFromImages(
        mediaBytes: List<ByteArray>,
        slideDims: List<Pair<Int, Int>>,
        outputFile: File
    ) {
        val firstDim = slideDims.first()
        val cx = 9144000L // 10 inches in EMU
        val cy = (cx * firstDim.second / firstDim.first.coerceAtLeast(1)).coerceIn(4572000L, 14000000L)

        val slideOverrides = mediaBytes.indices.joinToString("\n") { i ->
            """  <Override PartName="/ppt/slides/slide${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Default Extension="jpg" ContentType="image/jpeg"/>
              <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
              <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
              <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
              <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
            $slideOverrides
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
            </Relationships>
        """.trimIndent()

        val sldIdLst = mediaBytes.indices.joinToString("\n") { i ->
            """    <p:sldId id="${256 + i}" r:id="rId${i + 2}"/>"""
        }
        val presentationXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
              <p:sldIdLst>
            $sldIdLst
              </p:sldIdLst>
              <p:sldSz cx="$cx" cy="$cy" type="custom"/>
              <p:notesSz cx="$cy" cy="$cx"/>
              <p:defaultTextStyle>
                <a:defPPr><a:defRPr lang="en-US"/></a:defPPr>
              </p:defaultTextStyle>
            </p:presentation>
        """.trimIndent()

        val presRelsItems = mediaBytes.indices.joinToString("\n") { i ->
            """  <Relationship Id="rId${i + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>"""
        }
        val presentationRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
            $presRelsItems
            </Relationships>
        """.trimIndent()

        val slideMasterXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
              <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
              <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
              <p:txStyles>
                <p:titleStyle><a:lvl1pPr algn="ctr"><a:defRPr lang="en-US" sz="4400"/></a:lvl1pPr></p:titleStyle>
                <p:bodyStyle><a:lvl1pPr><a:defRPr lang="en-US" sz="2400"/></a:lvl1pPr></p:bodyStyle>
                <p:otherStyle><a:lvl1pPr><a:defRPr lang="en-US"/></a:lvl1pPr></p:otherStyle>
              </p:txStyles>
            </p:sldMaster>
        """.trimIndent()

        val slideMasterRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
            </Relationships>
        """.trimIndent()

        val themeXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Office Theme">
              <a:themeElements>
                <a:clrScheme name="Office">
                  <a:dk1><a:sysClr val="windowText" lastClr="000000"/></a:dk1>
                  <a:lt1><a:sysClr val="window" lastClr="FFFFFF"/></a:lt1>
                  <a:dk2><a:srgbClr val="1F497D"/></a:dk2>
                  <a:lt2><a:srgbClr val="EEECE1"/></a:lt2>
                  <a:accent1><a:srgbClr val="4F81BD"/></a:accent1>
                  <a:accent2><a:srgbClr val="C0504D"/></a:accent2>
                  <a:accent3><a:srgbClr val="9BBB59"/></a:accent3>
                  <a:accent4><a:srgbClr val="8064A2"/></a:accent4>
                  <a:accent5><a:srgbClr val="4BACC6"/></a:accent5>
                  <a:accent6><a:srgbClr val="F79646"/></a:accent6>
                  <a:hlink><a:srgbClr val="0000FF"/></a:hlink>
                  <a:folHlink><a:srgbClr val="800080"/></a:folHlink>
                </a:clrScheme>
                <a:fontScheme name="Office">
                  <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:majorFont>
                  <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:minorFont>
                </a:fontScheme>
                <a:fmtScheme name="Office">
                  <a:fillStyleLst>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                  </a:fillStyleLst>
                  <a:lnStyleLst>
                    <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
                    <a:ln w="19050"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
                    <a:ln w="28575"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
                  </a:lnStyleLst>
                  <a:effectStyleLst>
                    <a:effectStyle><a:effectLst/></a:effectStyle>
                    <a:effectStyle><a:effectLst/></a:effectStyle>
                    <a:effectStyle><a:effectLst/></a:effectStyle>
                  </a:effectStyleLst>
                  <a:bgFillStyleLst>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                    <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
                  </a:bgFillStyleLst>
                </a:fmtScheme>
              </a:themeElements>
            </a:theme>
        """.trimIndent()

        val slideLayoutXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
              <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
            </p:sldLayout>
        """.trimIndent()

        val slideLayoutRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
            </Relationships>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypes)
            zip.writeEntry("_rels/.rels", rootRels)
            zip.writeEntry("ppt/presentation.xml", presentationXml)
            zip.writeEntry("ppt/_rels/presentation.xml.rels", presentationRels)
            zip.writeEntry("ppt/slideMasters/slideMaster1.xml", slideMasterXml)
            zip.writeEntry("ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels)
            zip.writeEntry("ppt/theme/theme1.xml", themeXml)
            zip.writeEntry("ppt/slideLayouts/slideLayout1.xml", slideLayoutXml)
            zip.writeEntry("ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels)

            mediaBytes.forEachIndexed { idx, bytes ->
                val n = idx + 1
                val slideXml = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:cSld><p:spTree>
                        <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                        <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
                        <p:pic>
                          <p:nvPicPr><p:cNvPr id="2" name="Page $n"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>
                          <p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
                          <p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                        </p:pic>
                      </p:spTree></p:cSld>
                      <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
                    </p:sld>
                """.trimIndent()
                val slideRels = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$n.jpg"/>
                    </Relationships>
                """.trimIndent()
                zip.writeEntry("ppt/slides/slide$n.xml", slideXml)
                zip.writeEntry("ppt/slides/_rels/slide$n.xml.rels", slideRels)
                zip.putNextEntry(ZipEntry("ppt/media/image$n.jpg"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun writeXlsxFromSheets(sheets: List<List<List<String>>>, outputFile: File) {
        val safeSheets = sheets.ifEmpty { listOf(emptyList()) }
        val sheetOverrides = safeSheets.indices.joinToString("\n") { i ->
            """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            $sheetOverrides
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val sheetEntries = safeSheets.indices.joinToString("\n") { i ->
            """    <sheet name="Page ${i + 1}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }
        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
            $sheetEntries
              </sheets>
            </workbook>
        """.trimIndent()

        val wbRelsItems = safeSheets.indices.joinToString("\n") { i ->
            """  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
        }
        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            $wbRelsItems
              <Relationship Id="rId${safeSheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
              <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
              <borders count="1"><border/></borders>
              <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
              <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
            </styleSheet>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypes)
            zip.writeEntry("_rels/.rels", rootRels)
            zip.writeEntry("xl/workbook.xml", workbookXml)
            zip.writeEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zip.writeEntry("xl/styles.xml", stylesXml)

            safeSheets.forEachIndexed { idx, rows ->
                val rowsXml = StringBuilder()
                rows.forEachIndexed { rIdx, cols ->
                    val rNum = rIdx + 1
                    rowsXml.append("    <row r=\"$rNum\">")
                    cols.forEachIndexed { cIdx, value ->
                        val colRef = colName(cIdx) + rNum
                        val isPureNumber = Regex("^-?\\d+(\\.\\d+)?$").matches(value) &&
                            !(value.startsWith("0") && value.length > 1 && !value.startsWith("0."))
                        if (isPureNumber) {
                            rowsXml.append("<c r=\"$colRef\"><v>$value</v></c>")
                        } else {
                            rowsXml.append("<c r=\"$colRef\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlEscape(value)}</t></is></c>")
                        }
                    }
                    rowsXml.append("</row>\n")
                }
                val sheetXml = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                    $rowsXml
                      </sheetData>
                    </worksheet>
                """.trimIndent()
                zip.writeEntry("xl/worksheets/sheet${idx + 1}.xml", sheetXml)
            }
        }
    }

    private fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    suspend fun saveFilesToTreeUri(
        treeUri: Uri,
        filesWithMime: List<Pair<File, String>>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val treeDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
            val dirUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            var saved = 0
            for ((file, mime) in filesWithMime) {
                val createdUri = android.provider.DocumentsContract.createDocument(
                    resolver,
                    dirUri,
                    mime,
                    file.name
                ) ?: continue
                resolver.openOutputStream(createdUri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                }
                saved++
            }
            saved
        }
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.trimStart().toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
