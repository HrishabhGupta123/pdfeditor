package com.propdf.editor.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.propdf.editor.data.SettingsStore
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class OcrEngine(
    private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /**
     * Converts scanned image URIs into a searchable PDF with an invisible OCR text layer.
     */
    suspend fun createSearchablePdfFromImages(
        imageUris: List<Uri>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                for (uri in imageUris) {
                    val bmp = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: continue

                    val pw = PDRectangle.A4.width
                    val ph = (pw * bmp.height / bmp.width.coerceAtLeast(1))
                    val page = PDPage(PDRectangle(pw, ph))
                    doc.addPage(page)

                    val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.85f)
                    val visionText = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
                    val lineStyles = analyzeLineVisualStyles(bmp, visionText)

                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImg, 0f, 0f, pw, ph)
                        drawInvisibleOcrLayer(doc, cs, pw, ph, bmp.width, bmp.height, visionText, lineStyles)
                    }
                    bmp.recycle()
                }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    /**
     * Embeds real, editable PDF text onto scanned pages of an existing PDF by
     * erasing only the dark text-ink pixels from the scanned background (preserving
     * stamps, signatures, and graphics) and writing matched-width PDF text on top.
     */
    suspend fun makePdfEditableWithOcr(
        sourceFile: File,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                val stripper = PDFTextStripper()
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = minOf(doc.numberOfPages, renderer.pageCount)
                        for (i in 0 until count) {
                            stripper.startPage = i + 1
                            stripper.endPage = i + 1
                            val existingChars = stripper.getText(doc).count { !it.isWhitespace() }
                            if (existingChars >= 15) continue

                            val pdPage = doc.getPage(i)
                            val pw = pdPage.mediaBox.width.coerceAtLeast(1f)
                            val ph = pdPage.mediaBox.height.coerceAtLeast(1f)

                            val bmp = renderer.openPage(i).use { rPage ->
                                val w = (rPage.width * 2).coerceAtLeast(1440)
                                val h = (w.toFloat() * rPage.height / rPage.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
                                    b.eraseColor(Color.WHITE)
                                    rPage.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }

                            val visionText = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
                            if (visionText.textBlocks.isNotEmpty()) {
                                val lineStyles = analyzeLineVisualStyles(bmp, visionText)
                                PDPageContentStream(
                                    doc,
                                    pdPage,
                                    PDPageContentStream.AppendMode.APPEND,
                                    true,
                                    true
                                ).use { cs ->
                                    drawInvisibleOcrLayer(doc, cs, pw, ph, bmp.width, bmp.height, visionText, lineStyles)
                                }
                            }
                            bmp.recycle()
                        }
                    }
                }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    private fun sanitizePdfText(raw: String): String {
        return raw
            .replace('\u201C', '"').replace('\u201D', '"')
            .replace('\u2018', '\'').replace('\u2019', '\'')
            .replace('\u2013', '-').replace('\u2014', '-')
            .replace('\u2022', '*')
            .replace("\u20B9", "Rs.")
            .replace(Regex("[^\\x20-\\x7E]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeOcrUnicode(raw: String): String {
        return raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isWinAnsiCompatible(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code < 0x20) return false
            if (code > 0x7E && !WinAnsiEncoding.INSTANCE.contains(code)) return false
        }
        return true
    }

    /**
     * Erases neutral dark text-ink pixels inside each recognized word box using the
     * surrounding paper color, leaving colored stamps, signatures, and borders intact.
     * Returns sampled ink color per line identity.
     */
    private fun eraseRecognizedTextInk(
        bmp: Bitmap,
        visionText: com.google.mlkit.vision.text.Text
    ): Map<Pair<Int, Int>, Int> {
        val w = bmp.width
        val h = bmp.height
        val lineInkMap = HashMap<Pair<Int, Int>, Int>()
        visionText.textBlocks.forEachIndexed { blockIdx, block ->
            block.lines.forEachIndexed { lineIdx, line ->
                val lBox = line.boundingBox ?: return@forEachIndexed
                // Sample local background color (median RGB) from top/bottom/side border around the line
                val sx0 = (lBox.left - 4).coerceIn(0, w - 1)
                val sx1 = (lBox.right + 4).coerceIn(0, w - 1)
                val syTop = (lBox.top - 4).coerceIn(0, h - 1)
                val syBot = (lBox.bottom + 4).coerceIn(0, h - 1)
                val bgRs = ArrayList<Int>(36)
                val bgGs = ArrayList<Int>(36)
                val bgBs = ArrayList<Int>(36)
                val step = ((sx1 - sx0) / 16).coerceAtLeast(1)
                for (x in sx0..sx1 step step) {
                    for (y in listOf(syTop, syBot)) {
                        val px = bmp.getPixel(x, y)
                        bgRs.add(Color.red(px))
                        bgGs.add(Color.green(px))
                        bgBs.add(Color.blue(px))
                    }
                }
                val (bgR, bgG, bgB) = if (bgRs.isNotEmpty()) {
                    bgRs.sort(); bgGs.sort(); bgBs.sort()
                    val mid = bgRs.size / 2
                    Triple(bgRs[mid], bgGs[mid], bgBs[mid])
                } else Triple(255, 255, 255)
                val paperColor = Color.rgb(bgR, bgG, bgB)
                val paperLum = 0.299 * bgR + 0.587 * bgG + 0.114 * bgB

                var inkR = 0L; var inkG = 0L; var inkB = 0L; var inkCount = 0
                for (elem in line.elements) {
                    val eb = elem.boundingBox ?: continue
                    val ex0 = (eb.left - 2).coerceIn(0, w - 1)
                    val ex1 = (eb.right + 2).coerceIn(0, w - 1)
                    val ey0 = (eb.top - 2).coerceIn(0, h - 1)
                    val ey1 = (eb.bottom + 2).coerceIn(0, h - 1)
                    val bw = ex1 - ex0 + 1
                    val bh = ey1 - ey0 + 1
                    if (bw <= 0 || bh <= 0) continue
                    val pixels = IntArray(bw * bh)
                    bmp.getPixels(pixels, 0, bw, ex0, ey0, bw, bh)
                    var modified = false
                    for (idx in pixels.indices) {
                        val px = pixels[idx]
                        val r = Color.red(px); val g = Color.green(px); val b = Color.blue(px)
                        val lum = 0.299 * r + 0.587 * g + 0.114 * b
                        val chroma = maxOf(r, g, b) - minOf(r, g, b)
                        val dr = r - bgR
                        val dg = g - bgG
                        val db = b - bgB
                        val colorDistSq = dr * dr + dg * dg + db * db
                        // Preserve colored stamps overlapping white paper (high chroma, non-black)
                        val isStampOnWhite = paperLum >= 190 && chroma >= 45 && lum >= 100
                        if (!isStampOnWhite && colorDistSq > 42 * 42) {
                            if (colorDistSq > 60 * 60) {
                                inkR += r; inkG += g; inkB += b; inkCount++
                            }
                            pixels[idx] = paperColor
                            modified = true
                        }
                    }
                    if (modified) {
                        bmp.setPixels(pixels, 0, bw, ex0, ey0, bw, bh)
                    }
                }
                if (inkCount > 0) {
                    lineInkMap[blockIdx to lineIdx] = Color.rgb((inkR / inkCount).toInt(), (inkG / inkCount).toInt(), (inkB / inkCount).toInt())
                } else if (paperLum < 128) {
                    lineInkMap[blockIdx to lineIdx] = Color.WHITE
                }
            }
        }
        return lineInkMap
    }

    private fun drawEditableOcrLayer(
        cs: PDPageContentStream,
        pageW: Float,
        pageH: Float,
        bmpW: Int,
        bmpH: Int,
        visionText: com.google.mlkit.vision.text.Text,
        lineColors: Map<Pair<Int, Int>, Int>
    ) {
        if (bmpW <= 0 || bmpH <= 0) return
        cs.setRenderingMode(RenderingMode.FILL)
        visionText.textBlocks.forEachIndexed { blockIdx, block ->
            block.lines.forEachIndexed { lineIdx, line ->
                val box = line.boundingBox ?: return@forEachIndexed
                val cleanText = sanitizePdfText(line.text)
                if (cleanText.isBlank()) return@forEachIndexed
                val fontSizePt = ((box.height().toFloat() / bmpH) * pageH * 0.80f).coerceIn(6f, 48f)
                val targetWidthPt = (box.width().toFloat() / bmpW) * pageW
                val rawWidthPt = (PDType1Font.HELVETICA.getStringWidth(cleanText) / 1000f) * fontSizePt
                val hScale = if (rawWidthPt > 1f) ((targetWidthPt / rawWidthPt) * 100f).coerceIn(60f, 150f) else 100f
                val x = (box.left.toFloat() / bmpW) * pageW
                val y = ((1f - (box.bottom.toFloat() / bmpH)) * pageH + fontSizePt * 0.20f)
                    .coerceIn(4f, pageH - 4f)
                val ink = lineColors[blockIdx to lineIdx] ?: Color.BLACK
                cs.setNonStrokingColor(Color.red(ink), Color.green(ink), Color.blue(ink))
                cs.setFont(PDType1Font.HELVETICA, fontSizePt)
                cs.setHorizontalScaling(hScale)
                cs.beginText()
                cs.newLineAtOffset(x, y)
                cs.showText(cleanText)
                cs.endText()
            }
        }
        cs.setHorizontalScaling(100f)
    }

    private enum class OcrFontFamily { SANS, SERIF, MONO }

    private data class LineVisualStyle(
        val inkColor: Int,
        val isBold: Boolean,
        val isItalic: Boolean,
        val family: OcrFontFamily,
        val inkHeightPx: Float
    )

    /**
     * Non-destructively analyzes each OCR line's ink color, stroke weight (bold),
     * slant (italic), serif/monospace characteristics, and true ink cap-height
     * from the rendered page bitmap.
     */
    private fun analyzeLineVisualStyles(
        bmp: Bitmap,
        visionText: com.google.mlkit.vision.text.Text
    ): Map<Pair<Int, Int>, LineVisualStyle> {
        val w = bmp.width
        val h = bmp.height
        val styles = HashMap<Pair<Int, Int>, LineVisualStyle>()
        visionText.textBlocks.forEachIndexed { blockIdx, block ->
            block.lines.forEachIndexed { lineIdx, line ->
                val lBox = line.boundingBox ?: return@forEachIndexed
                val sx0 = (lBox.left - 4).coerceIn(0, w - 1)
                val sx1 = (lBox.right + 4).coerceIn(0, w - 1)
                val syTop = (lBox.top - 4).coerceIn(0, h - 1)
                val syBot = (lBox.bottom + 4).coerceIn(0, h - 1)
                val bgRs = ArrayList<Int>(36)
                val bgGs = ArrayList<Int>(36)
                val bgBs = ArrayList<Int>(36)
                val step = ((sx1 - sx0) / 16).coerceAtLeast(1)
                for (x in sx0..sx1 step step) {
                    for (y in listOf(syTop, syBot)) {
                        val px = bmp.getPixel(x, y)
                        bgRs.add(Color.red(px))
                        bgGs.add(Color.green(px))
                        bgBs.add(Color.blue(px))
                    }
                }
                val (bgR, bgG, bgB) = if (bgRs.isNotEmpty()) {
                    bgRs.sort(); bgGs.sort(); bgBs.sort()
                    val mid = bgRs.size / 2
                    Triple(bgRs[mid], bgGs[mid], bgBs[mid])
                } else Triple(255, 255, 255)
                val paperLum = 0.299 * bgR + 0.587 * bgG + 0.114 * bgB

                val inkRs = ArrayList<Int>(128)
                val inkGs = ArrayList<Int>(128)
                val inkBs = ArrayList<Int>(128)
                var totalWordPixels = 0
                var inkPixels = 0
                var runLenSum = 0L
                var runCount = 0
                var minInkY = Int.MAX_VALUE
                var maxInkY = Int.MIN_VALUE
                var topSumX = 0.0; var topCount = 0
                var botSumX = 0.0; var botCount = 0
                var edgeBandInk = 0
                var midBandInk = 0
                val charWidths = ArrayList<Float>(line.elements.size)

                for (elem in line.elements) {
                    val eb = elem.boundingBox ?: continue
                    val cleanWord = elem.text.trim()
                    if (cleanWord.length >= 3 && eb.width() > 4) {
                        charWidths.add(eb.width().toFloat() / cleanWord.length)
                    }
                    val ex0 = eb.left.coerceIn(0, w - 1)
                    val ex1 = eb.right.coerceIn(0, w - 1)
                    val ey0 = eb.top.coerceIn(0, h - 1)
                    val ey1 = eb.bottom.coerceIn(0, h - 1)
                    val bw = ex1 - ex0 + 1
                    val bh = ey1 - ey0 + 1
                    if (bw <= 1 || bh <= 1) continue
                    val pixels = IntArray(bw * bh)
                    bmp.getPixels(pixels, 0, bw, ex0, ey0, bw, bh)
                    totalWordPixels += pixels.size
                    val topCutoff = (bh * 0.35f).toInt()
                    val botCutoff = (bh * 0.65f).toInt()
                    val edgeTop = (bh * 0.18f).toInt().coerceAtLeast(1)
                    val edgeBot = (bh * 0.82f).toInt().coerceAtMost(bh - 1)
                    val midTop = (bh * 0.40f).toInt()
                    val midBot = (bh * 0.60f).toInt()

                    for (ry in 0 until bh) {
                        var curRun = 0
                        val rowOffset = ry * bw
                        val absY = ey0 + ry
                        for (rx in 0 until bw) {
                            val px = pixels[rowOffset + rx]
                            val r = Color.red(px); val g = Color.green(px); val b = Color.blue(px)
                            val dr = r - bgR; val dg = g - bgG; val db = b - bgB
                            val distSq = dr * dr + dg * dg + db * db
                            if (distSq > 45 * 45) {
                                inkPixels++
                                curRun++
                                if (absY < minInkY) minInkY = absY
                                if (absY > maxInkY) maxInkY = absY
                                if (distSq > 60 * 60 && inkRs.size < 512) {
                                    inkRs.add(r); inkGs.add(g); inkBs.add(b)
                                }
                                if (ry <= topCutoff) {
                                    topSumX += rx; topCount++
                                } else if (ry >= botCutoff) {
                                    botSumX += rx; botCount++
                                }
                                if (ry <= edgeTop || ry >= edgeBot) {
                                    edgeBandInk++
                                } else if (ry in midTop..midBot) {
                                    midBandInk++
                                }
                            } else if (curRun > 0) {
                                runLenSum += curRun
                                runCount++
                                curRun = 0
                            }
                        }
                        if (curRun > 0) {
                            runLenSum += curRun
                            runCount++
                        }
                    }
                }

                val inkColor = if (inkRs.isNotEmpty()) {
                    inkRs.sort(); inkGs.sort(); inkBs.sort()
                    val mid = inkRs.size / 2
                    Color.rgb(inkRs[mid], inkGs[mid], inkBs[mid])
                } else if (paperLum < 128) {
                    Color.WHITE
                } else {
                    Color.BLACK
                }

                val inkHeightPx = if (minInkY <= maxInkY) {
                    (maxInkY - minInkY + 1).toFloat().coerceAtLeast(lBox.height() * 0.55f)
                } else {
                    lBox.height() * 0.80f
                }

                val inkDensity = if (totalWordPixels > 0) inkPixels.toFloat() / totalWordPixels else 0f
                val avgRunPx = if (runCount > 0) runLenSum.toFloat() / runCount else 0f
                val strokeRatio = avgRunPx / inkHeightPx.coerceAtLeast(8f)
                val isBold = (strokeRatio >= 0.135f && inkDensity >= 0.16f) || inkDensity >= 0.25f

                val slantRatio = if (topCount >= 10 && botCount >= 10) {
                    ((topSumX / topCount) - (botSumX / botCount)) / inkHeightPx.coerceAtLeast(8f)
                } else 0.0
                val isItalic = slantRatio > 0.095

                val isMono = if (charWidths.size >= 3) {
                    val mean = charWidths.average()
                    if (mean > 2.0) {
                        val variance = charWidths.sumOf { (it - mean) * (it - mean) } / charWidths.size
                        kotlin.math.sqrt(variance) / mean < 0.07
                    } else false
                } else false

                // Serif glyphs have heavier ink in the top/bottom 18% cap/baseline bands vs middle 20%
                val serifRatio = if (midBandInk > 10) edgeBandInk.toFloat() / midBandInk.toFloat() else 0f
                val family = when {
                    isMono -> OcrFontFamily.MONO
                    serifRatio >= 1.38f -> OcrFontFamily.SERIF
                    else -> OcrFontFamily.SANS
                }

                styles[blockIdx to lineIdx] = LineVisualStyle(
                    inkColor = inkColor,
                    isBold = isBold,
                    isItalic = isItalic,
                    family = family,
                    inkHeightPx = inkHeightPx
                )
            }
        }
        return styles
    }

    private fun selectPdFont(style: LineVisualStyle): PDType1Font = when (style.family) {
        OcrFontFamily.SERIF -> when {
            style.isBold && style.isItalic -> PDType1Font.TIMES_BOLD_ITALIC
            style.isBold -> PDType1Font.TIMES_BOLD
            style.isItalic -> PDType1Font.TIMES_ITALIC
            else -> PDType1Font.TIMES_ROMAN
        }
        OcrFontFamily.MONO -> when {
            style.isBold && style.isItalic -> PDType1Font.COURIER_BOLD_OBLIQUE
            style.isBold -> PDType1Font.COURIER_BOLD
            style.isItalic -> PDType1Font.COURIER_OBLIQUE
            else -> PDType1Font.COURIER
        }
        OcrFontFamily.SANS -> when {
            style.isBold && style.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
            style.isBold -> PDType1Font.HELVETICA_BOLD
            style.isItalic -> PDType1Font.HELVETICA_OBLIQUE
            else -> PDType1Font.HELVETICA
        }
    }

    private fun drawInvisibleOcrLayer(
        doc: PDDocument,
        cs: PDPageContentStream,
        pageW: Float,
        pageH: Float,
        bmpW: Int,
        bmpH: Int,
        visionText: com.google.mlkit.vision.text.Text,
        lineStyles: Map<Pair<Int, Int>, LineVisualStyle> = emptyMap()
    ) {
        if (bmpW <= 0 || bmpH <= 0) return
        var cachedUnicodeFont: PDFont? = null
        var unicodeFontAttempted = false
        fun getUnicodeFont(): PDFont? {
            if (!unicodeFontAttempted) {
                unicodeFontAttempted = true
                cachedUnicodeFont = runCatching {
                    context.assets.open("fonts/Arimo-Regular.ttf").use { stream ->
                        PDType0Font.load(doc, stream)
                    }
                }.getOrNull()
            }
            return cachedUnicodeFont
        }

        cs.setRenderingMode(RenderingMode.NEITHER)
        visionText.textBlocks.forEachIndexed { blockIdx, block ->
            block.lines.forEachIndexed { lineIdx, line ->
                val box = line.boundingBox ?: return@forEachIndexed
                val rawUnicode = normalizeOcrUnicode(line.text)
                if (rawUnicode.isBlank()) return@forEachIndexed
                val style = lineStyles[blockIdx to lineIdx]
                val useWinAnsi = isWinAnsiCompatible(rawUnicode)
                val unicodeTtf = if (!useWinAnsi) getUnicodeFont() else null
                val chosenFont: PDFont
                val textToDraw: String
                if (useWinAnsi) {
                    chosenFont = if (style != null) selectPdFont(style) else PDType1Font.HELVETICA
                    textToDraw = rawUnicode
                } else if (unicodeTtf != null) {
                    chosenFont = unicodeTtf
                    textToDraw = rawUnicode
                } else {
                    chosenFont = if (style != null) selectPdFont(style) else PDType1Font.HELVETICA
                    textToDraw = sanitizePdfText(rawUnicode)
                }
                if (textToDraw.isBlank()) return@forEachIndexed

                val effHeightPx = style?.inkHeightPx ?: (box.height().toFloat() * 0.80f)
                val fontSizePt = ((effHeightPx / bmpH) * pageH * 0.94f).coerceIn(6f, 72f)
                val targetWidthPt = (box.width().toFloat() / bmpW) * pageW
                val rawWidthPt = runCatching { (chosenFont.getStringWidth(textToDraw) / 1000f) * fontSizePt }.getOrDefault(0f)
                val hScale = if (rawWidthPt > 1f) ((targetWidthPt / rawWidthPt) * 100f).coerceIn(60f, 150f) else 100f
                val x = (box.left.toFloat() / bmpW) * pageW
                val y = ((1f - (box.bottom.toFloat() / bmpH)) * pageH + fontSizePt * 0.20f)
                    .coerceIn(4f, pageH - 4f)
                val ink = style?.inkColor ?: Color.BLACK
                cs.setNonStrokingColor(Color.red(ink), Color.green(ink), Color.blue(ink))
                cs.setFont(chosenFont, fontSizePt)
                cs.setHorizontalScaling(hScale)
                cs.beginText()
                cs.newLineAtOffset(x, y)
                val drew = runCatching { cs.showText(textToDraw) }.isSuccess
                if (!drew) {
                    val fallback = sanitizePdfText(rawUnicode)
                    if (fallback.isNotBlank()) {
                        cs.setFont(if (style != null) selectPdFont(style) else PDType1Font.HELVETICA, fontSizePt)
                        runCatching { cs.showText(fallback) }
                    }
                }
                cs.endText()
            }
        }
        cs.setHorizontalScaling(100f)
    }

    /**
     * Runs OCR on an existing PDF and returns extracted text (or delegates to companion backend).
     */
    suspend fun recognizePdfText(file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val useBackend = settingsStore.useBackendForHeavyTasks.value
            val backendUrl = settingsStore.backendUrl.value
            if (useBackend && backendUrl.isNotBlank()) {
                return@runCatching callBackendOcr(backendUrl, file)
            }

            val sb = StringBuilder()
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val w = (page.width * 2).coerceAtLeast(1080)
                            val h = (page.height * 2).coerceAtLeast(1440)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val result = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
                            sb.append("--- Page ${i + 1} ---\n")
                            sb.append(result.text).append("\n\n")
                            bmp.recycle()
                        }
                    }
                }
            }
            sb.toString().trim()
        }
    }

    private fun callBackendOcr(baseUrl: String, file: File): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                file.name,
                file.asRequestBody("application/pdf".toMediaType())
            )
            .build()
        val req = Request.Builder().url("$baseUrl/api/ocr").post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Backend OCR failed: HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }
}
