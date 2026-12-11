package com.propdf.editor.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDListBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.withContext
import java.io.File

class PdfEngine(private val context: Context) {

    private val stripRenderMutex = Mutex()
    val annotationKit = PdfAnnotationKit()
    val editorKit = PdfEditorKit()

    suspend fun getPageCount(file: File, password: String? = null): Int = withContext(Dispatchers.IO) {
        runCatching {
            val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
            doc.use { it.numberOfPages }
        }.getOrDefault(0)
    }

    suspend fun renderPage(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = 1080
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val height = (page.height * ratio).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidthPx, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    suspend fun extractOutline(file: File): List<PdfOutlineItem> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { doc ->
                val result = mutableListOf<PdfOutlineItem>()
                val root = doc.documentCatalog.documentOutline ?: return@use result
                fun traverse(item: PDOutlineItem?, level: Int) {
                    var current = item
                    while (current != null) {
                        val dest = current.destination ?: (current.action as? PDActionGoTo)?.destination
                        val pageIdx = if (dest is PDPageDestination) {
                            val page = dest.page
                            if (page != null) doc.pages.indexOf(page).coerceAtLeast(0) else dest.pageNumber.coerceAtLeast(0)
                        } else 0
                        result.add(PdfOutlineItem(current.title ?: "Bookmark", pageIdx, level))
                        traverse(current.firstChild, level + 1)
                        current = current.nextSibling
                    }
                }
                traverse(root.firstChild, 0)
                result
            }
        }.getOrDefault(emptyList())
    }

    suspend fun extractPageText(file: File, pageIndex: Int): String = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { doc ->
                val stripper = PDFTextStripper().apply {
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                }
                stripper.getText(doc)
            }
        }.getOrDefault("")
    }

    suspend fun extractTextBlocks(file: File, pageIndex: Int): List<PdfTextBlock> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    extractTextBlocksFromDoc(doc, file, pageIndex, sampleColors = true)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun extractTextBlocksForPages(
        file: File,
        pages: List<Int>,
        sampleColors: Boolean = false
    ): Map<Int, List<PdfTextBlock>> = withContext(Dispatchers.IO) {
        runCatching {
            val out = mutableMapOf<Int, List<PdfTextBlock>>()
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                for (p in pages) {
                    if (p in 0 until doc.numberOfPages) {
                        out[p] = extractTextBlocksFromDoc(doc, file, p, sampleColors = sampleColors)
                    }
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun extractTextBlocksFromDoc(
        doc: PDDocument,
        file: File,
        pageIndex: Int,
        sampleColors: Boolean
    ): List<PdfTextBlock> {
                    if (pageIndex !in 0 until doc.numberOfPages) return emptyList()
                    val page = doc.getPage(pageIndex)
                    val pw = page.mediaBox.width.coerceAtLeast(1f)
                    val ph = page.mediaBox.height.coerceAtLeast(1f)

                    data class LineBox(
                        val left: Float,
                        val top: Float,
                        val right: Float,
                        val bottom: Float,
                        val text: String,
                        val fontSize: Float,
                        val style: ParagraphStyle,
                        val charBoxes: List<RectF>,
                        val runs: List<StyledRun> = emptyList()
                    )

                    val lines = mutableListOf<LineBox>()
                    val posColors = java.util.IdentityHashMap<TextPosition, Int>()
                    val posFauxBold = java.util.IdentityHashMap<TextPosition, Boolean>()
                    val posCtmY = java.util.IdentityHashMap<TextPosition, Float>()
                    val stripper = object : PDFTextStripper() {
                        init {
                            listOf(
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingColorSpace(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingDeviceRGBColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingDeviceGrayColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingDeviceCMYKColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorN(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingColorN(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColor(),
                                com.tom_roush.pdfbox.contentstream.operator.color.SetStrokingColor()
                            ).forEach { op -> addOperator(op) }
                        }

                        override fun processTextPosition(text: TextPosition?) {
                            if (text != null) {
                                val rMode = runCatching { graphicsState.textState.renderingMode }.getOrNull()
                                val isFauxBold = rMode == RenderingMode.FILL_STROKE
                                if (isFauxBold) posFauxBold[text] = true
                                val argb = runCatching {
                                    val c = if (rMode == RenderingMode.STROKE) {
                                        graphicsState.strokingColor
                                    } else {
                                        graphicsState.nonStrokingColor
                                    }
                                    val rgb = runCatching { c.toRGB() }.getOrNull()
                                    if (rgb != null) {
                                        0xFF000000.toInt() or rgb
                                    } else {
                                        val comps = c.components
                                        when (comps.size) {
                                            3 -> Color.rgb(
                                                (comps[0].coerceIn(0f, 1f) * 255).toInt(),
                                                (comps[1].coerceIn(0f, 1f) * 255).toInt(),
                                                (comps[2].coerceIn(0f, 1f) * 255).toInt()
                                            )
                                            1 -> {
                                                val g = (comps[0].coerceIn(0f, 1f) * 255).toInt()
                                                Color.rgb(g, g, g)
                                            }
                                            4 -> {
                                                val r = (255 * (1 - comps[0].coerceIn(0f, 1f)) * (1 - comps[3].coerceIn(0f, 1f))).toInt()
                                                val g = (255 * (1 - comps[1].coerceIn(0f, 1f)) * (1 - comps[3].coerceIn(0f, 1f))).toInt()
                                                val b = (255 * (1 - comps[2].coerceIn(0f, 1f)) * (1 - comps[3].coerceIn(0f, 1f))).toInt()
                                                Color.rgb(r, g, b)
                                            }
                                            else -> 0xFF000000.toInt()
                                        }
                                    }
                                }.getOrDefault(0xFF000000.toInt())
                                posColors[text] = argb
                                val ctmY = runCatching { kotlin.math.abs(graphicsState.currentTransformationMatrix.scalingFactorY) }.getOrDefault(1f)
                                if (ctmY > 0.05f && ctmY < 10f) {
                                    posCtmY[text] = ctmY
                                }
                            }
                            super.processTextPosition(text)
                        }

                        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                            if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return

                            fun emitSegment(seg: List<TextPosition>) {
                                val trimmed = seg.dropWhile { it.unicode.isNullOrBlank() }
                                    .dropLastWhile { it.unicode.isNullOrBlank() }
                                if (trimmed.isEmpty()) return
                                var minX = Float.MAX_VALUE
                                var maxX = Float.MIN_VALUE
                                var minY = Float.MAX_VALUE
                                var maxY = Float.MIN_VALUE
                                val sizeSamples = ArrayList<Float>(trimmed.size)
                                val baseYSamples = ArrayList<Float>(trimmed.size)
                                val intraWordGaps = ArrayList<Float>(trimmed.size)
                                val sb = StringBuilder()
                                val fontVotes = HashMap<Pair<String, String>, Int>()
                                val colorVotes = HashMap<Int, Int>()
                                var boldVotes = 0
                                var italicVotes = 0
                                var nonBlankCount = 0
                                var prevCharEndX = Float.NaN

                                data class CharStyle(
                                    val text: String,
                                    val fontName: String,
                                    val cleanFontName: String,
                                    val visualPt: Float,
                                    val baseY: Float,
                                    val isBold: Boolean,
                                    val isItalic: Boolean,
                                    val colorArgb: Int
                                )
                                val charStyles = ArrayList<CharStyle>(trimmed.size)
                                val charBoxes = mutableListOf<RectF>()
                                var prevTpUnicode: String? = null
                                var prevTpX = Float.NaN
                                var prevTpY = Float.NaN
                                for (tp in trimmed) {
                                    val u = tp.unicode ?: ""
                                    val x = tp.xDirAdj
                                    val y = tp.yDirAdj
                                    if (u.isNotBlank() && prevTpUnicode == u &&
                                        !prevTpX.isNaN() && kotlin.math.abs(x - prevTpX) <= 0.9f &&
                                        kotlin.math.abs(y - prevTpY) <= 0.9f
                                    ) {
                                        val lastIdx = charStyles.lastIndex
                                        if (lastIdx >= 0 && !charStyles[lastIdx].isBold) {
                                            charStyles[lastIdx] = charStyles[lastIdx].copy(isBold = true)
                                            boldVotes++
                                        }
                                        continue
                                    }
                                    prevTpUnicode = if (u.isNotBlank()) u else null
                                    prevTpX = x
                                    prevTpY = y
                                    sb.append(u)
                                    val w = tp.widthDirAdj
                                    val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt * 0.8f).coerceAtLeast(6f)
                                    if (x < minX) minX = x
                                    if (x + w > maxX) maxX = x + w
                                    if (y - h < minY) minY = y - h
                                    if (y > maxY) maxY = y
                                    if (u.isNotBlank()) {
                                        nonBlankCount++
                                        if (!prevCharEndX.isNaN()) {
                                            val gap = x - prevCharEndX
                                            if (gap > -2f && gap < h * 0.55f) {
                                                intraWordGaps.add(gap)
                                            }
                                        }
                                        prevCharEndX = x + w
                                        if (w > 0.2f) {
                                            charBoxes.add(
                                                RectF(
                                                    (x / pw).coerceIn(0f, 1f),
                                                    ((y - h) / ph).coerceIn(0f, 1f),
                                                    ((x + w) / pw).coerceIn(0f, 1f),
                                                    (y / ph).coerceIn(0f, 1f)
                                                )
                                            )
                                        }
                                        val tpFont = tp.font
                                        val rawName = tpFont?.name.orEmpty()
                                        val cleanName = rawName.substringAfter('+', rawName)
                                        val tpFd = tpFont?.fontDescriptor
                                        var normName = FontCatalog.normalizeDetectedFontName(rawName)
                                        if (tpFd != null && (normName == "Arial" || normName.length <= 4 || normName.matches(Regex("^[FTC]\\d+.*")))) {
                                            if (!cleanName.contains("arial", ignoreCase = true) && !cleanName.contains("helvetica", ignoreCase = true)) {
                                                normName = when {
                                                    tpFd.isFixedPitch -> "Courier New"
                                                    tpFd.isSerif -> "Times New Roman"
                                                    else -> normName
                                                }
                                            }
                                        }
                                        val fontKey = normName to cleanName
                                        fontVotes[fontKey] = (fontVotes[fontKey] ?: 0) + 1
                                        val col = posColors[tp] ?: 0xFF000000.toInt()
                                        colorVotes[col] = (colorVotes[col] ?: 0) + 1
                                        val tpFdBold = tpFd != null && (tpFd.isForceBold || tpFd.fontWeight >= 600f)
                                        val fdName = tpFd?.fontName.orEmpty()
                                        val fdFamily = tpFd?.fontFamily.orEmpty()
                                        fun hasBoldToken(s: String): Boolean {
                                            if (s.isBlank()) return false
                                            val l = s.lowercase()
                                            return l.contains("bold") ||
                                                l.contains("black") ||
                                                l.contains("heavy") ||
                                                l.contains("semibold") ||
                                                l.contains("demi") ||
                                                l.contains("extrabold") ||
                                                l.contains("ultrabold") ||
                                                l.contains("cmbx") ||
                                                l.contains("cmb1") ||
                                                l.endsWith("-bd") ||
                                                l.endsWith("_bd") ||
                                                l.contains("-bd-") ||
                                                l.contains("bdit") ||
                                                l.contains("bdmt") ||
                                                l.contains("-w6") ||
                                                l.contains("-w7") ||
                                                l.contains("-w8") ||
                                                l.contains("-w9") ||
                                                l.contains("-600") ||
                                                l.contains("-700") ||
                                                l.contains("-800") ||
                                                l.contains("-900")
                                        }
                                        val tpBold = hasBoldToken(cleanName) ||
                                            hasBoldToken(fdName) ||
                                            hasBoldToken(fdFamily) ||
                                            tpFdBold ||
                                            posFauxBold[tp] == true
                                        if (tpBold) boldVotes++
                                        val tpShear = runCatching { kotlin.math.abs(tp.textMatrix.shearX) }.getOrDefault(0f)
                                        fun hasItalicToken(s: String): Boolean {
                                            if (s.isBlank()) return false
                                            val l = s.lowercase()
                                            return l.contains("italic") ||
                                                l.contains("oblique") ||
                                                l.contains("slant") ||
                                                l.contains("cursive") ||
                                                l.contains("cmti") ||
                                                l.contains("cmsl") ||
                                                l.endsWith("-it") ||
                                                l.endsWith("_it") ||
                                                l.contains("itmt") ||
                                                l.contains("bdit")
                                        }
                                        val tpItalic = hasItalicToken(cleanName) ||
                                            hasItalicToken(fdName) ||
                                            hasItalicToken(fdFamily) ||
                                            (tpFd != null && (tpFd.italicAngle != 0f || tpFd.isItalic)) ||
                                            tpShear > 0.08f
                                        if (tpItalic) italicVotes++
                                        val exactScalePt = runCatching {
                                            val ys = kotlin.math.abs(tp.yScale)
                                            val fs = tp.fontSize
                                            when {
                                                ys > 3f && kotlin.math.abs(ys - tp.fontSizeInPt) < 1.5f -> ys
                                                fs > 1f && ys > 0.05f && kotlin.math.abs(fs * ys - tp.fontSizeInPt) < 1.5f -> fs * ys
                                                else -> 0f
                                            }
                                        }.getOrDefault(0f)
                                        val tmScaleY = runCatching { kotlin.math.abs(tp.textMatrix.scalingFactorY) }.getOrDefault(0f)
                                        val rawPt = when {
                                            exactScalePt > 3f && exactScalePt <= 144f -> exactScalePt
                                            tp.fontSizeInPt > 3f && tp.fontSizeInPt <= 144f -> tp.fontSizeInPt
                                            tmScaleY > 3f && tmScaleY <= 144f -> tmScaleY
                                            else -> (tp.heightDir * 1.9f).coerceIn(4f, 144f)
                                        }
                                        val ctmY = posCtmY[tp] ?: 1f
                                        val visualPt = if (ctmY in 0.2f..0.98f && tp.heightDir > 1f && rawPt > tp.heightDir * 1.65f) {
                                            (rawPt * ctmY).coerceIn(4f, 144f)
                                        } else {
                                            rawPt
                                        }
                                        sizeSamples.add(visualPt)
                                        baseYSamples.add(y)
                                        charStyles.add(CharStyle(u, normName, cleanName, visualPt, y, tpBold, tpItalic, col))
                                    } else {
                                        prevCharEndX = Float.NaN
                                        val lastCs = charStyles.lastOrNull()
                                        if (lastCs != null) {
                                            charStyles.add(lastCs.copy(text = u))
                                        }
                                    }
                                }
                                val segText = sb.toString().trimEnd()
                                if (segText.isBlank() || minX >= maxX || minY >= maxY) return
                                sizeSamples.sort()
                                baseYSamples.sort()
                                val medianSize = if (sizeSamples.isNotEmpty()) {
                                    sizeSamples[sizeSamples.size / 2].coerceIn(4f, 144f)
                                } else 11f
                                val medianBaseY = if (baseYSamples.isNotEmpty()) baseYSamples[baseYSamples.size / 2] else maxY
                                val detectedCharSpacing = if (intraWordGaps.size >= 4) {
                                    intraWordGaps.sort()
                                    val medGap = intraWordGaps[intraWordGaps.size / 2]
                                    val gapRatio = medGap / medianSize.coerceAtLeast(4f)
                                    when {
                                        gapRatio > 0.085f -> (gapRatio * 12f).coerceIn(0.4f, 6f)
                                        gapRatio < -0.04f -> (gapRatio * 12f).coerceIn(-2f, -0.3f)
                                        else -> 0f
                                    }
                                } else 0f
                                val winningFont = fontVotes.maxByOrNull { it.value }?.key ?: ("Arial" to "")
                                val normalizedName = winningFont.first
                                val cleanFontName = winningFont.second
                                val detectedColor = colorVotes.maxByOrNull { it.value }?.key ?: 0xFF000000.toInt()
                                val isBoldDetected = nonBlankCount > 0 && boldVotes * 2 > nonBlankCount
                                val isItalicDetected = nonBlankCount > 0 && italicVotes * 2 > nonBlankCount
                                val lineStyle = ParagraphStyle(
                                    fontName = normalizedName,
                                    fontSizePt = medianSize,
                                    isBold = isBoldDetected,
                                    isItalic = isItalicDetected,
                                    charSpacing = detectedCharSpacing,
                                    colorArgb = detectedColor,
                                    detectedFontName = cleanFontName
                                )
                                val rawRuns = charStyles.map { csItem ->
                                    val isSmall = csItem.visualPt <= medianSize * 0.78f && csItem.text.isNotBlank()
                                    val isSup = isSmall && csItem.baseY <= medianBaseY - medianSize * 0.16f
                                    val isSub = isSmall && !isSup && csItem.baseY >= medianBaseY + medianSize * 0.08f
                                    val runPt = if (isSup || isSub) medianSize else csItem.visualPt
                                    StyledRun(
                                        text = csItem.text,
                                        style = lineStyle.copy(
                                            fontName = csItem.fontName,
                                            fontSizePt = runPt,
                                            isBold = csItem.isBold,
                                            isItalic = csItem.isItalic,
                                            isSuperscript = isSup,
                                            isSubscript = isSub,
                                            colorArgb = csItem.colorArgb,
                                            detectedFontName = csItem.cleanFontName
                                        )
                                    )
                                }
                                val mergedRuns = RichTextOps.mergeAdjacentRuns(rawRuns)
                                lines.add(
                                    LineBox(
                                        left = (minX / pw).coerceIn(0f, 1f),
                                        top = (minY / ph).coerceIn(0f, 1f),
                                        right = (maxX / pw).coerceIn(0f, 1f),
                                        bottom = (maxY / ph).coerceIn(0f, 1f),
                                        text = segText,
                                        fontSize = medianSize,
                                        style = lineStyle,
                                        charBoxes = charBoxes,
                                        runs = mergedRuns
                                    )
                                )
                            }

                            // Split on large horizontal column gaps only (mixed styles stay as StyledRuns in one box)
                            val curSeg = mutableListOf<TextPosition>()
                            var prevNonSpaceEndX = Float.NaN
                            var prevFontPt = 10f
                            for (tp in textPositions) {
                                val u = tp.unicode
                                if (!u.isNullOrBlank()) {
                                    if (!prevNonSpaceEndX.isNaN()) {
                                        val gap = tp.xDirAdj - prevNonSpaceEndX
                                        val splitThreshold = maxOf(prevFontPt * 0.65f, 6f)
                                        if (gap > splitThreshold && curSeg.isNotEmpty()) {
                                            emitSegment(curSeg)
                                            curSeg.clear()
                                        }
                                    }
                                    curSeg.add(tp)
                                    prevNonSpaceEndX = tp.xDirAdj + tp.widthDirAdj
                                    val tmScaleY = runCatching { kotlin.math.abs(tp.textMatrix.scalingFactorY) }.getOrDefault(0f)
                                    prevFontPt = when {
                                        tp.fontSizeInPt > 3f && tp.fontSizeInPt <= 144f -> tp.fontSizeInPt
                                        tmScaleY > 3f && tmScaleY <= 144f -> tmScaleY
                                        else -> prevFontPt
                                    }
                                } else if (curSeg.isNotEmpty()) {
                                    curSeg.add(tp)
                                }
                            }
                            if (curSeg.isNotEmpty()) {
                                emitSegment(curSeg)
                            }
                        }
                    }.apply {
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                        sortByPosition = true
                    }
                    stripper.getText(doc)

                    // Detect horizontal vector strokes (underline/strikethrough) & colored highlight spans
                    val (horizLines, highlightRects) = extractTextDecorationsAndHighlights(page, pw, ph)
                    if (horizLines.isNotEmpty() || highlightRects.isNotEmpty()) {
                        for (idx in lines.indices) {
                            val lb = lines[idx]
                            val lw = (lb.right - lb.left).coerceAtLeast(0.005f)
                            val lh = (lb.bottom - lb.top).coerceAtLeast(0.005f)
                            var hasUnderline = false
                            var hasStrike = false
                            for (hl in horizLines) {
                                val overlapW = minOf(lb.right, hl.right) - maxOf(lb.left, hl.left)
                                if (overlapW >= lw * 0.45f) {
                                    val cy = hl.centerY()
                                    if (cy in (lb.bottom - lh * 0.22f)..(lb.bottom + lh * 0.35f)) {
                                        hasUnderline = true
                                    } else if (cy in (lb.top + lh * 0.25f)..(lb.bottom - lh * 0.25f)) {
                                        hasStrike = true
                                    }
                                }
                            }
                            var detectedHighlight = 0
                            for ((hlRect, hlColor) in highlightRects) {
                                val overlapW = minOf(lb.right, hlRect.right) - maxOf(lb.left, hlRect.left)
                                val overlapH = minOf(lb.bottom, hlRect.bottom) - maxOf(lb.top, hlRect.top)
                                if (overlapW >= 0.008f && overlapH >= lh * 0.45f) {
                                    detectedHighlight = hlColor
                                    break
                                }
                            }
                            if (hasUnderline || hasStrike || detectedHighlight != 0) {
                                val totalChars = lb.text.length.coerceAtLeast(1)
                                var charPos = 0
                                val updatedRuns = lb.runs.map { run ->
                                    val rStartNorm = lb.left + lw * (charPos.toFloat() / totalChars)
                                    charPos += run.text.length
                                    val rEndNorm = lb.left + lw * (charPos.toFloat() / totalChars)
                                    val rSpanW = (rEndNorm - rStartNorm).coerceAtLeast(0.002f)
                                    val runUnderline = hasUnderline && horizLines.any { hl ->
                                        val cy = hl.centerY()
                                        val ovW = minOf(rEndNorm, hl.right) - maxOf(rStartNorm, hl.left)
                                        cy in (lb.bottom - lh * 0.22f)..(lb.bottom + lh * 0.35f) &&
                                            ovW >= rSpanW * 0.45f
                                    }
                                    val runStrike = hasStrike && horizLines.any { hl ->
                                        val cy = hl.centerY()
                                        val ovW = minOf(rEndNorm, hl.right) - maxOf(rStartNorm, hl.left)
                                        cy in (lb.top + lh * 0.25f)..(lb.bottom - lh * 0.25f) &&
                                            ovW >= rSpanW * 0.45f
                                    }
                                    val runHl = if (detectedHighlight != 0) {
                                        highlightRects.firstOrNull { (hr, _) ->
                                            val ovW = minOf(rEndNorm, hr.right) - maxOf(rStartNorm, hr.left)
                                            val ovH = minOf(lb.bottom, hr.bottom) - maxOf(lb.top, hr.top)
                                            ovW >= rSpanW * 0.45f && ovH >= lh * 0.45f
                                        }?.second ?: 0
                                    } else 0
                                    run.copy(
                                        style = run.style.copy(
                                            isUnderline = run.style.isUnderline || runUnderline,
                                            isStrikethrough = run.style.isStrikethrough || runStrike,
                                            highlightColorArgb = if (runHl != 0) runHl else run.style.highlightColorArgb
                                        )
                                    )
                                }
                                val allRunsUnderline = updatedRuns.isNotEmpty() && updatedRuns.all { it.style.isUnderline }
                                val allRunsStrike = updatedRuns.isNotEmpty() && updatedRuns.all { it.style.isStrikethrough }
                                lines[idx] = lb.copy(
                                    style = lb.style.copy(
                                        isUnderline = lb.style.isUnderline || (if (lb.runs.size <= 1) hasUnderline else allRunsUnderline),
                                        isStrikethrough = lb.style.isStrikethrough || (if (lb.runs.size <= 1) hasStrike else allRunsStrike),
                                        highlightColorArgb = if (detectedHighlight != 0 && lb.runs.size <= 1) detectedHighlight else lb.style.highlightColorArgb
                                    ),
                                    runs = updatedRuns
                                )
                            }
                        }
                    }

                    // Group nearby lines into paragraph/text blocks (supports multi-column layouts)
                    data class OpenGroup(
                        val rect: RectF,
                        val lines: MutableList<LineBox>,
                        val fontSize: Float
                    )
                    val openGroups = mutableListOf<OpenGroup>()

                    val hasSiblingOnRow = BooleanArray(lines.size) { i ->
                        val li = lines[i]
                        val lh = (li.bottom - li.top).coerceAtLeast(0.01f)
                        lines.indices.any { j ->
                            if (i == j) return@any false
                            val lj = lines[j]
                            kotlin.math.abs(lj.top - li.top) < lh * 0.65f &&
                                (lj.left > li.right + 0.03f || li.left > lj.right + 0.03f)
                        }
                    }

                    val clauseStartRegex = Regex("^(\\d+(\\.\\d+)*\\.?|\\([a-zA-Z0-9]+\\)|[•\\-\\*])\\s+.*")
                    for ((lineIdx, line) in lines.withIndex()) {
                        val lineHeight = (line.bottom - line.top).coerceAtLeast(0.01f)
                        val maxGapFactor = if (hasSiblingOnRow[lineIdx]) 0.55f else 0.75f
                        val isClauseStart = clauseStartRegex.matches(line.text.trimStart())
                        val match = openGroups.lastOrNull { grp ->
                            val lastLine = grp.lines.last()
                            val notSameRow = line.top >= lastLine.bottom - lineHeight * 0.4f
                            val verticalGap = line.top - grp.rect.bottom
                            val closeVertically = verticalGap in (-lineHeight * 0.4f)..(lineHeight * maxGapFactor)
                            val sameColumn = kotlin.math.abs(line.left - lastLine.left) < 0.04f &&
                                kotlin.math.abs(line.left - grp.rect.left) < 0.05f
                            val sameStyle = kotlin.math.abs(line.fontSize - grp.fontSize) < 1.5f &&
                                line.style.isBold == grp.lines.first().style.isBold
                            val notNewClause = !isClauseStart || grp.lines.size == 1 && verticalGap < lineHeight * 0.35f &&
                                kotlin.math.abs(line.left - lastLine.left) < 0.015f
                            notSameRow && closeVertically && sameColumn && sameStyle && notNewClause
                        }
                        if (match != null) {
                            match.rect.union(line.left, line.top, line.right, line.bottom)
                            match.lines.add(line)
                        } else {
                            openGroups.add(
                                OpenGroup(
                                    rect = RectF(line.left, line.top, line.right, line.bottom),
                                    lines = mutableListOf(line),
                                    fontSize = line.fontSize
                                )
                            )
                        }
                    }

                    val blocks = mutableListOf<PdfTextBlock>()
                    val padX = 0.006f
                    val padY = 0.004f
                    openGroups.sortedWith(compareBy({ it.rect.top }, { it.rect.left })).forEach { grp ->
                        val curLines = grp.lines
                        val r = grp.rect
                        val paras = if (curLines.size > 1) {
                            val lineRatios = (0 until curLines.lastIndex).map { i ->
                                (((curLines[i + 1].top - curLines[i].top) * ph) /
                                    curLines[i].fontSize.coerceAtLeast(4f)).coerceIn(0.8f, 3.0f)
                            }
                            val gapsPt = (0 until curLines.lastIndex).map { i ->
                                ((curLines[i + 1].top - curLines[i].bottom) * ph).coerceAtLeast(0f)
                            }
                            val medianRatio = lineRatios.sorted()[lineRatios.size / 2]
                            val medianGap = gapsPt.sorted()[gapsPt.size / 2]
                            val blockW = r.width().coerceAtLeast(0.01f)
                            val bulletOrNumRegex = Regex("^([•\\-*▪○]|\\d+[.)])\\s*.*")
                            val merged = mutableListOf<StyledParagraph>()
                            var curText = StringBuilder()
                            var curRuns = mutableListOf<StyledRun>()
                            var curStyle: ParagraphStyle? = null
                            for (idx in curLines.indices) {
                                val lb = curLines[idx]
                                val extraPara = if (idx < curLines.lastIndex) {
                                    (gapsPt[idx] - medianGap).takeIf { it > 1.5f } ?: 0f
                                } else 0f
                                val lineRuns = lb.runs.map { run ->
                                    run.copy(
                                        style = run.style.copy(
                                            lineSpacing = medianRatio,
                                            paragraphSpacingPt = extraPara
                                        )
                                    )
                                }
                                if (curStyle == null) {
                                    curText.append(lb.text)
                                    curRuns.addAll(lineRuns)
                                    curStyle = lb.style.copy(lineSpacing = medianRatio, paragraphSpacingPt = extraPara)
                                } else {
                                    curText.append(" ").append(lb.text)
                                    val spaceStyle = curRuns.lastOrNull()?.style ?: curStyle
                                    curRuns.add(StyledRun(" ", spaceStyle))
                                    curRuns.addAll(lineRuns)
                                    curStyle = curStyle.copy(paragraphSpacingPt = extraPara)
                                }
                                val nextLine = curLines.getOrNull(idx + 1)
                                val isSoftWrap = nextLine != null &&
                                    extraPara == 0f &&
                                    (lb.right - r.left) >= blockW * 0.78f &&
                                    !bulletOrNumRegex.matches(nextLine.text.trimStart())
                                if (!isSoftWrap) {
                                    merged.add(StyledParagraph(curText.toString(), curStyle, runs = curRuns))
                                    curText = StringBuilder()
                                    curRuns = mutableListOf()
                                    curStyle = null
                                }
                            }
                            merged
                        } else {
                            curLines.map {
                                StyledParagraph(
                                    it.text,
                                    it.style.copy(lineSpacing = 0f, paragraphSpacingPt = 0f),
                                    runs = it.runs.map { run ->
                                        run.copy(
                                            style = run.style.copy(lineSpacing = 0f, paragraphSpacingPt = 0f)
                                        )
                                    }
                                )
                            }
                        }
                        blocks.add(
                            PdfTextBlock(
                                id = "blk_${pageIndex}_${blocks.size}",
                                pageIndex = pageIndex,
                                rect = RectF(
                                    (r.left - padX).coerceIn(0f, 1f),
                                    (r.top - padY).coerceIn(0f, 1f),
                                    (r.right + padX).coerceIn(0f, 1f),
                                    (r.bottom + padY).coerceIn(0f, 1f)
                                ),
                                text = paras.joinToString("\n") { it.text },
                                fontSizePt = grp.fontSize,
                                pageWidthPt = pw,
                                initialParagraphs = paras,
                                charRects = curLines.flatMap { it.charBoxes }
                            )
                        )
                    }
                    // Sample actual rendered pixels only if PDF vector colors were not captured
                    val hasPdfVectorColors = posColors.isNotEmpty()
                    val sampleBmp = if (sampleColors && !hasPdfVectorColors) renderPageSync(file, pageIndex, 720) else null
                    if (sampleBmp != null) {
                        try {
                            val updatedBlocks = blocks.map { blk ->
                                val sampledParas = if (hasPdfVectorColors) {
                                    blk.initialParagraphs
                                } else {
                                    blk.initialParagraphs.mapIndexed { idx, para ->
                                        val fracTop = blk.rect.top + (blk.rect.height() * idx / blk.initialParagraphs.size.coerceAtLeast(1))
                                        val fracBot = blk.rect.top + (blk.rect.height() * (idx + 1) / blk.initialParagraphs.size.coerceAtLeast(1))
                                        val inkColor = sampleInkColor(
                                            sampleBmp,
                                            blk.rect.left,
                                            fracTop,
                                            blk.rect.right,
                                            fracBot
                                        )
                                        if (inkColor != null && para.runs.size <= 1) {
                                            para.copy(
                                                style = para.style.copy(colorArgb = inkColor),
                                                runs = para.runs.map { r -> r.copy(style = r.style.copy(colorArgb = inkColor)) }
                                            )
                                        } else para
                                    }
                                }
                                val bgCol = sampleBackgroundColor(
                                    sampleBmp,
                                    blk.rect.left,
                                    blk.rect.top,
                                    blk.rect.right,
                                    blk.rect.bottom
                                )
                                blk.copy(
                                    backgroundColorArgb = bgCol,
                                    initialParagraphs = sampledParas
                                )
                            }
                            return restoreSavedTableBlocks(doc, pageIndex, updatedBlocks)
                        } finally {
                            sampleBmp.recycle()
                        }
                    }
                    return restoreSavedTableBlocks(doc, pageIndex, blocks)
    }

    /**
     * Scans a page's content stream for thin horizontal lines/rectangles (underline/strikethrough)
     * and colored highlight rectangles behind text runs.
     */
    private fun extractTextDecorationsAndHighlights(
        page: PDPage,
        pw: Float,
        ph: Float
    ): Pair<List<RectF>, List<Pair<RectF, Int>>> {
        val strokes = mutableListOf<RectF>()
        val highlights = mutableListOf<Pair<RectF, Int>>()
        runCatching {
            val parser = PDFStreamParser(page)
            parser.parse()
            val operands = ArrayList<Any>()
            val stack = ArrayDeque<Pair<Matrix, Int?>>()
            var ctm = Matrix()
            var fillColor: Int? = null
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var hasPath = false

            fun numAt(i: Int): Float = (operands.getOrNull(i) as? COSNumber)?.floatValue() ?: 0f
            fun addPt(px: Float, py: Float) {
                val pt = ctm.transformPoint(px, py)
                val nx = (pt.x / pw).coerceIn(0f, 1f)
                val ny = (1f - pt.y / ph).coerceIn(0f, 1f)
                if (nx < minX) minX = nx
                if (nx > maxX) maxX = nx
                if (ny < minY) minY = ny
                if (ny > maxY) maxY = ny
                hasPath = true
            }
            fun reset() {
                hasPath = false
                minX = Float.MAX_VALUE; minY = Float.MAX_VALUE
                maxX = -Float.MAX_VALUE; maxY = -Float.MAX_VALUE
            }

            for (tok in parser.tokens) {
                if (tok is Operator) {
                    when (tok.name) {
                        "q" -> stack.addLast(ctm.clone() to fillColor)
                        "Q" -> stack.removeLastOrNull()?.let { ctm = it.first; fillColor = it.second }
                        "cm" -> if (operands.size >= 6) {
                            ctm.concatenate(Matrix(numAt(0), numAt(1), numAt(2), numAt(3), numAt(4), numAt(5)))
                        }
                        "rg", "sc", "scn" -> {
                            val nums = operands.filterIsInstance<COSNumber>()
                            if (nums.size >= 3) {
                                fillColor = Color.rgb(
                                    (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                    (nums[1].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                    (nums[2].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                )
                            } else if (nums.size == 1) {
                                val g = (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                fillColor = Color.rgb(g, g, g)
                            }
                        }
                        "g" -> if (operands.isNotEmpty()) {
                            val g = (numAt(0).coerceIn(0f, 1f) * 255).toInt()
                            fillColor = Color.rgb(g, g, g)
                        }
                        "k" -> if (operands.size >= 4) {
                            val c = numAt(0).coerceIn(0f, 1f); val m = numAt(1).coerceIn(0f, 1f)
                            val y = numAt(2).coerceIn(0f, 1f); val k = numAt(3).coerceIn(0f, 1f)
                            fillColor = Color.rgb(
                                ((1f - c) * (1f - k) * 255).toInt(),
                                ((1f - m) * (1f - k) * 255).toInt(),
                                ((1f - y) * (1f - k) * 255).toInt()
                            )
                        }
                        "m", "l" -> if (operands.size >= 2) addPt(numAt(0), numAt(1))
                        "re" -> if (operands.size >= 4) {
                            val x = numAt(0); val y = numAt(1); val w = numAt(2); val h = numAt(3)
                            addPt(x, y); addPt(x + w, y + h)
                        }
                        "f", "F", "f*", "S", "s", "B", "b", "B*", "b*" -> {
                            if (hasPath) {
                                val w = maxX - minX
                                val h = maxY - minY
                                if (h < 0.008f && w >= 0.012f) {
                                    strokes.add(RectF(minX, minY, maxX, maxY))
                                } else if (tok.name != "S" && tok.name != "s" &&
                                    h in 0.008f..0.055f && w in 0.012f..0.85f
                                ) {
                                    val fc = fillColor
                                    if (fc != null && fc != 0xFFFFFFFF.toInt()) {
                                        val r = Color.red(fc); val g = Color.green(fc); val b = Color.blue(fc)
                                        val chroma = maxOf(r, g, b) - minOf(r, g, b)
                                        if (chroma >= 24) {
                                            highlights.add(RectF(minX, minY, maxX, maxY) to fc)
                                        }
                                    }
                                }
                            }
                            reset()
                        }
                        "n", "W", "W*" -> reset()
                    }
                    operands.clear()
                } else {
                    operands.add(tok)
                }
            }
        }
        return strokes to highlights
    }

    suspend fun searchText(file: File, query: String): List<PdfSearchMatch> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            PDDocument.load(file).use { doc ->
                val matches = mutableListOf<PdfSearchMatch>()
                val lowerQuery = query.lowercase()
                for (i in 0 until doc.numberOfPages) {
                    val stripper = PDFTextStripper().apply {
                        startPage = i + 1
                        endPage = i + 1
                    }
                    val text = stripper.getText(doc)
                    val lowerText = text.lowercase()
                    val firstIdx = lowerText.indexOf(lowerQuery)
                    if (firstIdx >= 0) {
                        var count = 0
                        var idx = firstIdx
                        while (idx >= 0) {
                            count++
                            idx = lowerText.indexOf(lowerQuery, idx + lowerQuery.length)
                        }
                        val start = (firstIdx - 35).coerceAtLeast(0)
                        val end = (firstIdx + query.length + 55).coerceAtMost(text.length)
                        val snippet = text.substring(start, end).replace('\n', ' ').trim()
                        matches.add(PdfSearchMatch(i, "...$snippet...", count))
                    }
                }
                matches
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveOverlaysToPdf(
        sourceFile: File,
        overlays: List<PdfOverlay>,
        outputFile: File = sourceFile
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val tempOut = File(context.cacheDir, "tmp_save_${System.currentTimeMillis()}.pdf")
            PDDocument.load(sourceFile).use { doc ->
                val grouped = overlays.groupBy { it.pageIndex }
                for ((pageIdx, pageOverlays) in grouped) {
                    if (pageIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pageIdx)
                    val mediaBox = page.mediaBox
                    val pw = mediaBox.width
                    val ph = mediaBox.height

                    val nativeDeletes = pageOverlays.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
                    if (nativeDeletes.isNotEmpty()) {
                        annotationKit.removeAnnotationsInDoc(doc, pageIdx, nativeDeletes)
                    }
                    val rectsToStrip = pageOverlays
                        .filterIsInstance<PdfOverlay.ReplaceTextBlock>()
                        .map { it.originalRect }
                    if (rectsToStrip.isNotEmpty()) {
                        val wasInvisibleOcrOnly = stripTextInRects(doc, page, rectsToStrip)
                        if (wasInvisibleOcrOnly) {
                            val strippedVec = stripGraphicsInRects(doc, page, rectsToStrip, containMode = true)
                            if (strippedVec == 0 && hasLargeScanImage(page)) {
                                PDPageContentStream(
                                    doc,
                                    page,
                                    PDPageContentStream.AppendMode.APPEND,
                                    true,
                                    true
                                ).use { maskCs ->
                                    setNonStrokingColor(maskCs, 0xFFFFFFFF.toInt())
                                    rectsToStrip.forEach { tr ->
                                        val tx = (tr.left * pw).coerceAtLeast(0f)
                                        val ty = ((1f - tr.bottom) * ph).coerceAtLeast(0f)
                                        val tw = (tr.width() * pw).coerceAtLeast(4f)
                                        val th = (tr.height() * ph).coerceAtLeast(4f)
                                        maskCs.addRect(tx, ty, tw, th)
                                        maskCs.fill()
                                    }
                                }
                            }
                        }
                    }
                    val graphicRectsToStrip = pageOverlays
                        .filterIsInstance<PdfOverlay.MoveGraphicObject>()
                        .filter { !it.isDuplicate && (it.isDeleted || it.targetRect != it.originalRect) }
                        .map { it.originalRect }
                    if (graphicRectsToStrip.isNotEmpty()) {
                        val strippedCount = stripGraphicsInRects(doc, page, graphicRectsToStrip)
                        if (strippedCount == 0 && hasLargeScanImage(page)) {
                            PDPageContentStream(
                                doc,
                                page,
                                PDPageContentStream.AppendMode.APPEND,
                                true,
                                true
                            ).use { maskCs ->
                                setNonStrokingColor(maskCs, 0xFFFFFFFF.toInt())
                                graphicRectsToStrip.forEach { gr ->
                                    val gx = (gr.left * pw).coerceAtLeast(0f)
                                    val gy = ((1f - gr.bottom) * ph).coerceAtLeast(0f)
                                    val gw = (gr.width() * pw).coerceAtLeast(4f)
                                    val gh = (gr.height() * ph).coerceAtLeast(4f)
                                    maskCs.addRect(gx, gy, gw, gh)
                                    maskCs.fill()
                                }
                            }
                        }
                    }

                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        for (overlay in pageOverlays) {
                            when (overlay) {
                                is PdfOverlay.InkStroke, is PdfOverlay.BoxAnnotation -> Unit

                                is PdfOverlay.TextOverlay -> {
                                    val gs = PDExtendedGraphicsState().apply {
                                        nonStrokingAlphaConstant = 1f
                                    }
                                    cs.setGraphicsStateParameters(gs)
                                    cs.beginText()
                                    cs.setFont(PDType1Font.HELVETICA, overlay.fontSizeSp)
                                    setNonStrokingColor(cs, overlay.colorArgb)
                                    cs.newLineAtOffset(overlay.xNorm * pw, (1f - overlay.yNorm) * ph)
                                    cs.showText(sanitizePdfText(overlay.text))
                                    cs.endText()
                                }

                                is PdfOverlay.ImageOverlay -> {
                                    val bmp = BitmapFactory.decodeFile(overlay.imagePath) ?: continue
                                    val pdImage = LosslessFactory.createFromImage(doc, bmp)
                                    val left = overlay.rect.left * pw
                                    val bottom = (1f - overlay.rect.bottom) * ph
                                    val w = (overlay.rect.width() * pw).coerceAtLeast(24f)
                                    val h = (overlay.rect.height() * ph).coerceAtLeast(24f)
                                    cs.drawImage(pdImage, left, bottom, w, h)
                                    bmp.recycle()
                                }

                                is PdfOverlay.StampOverlay -> {
                                    val left = overlay.rect.left * pw
                                    val bottom = (1f - overlay.rect.bottom) * ph
                                    val w = (overlay.rect.width() * pw).coerceAtLeast(80f)
                                    val h = (overlay.rect.height() * ph).coerceAtLeast(28f)
                                    val colorInt = overlay.stamp.colorHex.toInt()
                                    setStrokingColor(cs, colorInt)
                                    cs.setLineWidth(2.5f)
                                    cs.addRect(left, bottom, w, h)
                                    cs.stroke()

                                    cs.beginText()
                                    cs.setFont(PDType1Font.HELVETICA_BOLD, 13f)
                                    setNonStrokingColor(cs, colorInt)
                                    cs.setTextMatrix(Matrix.getTranslateInstance(left + 8f, bottom + h / 2f - 4f))
                                    cs.showText(overlay.stamp.label)
                                    cs.endText()
                                }

                                is PdfOverlay.ReplaceTextBlock -> {
                                    // Old text operators inside originalRect were stripped by stripTextInRects;
                                    // render the new text transparently on top with no background fill box.
                                    val parasToRender = if (overlay.paragraphs.isNotEmpty()) {
                                        overlay.paragraphs
                                    } else if (overlay.newText.isNotBlank()) {
                                        listOf(
                                            StyledParagraph(
                                                text = overlay.newText,
                                                style = ParagraphStyle(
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

                                    if (parasToRender.isNotEmpty()) {
                                        val tgtLeft = (overlay.targetRect.left * pw).coerceAtLeast(0f)
                                        val tgtTop = ((1f - overlay.targetRect.top) * ph).coerceAtMost(ph)
                                        val tgtBot = ((1f - overlay.targetRect.bottom) * ph).coerceAtLeast(0f)
                                        val tgtW = (overlay.targetRect.width() * pw).coerceAtLeast(20f)
                                        val tgtH = (tgtTop - tgtBot).coerceAtLeast(12f)
                                        val boxFirstSt = parasToRender.first().style
                                        if (boxFirstSt.shadingColorArgb != 0) {
                                            setNonStrokingColor(cs, boxFirstSt.shadingColorArgb)
                                            cs.addRect(tgtLeft, tgtBot, tgtW, tgtH)
                                            cs.fill()
                                        }
                                        val effectiveBorder = when {
                                            boxFirstSt.borderStyle != "NONE" -> boxFirstSt.borderStyle
                                            boxFirstSt.hasBorder -> "BOX"
                                            else -> "NONE"
                                        }
                                        if (effectiveBorder != "NONE") {
                                            setStrokingColor(cs, boxFirstSt.colorArgb)
                                            cs.setLineWidth(if (effectiveBorder == "THICK") 2.5f else 1f)
                                            when (effectiveBorder) {
                                                "BOTTOM" -> {
                                                    cs.moveTo(tgtLeft, tgtBot)
                                                    cs.lineTo(tgtLeft + tgtW, tgtBot)
                                                }
                                                "TOP" -> {
                                                    cs.moveTo(tgtLeft, tgtTop)
                                                    cs.lineTo(tgtLeft + tgtW, tgtTop)
                                                }
                                                "LEFT" -> {
                                                    cs.moveTo(tgtLeft, tgtBot)
                                                    cs.lineTo(tgtLeft, tgtTop)
                                                }
                                                "RIGHT" -> {
                                                    cs.moveTo(tgtLeft + tgtW, tgtBot)
                                                    cs.lineTo(tgtLeft + tgtW, tgtTop)
                                                }
                                                else -> cs.addRect(tgtLeft, tgtBot, tgtW, tgtH)
                                            }
                                            cs.stroke()
                                        }
                                        var cursorY = tgtTop - 2f

                                        for ((pIdx, para) in parasToRender.withIndex()) {
                                            val st = para.style
                                            val font = resolvePdfFont(doc, st.fontName, st.isBold, st.isItalic)
                                            val basePt = st.fontSizePt.coerceIn(4f, 144f)
                                            val fontSize = if (st.isSuperscript || st.isSubscript) basePt * 0.58f else basePt
                                            val yShift = when {
                                                st.isSuperscript -> basePt * 0.35f
                                                st.isSubscript -> -basePt * 0.20f
                                                else -> 0f
                                            }
                                            val effMult = if (st.lineSpacing > 0f) st.lineSpacing.coerceIn(0.5f, 3.0f) else 1.0f
                                            val leading = basePt * effMult
                                            val indent = st.indentPt.coerceAtLeast(0f)
                                            val availPdfW = (tgtW - 4f - indent).coerceAtLeast(20f)
                                            val runs = para.effectiveRuns()
                                            if (runs.size <= 1) {
                                            val wrappedLines = wrapTextToWidth(
                                                para.text,
                                                font,
                                                fontSize,
                                                availPdfW
                                            )
                                            cs.setHorizontalScaling(st.horizontalScalePct.coerceIn(50f, 200f))
                                            cs.setCharacterSpacing(st.charSpacing.coerceIn(-5f, 20f))
                                            for ((lineIdx, line) in wrappedLines.withIndex()) {
                                                cursorY -= basePt
                                                val clean = sanitizePdfText(line)
                                                val lineW = runCatching {
                                                    font.getStringWidth(clean) / 1000f * fontSize * (st.horizontalScalePct / 100f)
                                                }.getOrDefault(0f)
                                                val isNotLast = lineIdx < wrappedLines.lastIndex || pIdx < parasToRender.lastIndex
                                                val spaces = clean.count { it == ' ' }
                                                val wordSpace = if (st.alignment == PdfTextAlign.JUSTIFY &&
                                                    isNotLast && spaces > 0 && lineW > availPdfW * 0.45f && lineW < availPdfW * 0.98f
                                                ) {
                                                    ((availPdfW - lineW) / spaces).coerceIn(0f, 30f)
                                                } else 0f
                                                val xPos = when (st.alignment) {
                                                    PdfTextAlign.LEFT, PdfTextAlign.JUSTIFY -> tgtLeft + 2f + indent
                                                    PdfTextAlign.CENTER -> tgtLeft + indent + ((tgtW - indent - lineW) / 2f).coerceAtLeast(0f)
                                                    PdfTextAlign.RIGHT -> tgtLeft + (tgtW - lineW - 2f).coerceAtLeast(0f)
                                                }
                                                val drawnW = if (wordSpace > 0f) availPdfW else lineW
                                                if (st.highlightColorArgb != 0 && clean.isNotBlank()) {
                                                    setNonStrokingColor(cs, st.highlightColorArgb)
                                                    cs.addRect(xPos, cursorY + yShift - fontSize * 0.2f, drawnW, fontSize * 1.1f)
                                                    cs.fill()
                                                }
                                                cs.beginText()
                                                cs.setFont(font, fontSize)
                                                if (wordSpace > 0f) cs.setWordSpacing(wordSpace)
                                                setNonStrokingColor(cs, st.colorArgb)
                                                cs.newLineAtOffset(xPos, cursorY + yShift)
                                                cs.showText(clean)
                                                if (wordSpace > 0f) cs.setWordSpacing(0f)
                                                cs.endText()

                                                if (st.isUnderline && clean.isNotBlank()) {
                                                    setStrokingColor(cs, st.colorArgb)
                                                    cs.setLineWidth((fontSize * 0.06f).coerceAtLeast(0.8f))
                                                    cs.moveTo(xPos, cursorY + yShift - 1.5f)
                                                    cs.lineTo(xPos + drawnW, cursorY + yShift - 1.5f)
                                                    cs.stroke()
                                                }
                                                if (st.isStrikethrough && clean.isNotBlank()) {
                                                    setStrokingColor(cs, st.colorArgb)
                                                    cs.setLineWidth((fontSize * 0.06f).coerceAtLeast(0.8f))
                                                    val strikeY = cursorY + yShift + fontSize * 0.3f
                                                    cs.moveTo(xPos, strikeY)
                                                    cs.lineTo(xPos + drawnW, strikeY)
                                                    cs.stroke()
                                                }
                                                cursorY -= (leading - basePt)
                                            }
                                            } else {
                                                // Multi-run rich paragraph rendering
                                                data class MeasuredPiece(val text: String, val style: ParagraphStyle, val font: PDFont, val size: Float, val w: Float)
                                                val visualLines = mutableListOf<MutableList<MeasuredPiece>>()
                                                var curLine = mutableListOf<MeasuredPiece>()
                                                var curW = 0f
                                                for (r in runs) {
                                                    val rSt = r.style
                                                    val rFont = resolvePdfFont(doc, rSt.fontName, rSt.isBold, rSt.isItalic)
                                                    val rBase = rSt.fontSizePt.coerceIn(4f, 144f)
                                                    val rSize = if (rSt.isSuperscript || rSt.isSubscript) rBase * 0.58f else rBase
                                                    val tokens = Regex("\\S+|\\s+").findAll(r.text).map { it.value }.toList()
                                                    for (tok in tokens) {
                                                        val cleanTok = sanitizePdfText(tok)
                                                        if (cleanTok.isEmpty()) continue
                                                        val tokW = runCatching {
                                                            rFont.getStringWidth(cleanTok) / 1000f * rSize * (rSt.horizontalScalePct / 100f)
                                                        }.getOrDefault(0f)
                                                        if (curLine.isNotEmpty() && cleanTok.isNotBlank() && curW + tokW > availPdfW) {
                                                            visualLines.add(curLine)
                                                            curLine = mutableListOf()
                                                            curW = 0f
                                                        }
                                                        curLine.add(MeasuredPiece(cleanTok, rSt, rFont, rSize, tokW))
                                                        curW += tokW
                                                    }
                                                }
                                                if (curLine.isNotEmpty() || visualLines.isEmpty()) visualLines.add(curLine)
                                                for (vLine in visualLines) {
                                                    cursorY -= basePt
                                                    val totalLineW = vLine.sumOf { it.w.toDouble() }.toFloat()
                                                    var drawX = when (st.alignment) {
                                                        PdfTextAlign.LEFT, PdfTextAlign.JUSTIFY -> tgtLeft + 2f + indent
                                                        PdfTextAlign.CENTER -> tgtLeft + indent + ((tgtW - indent - totalLineW) / 2f).coerceAtLeast(0f)
                                                        PdfTextAlign.RIGHT -> tgtLeft + (tgtW - totalLineW - 2f).coerceAtLeast(0f)
                                                    }
                                                    for (piece in vLine) {
                                                        val pSt = piece.style
                                                        val pBase = pSt.fontSizePt.coerceIn(4f, 144f)
                                                        val pYShift = when {
                                                            pSt.isSuperscript -> pBase * 0.35f
                                                            pSt.isSubscript -> -pBase * 0.20f
                                                            else -> 0f
                                                        }
                                                        if (pSt.highlightColorArgb != 0 && piece.text.isNotBlank()) {
                                                            setNonStrokingColor(cs, pSt.highlightColorArgb)
                                                            cs.addRect(drawX, cursorY + pYShift - piece.size * 0.2f, piece.w, piece.size * 1.1f)
                                                            cs.fill()
                                                        }
                                                        cs.beginText()
                                                        cs.setFont(piece.font, piece.size)
                                                        setNonStrokingColor(cs, pSt.colorArgb)
                                                        cs.newLineAtOffset(drawX, cursorY + pYShift)
                                                        cs.showText(piece.text)
                                                        cs.endText()
                                                        if (pSt.isUnderline && piece.text.isNotBlank()) {
                                                            setStrokingColor(cs, pSt.colorArgb)
                                                            cs.setLineWidth((piece.size * 0.06f).coerceAtLeast(0.8f))
                                                            cs.moveTo(drawX, cursorY + pYShift - 1.5f)
                                                            cs.lineTo(drawX + piece.w, cursorY + pYShift - 1.5f)
                                                            cs.stroke()
                                                        }
                                                        if (pSt.isStrikethrough && piece.text.isNotBlank()) {
                                                            setStrokingColor(cs, pSt.colorArgb)
                                                            cs.setLineWidth((piece.size * 0.06f).coerceAtLeast(0.8f))
                                                            val strikeY = cursorY + pYShift + piece.size * 0.3f
                                                            cs.moveTo(drawX, strikeY)
                                                            cs.lineTo(drawX + piece.w, strikeY)
                                                            cs.stroke()
                                                        }
                                                        drawX += piece.w
                                                    }
                                                    cursorY -= (leading - basePt)
                                                }
                                            }
                                            cursorY -= st.paragraphSpacingPt.coerceIn(0f, 72f)
                                        }
                                        cs.setHorizontalScaling(100f)
                                        cs.setCharacterSpacing(0f)
                                    }
                                }

                                is PdfOverlay.MoveGraphicObject -> {
                                    if (!overlay.isDeleted) {
                                        val left = overlay.targetRect.left * pw
                                        val bottom = (1f - overlay.targetRect.bottom) * ph
                                        val w = (overlay.targetRect.width() * pw).coerceAtLeast(4f)
                                        val h = (overlay.targetRect.height() * ph).coerceAtLeast(4f)
                                        val snapFile = overlay.snapshotPath?.let { File(it) }
                                        if (snapFile != null && snapFile.exists()) {
                                            val img = PDImageXObject.createFromFile(snapFile.absolutePath, doc)
                                            if (overlay.isBehindText) {
                                                val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.35f }
                                                cs.saveGraphicsState()
                                                cs.setGraphicsStateParameters(gs)
                                                cs.drawImage(img, left, bottom, w, h)
                                                cs.restoreGraphicsState()
                                            } else {
                                                cs.drawImage(img, left, bottom, w, h)
                                            }
                                        } else {
                                            if (overlay.fillColorArgb != null) {
                                                if (overlay.isBehindText) {
                                                    val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.30f }
                                                    cs.saveGraphicsState()
                                                    cs.setGraphicsStateParameters(gs)
                                                    setNonStrokingColor(cs, overlay.fillColorArgb)
                                                    cs.addRect(left, bottom, w, h)
                                                    cs.fill()
                                                    cs.restoreGraphicsState()
                                                } else {
                                                    setNonStrokingColor(cs, overlay.fillColorArgb)
                                                    cs.addRect(left, bottom, w, h)
                                                    cs.fill()
                                                }
                                            }
                                            if (overlay.strokeColorArgb != null) {
                                                setStrokingColor(cs, overlay.strokeColorArgb)
                                                cs.setLineWidth(1.5f)
                                                cs.addRect(left, bottom, w, h)
                                                cs.stroke()
                                            }
                                        }
                                    }
                                }
                                is PdfOverlay.WatermarkOverlay,
                                is PdfOverlay.LinkOverlay,
                                is PdfOverlay.DeleteNativeAnnotation -> Unit
                            }
                        }
                    }
                }
                    for ((pageIdx, pageOverlays) in grouped) {
                        if (pageIdx !in 0 until doc.numberOfPages) continue
                        val targetPage = doc.getPage(pageIdx)
                        for (overlay in pageOverlays) {
                            if (overlay is PdfOverlay.InkStroke || overlay is PdfOverlay.BoxAnnotation) {
                                annotationKit.applyAnnotationOverlay(doc, targetPage, overlay)
                            }
                        }
                    }
                val sec = SecurityEngine()
                overlays.filterIsInstance<PdfOverlay.WatermarkOverlay>().forEach { wmOv ->
                    if (wmOv.isDeleted) {
                        sec.removeWatermarkInDoc(doc, wmOv.config.targetPages)
                    } else {
                        sec.removeWatermarkInDoc(doc, wmOv.config.targetPages)
                        sec.applyWatermarkInDoc(doc, wmOv.config, context)
                    }
                }
                overlays.filterIsInstance<PdfOverlay.LinkOverlay>().forEach { lnkOv ->
                    if (lnkOv.isDeleted) {
                        removeLinkInDoc(doc, lnkOv.link, lnkOv.originalRect)
                    } else {
                        applyLinkInDoc(doc, lnkOv.link, lnkOv.originalRect)
                    }
                }
                val allDeletes = overlays.filterIsInstance<PdfOverlay.DeleteNativeAnnotation>()
                val deletedIds = allDeletes.map { it.annotationId }.filter { it.isNotBlank() }.toSet()
                val activeOverlayIds = overlays.filterNot { it is PdfOverlay.DeleteNativeAnnotation }.map { it.id }.toSet()
                for (p in 0 until doc.numberOfPages) {
                    val pg = doc.getPage(p)
                    val pageDeletes = allDeletes.filter { it.pageIndex == p }
                    val pw = pg.mediaBox.width.coerceAtLeast(1f)
                    val ph = pg.mediaBox.height.coerceAtLeast(1f)
                    pg.annotations = pg.annotations.filterNot { ann ->
                        val n = ann.annotationName.orEmpty()
                        val sub = ann.subtype.orEmpty()
                        val isTargetSubtype = sub in listOf("Highlight", "Underline", "StrikeOut", "Squiggly", "Ink", "Square", "Circle", "Line", "Text")
                        val matchesById = isTargetSubtype && ((n.isNotBlank() && n in deletedIds) || (n.isNotBlank() && n !in activeOverlayIds))
                        val matchesLegacyRect = if (isTargetSubtype && pageDeletes.isNotEmpty()) {
                            val b = ann.rectangle
                            val annRect = if (b != null) {
                                RectF(
                                    (b.lowerLeftX / pw).coerceIn(0f, 1f),
                                    (1f - b.upperRightY / ph).coerceIn(0f, 1f),
                                    (b.upperRightX / pw).coerceIn(0f, 1f),
                                    (1f - b.lowerLeftY / ph).coerceIn(0f, 1f)
                                )
                            } else null
                            annRect != null && pageDeletes.any { d ->
                                val kindOk = when (d.kind) {
                                    PdfAnnotationKind.MARKUP -> sub.equals("Highlight", true) || sub.equals("Underline", true) || sub.equals("StrikeOut", true) || sub.equals("Squiggly", true)
                                    PdfAnnotationKind.INK -> sub.equals("Ink", true) || sub.equals("Line", true) || sub.equals("Square", true) || sub.equals("Circle", true)
                                    PdfAnnotationKind.NOTE -> sub.equals("Text", true)
                                }
                                val pad = RectF(
                                    (d.rect.left - 0.03f).coerceAtLeast(0f),
                                    (d.rect.top - 0.03f).coerceAtLeast(0f),
                                    (d.rect.right + 0.03f).coerceAtMost(1f),
                                    (d.rect.bottom + 0.03f).coerceAtMost(1f)
                                )
                                kindOk && (RectF.intersects(annRect, pad) || pad.contains(annRect.centerX(), annRect.centerY()))
                            }
                        } else false
                        matchesById || matchesLegacyRect
                    }.toMutableList()
                }
                updateSavedTableMetadata(doc, overlays)
                updateSavedDrawingMetadata(doc, overlays)
                updateSavedMarkupMetadata(doc, overlays)
                updateSavedNotesMetadata(doc, overlays)
                doc.save(tempOut)
            }
            tempOut.copyTo(outputFile, overwrite = true)
            tempOut.delete()
            outputFile
        }
    }

    suspend fun getFormFields(file: File): List<AcroFormFieldInfo> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { doc ->
                val acroForm: PDAcroForm = doc.documentCatalog.acroForm ?: return@use emptyList()
                acroForm.fieldTree.map { field ->
                    when (field) {
                        is PDTextField -> AcroFormFieldInfo(
                            fullyQualifiedName = field.fullyQualifiedName,
                            fieldType = "Text",
                            value = field.value ?: ""
                        )
                        is PDCheckBox -> AcroFormFieldInfo(
                            fullyQualifiedName = field.fullyQualifiedName,
                            fieldType = "CheckBox",
                            value = field.value ?: "",
                            isChecked = field.isChecked
                        )
                        is PDComboBox -> AcroFormFieldInfo(
                            fullyQualifiedName = field.fullyQualifiedName,
                            fieldType = "Choice",
                            value = field.value.firstOrNull() ?: "",
                            options = field.options
                        )
                        is PDListBox -> AcroFormFieldInfo(
                            fullyQualifiedName = field.fullyQualifiedName,
                            fieldType = "Choice",
                            value = field.value.firstOrNull() ?: "",
                            options = field.options
                        )
                        else -> AcroFormFieldInfo(
                            fullyQualifiedName = field.fullyQualifiedName,
                            fieldType = "Other",
                            value = field.valueAsString ?: ""
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveFormFields(file: File, updates: Map<String, String>): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempOut = File(context.cacheDir, "tmp_form_${System.currentTimeMillis()}.pdf")
                PDDocument.load(file).use { doc ->
                    val acroForm = doc.documentCatalog.acroForm ?: error("No form fields found")
                    for ((name, newValue) in updates) {
                        val field = acroForm.getField(name) ?: continue
                        when (field) {
                            is PDCheckBox -> if (newValue.toBoolean()) field.check() else field.unCheck()
                            is PDTextField -> field.value = newValue
                            is PDComboBox -> field.setValue(newValue)
                            is PDListBox -> field.setValue(newValue)
                        }
                    }
                    doc.save(tempOut)
                }
                tempOut.copyTo(file, overwrite = true)
                tempOut.delete()
                file
            }
        }

    suspend fun reorganizePages(
        sourceFile: File,
        pageOrder: List<Int>,
        rotations: Map<Int, Int>,
        outputFile: File = sourceFile
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val tempOut = File(context.cacheDir, "tmp_org_${System.currentTimeMillis()}.pdf")
            PDDocument.load(sourceFile).use { src ->
                PDDocument().use { dest ->
                    for (origIndex in pageOrder) {
                        if (origIndex !in 0 until src.numberOfPages) continue
                        val imported = dest.importPage(src.getPage(origIndex))
                        val extraRot = rotations[origIndex] ?: 0
                        if (extraRot != 0) {
                            imported.rotation = (imported.rotation + extraRot) % 360
                        }
                    }
                    dest.save(tempOut)
                }
            }
            tempOut.copyTo(outputFile, overwrite = true)
            tempOut.delete()
            outputFile
        }
    }

    suspend fun insertBlankPage(file: File, afterPageIndex: Int): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempOut = File(context.cacheDir, "tmp_blank_${System.currentTimeMillis()}.pdf")
                PDDocument.load(file).use { doc ->
                    val blank = PDPage(PDRectangle.A4)
                    val targetIdx = (afterPageIndex + 1).coerceIn(0, doc.numberOfPages)
                    if (targetIdx >= doc.numberOfPages) {
                        doc.addPage(blank)
                    } else {
                        val anchor = doc.getPage(targetIdx)
                        doc.pages.insertBefore(blank, anchor)
                    }
                    doc.save(tempOut)
                }
                tempOut.copyTo(file, overwrite = true)
                tempOut.delete()
                file
            }
        }

    suspend fun mergePdfs(files: List<File>, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val merger = PDFMergerUtility()
                merger.destinationFileName = outputFile.absolutePath
                files.forEach { merger.addSource(it) }
                merger.mergeDocuments(null)
                outputFile
            }
        }

    suspend fun splitPdf(
        sourceFile: File,
        startPage1Based: Int,
        endPage1Based: Int,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { src ->
                val start = (startPage1Based - 1).coerceIn(0, src.numberOfPages - 1)
                val end = (endPage1Based - 1).coerceIn(start, src.numberOfPages - 1)
                PDDocument().use { dest ->
                    for (i in start..end) {
                        dest.importPage(src.getPage(i))
                    }
                    dest.save(outputFile)
                }
            }
            outputFile
        }
    }

    private fun setStrokingColor(cs: PDPageContentStream, argb: Int) {
        cs.setStrokingColor(Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    private fun setNonStrokingColor(cs: PDPageContentStream, argb: Int) {
        cs.setNonStrokingColor(Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    private fun renderPageSync(file: File, pageIndex: Int, targetWidthPx: Int): Bitmap? {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@runCatching null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val height = (page.height * ratio).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidthPx, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    private fun sampleInkColor(
        bmp: Bitmap,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ): Int? {
        val x0 = (leftNorm * bmp.width).toInt().coerceIn(0, bmp.width - 1)
        val x1 = (rightNorm * bmp.width).toInt().coerceIn(x0, bmp.width - 1)
        val y0 = (topNorm * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        val y1 = (bottomNorm * bmp.height).toInt().coerceIn(y0, bmp.height - 1)
        val stepX = ((x1 - x0) / 36).coerceAtLeast(1)
        val stepY = ((y1 - y0) / 10).coerceAtLeast(1)

        var bestSatColor: Int? = null
        var bestSatScore = 0
        var darkSumR = 0
        var darkSumG = 0
        var darkSumB = 0
        var darkCount = 0

        var y = y0
        while (y <= y1) {
            var x = x0
            while (x <= x1) {
                val px = bmp.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val sat = maxC - minC
                // Ignore near-white / light-gray background
                if (!(r > 220 && g > 220 && b > 220)) {
                    if (sat > 35 && sat > bestSatScore) {
                        bestSatScore = sat
                        bestSatColor = Color.rgb(r, g, b)
                    }
                    if (maxC < 190) {
                        darkSumR += r
                        darkSumG += g
                        darkSumB += b
                        darkCount++
                    }
                }
                x += stepX
            }
            y += stepY
        }
        if (bestSatColor != null) return bestSatColor
        if (darkCount > 0) {
            return Color.rgb(darkSumR / darkCount, darkSumG / darkCount, darkSumB / darkCount)
        }
        return null
    }

    private fun sampleBackgroundColor(
        bmp: Bitmap,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ): Int {
        val x0 = (leftNorm * bmp.width).toInt().coerceIn(0, bmp.width - 1)
        val x1 = (rightNorm * bmp.width).toInt().coerceIn(x0, bmp.width - 1)
        val y0 = (topNorm * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        val y1 = (bottomNorm * bmp.height).toInt().coerceIn(y0, bmp.height - 1)
        val stepX = ((x1 - x0) / 16).coerceAtLeast(1)

        // Sample top & bottom edge pixels of the box to find the exact most frequent background color
        val counts = HashMap<Int, Int>()
        for (y in listOf(y0, y1)) {
            var x = x0
            while (x <= x1) {
                val px = bmp.getPixel(x, y)
                val key = Color.rgb(Color.red(px), Color.green(px), Color.blue(px))
                counts[key] = (counts[key] ?: 0) + 1
                x += stepX
            }
        }
        return counts.maxByOrNull { it.value }?.key ?: Color.WHITE
    }

    private fun sanitizePdfText(input: String): String {
        return input.replace(Regex("[^\\x20-\\x7E]"), " ")
    }

    private fun resolvePdfFont(
        doc: PDDocument,
        fontName: String,
        isBold: Boolean,
        isItalic: Boolean
    ): PDFont {
        FontCatalog.findBundledAssetFont(fontName, isBold)?.let { assetPath ->
            if (!isItalic) {
                runCatching {
                    context.assets.open(assetPath).use { stream ->
                        return PDType0Font.load(doc, stream)
                    }
                }
            }
        }
        FontCatalog.findSystemFontFile(fontName)?.let { ttf ->
            if (!isBold && !isItalic) {
                runCatching { return PDType0Font.load(doc, ttf) }
            }
        }
        val lower = fontName.lowercase()
        return when {
            lower.contains("times") || lower.contains("georgia") || lower.contains("garamond") ||
                lower.contains("palatino") || lower.contains("cambria") || lower.contains("serif") -> when {
                isBold && isItalic -> PDType1Font.TIMES_BOLD_ITALIC
                isBold -> PDType1Font.TIMES_BOLD
                isItalic -> PDType1Font.TIMES_ITALIC
                else -> PDType1Font.TIMES_ROMAN
            }
            lower.contains("courier") || lower.contains("consolas") || lower.contains("mono") ||
                lower.contains("fira") -> when {
                isBold && isItalic -> PDType1Font.COURIER_BOLD_OBLIQUE
                isBold -> PDType1Font.COURIER_BOLD
                isItalic -> PDType1Font.COURIER_OBLIQUE
                else -> PDType1Font.COURIER
            }
            else -> when {
                isBold && isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                isBold -> PDType1Font.HELVETICA_BOLD
                isItalic -> PDType1Font.HELVETICA_OBLIQUE
                else -> PDType1Font.HELVETICA
            }
        }
    }

    private fun wrapTextToWidth(
        text: String,
        font: PDFont,
        fontSize: Float,
        maxWidth: Float
    ): List<String> {
        val result = mutableListOf<String>()
        for (paragraph in text.lines()) {
            if (paragraph.isBlank()) {
                result.add("")
                continue
            }
            val words = paragraph.split(" ")
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                val w = runCatching {
                    font.getStringWidth(sanitizePdfText(candidate)) / 1000f * fontSize
                }.getOrDefault(candidate.length * fontSize * 0.5f)
                if (w > maxWidth && current.isNotEmpty()) {
                    result.add(current.toString())
                    current = StringBuilder(word)
                } else {
                    current = StringBuilder(candidate)
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result
    }

    private fun drawEllipse(cs: PDPageContentStream, x: Float, y: Float, w: Float, h: Float) {
        val k = 0.5522848f
        val ox = (w / 2f) * k
        val oy = (h / 2f) * k
        val xe = x + w
        val ye = y + h
        val xm = x + w / 2f
        val ym = y + h / 2f
        cs.moveTo(x, ym)
        cs.curveTo(x, ym + oy, xm - ox, ye, xm, ye)
        cs.curveTo(xm + ox, ye, xe, ym + oy, xe, ym)
        cs.curveTo(xe, ym - oy, xm + ox, y, xm, y)
        cs.curveTo(xm - ox, y, x, ym - oy, x, ym)
    }

    suspend fun extractPageAnnotations(file: File, pageIndex: Int): List<PdfSavedAnnotation> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                annotationKit.extractPageAnnotations(doc, pageIndex)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun renderPageWithStrippedText(
        file: File,
        pageIndex: Int,
        rectsNorm: List<RectF>,
        targetWidthPx: Int = 1080,
        graphicRectsNorm: List<RectF> = emptyList(),
        stripWatermark: Boolean = false,
        deletedNativeAnnotations: List<PdfOverlay.DeleteNativeAnnotation> = emptyList()
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (rectsNorm.isEmpty() && graphicRectsNorm.isEmpty() && !stripWatermark && deletedNativeAnnotations.isEmpty()) {
            return@withContext renderPage(file, pageIndex, targetWidthPx)
        }
        val tempFile = File(context.cacheDir, "tmp_strip_${pageIndex}_${System.currentTimeMillis()}.pdf")
        try {
            var strippedGraphicCount = 0
            var scanPage = false
            var ocrMaskRects: List<RectF> = emptyList()
            var textRectsForMask: List<RectF> = emptyList()
            stripRenderMutex.withLock {
                PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    if (pageIndex !in 0 until doc.numberOfPages) return@withContext null
                    val page = doc.getPage(pageIndex)
                    if (stripWatermark) {
                        SecurityEngine().removeWatermarkInDoc(doc, setOf(pageIndex))
                    }
                    if (deletedNativeAnnotations.isNotEmpty()) {
                        annotationKit.removeAnnotationsInDoc(doc, pageIndex, deletedNativeAnnotations)
                    }
                    if (rectsNorm.isNotEmpty()) {
                        val wasInvisibleOcrOnly = stripTextInRects(doc, page, rectsNorm)
                        if (wasInvisibleOcrOnly) {
                            val strippedVec = stripGraphicsInRects(doc, page, rectsNorm, containMode = true)
                            if (strippedVec == 0 && hasLargeScanImage(page)) {
                                ocrMaskRects = rectsNorm
                            }
                        }
                    }
                    if (graphicRectsNorm.isNotEmpty()) {
                        strippedGraphicCount = stripGraphicsInRects(doc, page, graphicRectsNorm)
                        if (strippedGraphicCount == 0 && hasLargeScanImage(page)) {
                            scanPage = true
                            textRectsForMask = extractTextBlocksFromDoc(doc, file, pageIndex, sampleColors = false).map { it.rect }
                        }
                    }
                    doc.save(tempFile)
                }
            }
            val bmp = renderPageSync(tempFile, pageIndex, targetWidthPx)
            if (bmp != null && scanPage && graphicRectsNorm.isNotEmpty()) {
                eraseGraphicRegionsOnBitmap(bmp, graphicRectsNorm, textRectsForMask)
            }
            if (bmp != null && ocrMaskRects.isNotEmpty()) {
                eraseGraphicRegionsOnBitmap(bmp, ocrMaskRects, emptyList())
            }
            bmp
        } catch (_: Throwable) {
            renderPage(file, pageIndex, targetWidthPx)
        } finally {
            tempFile.delete()
        }
    }

    private fun stripGraphicsInRects(
        doc: PDDocument,
        page: PDPage,
        rectsNorm: List<RectF>,
        containMode: Boolean = false
    ): Int {
        if (rectsNorm.isEmpty()) return 0
        var removedCount = 0
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)

        fun matchesAnyRect(r: RectF): Boolean {
            return rectsNorm.any { t ->
                if (containMode) {
                    val tol = 0.006f
                    r.left >= t.left - tol &&
                        r.top >= t.top - tol &&
                        r.right <= t.right + tol &&
                        r.bottom <= t.bottom + tol &&
                        r.width() < 0.25f && r.height() < 0.15f
                } else {
                    val isThinTarget = t.width() < 0.015f || t.height() < 0.015f
                    if (isThinTarget) {
                        val isThinSeg = r.width() < 0.018f || r.height() < 0.018f
                        val tol = 0.012f
                        isThinSeg &&
                            r.left >= t.left - tol &&
                            r.top >= t.top - tol &&
                            r.right <= t.right + tol &&
                            r.bottom <= t.bottom + tol
                    } else {
                        val tol = 0.015f
                        kotlin.math.abs(r.left - t.left) <= tol &&
                            kotlin.math.abs(r.top - t.top) <= tol &&
                            kotlin.math.abs(r.right - t.right) <= tol &&
                            kotlin.math.abs(r.bottom - t.bottom) <= tol
                    }
                }
            }
        }

        val pathConstructOps = setOf("m", "l", "c", "v", "y", "h", "re")
        val pathPaintOps = setOf("f", "F", "f*", "S", "s", "B", "b", "B*", "b*")

        fun filterGraphicTokens(
            tokens: List<Any>,
            resources: PDResources?,
            initCtm: Matrix
        ): List<Any> {
            val outTokens = ArrayList<Any>(tokens.size)
            val operands = ArrayList<Any>()
            val pathBuffer = ArrayList<Any>()
            val ctmStack = ArrayDeque<Matrix>()
            var ctm = initCtm.clone()
            var hasPath = false
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE

            fun numAt(idx: Int): Float = (operands.getOrNull(idx) as? COSNumber)?.floatValue() ?: 0f

            fun addPt(px: Float, py: Float) {
                val pt = ctm.transformPoint(px, py)
                val nx = (pt.x / pw).coerceIn(0f, 1f)
                val ny = (1f - pt.y / ph).coerceIn(0f, 1f)
                if (nx < minX) minX = nx
                if (nx > maxX) maxX = nx
                if (ny < minY) minY = ny
                if (ny > maxY) maxY = ny
                hasPath = true
            }

            fun resetPath() {
                hasPath = false
                minX = Float.MAX_VALUE
                minY = Float.MAX_VALUE
                maxX = -Float.MAX_VALUE
                maxY = -Float.MAX_VALUE
                pathBuffer.clear()
            }

            for (token in tokens) {
                if (token is Operator) {
                    val op = token.name
                    when {
                        op == "q" -> {
                            ctmStack.addLast(ctm.clone())
                            outTokens.addAll(operands)
                            outTokens.add(token)
                        }
                        op == "Q" -> {
                            ctm = ctmStack.removeLastOrNull() ?: Matrix()
                            outTokens.addAll(operands)
                            outTokens.add(token)
                        }
                        op == "cm" && operands.size >= 6 -> {
                            val m = Matrix(numAt(0), numAt(1), numAt(2), numAt(3), numAt(4), numAt(5))
                            ctm.concatenate(m)
                            outTokens.addAll(operands)
                            outTokens.add(token)
                        }
                        op in pathConstructOps -> {
                            when (op) {
                                "m", "l" -> if (operands.size >= 2) addPt(numAt(0), numAt(1))
                                "c" -> if (operands.size >= 6) {
                                    addPt(numAt(0), numAt(1))
                                    addPt(numAt(2), numAt(3))
                                    addPt(numAt(4), numAt(5))
                                }
                                "v", "y" -> if (operands.size >= 4) {
                                    addPt(numAt(0), numAt(1))
                                    addPt(numAt(2), numAt(3))
                                }
                                "re" -> if (operands.size >= 4) {
                                    val x = numAt(0)
                                    val y = numAt(1)
                                    val w = numAt(2)
                                    val h = numAt(3)
                                    addPt(x, y)
                                    addPt(x + w, y + h)
                                }
                            }
                            pathBuffer.addAll(operands)
                            pathBuffer.add(token)
                        }
                        op in pathPaintOps -> {
                            val r = if (hasPath) RectF(minX, minY, maxX, maxY) else null
                            if (r == null || !matchesAnyRect(r)) {
                                outTokens.addAll(pathBuffer)
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            } else {
                                removedCount++
                            }
                            resetPath()
                        }
                        op == "n" || op == "W" || op == "W*" -> {
                            outTokens.addAll(pathBuffer)
                            outTokens.addAll(operands)
                            outTokens.add(token)
                            resetPath()
                        }
                        op == "Do" -> {
                            val xObjName = operands.lastOrNull() as? COSName
                            val xObj = if (xObjName != null) resources?.getXObject(xObjName) else null
                            var dropDo = false
                            if (xObj is PDFormXObject) {
                                runCatching {
                                    val fp = PDFStreamParser(xObj)
                                    fp.parse()
                                    val formCtm = ctm.clone()
                                    xObj.matrix?.let { formCtm.concatenate(it) }
                                    val filteredForm = filterGraphicTokens(fp.tokens, xObj.resources ?: resources, formCtm)
                                    xObj.cosObject.createOutputStream().use { fout ->
                                        ContentStreamWriter(fout).writeTokens(filteredForm)
                                    }
                                }
                            } else if (xObj is PDImageXObject) {
                                val p1 = ctm.transformPoint(0f, 0f)
                                val p2 = ctm.transformPoint(1f, 1f)
                                val r = RectF(
                                    (minOf(p1.x, p2.x) / pw).coerceIn(0f, 1f),
                                    (1f - maxOf(p1.y, p2.y) / ph).coerceIn(0f, 1f),
                                    (maxOf(p1.x, p2.x) / pw).coerceIn(0f, 1f),
                                    (1f - minOf(p1.y, p2.y) / ph).coerceIn(0f, 1f)
                                )
                                if (matchesAnyRect(r)) {
                                    dropDo = true
                                    removedCount++
                                }
                            }
                            if (!dropDo) {
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            }
                        }
                        else -> {
                            if (pathBuffer.isNotEmpty()) {
                                outTokens.addAll(pathBuffer)
                                pathBuffer.clear()
                            }
                            outTokens.addAll(operands)
                            outTokens.add(token)
                        }
                    }
                    operands.clear()
                } else {
                    operands.add(token)
                }
            }
            if (pathBuffer.isNotEmpty()) outTokens.addAll(pathBuffer)
            return outTokens
        }

        runCatching {
            val parser = PDFStreamParser(page)
            parser.parse()
            val filtered = filterGraphicTokens(parser.tokens, page.resources, Matrix())
            val newStream = PDStream(doc)
            newStream.createOutputStream().use { fout ->
                ContentStreamWriter(fout).writeTokens(filtered)
            }
            page.setContents(newStream)
        }
        return removedCount
    }

    private fun hasLargeScanImage(page: PDPage): Boolean {
        return runCatching {
            page.resources?.xObjectNames?.any { name ->
                val xo = page.resources.getXObject(name)
                xo is PDImageXObject && xo.width >= 300 && xo.height >= 300
            } == true
        }.getOrDefault(false)
    }

    private fun sampleLocalBorderColor(bmp: Bitmap, left: Int, top: Int, right: Int, bottom: Int): Int {
        val w = bmp.width
        val h = bmp.height
        val sx0 = (left - 3).coerceIn(0, w - 1)
        val sx1 = (right + 3).coerceIn(0, w - 1)
        val syTop = (top - 3).coerceIn(0, h - 1)
        val syBot = (bottom + 3).coerceIn(0, h - 1)
        val rs = ArrayList<Int>(36)
        val gs = ArrayList<Int>(36)
        val bs = ArrayList<Int>(36)
        val step = ((sx1 - sx0) / 16).coerceAtLeast(1)
        for (x in sx0..sx1 step step) {
            for (y in listOf(syTop, syBot)) {
                val px = bmp.getPixel(x, y)
                rs.add(Color.red(px)); gs.add(Color.green(px)); bs.add(Color.blue(px))
            }
        }
        return if (rs.isNotEmpty()) {
            rs.sort(); gs.sort(); bs.sort()
            val mid = rs.size / 2
            Color.rgb(rs[mid], gs[mid], bs[mid])
        } else Color.WHITE
    }

    private fun eraseGraphicRegionsOnBitmap(
        bmp: Bitmap,
        graphicRects: List<RectF>,
        textRects: List<RectF>
    ) {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return
        for (gr in graphicRects) {
            val x0 = (gr.left * w).toInt().coerceIn(0, w - 1)
            val y0 = (gr.top * h).toInt().coerceIn(0, h - 1)
            val x1 = (gr.right * w).toInt().coerceIn(x0 + 1, w)
            val y1 = (gr.bottom * h).toInt().coerceIn(y0 + 1, h)
            val bw = x1 - x0
            val bh = y1 - y0
            val fillCol = sampleLocalBorderColor(bmp, x0, y0, x1 - 1, y1 - 1)
            val overlapsText = textRects.any { tr -> RectF.intersects(tr, gr) }
            val pixels = IntArray(bw * bh)
            bmp.getPixels(pixels, 0, bw, x0, y0, bw, bh)
            for (dy in 0 until bh) {
                for (dx in 0 until bw) {
                    val px = pixels[dy * bw + dx]
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val lum = 0.299 * r + 0.587 * g + 0.114 * b
                    val chroma = maxOf(r, g, b) - minOf(r, g, b)
                    if (!overlapsText || (chroma >= 14 && lum < 238)) {
                        pixels[dy * bw + dx] = fillCol
                    }
                }
            }
            bmp.setPixels(pixels, 0, bw, x0, y0, bw, bh)
        }
    }

    private fun stripTextInRects(doc: PDDocument, page: PDPage, rectsNorm: List<RectF>): Boolean {
        if (rectsNorm.isEmpty()) return false
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)
        val pageIndex = doc.pages.indexOf(page).coerceAtLeast(0)

        // Pass 1: Use PDFTextStripper's exact xDirAdj/yDirAdj coordinates to record which
        // text-showing operators (Tj, TJ, ', ") and TJ chunks fall inside rectsNorm.
        val opTotalChars = HashMap<Int, Int>()
        val opHitChars = HashMap<Int, Int>()
        val opTrMode = HashMap<Int, Int>()
        val opChunks = HashMap<Int, MutableList<Pair<Boolean, Float>>>()
        var scanOpIndex = -1
        var curTrMode = 0
        var curChunkHits = 0
        var curChunkTotal = 0
        var curChunkAdvanceEm = 0f
        val textOps = setOf("Tj", "TJ", "'", "\"")

        val locator = object : PDFTextStripper() {
            override fun processOperator(operator: Operator?, operands: MutableList<COSBase>?) {
                if (operator != null) {
                    if (operator.name == "Tr") {
                        curTrMode = (operands?.lastOrNull() as? COSNumber)?.intValue() ?: 0
                    } else if (operator.name in textOps) {
                        scanOpIndex++
                        opTrMode[scanOpIndex] = curTrMode
                    }
                }
                super.processOperator(operator, operands)
            }

            override fun showText(string: ByteArray?) {
                curChunkHits = 0
                curChunkTotal = 0
                curChunkAdvanceEm = 0f
                super.showText(string)
                if (scanOpIndex >= 0) {
                    val allHit = curChunkTotal > 0 && curChunkHits * 2 >= curChunkTotal
                    opChunks.getOrPut(scanOpIndex) { mutableListOf() }
                        .add(allHit to (-curChunkAdvanceEm * 1000f))
                }
            }

            override fun processTextPosition(text: TextPosition?) {
                if (text != null && scanOpIndex >= 0) {
                    opTotalChars[scanOpIndex] = opTotalChars.getOrDefault(scanOpIndex, 0) + 1
                    curChunkTotal++
                    val fs = text.fontSizeInPt.coerceAtLeast(1f)
                    curChunkAdvanceEm += (text.widthDirAdj / fs)
                    val cx = ((text.xDirAdj + text.widthDirAdj * 0.5f) / pw).coerceIn(0f, 1f)
                    val cy = ((text.yDirAdj - text.heightDir * 0.35f) / ph).coerceIn(0f, 1f)
                    val insetX = 0.0055f
                    val insetY = 0.0035f
                    val hit = rectsNorm.any { r ->
                        val minX = (r.left + insetX).coerceAtMost(r.centerX())
                        val maxX = (r.right - insetX).coerceAtLeast(r.centerX())
                        val minY = (r.top + insetY).coerceAtMost(r.centerY())
                        val maxY = (r.bottom - insetY).coerceAtLeast(r.centerY())
                        cx in minX..maxX && cy in minY..maxY
                    }
                    if (hit) {
                        opHitChars[scanOpIndex] = opHitChars.getOrDefault(scanOpIndex, 0) + 1
                        curChunkHits++
                    }
                }
                super.processTextPosition(text)
            }
        }.apply {
            startPage = pageIndex + 1
            endPage = pageIndex + 1
            sortByPosition = false
        }
        runCatching { locator.getText(doc) }

        if (opHitChars.isEmpty()) return false
        val onlyInvisibleHit = opHitChars.keys.all { opTrMode[it] == 3 }

        // Pass 2: Rewrite page (and any Form XObject) streams skipping or partially blanking matched operators.
        var rewriteOpIndex = -1
        fun filterTokens(tokens: List<Any>, resources: PDResources?): List<Any> {
            val outTokens = ArrayList<Any>(tokens.size)
            val operands = ArrayList<Any>()
            for (token in tokens) {
                if (token is Operator) {
                    val op = token.name
                    var skipOp = false
                    if (op == "Do") {
                        val xObjName = operands.lastOrNull() as? COSName
                        val xObj = if (xObjName != null) resources?.getXObject(xObjName) else null
                        if (xObj is PDFormXObject) {
                            runCatching {
                                val formParser = PDFStreamParser(xObj)
                                formParser.parse()
                                val filteredForm = filterTokens(formParser.tokens, xObj.resources ?: resources)
                                xObj.cosObject.createOutputStream().use { fout ->
                                    ContentStreamWriter(fout).writeTokens(filteredForm)
                                }
                            }
                        }
                    } else if (op in textOps) {
                        rewriteOpIndex++
                        val hitCount = opHitChars[rewriteOpIndex] ?: 0
                        val totalCount = opTotalChars[rewriteOpIndex] ?: 0
                        if (hitCount > 0) {
                            if (op != "TJ") {
                                if (hitCount * 2 >= totalCount) {
                                    skipOp = true
                                    if (op == "'" || op == "\"") {
                                        outTokens.add(Operator.getOperator("T*"))
                                    }
                                }
                            } else if (hitCount >= totalCount) {
                                skipOp = true
                            } else {
                                val chunks = opChunks[rewriteOpIndex]
                                val arr = operands.lastOrNull() as? COSArray
                                if (arr != null && chunks != null) {
                                    val newArr = COSArray()
                                    var cIdx = 0
                                    for (item in arr) {
                                        if (item is COSString) {
                                            val chunk = chunks.getOrNull(cIdx++)
                                            if (chunk != null && chunk.first) {
                                                newArr.add(COSFloat(chunk.second))
                                            } else {
                                                newArr.add(item)
                                            }
                                        } else {
                                            newArr.add(item)
                                        }
                                    }
                                    operands[operands.lastIndex] = newArr
                                } else {
                                    skipOp = true
                                }
                            }
                        }
                    }
                    if (!skipOp) {
                        outTokens.addAll(operands)
                        outTokens.add(token)
                    }
                    operands.clear()
                } else {
                    operands.add(token)
                }
            }
            return outTokens
        }

        val parser = PDFStreamParser(page)
        parser.parse()
        val outTokens = filterTokens(parser.tokens, page.resources)

        val newStream = PDStream(doc)
        newStream.createOutputStream().use { out ->
            ContentStreamWriter(out).writeTokens(outTokens)
        }
        page.setContents(newStream)
        return onlyInvisibleHit
    }

    suspend fun extractGraphicObjects(file: File, pageIndex: Int): List<PdfGraphicObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file).use { doc ->
                    if (pageIndex !in 0 until doc.numberOfPages) return@use emptyList()
                    val page = doc.getPage(pageIndex)
                    val pw = page.mediaBox.width.coerceAtLeast(1f)
                    val ph = page.mediaBox.height.coerceAtLeast(1f)
                    val objects = mutableListOf<PdfGraphicObject>()
                    var sawLargeScanImage = false
                    val existingChars = runCatching {
                        PDFTextStripper().apply {
                            startPage = pageIndex + 1
                            endPage = pageIndex + 1
                        }.getText(doc).count { !it.isWhitespace() }
                    }.getOrDefault(0)
                    val hasRealPdfText = existingChars >= 15
                    var hasInvisibleOcrText = false

                    fun parseStream(tokens: List<Any>, resources: PDResources?, initCtm: Matrix) {
                        val operands = ArrayList<Any>()
                        val stateStack = ArrayDeque<Triple<Matrix, Int?, Int?>>()
                        var ctm = initCtm.clone()
                        var fillColor: Int? = null
                        var strokeColor: Int? = null
                        var hasPath = false
                        var minX = Float.MAX_VALUE
                        var minY = Float.MAX_VALUE
                        var maxX = -Float.MAX_VALUE
                        var maxY = -Float.MAX_VALUE

                        fun numAt(idx: Int): Float = (operands.getOrNull(idx) as? COSNumber)?.floatValue() ?: 0f

                        fun addPoint(px: Float, py: Float) {
                            val pt = ctm.transformPoint(px, py)
                            val nx = (pt.x / pw).coerceIn(0f, 1f)
                            val ny = (1f - pt.y / ph).coerceIn(0f, 1f)
                            if (nx < minX) minX = nx
                            if (nx > maxX) maxX = nx
                            if (ny < minY) minY = ny
                            if (ny > maxY) maxY = ny
                            hasPath = true
                        }

                        fun resetPath() {
                            hasPath = false
                            minX = Float.MAX_VALUE
                            minY = Float.MAX_VALUE
                            maxX = -Float.MAX_VALUE
                            maxY = -Float.MAX_VALUE
                        }

                        for (token in tokens) {
                            if (token is Operator) {
                                when (token.name) {
                                    "q" -> stateStack.addLast(Triple(ctm.clone(), fillColor, strokeColor))
                                    "Q" -> {
                                        val prev = stateStack.removeLastOrNull()
                                        if (prev != null) {
                                            ctm = prev.first
                                            fillColor = prev.second
                                            strokeColor = prev.third
                                        }
                                    }
                                    "cm" -> if (operands.size >= 6) {
                                        val m = Matrix(numAt(0), numAt(1), numAt(2), numAt(3), numAt(4), numAt(5))
                                        ctm.concatenate(m)
                                    }
                                    "sc", "scn" -> {
                                        val nums = operands.filterIsInstance<COSNumber>()
                                        if (nums.size >= 3) {
                                            fillColor = Color.rgb(
                                                (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                                (nums[1].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                                (nums[2].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                            )
                                        } else if (nums.size == 1) {
                                            val g = (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                            fillColor = Color.rgb(g, g, g)
                                        }
                                    }
                                    "SC", "SCN" -> {
                                        val nums = operands.filterIsInstance<COSNumber>()
                                        if (nums.size >= 3) {
                                            strokeColor = Color.rgb(
                                                (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                                (nums[1].floatValue().coerceIn(0f, 1f) * 255).toInt(),
                                                (nums[2].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                            )
                                        } else if (nums.size == 1) {
                                            val g = (nums[0].floatValue().coerceIn(0f, 1f) * 255).toInt()
                                            strokeColor = Color.rgb(g, g, g)
                                        }
                                    }
                                    "g" -> if (operands.isNotEmpty()) {
                                        val g = (numAt(0).coerceIn(0f, 1f) * 255).toInt()
                                        fillColor = Color.rgb(g, g, g)
                                    }
                                    "G" -> if (operands.isNotEmpty()) {
                                        val g = (numAt(0).coerceIn(0f, 1f) * 255).toInt()
                                        strokeColor = Color.rgb(g, g, g)
                                    }
                                    "rg" -> if (operands.size >= 3) {
                                        fillColor = Color.rgb(
                                            (numAt(0).coerceIn(0f, 1f) * 255).toInt(),
                                            (numAt(1).coerceIn(0f, 1f) * 255).toInt(),
                                            (numAt(2).coerceIn(0f, 1f) * 255).toInt()
                                        )
                                    }
                                    "RG" -> if (operands.size >= 3) {
                                        strokeColor = Color.rgb(
                                            (numAt(0).coerceIn(0f, 1f) * 255).toInt(),
                                            (numAt(1).coerceIn(0f, 1f) * 255).toInt(),
                                            (numAt(2).coerceIn(0f, 1f) * 255).toInt()
                                        )
                                    }
                                    "k" -> if (operands.size >= 4) {
                                        val c = numAt(0).coerceIn(0f, 1f)
                                        val m = numAt(1).coerceIn(0f, 1f)
                                        val y = numAt(2).coerceIn(0f, 1f)
                                        val k = numAt(3).coerceIn(0f, 1f)
                                        fillColor = Color.rgb(
                                            ((1f - c) * (1f - k) * 255).toInt(),
                                            ((1f - m) * (1f - k) * 255).toInt(),
                                            ((1f - y) * (1f - k) * 255).toInt()
                                        )
                                    }
                                    "K" -> if (operands.size >= 4) {
                                        val c = numAt(0).coerceIn(0f, 1f)
                                        val m = numAt(1).coerceIn(0f, 1f)
                                        val y = numAt(2).coerceIn(0f, 1f)
                                        val k = numAt(3).coerceIn(0f, 1f)
                                        strokeColor = Color.rgb(
                                            ((1f - c) * (1f - k) * 255).toInt(),
                                            ((1f - m) * (1f - k) * 255).toInt(),
                                            ((1f - y) * (1f - k) * 255).toInt()
                                        )
                                    }
                                    "m", "l" -> if (operands.size >= 2) {
                                        addPoint(numAt(0), numAt(1))
                                    }
                                    "c" -> if (operands.size >= 6) {
                                        addPoint(numAt(0), numAt(1))
                                        addPoint(numAt(2), numAt(3))
                                        addPoint(numAt(4), numAt(5))
                                    }
                                    "v", "y" -> if (operands.size >= 4) {
                                        addPoint(numAt(0), numAt(1))
                                        addPoint(numAt(2), numAt(3))
                                    }
                                    "re" -> if (operands.size >= 4) {
                                        val x = numAt(0)
                                        val y = numAt(1)
                                        val w = numAt(2)
                                        val h = numAt(3)
                                        addPoint(x, y)
                                        addPoint(x + w, y + h)
                                    }
                                    "f", "F", "f*", "S", "s", "B", "b", "B*", "b*" -> {
                                        if (hasPath) {
                                            val w = maxX - minX
                                            val h = maxY - minY
                                            val isFullPage = w > 0.96f && h > 0.96f
                                            val isFillOnly = token.name in setOf("f", "F", "f*")
                                            val isStrokeOnly = token.name in setOf("S", "s")
                                            val fCol = if (isStrokeOnly) null else fillColor
                                            val sCol = if (isFillOnly) null else strokeColor
                                            val isWhiteFullBg = isFullPage && (fCol == null || fCol == 0xFFFFFFFF.toInt()) && sCol == null
                                            if (!isWhiteFullBg && maxOf(w, h) >= 0.0035f) {
                                                val r = RectF(minX, minY, maxX, maxY)
                                                val dup = objects.any { prev ->
                                                    kotlin.math.abs(prev.rect.left - r.left) < 0.004f &&
                                                        kotlin.math.abs(prev.rect.top - r.top) < 0.004f &&
                                                        kotlin.math.abs(prev.rect.right - r.right) < 0.004f &&
                                                        kotlin.math.abs(prev.rect.bottom - r.bottom) < 0.004f
                                                }
                                                if (!dup) {
                                                    val isHoriz = h < 0.008f && w >= 0.015f
                                                    val isVert = w < 0.008f && h >= 0.015f
                                                    val mergeIdx = if (isHoriz) {
                                                        val cy = r.centerY()
                                                        objects.indexOfFirst { prev ->
                                                            prev.label != "Picture" &&
                                                                prev.rect.height() < 0.008f &&
                                                                kotlin.math.abs(prev.rect.centerY() - cy) < 0.006f &&
                                                                r.left <= prev.rect.right + 0.015f &&
                                                                r.right >= prev.rect.left - 0.015f
                                                        }
                                                    } else if (isVert) {
                                                        val cx = r.centerX()
                                                        objects.indexOfFirst { prev ->
                                                            prev.label != "Picture" &&
                                                                prev.rect.width() < 0.008f &&
                                                                kotlin.math.abs(prev.rect.centerX() - cx) < 0.006f &&
                                                                r.top <= prev.rect.bottom + 0.015f &&
                                                                r.bottom >= prev.rect.top - 0.015f
                                                        }
                                                    } else -1
                                                    if (mergeIdx >= 0) {
                                                        val prev = objects[mergeIdx]
                                                        val merged = RectF(
                                                            minOf(prev.rect.left, r.left),
                                                            minOf(prev.rect.top, r.top),
                                                            maxOf(prev.rect.right, r.right),
                                                            maxOf(prev.rect.bottom, r.bottom)
                                                        )
                                                        objects[mergeIdx] = prev.copy(
                                                            rect = merged,
                                                            fillColorArgb = prev.fillColorArgb ?: fCol,
                                                            strokeColorArgb = prev.strokeColorArgb ?: sCol
                                                        )
                                                    } else {
                                                        objects.add(
                                                            PdfGraphicObject(
                                                                id = "obj_${pageIndex}_${objects.size}",
                                                                pageIndex = pageIndex,
                                                                rect = r,
                                                                fillColorArgb = fCol,
                                                                strokeColorArgb = sCol
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        resetPath()
                                    }
                                    "n", "W", "W*" -> resetPath()
                                    "Do" -> {
                                        val xObjName = operands.lastOrNull() as? COSName
                                        val xObj = if (xObjName != null) resources?.getXObject(xObjName) else null
                                        if (xObj is PDFormXObject) {
                                            runCatching {
                                                val fp = PDFStreamParser(xObj)
                                                fp.parse()
                                                val formCtm = ctm.clone()
                                                xObj.matrix?.let { formCtm.concatenate(it) }
                                                parseStream(fp.tokens, xObj.resources ?: resources, formCtm)
                                            }
                                        } else if (xObj is PDImageXObject) {
                                            val p1 = ctm.transformPoint(0f, 0f)
                                            val p2 = ctm.transformPoint(1f, 1f)
                                            val left = (minOf(p1.x, p2.x) / pw).coerceIn(0f, 1f)
                                            val right = (maxOf(p1.x, p2.x) / pw).coerceIn(0f, 1f)
                                            val top = (1f - maxOf(p1.y, p2.y) / ph).coerceIn(0f, 1f)
                                            val bottom = (1f - minOf(p1.y, p2.y) / ph).coerceIn(0f, 1f)
                                            val w = right - left
                                            val h = bottom - top
                                            val isPageScanBg = (!hasRealPdfText || hasInvisibleOcrText) &&
                                                ((w > 0.70f && h > 0.55f) || (w > 0.96f && h > 0.96f))
                                            if (isPageScanBg) {
                                                sawLargeScanImage = true
                                            } else if (maxOf(w, h) >= 0.015f) {
                                                objects.add(
                                                    PdfGraphicObject(
                                                        id = "obj_${pageIndex}_${objects.size}",
                                                        pageIndex = pageIndex,
                                                        rect = RectF(left, top, right, bottom),
                                                        fillColorArgb = null,
                                                        strokeColorArgb = null,
                                                        label = "Picture"
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                                operands.clear()
                            } else {
                                operands.add(token)
                            }
                        }
                    }

                    val parser = PDFStreamParser(page)
                    parser.parse()
                    hasInvisibleOcrText = parser.tokens.indices.any { idx ->
                        val tok = parser.tokens[idx]
                        tok is Operator && tok.name == "Tr" && idx > 0 &&
                            (parser.tokens[idx - 1] as? COSNumber)?.intValue() == 3
                    }
                    parseStream(parser.tokens, page.resources, Matrix())
                    if (objects.count { it.label != "Picture" && it.rect.width() < 0.04f && it.rect.height() < 0.04f } > 15) {
                        val textRects = extractTextBlocksFromDoc(doc, file, pageIndex, sampleColors = false).map { it.rect }
                        if (textRects.isNotEmpty()) {
                            objects.removeAll { obj ->
                                obj.label != "Picture" &&
                                    obj.rect.width() < 0.04f &&
                                    obj.rect.height() < 0.04f &&
                                    textRects.any { t ->
                                        obj.rect.centerX() in (t.left - 0.004f)..(t.right + 0.004f) &&
                                            obj.rect.centerY() in (t.top - 0.004f)..(t.bottom + 0.004f)
                                    }
                            }
                        }
                    }
                    if (sawLargeScanImage && objects.none { it.label == "Picture" || it.label == "Stamp / Picture" }) {
                        detectRasterGraphicRegions(doc, file, pageIndex, objects)
                    }
                    restoreSavedTableGraphics(doc, pageIndex, objects)
                    restoreSavedDrawingGraphics(doc, pageIndex, objects)
                    restoreSavedMarkupGraphics(doc, pageIndex, objects)
                }
            }.getOrDefault(emptyList())
        }

    /**
     * Detects non-text visual objects (photos, small pictures, stamps, signatures, logos,
     * and framed figures) on scanned/raster or flattened slide pages using tight character-box
     * subtraction and local edge/color-richness clustering.
     */
    private fun detectRasterGraphicRegions(
        doc: PDDocument,
        file: File,
        pageIndex: Int,
        objects: MutableList<PdfGraphicObject>
    ) {
        val bmp = renderPageSync(file, pageIndex, 900) ?: return
        try {
            val w = bmp.width
            val h = bmp.height
            if (w < 60 || h < 60) return

            val textBlocks = extractTextBlocksFromDoc(doc, file, pageIndex, sampleColors = false)
            val charBoxes = textBlocks.flatMap { blk ->
                blk.charRects.ifEmpty { listOf(blk.rect) }
            }
            val cols = 90
            val rows = ((cols.toFloat() * h) / w).toInt().coerceIn(54, 140)
            val grid = BooleanArray(cols * rows)
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)

            // Estimate dominant page background luminance for stamp-on-white preservation
            var lumSum = 0L
            var lumCount = 0
            val stepY = (h / 16).coerceAtLeast(1)
            val stepX = (w / 16).coerceAtLeast(1)
            for (sy in 0 until h step stepY) {
                val off = sy * w
                for (sx in 0 until w step stepX) {
                    val c = pixels[off + sx]
                    lumSum += (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toLong()
                    lumCount++
                }
            }
            val avgPageLum = if (lumCount > 0) lumSum.toDouble() / lumCount else 255.0

            fun isInsideChar(nx: Float, ny: Float): Boolean {
                return charBoxes.any { r ->
                    nx >= r.left - 0.003f && nx <= r.right + 0.003f &&
                        ny >= r.top - 0.003f && ny <= r.bottom + 0.003f
                }
            }

            for (gy in 1 until rows - 1) {
                val y0 = (gy * h) / rows
                val y1 = ((gy + 1) * h) / rows
                for (gx in 1 until cols - 1) {
                    val x0 = (gx * w) / cols
                    val x1 = ((gx + 1) * w) / cols
                    val cx = (x0 + x1) * 0.5f / w
                    val cy = (y0 + y1) * 0.5f / h
                    val centerInText = isInsideChar(cx, cy)

                    var fgHits = 0
                    var coloredHits = 0
                    var total = 0
                    for (py in y0 until y1 step 2) {
                        val rowOff = py * w
                        val downOff = (py + 2).coerceAtMost(h - 1) * w
                        for (px in x0 until x1 step 2) {
                            val nx = px.toFloat() / w
                            val ny = py.toFloat() / h
                            val c = pixels[rowOff + px]
                            val r = Color.red(c)
                            val g = Color.green(c)
                            val b = Color.blue(c)
                            val lum = 0.299 * r + 0.587 * g + 0.114 * b
                            val chroma = maxOf(r, g, b) - minOf(r, g, b)

                            val rightPx = (px + 2).coerceAtMost(w - 1)
                            val cR = pixels[rowOff + rightPx]
                            val cD = pixels[downOff + px]
                            val lumR = 0.299 * Color.red(cR) + 0.587 * Color.green(cR) + 0.114 * Color.blue(cR)
                            val lumD = 0.299 * Color.red(cD) + 0.587 * Color.green(cD) + 0.114 * Color.blue(cD)
                            val grad = kotlin.math.abs(lum - lumR) + kotlin.math.abs(lum - lumD)

                            total++
                            if (avgPageLum >= 180 && chroma >= 26 && lum < 235) {
                                coloredHits++
                                fgHits++
                            } else if (!centerInText && !isInsideChar(nx, ny) && (grad >= 32.0 || chroma >= 24)) {
                                if (chroma >= 24) coloredHits++
                                fgHits++
                            }
                        }
                    }
                    if (total > 0 && (coloredHits >= 4 || (!centerInText && fgHits.toFloat() / total >= 0.22f))) {
                        grid[gy * cols + gx] = true
                    }
                }
            }

            val detectedRects = mutableListOf<RectF>()
            val visited = BooleanArray(cols * rows)
            val queue = ArrayDeque<Int>()
            for (sy in 1 until rows - 1) {
                for (sx in 1 until cols - 1) {
                    val startIdx = sy * cols + sx
                    if (!grid[startIdx] || visited[startIdx]) continue
                    visited[startIdx] = true
                    queue.addLast(startIdx)
                    var minGx = sx; var maxGx = sx
                    var minGy = sy; var maxGy = sy
                    var cellCount = 0
                    while (queue.isNotEmpty()) {
                        val cur = queue.removeFirst()
                        val cgx = cur % cols
                        val cgy = cur / cols
                        cellCount++
                        if (cgx < minGx) minGx = cgx
                        if (cgx > maxGx) maxGx = cgx
                        if (cgy < minGy) minGy = cgy
                        if (cgy > maxGy) maxGy = cgy
                        for (dy in -1..1) {
                            for (dx in -1..1) {
                                if (dx == 0 && dy == 0) continue
                                val nx = cgx + dx
                                val ny = cgy + dy
                                if (nx in 1 until cols - 1 && ny in 1 until rows - 1) {
                                    val nIdx = ny * cols + nx
                                    if (grid[nIdx] && !visited[nIdx]) {
                                        visited[nIdx] = true
                                        queue.addLast(nIdx)
                                    }
                                }
                            }
                        }
                    }
                    val left = ((minGx - 1).coerceAtLeast(0).toFloat() / cols).coerceIn(0f, 1f)
                    val top = ((minGy - 1).coerceAtLeast(0).toFloat() / rows).coerceIn(0f, 1f)
                    val right = ((maxGx + 2).coerceAtMost(cols).toFloat() / cols).coerceIn(0f, 1f)
                    val bottom = ((maxGy + 2).coerceAtMost(rows).toFloat() / rows).coerceIn(0f, 1f)
                    val rw = right - left
                    val rh = bottom - top
                    if (cellCount >= 2 && (rw >= 0.015f || rh >= 0.015f) && !(rw > 0.78f && rh > 0.72f)) {
                        detectedRects.add(RectF(left, top, right, bottom))
                    }
                }
            }
            detectedRects
                .sortedByDescending { it.width() * it.height() }
                .take(40)
                .forEach { r ->
                    objects.add(
                        PdfGraphicObject(
                            id = "obj_${pageIndex}_${objects.size}",
                            pageIndex = pageIndex,
                            rect = r,
                            fillColorArgb = null,
                            strokeColorArgb = null,
                            label = "Stamp / Picture"
                        )
                    )
                }
        } finally {
            bmp.recycle()
        }
    }

    private fun readSavedDrawingMeta(doc: PDDocument): MutableList<Pair<Int, RectF>> {
        val raw = runCatching { doc.documentInformation?.getCustomMetadataValue("ProPdfDrawings") }.getOrNull()
        if (raw.isNullOrBlank()) return mutableListOf()
        val list = mutableListOf<Pair<Int, RectF>>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    o.getInt("p") to RectF(
                        o.getDouble("l").toFloat(),
                        o.getDouble("t").toFloat(),
                        o.getDouble("r").toFloat(),
                        o.getDouble("b").toFloat()
                    )
                )
            }
        }
        return list
    }

    private fun updateSavedDrawingMetadata(doc: PDDocument, overlays: List<PdfOverlay>) {
        val strokes = overlays.filterIsInstance<PdfOverlay.InkStroke>()
        if (strokes.isEmpty()) {
            doc.documentInformation.setCustomMetadataValue("ProPdfDrawings", "")
            return
        }
        val arr = JSONArray()
        strokes.forEach { st ->
            val ptsArr = JSONArray()
            st.points.forEach { (nx, ny) ->
                ptsArr.put(JSONArray().put(nx.toDouble()).put(ny.toDouble()))
            }
            arr.put(
                JSONObject()
                    .put("id", st.id)
                    .put("p", st.pageIndex)
                    .put("c", st.colorArgb)
                    .put("sw", st.strokeWidthNorm.toDouble())
                    .put("hl", st.isHighlighter)
                    .put("pts", ptsArr)
            )
        }
        doc.documentInformation.setCustomMetadataValue("ProPdfDrawings", arr.toString())
    }

    private fun restoreSavedDrawingGraphics(
        doc: PDDocument,
        pageIndex: Int,
        objects: MutableList<PdfGraphicObject>
    ): List<PdfGraphicObject> {
        val saved = readSavedDrawingMeta(doc).filter { it.first == pageIndex }.map { it.second }
        if (saved.isEmpty()) return objects
        for (i in objects.indices) {
            val obj = objects[i]
            if (obj.label == "Picture" || obj.id.startsWith("tbl_cell_")) continue
            val cx = obj.rect.centerX()
            val cy = obj.rect.centerY()
            val matches = saved.any { sr ->
                cx in (sr.left - 0.015f)..(sr.right + 0.015f) &&
                    cy in (sr.top - 0.015f)..(sr.bottom + 0.015f) &&
                    obj.rect.width() <= sr.width() + 0.05f &&
                    obj.rect.height() <= sr.height() + 0.05f
            }
            if (matches) {
                objects[i] = obj.copy(label = "Drawing")
            }
        }
        return objects
    }

    private fun readSavedMarkupMeta(doc: PDDocument): MutableList<Pair<Int, RectF>> {
        val raw = runCatching { doc.documentInformation?.getCustomMetadataValue("ProPdfMarkups") }.getOrNull()
        if (raw.isNullOrBlank()) return mutableListOf()
        val list = mutableListOf<Pair<Int, RectF>>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    o.getInt("p") to RectF(
                        o.getDouble("l").toFloat(),
                        o.getDouble("t").toFloat(),
                        o.getDouble("r").toFloat(),
                        o.getDouble("b").toFloat()
                    )
                )
            }
        }
        return list
    }

    private fun updateSavedMarkupMetadata(doc: PDDocument, overlays: List<PdfOverlay>) {
        val boxes = overlays.filterIsInstance<PdfOverlay.BoxAnnotation>()
            .filter { it.type != AnnotationTool.STICKY_NOTE && it.type != AnnotationTool.REDACT }
        if (boxes.isEmpty()) {
            doc.documentInformation.setCustomMetadataValue("ProPdfMarkups", "")
            return
        }
        val arr = JSONArray()
        boxes.forEach { b ->
            arr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("p", b.pageIndex)
                    .put("type", b.type.name)
                    .put("l", b.rect.left.toDouble())
                    .put("t", b.rect.top.toDouble())
                    .put("r", b.rect.right.toDouble())
                    .put("b", b.rect.bottom.toDouble())
                    .put("c", b.colorArgb)
                    .put("txt", b.noteText)
            )
        }
        doc.documentInformation.setCustomMetadataValue("ProPdfMarkups", arr.toString())
    }

    private fun restoreSavedMarkupGraphics(
        doc: PDDocument,
        pageIndex: Int,
        objects: MutableList<PdfGraphicObject>
    ): List<PdfGraphicObject> {
        val saved = readSavedMarkupMeta(doc).filter { it.first == pageIndex }.map { it.second }
        if (saved.isEmpty()) return objects
        for (i in objects.indices) {
            val obj = objects[i]
            if (obj.label == "Picture" || obj.label == "Drawing" || obj.id.startsWith("tbl_cell_")) continue
            val cx = obj.rect.centerX()
            val cy = obj.rect.centerY()
            val matches = saved.any { sr ->
                cx in (sr.left - 0.015f)..(sr.right + 0.015f) &&
                    cy in (sr.top - 0.015f)..(sr.bottom + 0.015f) &&
                    obj.rect.width() <= sr.width() + 0.04f &&
                    obj.rect.height() <= sr.height() + 0.04f
            }
            if (matches) {
                objects[i] = obj.copy(label = "Markup")
            }
        }
        return objects
    }

    private fun updateSavedNotesMetadata(doc: PDDocument, overlays: List<PdfOverlay>) {
        val notes = overlays.filterIsInstance<PdfOverlay.BoxAnnotation>()
            .filter { it.type == AnnotationTool.STICKY_NOTE }
        if (notes.isEmpty()) {
            doc.documentInformation.setCustomMetadataValue("ProPdfNotes", "")
            return
        }
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("p", n.pageIndex)
                    .put("l", n.rect.left)
                    .put("t", n.rect.top)
                    .put("r", n.rect.right)
                    .put("b", n.rect.bottom)
                    .put("c", n.colorArgb)
                    .put("txt", n.noteText)
            )
        }
        doc.documentInformation.setCustomMetadataValue("ProPdfNotes", arr.toString())
    }

    suspend fun extractSavedNotes(file: File): List<PdfOverlay.BoxAnnotation> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { doc ->
                val raw = doc.documentInformation?.getCustomMetadataValue("ProPdfNotes")
                if (raw.isNullOrBlank()) return@use emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<PdfOverlay.BoxAnnotation>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(
                        PdfOverlay.BoxAnnotation(
                            id = o.optString("id", "saved_note_$i"),
                            pageIndex = o.getInt("p"),
                            type = AnnotationTool.STICKY_NOTE,
                            rect = RectF(
                                o.getDouble("l").toFloat(),
                                o.getDouble("t").toFloat(),
                                o.getDouble("r").toFloat(),
                                o.getDouble("b").toFloat()
                            ),
                            colorArgb = o.optInt("c", 0xFFFACC15.toInt()),
                            noteText = o.optString("txt", "")
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    suspend fun extractSavedAnnotations(file: File): List<PdfOverlay> = withContext(Dispatchers.IO) {
        runCatching {
            val out = mutableListOf<PdfOverlay>()
            val knownIds = HashSet<String>()
            PDDocument.load(file).use { doc ->
                // 1. Sticky notes
                val rawNotes = doc.documentInformation?.getCustomMetadataValue("ProPdfNotes")
                if (!rawNotes.isNullOrBlank()) {
                    val arr = JSONArray(rawNotes)
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val id = o.optString("id", "saved_note_$i")
                        knownIds.add(id)
                        out.add(
                            PdfOverlay.BoxAnnotation(
                                id = id,
                                pageIndex = o.getInt("p"),
                                type = AnnotationTool.STICKY_NOTE,
                                rect = RectF(
                                    o.getDouble("l").toFloat(),
                                    o.getDouble("t").toFloat(),
                                    o.getDouble("r").toFloat(),
                                    o.getDouble("b").toFloat()
                                ),
                                colorArgb = o.optInt("c", 0xFFFACC15.toInt()),
                                noteText = o.optString("txt", "")
                            )
                        )
                    }
                }
                // 2. Saved drawings (InkStroke)
                val rawDraw = doc.documentInformation?.getCustomMetadataValue("ProPdfDrawings")
                if (!rawDraw.isNullOrBlank()) {
                    val arr = JSONArray(rawDraw)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val ptsArr = o.optJSONArray("pts") ?: continue
                        val pts = mutableListOf<Pair<Float, Float>>()
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.optJSONArray(j) ?: continue
                            if (pair.length() >= 2) {
                                pts.add(pair.getDouble(0).toFloat() to pair.getDouble(1).toFloat())
                            }
                        }
                        if (pts.size >= 2) {
                            val id = o.optString("id", "saved_ink_$i")
                            knownIds.add(id)
                            out.add(
                                PdfOverlay.InkStroke(
                                    id = id,
                                    pageIndex = o.getInt("p"),
                                    points = pts,
                                    colorArgb = o.optInt("c", 0xFFEF4444.toInt()),
                                    strokeWidthNorm = o.optDouble("sw", 0.005).toFloat(),
                                    isHighlighter = o.optBoolean("hl", false)
                                )
                            )
                        }
                    }
                }
                // 3. Saved markups & shapes (BoxAnnotation)
                val rawMarkup = doc.documentInformation?.getCustomMetadataValue("ProPdfMarkups")
                if (!rawMarkup.isNullOrBlank()) {
                    val arr = JSONArray(rawMarkup)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val typeName = o.optString("type", "")
                        val tool = runCatching { AnnotationTool.valueOf(typeName) }.getOrNull() ?: continue
                        val id = o.optString("id", "saved_mk_$i")
                        knownIds.add(id)
                        out.add(
                            PdfOverlay.BoxAnnotation(
                                id = id,
                                pageIndex = o.getInt("p"),
                                type = tool,
                                rect = RectF(
                                    o.getDouble("l").toFloat(),
                                    o.getDouble("t").toFloat(),
                                    o.getDouble("r").toFloat(),
                                    o.getDouble("b").toFloat()
                                ),
                                colorArgb = o.optInt("c", 0xFFFACC15.toInt()),
                                noteText = o.optString("txt", "")
                            )
                        )
                    }
                }
                // 4. Import standard PDF annotations (including earlier saved /Ink strokes and external app annotations)
                for (p in 0 until doc.numberOfPages) {
                    val page = doc.getPage(p)
                    val pw = page.mediaBox.width.coerceAtLeast(1f)
                    val ph = page.mediaBox.height.coerceAtLeast(1f)
                    val nativeAnns = annotationKit.extractPageAnnotations(doc, p)
                    page.annotations.forEachIndexed { idx, rawAnn ->
                        if (rawAnn.subtype.equals("Ink", true)) {
                            val id = rawAnn.annotationName?.takeIf { it.isNotBlank() } ?: "native_ann_${p}_$idx"
                            if (id !in knownIds) {
                                val inkList = rawAnn.cosObject.getDictionaryObject(
                                    com.tom_roush.pdfbox.cos.COSName.getPDFName("InkList")
                                ) as? com.tom_roush.pdfbox.cos.COSArray
                                val comps = rawAnn.color?.components
                                val argb = if (comps != null && comps.size >= 3) {
                                    android.graphics.Color.rgb(
                                        (comps[0] * 255f).toInt().coerceIn(0, 255),
                                        (comps[1] * 255f).toInt().coerceIn(0, 255),
                                        (comps[2] * 255f).toInt().coerceIn(0, 255)
                                    )
                                } else 0xFFEF4444.toInt()
                                if (inkList != null) {
                                    for (sIdx in 0 until inkList.size()) {
                                        val strokeArr = inkList.getObject(sIdx) as? com.tom_roush.pdfbox.cos.COSArray ?: continue
                                        val pts = mutableListOf<Pair<Float, Float>>()
                                        var k = 0
                                        while (k + 1 < strokeArr.size()) {
                                            val xNum = strokeArr.getObject(k) as? com.tom_roush.pdfbox.cos.COSNumber
                                            val yNum = strokeArr.getObject(k + 1) as? com.tom_roush.pdfbox.cos.COSNumber
                                            if (xNum != null && yNum != null) {
                                                pts.add((xNum.floatValue() / pw).coerceIn(0f, 1f) to (1f - yNum.floatValue() / ph).coerceIn(0f, 1f))
                                            }
                                            k += 2
                                        }
                                        if (pts.size >= 2) {
                                            knownIds.add(id)
                                            out.add(
                                                PdfOverlay.InkStroke(
                                                    id = if (sIdx == 0) id else "${id}_$sIdx",
                                                    pageIndex = p,
                                                    points = pts,
                                                    colorArgb = argb,
                                                    strokeWidthNorm = 0.005f,
                                                    isHighlighter = false
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    for (na in nativeAnns) {
                        if (na.id in knownIds) continue
                        val mappedTool = when {
                            na.subtype.equals("Highlight", true) -> AnnotationTool.HIGHLIGHT
                            na.subtype.equals("Underline", true) -> AnnotationTool.UNDERLINE
                            na.subtype.equals("StrikeOut", true) || na.subtype.equals("Squiggly", true) -> AnnotationTool.STRIKETHROUGH
                            na.subtype.equals("Circle", true) -> AnnotationTool.CIRCLE
                            na.subtype.equals("Line", true) -> AnnotationTool.ARROW
                            na.subtype.equals("Square", true) -> AnnotationTool.RECTANGLE
                            na.subtype.equals("Text", true) -> AnnotationTool.STICKY_NOTE
                            else -> null
                        } ?: continue
                        out.add(
                            PdfOverlay.BoxAnnotation(
                                id = na.id,
                                pageIndex = p,
                                type = mappedTool,
                                rect = na.rect,
                                colorArgb = na.colorArgb,
                                noteText = na.noteText
                            )
                        )
                    }
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    private data class SavedTableCellMeta(
        val pageIndex: Int,
        val tableId: String,
        val r: Int,
        val c: Int,
        val textRect: RectF,
        val cellRect: RectF?
    )

    private val tableTxtIdRegex = Regex("""^tbl_(?:add_)?txt_(.+)_(\d+)_(\d+)$""")
    private val tableCellIdRegex = Regex("""^tbl_(?:add_)?cell_(.+)_(\d+)_(\d+)$""")

    private fun readSavedTableMeta(doc: PDDocument): MutableList<SavedTableCellMeta> {
        val raw = runCatching { doc.documentInformation?.getCustomMetadataValue("ProPdfTables") }.getOrNull()
        if (raw.isNullOrBlank()) return mutableListOf()
        val list = mutableListOf<SavedTableCellMeta>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val tr = o.getJSONArray("tr")
                val textRect = RectF(tr.getDouble(0).toFloat(), tr.getDouble(1).toFloat(), tr.getDouble(2).toFloat(), tr.getDouble(3).toFloat())
                val cellRect = if (o.has("cr") && !o.isNull("cr")) {
                    val cr = o.getJSONArray("cr")
                    RectF(cr.getDouble(0).toFloat(), cr.getDouble(1).toFloat(), cr.getDouble(2).toFloat(), cr.getDouble(3).toFloat())
                } else null
                list.add(
                    SavedTableCellMeta(
                        pageIndex = o.getInt("p"),
                        tableId = o.getString("t"),
                        r = o.getInt("r"),
                        c = o.getInt("c"),
                        textRect = textRect,
                        cellRect = cellRect
                    )
                )
            }
        }
        return list
    }

    private fun updateSavedTableMetadata(doc: PDDocument, overlays: List<PdfOverlay>) {
        val cells = readSavedTableMeta(doc)
        val cellRectsByKey = mutableMapOf<String, RectF?>()
        cells.forEach { cellRectsByKey["${it.pageIndex}|${it.tableId}|${it.r}|${it.c}"] = it.cellRect }

        overlays.filterIsInstance<PdfOverlay.MoveGraphicObject>().forEach { mv ->
            val m = tableCellIdRegex.matchEntire(mv.objectId) ?: return@forEach
            val key = "${mv.pageIndex}|${m.groupValues[1]}|${m.groupValues[2]}|${m.groupValues[3]}"
            if (mv.isDeleted) {
                cellRectsByKey.remove(key)
                cells.removeAll { "${it.pageIndex}|${it.tableId}|${it.r}|${it.c}" == key }
            } else {
                cellRectsByKey[key] = mv.targetRect
            }
        }

        overlays.filterIsInstance<PdfOverlay.ReplaceTextBlock>().forEach { ov ->
            val m = tableTxtIdRegex.matchEntire(ov.blockId) ?: return@forEach
            val tableId = m.groupValues[1]
            val r = m.groupValues[2].toIntOrNull() ?: return@forEach
            val c = m.groupValues[3].toIntOrNull() ?: return@forEach
            val key = "${ov.pageIndex}|$tableId|$r|$c"
            cells.removeAll { it.pageIndex == ov.pageIndex && it.tableId == tableId && it.r == r && it.c == c }
            if (ov.newText.isNotEmpty() || ov.paragraphs.isNotEmpty()) {
                cells.add(SavedTableCellMeta(ov.pageIndex, tableId, r, c, ov.targetRect, cellRectsByKey[key]))
            }
        }

        if (cells.isEmpty()) return
        val arr = JSONArray()
        cells.forEach { cell ->
            val o = JSONObject()
                .put("p", cell.pageIndex)
                .put("t", cell.tableId)
                .put("r", cell.r)
                .put("c", cell.c)
                .put("tr", JSONArray().put(cell.textRect.left).put(cell.textRect.top).put(cell.textRect.right).put(cell.textRect.bottom))
            cell.cellRect?.let { cr ->
                o.put("cr", JSONArray().put(cr.left).put(cr.top).put(cr.right).put(cr.bottom))
            }
            arr.put(o)
        }
        doc.documentInformation.setCustomMetadataValue("ProPdfTables", arr.toString())
    }

    private fun restoreSavedTableBlocks(
        doc: PDDocument,
        pageIndex: Int,
        blocks: List<PdfTextBlock>
    ): List<PdfTextBlock> {
        val saved = readSavedTableMeta(doc).filter { it.pageIndex == pageIndex }
        if (saved.isEmpty()) return blocks
        val result = blocks.toMutableList()
        val claimedIndices = mutableSetOf<Int>()
        for (cell in saved) {
            val box = cell.cellRect ?: cell.textRect
            val matchIdx = result.indices.firstOrNull { idx ->
                if (idx in claimedIndices) return@firstOrNull false
                val b = result[idx]
                val cx = b.rect.centerX()
                val cy = b.rect.centerY()
                cx in (box.left - 0.015f)..(box.right + 0.015f) &&
                    cy in (box.top - 0.015f)..(box.bottom + 0.015f)
            }
            val newId = "tbl_txt_${cell.tableId}_${cell.r}_${cell.c}"
            if (matchIdx != null) {
                claimedIndices.add(matchIdx)
                result[matchIdx] = result[matchIdx].copy(id = newId)
            } else {
                result.add(
                    PdfTextBlock(
                        id = newId,
                        pageIndex = pageIndex,
                        rect = cell.textRect,
                        text = "",
                        fontSizePt = 10f
                    )
                )
            }
        }
        return result
    }

    private fun restoreSavedTableGraphics(
        doc: PDDocument,
        pageIndex: Int,
        objects: MutableList<PdfGraphicObject>
    ): List<PdfGraphicObject> {
        val saved = readSavedTableMeta(doc).filter { it.pageIndex == pageIndex && it.cellRect != null }
        if (saved.isEmpty()) return objects
        val claimed = mutableSetOf<Int>()
        for (cell in saved) {
            val cr = cell.cellRect ?: continue
            val matchIdx = objects.indices.firstOrNull { idx ->
                if (idx in claimed) return@firstOrNull false
                val o = objects[idx]
                o.label != "Picture" &&
                    kotlin.math.abs(o.rect.left - cr.left) < 0.02f &&
                    kotlin.math.abs(o.rect.top - cr.top) < 0.02f &&
                    kotlin.math.abs(o.rect.right - cr.right) < 0.02f &&
                    kotlin.math.abs(o.rect.bottom - cr.bottom) < 0.02f
            }
            if (matchIdx != null) {
                claimed.add(matchIdx)
                objects[matchIdx] = objects[matchIdx].copy(id = "tbl_cell_${cell.tableId}_${cell.r}_${cell.c}")
            }
        }
        return objects
    }

    fun matchNumberFormat(txt: String): PageNumberFormat? {
        val t = txt.trim()
        return when {
            Regex("^\\d+$").matches(t) -> PageNumberFormat.PLAIN
            Regex("^[-–—(\\[\\s]*\\d+[\\s\\])\\-–—]*$").matches(t) -> PageNumberFormat.PLAIN
            Regex("^(Page|Pg\\.?|P\\.?)\\s+\\d+$", RegexOption.IGNORE_CASE).matches(t) -> PageNumberFormat.PAGE_X
            Regex("^(Page\\s+)?\\d+\\s+of\\s+\\d+$", RegexOption.IGNORE_CASE).matches(t) -> PageNumberFormat.PAGE_X_OF_N
            Regex("^\\d+\\s*/\\s*\\d+$").matches(t) -> PageNumberFormat.X_SLASH_N
            Regex("^[ivxlcdm]+$", RegexOption.IGNORE_CASE).matches(t) && t.length <= 6 -> PageNumberFormat.ROMAN
            else -> null
        }
    }

    fun matchEmbeddedNumberFormat(txt: String): PageNumberFormat? {
        matchNumberFormat(txt)?.let { return it }
        val t = txt.trim()
        if (t.isBlank()) return null
        return when {
            Regex("(Page\\s+)?\\d+\\s+of\\s+\\d+", RegexOption.IGNORE_CASE).containsMatchIn(t) -> PageNumberFormat.PAGE_X_OF_N
            Regex("\\b(Page|Pg\\.?|P\\.?)\\s+\\d+\\b", RegexOption.IGNORE_CASE).containsMatchIn(t) -> PageNumberFormat.PAGE_X
            Regex("\\b\\d+\\s*/\\s*\\d+\\b").containsMatchIn(t) -> PageNumberFormat.X_SLASH_N
            Regex("(^|[\\s|•\\-–—])\\d{1,4}$").containsMatchIn(t) ||
                Regex("^\\d{1,4}([\\s|•\\-–—]|$)").containsMatchIn(t) -> PageNumberFormat.PLAIN
            else -> null
        }
    }

    private fun isPageBorderObject(obj: PdfGraphicObject): Boolean {
        val r = obj.rect
        val isFullFrame = r.width() > 0.75f && r.height() > 0.75f
        val isVerticalEdge = r.height() > 0.75f && r.width() < 0.025f
        val isOuterHorizontalBorder = r.width() > 0.82f && r.height() < 0.015f && (r.top < 0.035f || r.bottom > 0.965f)
        return isFullFrame || isVerticalEdge || isOuterHorizontalBorder
    }

    private fun alignOfHF(b: PdfTextBlock): HFAlign {
        val cx = b.rect.centerX()
        return when {
            cx < 0.34f -> HFAlign.LEFT
            cx > 0.66f -> HFAlign.RIGHT
            else -> HFAlign.CENTER
        }
    }

    suspend fun detectHeaderFooter(file: File): DetectedHeaderFooter = withContext(Dispatchers.IO) {
        runCatching {
            val pageCount = PDDocument.load(file).use { it.numberOfPages }
            if (pageCount <= 0) return@runCatching DetectedHeaderFooter()
            val sampleIndices = if (pageCount <= 6) {
                (0 until pageCount).toList()
            } else {
                listOf(0, 1, 2, pageCount / 2, pageCount - 2, pageCount - 1).distinct()
            }
            val topLimit = if (pageCount == 1) 0.08f else 0.18f
            val botLimit = if (pageCount == 1) 0.92f else 0.84f
            val topBlocks = mutableListOf<Pair<Int, PdfTextBlock>>()
            val botBlocks = mutableListOf<Pair<Int, PdfTextBlock>>()
            for (p in sampleIndices) {
                val blocks = extractTextBlocks(file, p)
                blocks.filter { it.rect.centerY() < topLimit && it.text.isNotBlank() }
                    .forEach { topBlocks.add(p to it) }
                blocks.filter { it.rect.centerY() > botLimit && it.text.isNotBlank() }
                    .forEach { botBlocks.add(p to it) }
            }

            val minRepeatPages = if (pageCount > 1) 2 else 1
            var detectedFmt = PageNumberFormat.NONE
            var numInHeader = false
            var numAlign = HFAlign.CENTER

            fun pickSlotText(blocks: List<Pair<Int, PdfTextBlock>>, align: HFAlign, inHeader: Boolean): String {
                val slot = blocks.filter { alignOfHF(it.second) == align }
                if (slot.isEmpty()) return ""

                val numPages = slot.mapNotNull { (p, b) -> matchNumberFormat(b.text)?.let { p to it } }
                if (numPages.map { it.first }.distinct().size >= minRepeatPages && detectedFmt == PageNumberFormat.NONE) {
                    detectedFmt = numPages.groupingBy { it.second }.eachCount().maxByOrNull { it.value }?.key ?: PageNumberFormat.NONE
                    numInHeader = inHeader
                    numAlign = align
                }

                val nonNum = slot.filter { matchNumberFormat(it.second.text) == null }
                if (nonNum.isEmpty()) return ""
                // Only detect text that repeats across >= minRepeatPages distinct pages
                val byTextPages = nonNum.groupBy({ it.second.text.trim() }, { it.first })
                return byTextPages
                    .filter { (_, pages) -> pages.distinct().size >= minRepeatPages }
                    .maxByOrNull { (_, pages) -> pages.distinct().size }
                    ?.key ?: ""
            }

            val hL = pickSlotText(topBlocks, HFAlign.LEFT, true)
            val hC = pickSlotText(topBlocks, HFAlign.CENTER, true)
            val hR = pickSlotText(topBlocks, HFAlign.RIGHT, true)
            val fL = pickSlotText(botBlocks, HFAlign.LEFT, false)
            val fC = pickSlotText(botBlocks, HFAlign.CENTER, false)
            val fR = pickSlotText(botBlocks, HFAlign.RIGHT, false)

            val hasHeaderText = hL.isNotBlank() || hC.isNotBlank() || hR.isNotBlank() ||
                (detectedFmt != PageNumberFormat.NONE && numInHeader)
            val hasFooterText = fL.isNotBlank() || fC.isNotBlank() || fR.isNotBlank() ||
                (detectedFmt != PageNumberFormat.NONE && !numInHeader)

            val topObjs = mutableListOf<Pair<Int, PdfGraphicObject>>()
            val botObjs = mutableListOf<Pair<Int, PdfGraphicObject>>()
            for (p in sampleIndices) {
                val objs = extractGraphicObjects(file, p)
                objs.filter { !isPageBorderObject(it) && it.rect.centerY() < topLimit }.forEach { topObjs.add(p to it) }
                objs.filter { !isPageBorderObject(it) && it.rect.centerY() > botLimit }.forEach { botObjs.add(p to it) }
            }
            fun repeatingObjList(list: List<Pair<Int, PdfGraphicObject>>): List<PdfGraphicObject> {
                if (list.isEmpty()) return emptyList()
                if (pageCount == 1) return list.map { it.second }
                val clusters = mutableListOf<Pair<PdfGraphicObject, MutableSet<Int>>>()
                for ((p, obj) in list) {
                    val match = clusters.firstOrNull { (rep, _) ->
                        rep.label == obj.label &&
                            kotlin.math.abs(rep.rect.left - obj.rect.left) < 0.025f &&
                            kotlin.math.abs(rep.rect.top - obj.rect.top) < 0.025f &&
                            kotlin.math.abs(rep.rect.right - obj.rect.right) < 0.025f &&
                            kotlin.math.abs(rep.rect.bottom - obj.rect.bottom) < 0.025f
                    }
                    if (match != null) match.second.add(p) else clusters.add(obj to mutableSetOf(p))
                }
                return clusters.filter { it.second.size >= 2 }.map { it.first }
            }
            val repeatingTopObjs = repeatingObjList(topObjs)
            val repeatingBotObjs = repeatingObjList(botObjs)
            val hObjCount = repeatingTopObjs.size
            val fObjCount = repeatingBotObjs.size

            val repeatingHeaderTexts = topBlocks
                .groupBy({ it.second.text.trim() }, { it.first })
                .filter { (_, pages) -> pages.distinct().size >= minRepeatPages }
                .keys
            val repeatingFooterTexts = botBlocks
                .groupBy({ it.second.text.trim() }, { it.first })
                .filter { (_, pages) -> pages.distinct().size >= minRepeatPages }
                .keys

            val maxHeaderTextBot = topBlocks
                .filter { (_, b) -> b.text.trim() in repeatingHeaderTexts || (numInHeader && detectedFmt != PageNumberFormat.NONE && matchNumberFormat(b.text) != null) }
                .maxOfOrNull { it.second.rect.bottom } ?: 0f
            val maxHeaderObjBot = repeatingTopObjs.maxOfOrNull { it.rect.bottom } ?: 0f
            val maxHeaderBot = maxOf(maxHeaderTextBot, maxHeaderObjBot)
            val headerBottomNorm = if (maxHeaderBot > 0f) (maxHeaderBot + 0.012f).coerceIn(0.06f, 0.24f) else 0.11f

            val minFooterTextTop = botBlocks
                .filter { (_, b) -> b.text.trim() in repeatingFooterTexts || (!numInHeader && detectedFmt != PageNumberFormat.NONE && matchNumberFormat(b.text) != null) }
                .minOfOrNull { it.second.rect.top } ?: 1f
            val minFooterObjTop = repeatingBotObjs.minOfOrNull { it.rect.top } ?: 1f
            val minFooterTop = minOf(minFooterTextTop, minFooterObjTop)
            val footerTopNorm = if (minFooterTop < 1f) (minFooterTop - 0.012f).coerceIn(0.76f, 0.94f) else 0.89f

            DetectedHeaderFooter(
                hasHeader = hasHeaderText || hObjCount > 0,
                hasFooter = hasFooterText || fObjCount > 0,
                headerLeft = hL,
                headerCenter = hC,
                headerRight = hR,
                footerLeft = fL,
                footerCenter = fC,
                footerRight = fR,
                detectedNumberFormat = detectedFmt,
                numberInHeader = numInHeader,
                numberAlign = numAlign,
                headerObjectCount = hObjCount,
                footerObjectCount = fObjCount,
                headerBottomNorm = headerBottomNorm,
                footerTopNorm = footerTopNorm
            )
        }.getOrDefault(DetectedHeaderFooter())
    }

    private suspend fun collectDetectedMarginRects(
        file: File,
        pageCount: Int,
        includeHeader: Boolean,
        includeFooter: Boolean
    ): Map<Int, List<RectF>> {
        if (!includeHeader && !includeFooter) return emptyMap()
        val det = detectHeaderFooter(file)
        val headerTexts = setOf(det.headerLeft, det.headerCenter, det.headerRight).filter { it.isNotBlank() }.toSet()
        val footerTexts = setOf(det.footerLeft, det.footerCenter, det.footerRight).filter { it.isNotBlank() }.toSet()
        val hasHeaderNum = det.detectedNumberFormat != PageNumberFormat.NONE && det.numberInHeader
        val hasFooterNum = det.detectedNumberFormat != PageNumberFormat.NONE && !det.numberInHeader
        val topLimit = if (pageCount == 1) 0.08f else 0.18f
        val botLimit = if (pageCount == 1) 0.92f else 0.84f

        val rectsByPage = mutableMapOf<Int, List<RectF>>()
        for (p in 0 until pageCount) {
            val blocks = extractTextBlocks(file, p)
            val rects = blocks.filter { b ->
                val t = b.text.trim()
                val inHeader = includeHeader && det.hasHeader && b.rect.centerY() < topLimit &&
                    (t in headerTexts || (hasHeaderNum && matchNumberFormat(t) != null))
                val inFooter = includeFooter && det.hasFooter && b.rect.centerY() > botLimit &&
                    (t in footerTexts || (hasFooterNum && matchNumberFormat(t) != null))
                inHeader || inFooter
            }.map { b ->
                RectF(
                    (b.rect.left - 0.01f).coerceAtLeast(0f),
                    (b.rect.top - 0.008f).coerceAtLeast(0f),
                    (b.rect.right + 0.01f).coerceAtMost(1f),
                    (b.rect.bottom + 0.008f).coerceAtMost(1f)
                )
            }
            if (rects.isNotEmpty()) rectsByPage[p] = rects
        }
        return rectsByPage
    }

    private suspend fun collectDetectedMarginObjects(
        file: File,
        pageCount: Int,
        includeHeader: Boolean,
        includeFooter: Boolean
    ): Map<Int, List<PdfGraphicObject>> {
        if (!includeHeader && !includeFooter) return emptyMap()
        val topLimit = if (pageCount == 1) 0.08f else 0.18f
        val botLimit = if (pageCount == 1) 0.92f else 0.84f
        val sampleIndices = if (pageCount <= 6) (0 until pageCount).toList()
        else listOf(0, 1, 2, pageCount / 2, pageCount - 2, pageCount - 1).distinct()

        val minRepeat = if (pageCount > 1) 2 else 1
        val headerReps = mutableListOf<Pair<PdfGraphicObject, MutableSet<Int>>>()
        val footerReps = mutableListOf<Pair<PdfGraphicObject, MutableSet<Int>>>()
        for (p in sampleIndices) {
            val objs = extractGraphicObjects(file, p)
            for (obj in objs) {
                if (isPageBorderObject(obj)) continue
                val targetList = when {
                    includeHeader && obj.rect.centerY() < topLimit -> headerReps
                    includeFooter && obj.rect.centerY() > botLimit -> footerReps
                    else -> null
                } ?: continue
                val match = targetList.firstOrNull { (rep, _) ->
                    rep.label == obj.label &&
                        kotlin.math.abs(rep.rect.left - obj.rect.left) < 0.025f &&
                        kotlin.math.abs(rep.rect.top - obj.rect.top) < 0.025f &&
                        kotlin.math.abs(rep.rect.right - obj.rect.right) < 0.025f &&
                        kotlin.math.abs(rep.rect.bottom - obj.rect.bottom) < 0.025f
                }
                if (match != null) match.second.add(p) else targetList.add(obj to mutableSetOf(p))
            }
        }
        val validHeaderReps = headerReps.filter { it.second.size >= minRepeat }.map { it.first }
        val validFooterReps = footerReps.filter { it.second.size >= minRepeat }.map { it.first }
        if (validHeaderReps.isEmpty() && validFooterReps.isEmpty()) return emptyMap()

        val out = mutableMapOf<Int, List<PdfGraphicObject>>()
        for (p in 0 until pageCount) {
            val objs = extractGraphicObjects(file, p)
            val matched = objs.filter { obj ->
                val list = when {
                    includeHeader && obj.rect.centerY() < topLimit -> validHeaderReps
                    includeFooter && obj.rect.centerY() > botLimit -> validFooterReps
                    else -> emptyList()
                }
                list.any { rep ->
                    rep.label == obj.label &&
                        kotlin.math.abs(rep.rect.left - obj.rect.left) < 0.025f &&
                        kotlin.math.abs(rep.rect.top - obj.rect.top) < 0.025f &&
                        kotlin.math.abs(rep.rect.right - obj.rect.right) < 0.025f &&
                        kotlin.math.abs(rep.rect.bottom - obj.rect.bottom) < 0.025f
                }
            }
            if (matched.isNotEmpty()) out[p] = matched
        }
        return out
    }

    suspend fun buildRemoveHeaderFooterOverlays(
        file: File,
        removeHeader: Boolean,
        removeFooter: Boolean
    ): List<PdfOverlay> = withContext(Dispatchers.IO) {
        runCatching {
            if (!removeHeader && !removeFooter) return@runCatching emptyList()
            val pageCount = PDDocument.load(file).use { it.numberOfPages }
            val rectsByPage = collectDetectedMarginRects(file, pageCount, removeHeader, removeFooter)
            val objsByPage = collectDetectedMarginObjects(file, pageCount, removeHeader, removeFooter)
            val result = mutableListOf<PdfOverlay>()
            for ((p, rects) in rectsByPage) {
                rects.forEachIndexed { idx, r ->
                    val id = "hf_rm_${p}_${idx}_${System.currentTimeMillis()}"
                    result.add(
                        PdfOverlay.ReplaceTextBlock(
                            id = id,
                            pageIndex = p,
                            blockId = id,
                            originalRect = r,
                            targetRect = r,
                            newText = ""
                        )
                    )
                }
            }
            for ((p, objs) in objsByPage) {
                for (obj in objs) {
                    result.add(
                        PdfOverlay.MoveGraphicObject(
                            id = "hf_rm_obj_${obj.id}",
                            pageIndex = p,
                            objectId = obj.id,
                            originalRect = obj.rect,
                            targetRect = obj.rect,
                            fillColorArgb = obj.fillColorArgb,
                            strokeColorArgb = obj.strokeColorArgb,
                            isDeleted = true
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    suspend fun buildApplyHeaderFooterOverlays(
        file: File,
        config: HeaderFooterConfig
    ): List<PdfOverlay> = withContext(Dispatchers.IO) {
        runCatching {
            val pageCount = PDDocument.load(file).use { it.numberOfPages }
            val hasNewHeader = config.applyHeader && (config.headerLeft.isNotBlank() || config.headerCenter.isNotBlank() ||
                config.headerRight.isNotBlank() || (config.pageNumberFormat != PageNumberFormat.NONE && config.pageNumberInHeader) ||
                config.showDividerLine || !config.logoImagePath.isNullOrBlank())
            val hasNewFooter = config.applyFooter && (config.footerLeft.isNotBlank() || config.footerCenter.isNotBlank() ||
                config.footerRight.isNotBlank() || (config.pageNumberFormat != PageNumberFormat.NONE && !config.pageNumberInHeader) ||
                config.showDividerLine || !config.logoImagePath.isNullOrBlank())
            val rectsByPage = collectDetectedMarginRects(file, pageCount, includeHeader = hasNewHeader, includeFooter = hasNewFooter)

            val targetPages = parsePageRange(config.pageRange, pageCount)
            val activePages = targetPages.filterNot { config.skipFirstPage && it == 0 }
            val totalDisplay = activePages.size.coerceAtLeast(1)
            val result = mutableListOf<PdfOverlay>()

            val pageWidthPt = 595f
            val pageHeightPt = 842f
            val marginXNorm = (config.sideMarginPt.coerceIn(14f, 96f) / pageWidthPt).coerceIn(0.02f, 0.18f)
            val topYNorm = (config.marginPt.coerceIn(12f, 64f) / pageHeightPt).coerceIn(0.014f, 0.09f)
            val botYNorm = (1f - (config.marginPt.coerceIn(12f, 64f) / pageHeightPt) - 0.024f).coerceIn(0.87f, 0.965f)
            val boxHNorm = 0.032f

            var logoAspect = 0.5f
            val logoPath = config.logoImagePath
            if (!logoPath.isNullOrBlank()) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(logoPath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    logoAspect = (opts.outHeight.toFloat() / opts.outWidth.toFloat()) * (pageWidthPt / pageHeightPt)
                }
            }

            var pageSeq = 0
            for (p in 0 until pageCount) {
                if (p !in targetPages) continue
                rectsByPage[p]?.forEachIndexed { idx, r ->
                    val rmId = "hf_rm_${p}_${idx}_${System.currentTimeMillis()}"
                    result.add(
                        PdfOverlay.ReplaceTextBlock(
                            id = rmId,
                            pageIndex = p,
                            blockId = rmId,
                            originalRect = r,
                            targetRect = r,
                            newText = ""
                        )
                    )
                }
                if (config.skipFirstPage && p == 0) continue

                val displayNum = config.startNumber + pageSeq
                pageSeq++
                val numStr = formatPageNumber(displayNum, totalDisplay, config.pageNumberFormat)

                val slots = mutableListOf<Pair<String, Triple<String, Float, PdfTextAlign>>>()
                if (config.applyHeader) {
                    slots.add("hl" to Triple(resolveSlot(config.headerLeft, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.LEFT), topYNorm, PdfTextAlign.LEFT))
                    slots.add("hc" to Triple(resolveSlot(config.headerCenter, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.CENTER), topYNorm, PdfTextAlign.CENTER))
                    slots.add("hr" to Triple(resolveSlot(config.headerRight, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.RIGHT), topYNorm, PdfTextAlign.RIGHT))
                }
                if (config.applyFooter) {
                    slots.add("fl" to Triple(resolveSlot(config.footerLeft, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.LEFT), botYNorm, PdfTextAlign.LEFT))
                    slots.add("fc" to Triple(resolveSlot(config.footerCenter, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.CENTER), botYNorm, PdfTextAlign.CENTER))
                    slots.add("fr" to Triple(resolveSlot(config.footerRight, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.RIGHT), botYNorm, PdfTextAlign.RIGHT))
                }
                for ((tag, info) in slots) {
                    val (txt, yTop, align) = info
                    val clean = sanitizePdfText(txt.trim())
                    if (clean.isBlank()) continue
                    val targetRect = when (align) {
                        PdfTextAlign.LEFT -> RectF(marginXNorm, yTop, 0.45f, yTop + boxHNorm)
                        PdfTextAlign.CENTER -> RectF(0.20f, yTop, 0.80f, yTop + boxHNorm)
                        PdfTextAlign.RIGHT -> RectF(0.55f, yTop, 1f - marginXNorm, yTop + boxHNorm)
                        else -> RectF(marginXNorm, yTop, 1f - marginXNorm, yTop + boxHNorm)
                    }
                    val addId = "hf_add_${p}_$tag"
                    result.add(
                        PdfOverlay.ReplaceTextBlock(
                            id = addId,
                            pageIndex = p,
                            blockId = addId,
                            originalRect = RectF(0f, 0f, 0f, 0f),
                            targetRect = targetRect,
                            newText = clean,
                            fontName = "Arial",
                            fontSizePt = config.fontSizePt.coerceIn(7f, 20f),
                            isBold = config.isBold,
                            isItalic = config.isItalic,
                            alignment = align,
                            colorArgb = config.colorArgb
                        )
                    )
                }

                if (config.showDividerLine) {
                    val lineTag = if (config.applyHeader && !config.applyFooter) "h" else if (!config.applyHeader && config.applyFooter) "f" else "hf"
                    if (config.applyHeader) {
                        val lineY = (topYNorm + 0.036f).coerceIn(0.03f, 0.11f)
                        result.add(
                            PdfOverlay.InkStroke(
                                id = "hf_line_h_$p",
                                pageIndex = p,
                                points = listOf(marginXNorm to lineY, (1f - marginXNorm) to lineY),
                                colorArgb = config.dividerColorArgb,
                                strokeWidthNorm = 0.002f
                            )
                        )
                    }
                    if (config.applyFooter && lineTag != "h") {
                        val lineY = (botYNorm - 0.008f).coerceIn(0.86f, 0.96f)
                        result.add(
                            PdfOverlay.InkStroke(
                                id = "hf_line_f_$p",
                                pageIndex = p,
                                points = listOf(marginXNorm to lineY, (1f - marginXNorm) to lineY),
                                colorArgb = config.dividerColorArgb,
                                strokeWidthNorm = 0.002f
                            )
                        )
                    }
                }

                if (!logoPath.isNullOrBlank()) {
                    val bw = config.logoWidthNorm.coerceIn(0.06f, 0.28f)
                    val bh = (bw * logoAspect).coerceIn(0.025f, 0.08f)
                    val lx = when (config.logoAlign) {
                        HFAlign.LEFT -> marginXNorm
                        HFAlign.CENTER -> (0.5f - bw / 2f)
                        HFAlign.RIGHT -> (1f - marginXNorm - bw)
                    }.coerceIn(0.02f, 1f - bw - 0.02f)
                    val ly = if (config.logoInHeader) topYNorm else (botYNorm - (bh - boxHNorm).coerceAtLeast(0f))
                    val prefix = if (config.logoInHeader) "hf_logo_h_$p" else "hf_logo_f_$p"
                    result.add(
                        PdfOverlay.ImageOverlay(
                            id = prefix,
                            pageIndex = p,
                            rect = RectF(lx, ly.coerceIn(0.01f, 0.98f - bh), lx + bw, (ly + bh).coerceAtMost(0.99f)),
                            imagePath = logoPath,
                            isSignature = false
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    suspend fun removeHeaderFooter(
        file: File,
        removeHeader: Boolean,
        removeFooter: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!removeHeader && !removeFooter) return@runCatching file
            val pageCount = PDDocument.load(file).use { it.numberOfPages }
            val rectsByPage = collectDetectedMarginRects(file, pageCount, removeHeader, removeFooter)
            if (rectsByPage.isEmpty()) return@runCatching file
            val tempOut = File(context.cacheDir, "tmp_hf_rm_${System.currentTimeMillis()}.pdf")
            PDDocument.load(file).use { doc ->
                for ((p, rects) in rectsByPage) {
                    if (p in 0 until doc.numberOfPages) {
                        stripTextInRects(doc, doc.getPage(p), rects)
                    }
                }
                doc.save(tempOut)
            }
            tempOut.copyTo(file, overwrite = true)
            tempOut.delete()
            file
        }
    }

    suspend fun applyHeaderFooter(file: File, config: HeaderFooterConfig): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val pageCount = PDDocument.load(file).use { it.numberOfPages }
            val hasNewHeader = config.headerLeft.isNotBlank() || config.headerCenter.isNotBlank() ||
                config.headerRight.isNotBlank() || (config.pageNumberFormat != PageNumberFormat.NONE && config.pageNumberInHeader)
            val hasNewFooter = config.footerLeft.isNotBlank() || config.footerCenter.isNotBlank() ||
                config.footerRight.isNotBlank() || (config.pageNumberFormat != PageNumberFormat.NONE && !config.pageNumberInHeader)
            val rectsByPage = collectDetectedMarginRects(file, pageCount, includeHeader = hasNewHeader, includeFooter = hasNewFooter)

            val tempOut = File(context.cacheDir, "tmp_hf_${System.currentTimeMillis()}.pdf")
            PDDocument.load(file).use { doc ->
                val targetPages = parsePageRange(config.pageRange, doc.numberOfPages)
                val activePages = targetPages.filterNot { config.skipFirstPage && it == 0 }
                val totalDisplay = activePages.size.coerceAtLeast(1)
                var pageSeq = 0
                for (p in 0 until doc.numberOfPages) {
                    if (p !in targetPages) continue
                    val page = doc.getPage(p)
                    rectsByPage[p]?.let { rects ->
                        stripTextInRects(doc, page, rects)
                    }
                    if (config.skipFirstPage && p == 0) continue

                    val displayNum = config.startNumber + pageSeq
                    pageSeq++
                    val numStr = formatPageNumber(displayNum, totalDisplay, config.pageNumberFormat)

                    val hLeft = resolveSlot(config.headerLeft, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.LEFT)
                    val hCenter = resolveSlot(config.headerCenter, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.CENTER)
                    val hRight = resolveSlot(config.headerRight, numStr, config.pageNumberInHeader && config.pageNumberAlign == HFAlign.RIGHT)

                    val fLeft = resolveSlot(config.footerLeft, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.LEFT)
                    val fCenter = resolveSlot(config.footerCenter, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.CENTER)
                    val fRight = resolveSlot(config.footerRight, numStr, !config.pageNumberInHeader && config.pageNumberAlign == HFAlign.RIGHT)

                    if (listOf(hLeft, hCenter, hRight, fLeft, fCenter, fRight).all { it.isBlank() }) continue

                    val mediaBox = page.cropBox ?: page.mediaBox
                    val pw = mediaBox.width
                    val ph = mediaBox.height
                    val font = when {
                        config.isBold && config.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                        config.isBold -> PDType1Font.HELVETICA_BOLD
                        config.isItalic -> PDType1Font.HELVETICA_OBLIQUE
                        else -> PDType1Font.HELVETICA
                    }
                    val fontSize = config.fontSizePt.coerceIn(7f, 20f)
                    val marginX = 36f
                    val marginY = config.marginPt.coerceIn(12f, 56f)
                    val headerY = (ph - marginY).coerceIn(marginY, ph - 10f)
                    val footerY = (marginY - fontSize * 0.25f).coerceAtLeast(8f)

                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        setNonStrokingColor(cs, config.colorArgb)
                        cs.setFont(font, fontSize)

                        fun drawSlot(txt: String, y: Float, align: HFAlign) {
                            val clean = sanitizePdfText(txt.trim())
                            if (clean.isBlank()) return
                            val tw = (font.getStringWidth(clean) / 1000f) * fontSize
                            val x = when (align) {
                                HFAlign.LEFT -> marginX
                                HFAlign.CENTER -> ((pw - tw) / 2f).coerceAtLeast(marginX)
                                HFAlign.RIGHT -> (pw - marginX - tw).coerceAtLeast(marginX)
                            }
                            cs.beginText()
                            cs.setTextMatrix(Matrix.getTranslateInstance(x, y))
                            cs.showText(clean)
                            cs.endText()
                        }

                        drawSlot(hLeft, headerY, HFAlign.LEFT)
                        drawSlot(hCenter, headerY, HFAlign.CENTER)
                        drawSlot(hRight, headerY, HFAlign.RIGHT)
                        drawSlot(fLeft, footerY, HFAlign.LEFT)
                        drawSlot(fCenter, footerY, HFAlign.CENTER)
                        drawSlot(fRight, footerY, HFAlign.RIGHT)
                    }
                }
                doc.save(tempOut)
            }
            tempOut.copyTo(file, overwrite = true)
            tempOut.delete()
            file
        }
    }

    private fun parsePageRange(rangeText: String, pageCount: Int): Set<Int> {
        val trimmed = rangeText.trim()
        if (trimmed.isBlank()) return (0 until pageCount).toSet()
        val result = linkedSetOf<Int>()
        for (part in trimmed.split(",")) {
            val token = part.trim()
            if (token.isEmpty()) continue
            if ("-" in token) {
                val bounds = token.split("-", limit = 2)
                val s = bounds[0].trim().toIntOrNull() ?: continue
                val e = bounds[1].trim().toIntOrNull() ?: continue
                val lo = minOf(s, e).coerceIn(1, pageCount)
                val hi = maxOf(s, e).coerceIn(1, pageCount)
                for (p in lo..hi) result.add(p - 1)
            } else {
                val p = token.toIntOrNull() ?: continue
                if (p in 1..pageCount) result.add(p - 1)
            }
        }
        return if (result.isEmpty()) (0 until pageCount).toSet() else result
    }

    private fun resolveSlot(base: String, numStr: String, hasNum: Boolean): String {
        if (!hasNum || numStr.isBlank()) return base
        return if (base.isBlank()) numStr else "$base  $numStr"
    }

    fun formatPageNumber(num: Int, total: Int, fmt: PageNumberFormat): String {
        return when (fmt) {
            PageNumberFormat.NONE -> ""
            PageNumberFormat.PLAIN -> "$num"
            PageNumberFormat.PAGE_X -> "Page $num"
            PageNumberFormat.PAGE_X_OF_N -> "Page $num of $total"
            PageNumberFormat.X_SLASH_N -> "$num / $total"
            PageNumberFormat.ROMAN -> toRoman(num)
        }
    }

    private fun toRoman(n: Int): String {
        if (n <= 0) return n.toString()
        val vals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val syms = arrayOf("m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i")
        var rem = n
        val sb = StringBuilder()
        for (i in vals.indices) {
            while (rem >= vals[i]) {
                rem -= vals[i]
                sb.append(syms[i])
            }
        }
        return sb.toString()
    }

    suspend fun extractLinks(file: File, pageIndex: Int): List<PdfLinkAnnotation> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(file).use { doc ->
                if (pageIndex !in 0 until doc.numberOfPages) return@use emptyList()
                val page = doc.getPage(pageIndex)
                val pw = page.mediaBox.width.coerceAtLeast(1f)
                val ph = page.mediaBox.height.coerceAtLeast(1f)
                val out = mutableListOf<PdfLinkAnnotation>()
                page.annotations.orEmpty().forEachIndexed { idx, ann ->
                    if (ann is PDAnnotationLink) {
                        val r = ann.rectangle ?: return@forEachIndexed
                        val rectNorm = RectF(
                            (r.lowerLeftX / pw).coerceIn(0f, 1f),
                            (1f - r.upperRightY / ph).coerceIn(0f, 1f),
                            (r.upperRightX / pw).coerceIn(0f, 1f),
                            (1f - r.lowerLeftY / ph).coerceIn(0f, 1f)
                        )
                        val action = ann.action
                        var targetType = PdfLinkTargetType.URL
                        var url = ""
                        var targetPage = 0
                        when (action) {
                            is PDActionURI -> {
                                targetType = PdfLinkTargetType.URL
                                url = action.uri.orEmpty()
                            }
                            is PDActionGoTo -> {
                                targetType = PdfLinkTargetType.PAGE
                                val dest = action.destination
                                val destPage = (dest as? com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination)?.page
                                targetPage = if (destPage != null) doc.pages.indexOf(destPage).coerceAtLeast(0) else 0
                            }
                            else -> {
                                val dest = ann.destination
                                if (dest is com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination) {
                                    targetType = PdfLinkTargetType.PAGE
                                    val destPage = dest.page
                                    targetPage = if (destPage != null) doc.pages.indexOf(destPage).coerceAtLeast(0) else 0
                                }
                            }
                        }
                        val styleStr = ann.cosObject.getString("ProPdfLinkStyle") ?: ""
                        val style = runCatching { PdfLinkStyle.valueOf(styleStr) }.getOrElse {
                            val bw = ann.borderStyle?.width ?: 0f
                            if (bw > 0f) PdfLinkStyle.BOX else PdfLinkStyle.INVISIBLE
                        }
                        val col = ann.cosObject.getInt("ProPdfLinkColor", 0xFF2563EB.toInt())
                        val lbl = ann.cosObject.getString("ProPdfLinkLabel").orEmpty()
                        val id = ann.annotationName?.takeIf { it.isNotBlank() } ?: "lnk_${pageIndex}_$idx"
                        out.add(
                            PdfLinkAnnotation(
                                id = id,
                                pageIndex = pageIndex,
                                rect = rectNorm,
                                targetType = targetType,
                                url = url,
                                targetPage = targetPage,
                                labelText = lbl,
                                style = style,
                                colorArgb = col
                            )
                        )
                    }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun removeMatchingLinkAnnotation(
        page: PDPage,
        linkId: String?,
        origRect: RectF?
    ) {
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)
        val current = page.annotations.orEmpty().toList()
        val remaining = current.filterNot { ann ->
            if (ann !is PDAnnotationLink) return@filterNot false
            if (!linkId.isNullOrBlank() && ann.annotationName == linkId) return@filterNot true
            if (origRect == null) return@filterNot false
            val r = ann.rectangle ?: return@filterNot false
            val rn = RectF(
                (r.lowerLeftX / pw).coerceIn(0f, 1f),
                (1f - r.upperRightY / ph).coerceIn(0f, 1f),
                (r.upperRightX / pw).coerceIn(0f, 1f),
                (1f - r.lowerLeftY / ph).coerceIn(0f, 1f)
            )
            val closeMatch = kotlin.math.abs(rn.left - origRect.left) < 0.03f &&
                kotlin.math.abs(rn.top - origRect.top) < 0.03f &&
                kotlin.math.abs(rn.right - origRect.right) < 0.04f
            val overlapMatch = RectF.intersects(rn, origRect) &&
                kotlin.math.abs(rn.centerX() - origRect.centerX()) < 0.05f &&
                kotlin.math.abs(rn.centerY() - origRect.centerY()) < 0.03f
            closeMatch || overlapMatch
        }
        if (remaining.size != current.size) {
            page.annotations = remaining.toMutableList()
        }
    }

    private fun applyLinkInDoc(
        doc: PDDocument,
        link: PdfLinkAnnotation,
        originalRect: RectF?
    ) {
        val pIdx = link.pageIndex
        if (pIdx !in 0 until doc.numberOfPages) return
        val page = doc.getPage(pIdx)
        val pw = page.mediaBox.width
        val ph = page.mediaBox.height
        val oldRect = originalRect ?: link.rect
        removeMatchingLinkAnnotation(page, link.id, oldRect)
        stripGraphicsInRects(doc, page, listOf(oldRect))
        val linkAnn = PDAnnotationLink().apply {
            annotationName = link.id.ifBlank { "lnk_${pIdx}_${System.currentTimeMillis()}" }
            val lx = link.rect.left.coerceIn(0f, 0.98f) * pw
            val rx = link.rect.right.coerceIn(link.rect.left + 0.02f, 1f) * pw
            val topY = (1f - link.rect.top.coerceIn(0f, 0.98f)) * ph
            val botY = (1f - link.rect.bottom.coerceIn(link.rect.top + 0.01f, 1f)) * ph
            rectangle = PDRectangle(lx, botY, (rx - lx).coerceAtLeast(10f), (topY - botY).coerceAtLeast(8f))
            if (link.targetType == PdfLinkTargetType.URL) {
                val cleanUrl = link.url.trim().let {
                    if (it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("mailto:", true)) it
                    else "https://$it"
                }
                action = PDActionURI().apply { uri = cleanUrl }
            } else {
                val tgtIdx = link.targetPage.coerceIn(0, doc.numberOfPages - 1)
                val dest = PDPageFitWidthDestination().apply {
                    this.page = doc.getPage(tgtIdx)
                }
                action = PDActionGoTo().apply { destination = dest }
            }
            val r = Color.red(link.colorArgb) / 255f
            val g = Color.green(link.colorArgb) / 255f
            val b = Color.blue(link.colorArgb) / 255f
            color = PDColor(floatArrayOf(r, g, b), PDDeviceRGB.INSTANCE)
            borderStyle = PDBorderStyleDictionary().apply {
                width = if (link.style == PdfLinkStyle.BOX) 1.5f else 0f
            }
            cosObject.setString("ProPdfLinkStyle", link.style.name)
            cosObject.setInt("ProPdfLinkColor", link.colorArgb)
            if (link.labelText.isNotBlank()) {
                cosObject.setString("ProPdfLinkLabel", link.labelText)
            }
        }
        page.annotations.add(linkAnn)

        if (link.style != PdfLinkStyle.INVISIBLE || link.labelText.isNotBlank()) {
            val lx = link.rect.left.coerceIn(0f, 0.98f) * pw
            val rx = link.rect.right.coerceIn(link.rect.left + 0.02f, 1f) * pw
            val topY = (1f - link.rect.top.coerceIn(0f, 0.98f)) * ph
            val botY = (1f - link.rect.bottom.coerceIn(link.rect.top + 0.01f, 1f)) * ph
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                setStrokingColor(cs, link.colorArgb)
                setNonStrokingColor(cs, link.colorArgb)
                if (link.style == PdfLinkStyle.UNDERLINE) {
                    cs.setLineWidth(1.25f)
                    cs.moveTo(lx, botY + 1f)
                    cs.lineTo(rx, botY + 1f)
                    cs.stroke()
                } else if (link.style == PdfLinkStyle.BOX) {
                    cs.setLineWidth(1.25f)
                    cs.addRect(lx, botY, (rx - lx).coerceAtLeast(10f), (topY - botY).coerceAtLeast(8f))
                    cs.stroke()
                }
                if (link.labelText.isNotBlank()) {
                    val clean = link.labelText.replace(Regex("[^\\x20-\\x7E]"), " ").trim()
                    if (clean.isNotBlank()) {
                        val fs = ((topY - botY) * 0.65f).coerceIn(9f, 22f)
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, fs)
                        cs.newLineAtOffset(lx + 4f, botY + ((topY - botY) - fs) * 0.35f + 2f)
                        cs.showText(clean)
                        cs.endText()
                    }
                }
            }
        }
    }

    private fun removeLinkInDoc(
        doc: PDDocument,
        link: PdfLinkAnnotation,
        originalRect: RectF?
    ) {
        if (link.pageIndex in 0 until doc.numberOfPages) {
            val page = doc.getPage(link.pageIndex)
            val targetRect = originalRect ?: link.rect
            removeMatchingLinkAnnotation(page, link.id, targetRect)
            stripGraphicsInRects(doc, page, listOf(targetRect))
            if (link.labelText.isNotBlank()) {
                stripTextInRects(doc, page, listOf(targetRect))
            }
        }
    }

    suspend fun saveLinkAnnotation(
        sourceFile: File,
        outputFile: File,
        draft: LinkDraftConfig,
        currentPage: Int,
        targetPages: Set<Int>? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val pages = targetPages ?: setOf(currentPage.coerceIn(0, doc.numberOfPages - 1))
                for (pIdx in pages) {
                    if (pIdx !in 0 until doc.numberOfPages) continue
                    val ann = PdfLinkAnnotation(
                        id = draft.editingLinkId ?: "lnk_${pIdx}_${System.currentTimeMillis()}",
                        pageIndex = pIdx,
                        rect = RectF(draft.rect),
                        targetType = draft.targetType,
                        url = draft.url,
                        targetPage = draft.targetPage,
                        labelText = draft.labelText,
                        style = draft.style,
                        colorArgb = draft.colorArgb
                    )
                    applyLinkInDoc(doc, ann, draft.originalRect)
                }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun removeLinkAnnotation(
        sourceFile: File,
        outputFile: File,
        link: PdfLinkAnnotation
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                removeLinkInDoc(doc, link, link.rect)
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun addBookmark(
        sourceFile: File,
        outputFile: File,
        title: String,
        pageIndex: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val pIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
                val outline = doc.documentCatalog.documentOutline ?: PDDocumentOutline().also {
                    doc.documentCatalog.documentOutline = it
                }
                val dest = PDPageFitWidthDestination().apply {
                    page = doc.getPage(pIdx)
                }
                val item = PDOutlineItem().apply {
                    this.title = title.trim().ifBlank { "Page ${pIdx + 1}" }
                    this.destination = dest
                }
                outline.addLast(item)
                outline.openNode()
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun renameBookmark(
        sourceFile: File,
        outputFile: File,
        oldTitle: String,
        pageIndex: Int,
        newTitle: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val outline = doc.documentCatalog.documentOutline
                fun visit(first: PDOutlineItem?): Boolean {
                    var cur = first
                    while (cur != null) {
                        val dest = cur.destination ?: (cur.action as? PDActionGoTo)?.destination
                        val destPage = (dest as? com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination)?.page
                        val curPageIdx = if (destPage != null) doc.pages.indexOf(destPage) else -1
                        if (cur.title == oldTitle && (curPageIdx == pageIndex || curPageIdx == -1)) {
                            cur.title = newTitle.trim().ifBlank { oldTitle }
                            return true
                        }
                        if (visit(cur.firstChild)) return true
                        cur = cur.nextSibling
                    }
                    return false
                }
                visit(outline?.firstChild)
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun removeBookmark(
        sourceFile: File,
        outputFile: File,
        title: String,
        pageIndex: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val outline = doc.documentCatalog.documentOutline
                if (outline != null) {
                    val kept = mutableListOf<PDOutlineItem>()
                    var removed = false
                    var cur = outline.firstChild
                    while (cur != null) {
                        val next = cur.nextSibling
                        val dest = cur.destination ?: (cur.action as? PDActionGoTo)?.destination
                        val destPage = (dest as? com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination)?.page
                        val curPageIdx = if (destPage != null) doc.pages.indexOf(destPage) else -1
                        if (!removed && cur.title == title && (curPageIdx == pageIndex || curPageIdx == -1)) {
                            removed = true
                        } else {
                            kept.add(cur)
                        }
                        cur = next
                    }
                    if (removed) {
                        val newOutline = PDDocumentOutline()
                        kept.forEach { item ->
                            val copyItem = PDOutlineItem().apply {
                                this.title = item.title
                                this.destination = item.destination
                                this.action = item.action
                            }
                            newOutline.addLast(copyItem)
                        }
                        doc.documentCatalog.documentOutline = newOutline
                    }
                }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun detectSensitiveInfo(file: File): List<SensitiveMatch> = withContext(Dispatchers.IO) {
        val out = mutableListOf<SensitiveMatch>()
        val patterns = listOf(
            "Email" to Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"),
            "PAN / ID" to Regex("\\b[A-Z]{5}\\d{4}[A-Z]\\b"),
            "Aadhaar / 12-Digit" to Regex("\\b\\d{4}[\\s-]\\d{4}[\\s-]\\d{4}\\b"),
            "SSN" to Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b"),
            "Phone" to Regex("(?:\\+?\\d{1,3}[\\s-]?)?(?:\\(?\\d{3,5}\\)?[\\s-]?)\\d{5,8}\\b")
        )
        runCatching {
            val pageCount = getPageCount(file)
            for (pageIdx in 0 until pageCount) {
                val blocks = extractTextBlocks(file, pageIdx)
                blocks.forEach { blk ->
                    val txt = blk.text
                    for ((label, rx) in patterns) {
                        rx.findAll(txt).forEach { m ->
                            val value = m.value.trim()
                            if (value.length < 5) return@forEach
                            if (label == "Phone" && value.count { it.isDigit() } < 8) return@forEach
                            val charBoxes = if (blk.charRects.size == txt.length) {
                                blk.charRects.subList(m.range.first, (m.range.last + 1).coerceAtMost(blk.charRects.size))
                            } else emptyList()
                            val rect = if (charBoxes.isNotEmpty()) {
                                RectF(
                                    charBoxes.minOf { it.left },
                                    charBoxes.minOf { it.top },
                                    charBoxes.maxOf { it.right },
                                    charBoxes.maxOf { it.bottom }
                                )
                            } else {
                                RectF(blk.rect)
                            }
                            if (out.none { it.pageIndex == pageIdx && it.matchedText == value }) {
                                out.add(
                                    SensitiveMatch(
                                        id = "sens_${pageIdx}_${out.size}",
                                        label = label,
                                        matchedText = value,
                                        pageIndex = pageIdx,
                                        rect = rect
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        out
    }
}
