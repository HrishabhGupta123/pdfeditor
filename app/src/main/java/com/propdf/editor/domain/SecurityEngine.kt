package com.propdf.editor.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SecurityEngine {

    suspend fun protectPdf(
        sourceFile: File,
        outputFile: File,
        userPassword: String,
        ownerPassword: String,
        allowPrinting: Boolean = true,
        allowCopy: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val permissions = AccessPermission().apply {
                    setCanPrint(allowPrinting)
                    setCanExtractContent(allowCopy)
                    setCanModify(false)
                }
                val policy = StandardProtectionPolicy(
                    ownerPassword.ifBlank { userPassword },
                    userPassword,
                    permissions
                ).apply {
                    encryptionKeyLength = 256
                }
                doc.protect(policy)
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun isPdfEncrypted(sourceFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            PDDocument.load(sourceFile).use { it.isEncrypted }
        } catch (_: com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException) {
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun isPdfPasswordProtected(sourceFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            PDDocument.load(sourceFile).use { false }
        } catch (_: com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException) {
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun unlockPdf(
        sourceFile: File,
        outputFile: File,
        password: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun detectWatermark(sourceFile: File): DetectedWatermark = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                val metaRaw = runCatching {
                    doc.documentInformation?.getCustomMetadataValue("ProPdfWatermark")
                }.getOrNull()
                if (!metaRaw.isNullOrBlank()) {
                    val obj = JSONObject(metaRaw)
                    val pagesArr = obj.optJSONArray("pages")
                    val pages = mutableSetOf<Int>()
                    if (pagesArr != null) {
                        for (i in 0 until pagesArr.length()) pages.add(pagesArr.optInt(i))
                    }
                    val cfg = WatermarkConfig(
                        text = obj.optString("text", "CONFIDENTIAL"),
                        imageUri = obj.optString("imageUri", "").takeIf { it.isNotBlank() },
                        imageScale = obj.optDouble("imageScale", 0.35).toFloat(),
                        fontName = obj.optString("fontName", "Helvetica"),
                        fontSize = obj.optDouble("fontSize", 48.0).toFloat(),
                        isBold = obj.optBoolean("isBold", true),
                        isItalic = obj.optBoolean("isItalic", false),
                        opacity = obj.optDouble("opacity", 0.25).toFloat(),
                        rotationDegrees = obj.optDouble("rotationDegrees", 45.0).toFloat(),
                        colorArgb = obj.optInt("colorArgb", 0xFFDC2626.toInt()),
                        xNorm = obj.optDouble("xNorm", 0.5).toFloat(),
                        yNorm = obj.optDouble("yNorm", 0.5).toFloat(),
                        positionPreset = runCatching {
                            WatermarkPositionPreset.valueOf(obj.optString("positionPreset", "CENTER"))
                        }.getOrDefault(WatermarkPositionPreset.CENTER),
                        isTiled = obj.optBoolean("isTiled", false),
                        isBehindContent = obj.optBoolean("isBehindContent", true),
                        pageScope = runCatching {
                            WatermarkPageScope.valueOf(obj.optString("pageScope", "ALL"))
                        }.getOrDefault(WatermarkPageScope.ALL),
                        customPagesText = obj.optString("customPagesText", ""),
                        targetPages = pages.takeIf { it.isNotEmpty() }
                    )
                    val label = if (cfg.imageUri != null) "Image watermark" else "\"${cfg.text}\""
                    return@use DetectedWatermark(
                        isPresent = true,
                        summary = "Watermark detected: $label",
                        config = cfg,
                        detectedPages = pages.ifEmpty { (0 until doc.numberOfPages).toSet() }
                    )
                }

                // Heuristic detection for third-party PDF watermarks (marked /Watermark or rotated large text)
                val scanLimit = minOf(doc.numberOfPages, 8)
                val detectedPages = mutableSetOf<Int>()
                var sampleText = ""
                var sampleAngle = 45f
                var sampleSize = 48f
                var sampleFont = "Helvetica"
                var sampleBold = true
                var sampleItalic = false
                var sampleXNorm = 0.5f
                var sampleYNorm = 0.5f

                for (p in 0 until scanLimit) {
                    val page = doc.getPage(p)
                    val pw = page.mediaBox.width.coerceAtLeast(1f)
                    val ph = page.mediaBox.height.coerceAtLeast(1f)
                    val parser = PDFStreamParser(page)
                    parser.parse()
                    val tokens = parser.tokens
                    val hasMarkedWatermark = tokens.windowed(3, 1).any { w ->
                        val op = w[2] as? Operator
                        val tag = (w[0] as? COSName)?.name.orEmpty()
                        val dict = w[1] as? COSDictionary
                        val subtype = dict?.getNameAsString(COSName.SUBTYPE).orEmpty()
                        op?.name == "BDC" && (tag.contains("Watermark", true) || subtype.equals("Watermark", true))
                    }
                    if (hasMarkedWatermark) detectedPages.add(p)

                    val rotatedTexts = mutableListOf<Pair<String, Triple<Float, Float, String>>>()
                    val rotatedCoords = mutableListOf<Pair<Float, Float>>()
                    val stripper = object : PDFTextStripper() {
                        override fun processTextPosition(text: TextPosition?) {
                            if (text != null) {
                                val m = text.textMatrix
                                val angle = -Math.toDegrees(kotlin.math.atan2(m.shearY.toDouble(), m.scaleX.toDouble())).toFloat()
                                val fs = text.fontSizeInPt
                                if (kotlin.math.abs(angle) > 8f && fs >= 20f) {
                                    rotatedTexts.add(text.unicode to Triple(angle, fs, text.font?.name.orEmpty()))
                                    rotatedCoords.add((text.xDirAdj / pw).coerceIn(0.04f, 0.96f) to (text.yDirAdj / ph).coerceIn(0.04f, 0.96f))
                                }
                            }
                            super.processTextPosition(text)
                        }
                    }.apply {
                        startPage = p + 1
                        endPage = p + 1
                    }
                    runCatching { stripper.getText(doc) }
                    if (rotatedTexts.isNotEmpty()) {
                        detectedPages.add(p)
                        if (sampleText.isBlank()) {
                            sampleText = rotatedTexts.joinToString("") { it.first }.trim().take(60)
                            val firstMeta = rotatedTexts.first().second
                            sampleAngle = firstMeta.first
                            sampleSize = firstMeta.second.coerceIn(12f, 144f)
                            val rawFont = firstMeta.third
                            sampleFont = when {
                                rawFont.contains("Times", true) || rawFont.contains("Serif", true) -> "Times New Roman"
                                rawFont.contains("Courier", true) || rawFont.contains("Mono", true) -> "Courier"
                                else -> "Helvetica"
                            }
                            sampleBold = rawFont.contains("Bold", true) || rawFont.contains("Black", true) || rawFont.contains("Heavy", true)
                            sampleItalic = rawFont.contains("Italic", true) || rawFont.contains("Oblique", true)
                            if (rotatedCoords.isNotEmpty()) {
                                sampleXNorm = rotatedCoords.map { it.first }.average().toFloat().coerceIn(0.04f, 0.96f)
                                sampleYNorm = rotatedCoords.map { it.second }.average().toFloat().coerceIn(0.04f, 0.96f)
                            }
                        }
                    }
                }

                if (detectedPages.isNotEmpty()) {
                    val summary = if (sampleText.isNotBlank()) "Detected: \"$sampleText\"" else "Watermark artifact detected"
                    DetectedWatermark(
                        isPresent = true,
                        summary = summary,
                        config = WatermarkConfig(
                            text = sampleText,
                            fontName = sampleFont,
                            isBold = sampleBold,
                            isItalic = sampleItalic,
                            fontSize = sampleSize,
                            rotationDegrees = sampleAngle,
                            xNorm = sampleXNorm,
                            yNorm = sampleYNorm
                        ),
                        detectedPages = detectedPages
                    )
                } else {
                    DetectedWatermark(isPresent = false)
                }
            }
        }.getOrDefault(DetectedWatermark(isPresent = false))
    }

    internal fun removeWatermarkInDoc(doc: PDDocument, targetPages: Set<Int>? = null) {
        val pagesToClean = targetPages ?: (0 until doc.numberOfPages).toSet()
        for (p in pagesToClean) {
            if (p in 0 until doc.numberOfPages) {
                stripWatermarkFromPage(doc, doc.getPage(p))
            }
        }
        if (targetPages == null || pagesToClean.size >= doc.numberOfPages) {
            doc.documentInformation?.setCustomMetadataValue("ProPdfWatermark", null)
        }
    }

    suspend fun removeWatermark(
        sourceFile: File,
        outputFile: File,
        targetPages: Set<Int>? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                removeWatermarkInDoc(doc, targetPages)
                doc.save(outputFile)
            }
            outputFile
        }
    }

    private fun stripWatermarkFromPage(doc: PDDocument, page: PDPage): Boolean {
        var stripped = false
        runCatching {
            val parser = PDFStreamParser(page)
            parser.parse()
            val tokens = parser.tokens
            val outTokens = ArrayList<Any>(tokens.size)
            val operands = ArrayList<Any>()
            var wmDepth = 0
            val bdcTags = ArrayDeque<Boolean>()

            for (token in tokens) {
                if (token is Operator) {
                    when (token.name) {
                        "BDC" -> {
                            val tag = (operands.getOrNull(0) as? COSName)?.name.orEmpty()
                            val propOperand = operands.getOrNull(1)
                            val dict = (propOperand as? COSDictionary)
                                ?: (propOperand as? COSName)?.let { page.resources?.getProperties(it)?.cosObject }
                            val subtype = dict?.getNameAsString(COSName.SUBTYPE).orEmpty()
                            val isWm = tag.equals("ProPdfWatermark", true) ||
                                tag.contains("Watermark", true) ||
                                subtype.equals("Watermark", true)
                            bdcTags.addLast(isWm)
                            if (isWm) {
                                wmDepth++
                                stripped = true
                            } else if (wmDepth == 0) {
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            }
                        }
                        "BMC" -> {
                            val tag = (operands.getOrNull(0) as? COSName)?.name.orEmpty()
                            val isWm = tag.equals("ProPdfWatermark", true) || tag.contains("Watermark", true)
                            bdcTags.addLast(isWm)
                            if (isWm) {
                                wmDepth++
                                stripped = true
                            } else if (wmDepth == 0) {
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            }
                        }
                        "EMC" -> {
                            val wasWm = bdcTags.removeLastOrNull() == true
                            if (wasWm) {
                                wmDepth = (wmDepth - 1).coerceAtLeast(0)
                            } else if (wmDepth == 0) {
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            }
                        }
                        else -> {
                            if (wmDepth == 0) {
                                outTokens.addAll(operands)
                                outTokens.add(token)
                            }
                        }
                    }
                    operands.clear()
                } else {
                    operands.add(token)
                }
            }

            // Fallback: if no marked watermark block existed, strip rotated large text blocks inside BT..ET
            val finalTokens = if (stripped) {
                outTokens
            } else {
                stripRotatedLargeTextBlocks(outTokens).also { if (it.size != outTokens.size) stripped = true }
            }

            if (stripped) {
                val newStream = PDStream(doc)
                newStream.createOutputStream().use { fout ->
                    ContentStreamWriter(fout).writeTokens(finalTokens)
                }
                page.setContents(newStream)
            }
        }
        return stripped
    }

    private fun stripRotatedLargeTextBlocks(tokens: List<Any>): List<Any> {
        val out = ArrayList<Any>(tokens.size)
        val operands = ArrayList<Any>()
        val btBuffer = ArrayList<Any>()
        var inBt = false
        var hasRotatedTm = false
        var hasLargeFont = false
        val cmRotatedStack = ArrayDeque<Boolean>()
        var curCmRotated = false

        for (token in tokens) {
            if (token is Operator) {
                when (token.name) {
                    "q" -> {
                        cmRotatedStack.addLast(curCmRotated)
                        if (inBt) {
                            btBuffer.addAll(operands); btBuffer.add(token)
                        } else {
                            out.addAll(operands); out.add(token)
                        }
                    }
                    "Q" -> {
                        curCmRotated = cmRotatedStack.removeLastOrNull() ?: false
                        if (inBt) {
                            btBuffer.addAll(operands); btBuffer.add(token)
                        } else {
                            out.addAll(operands); out.add(token)
                        }
                    }
                    "cm" -> {
                        if (operands.size >= 4) {
                            val b = (operands[1] as? COSNumber)?.floatValue() ?: 0f
                            val c = (operands[2] as? COSNumber)?.floatValue() ?: 0f
                            if (kotlin.math.abs(b) > 0.08f || kotlin.math.abs(c) > 0.08f) {
                                curCmRotated = true
                            }
                        }
                        if (inBt) {
                            btBuffer.addAll(operands); btBuffer.add(token)
                        } else {
                            out.addAll(operands); out.add(token)
                        }
                    }
                    "BT" -> {
                        inBt = true
                        hasRotatedTm = curCmRotated
                        hasLargeFont = false
                        btBuffer.clear()
                        btBuffer.addAll(operands)
                        btBuffer.add(token)
                    }
                    "ET" -> {
                        btBuffer.addAll(operands)
                        btBuffer.add(token)
                        if (!(hasRotatedTm && hasLargeFont)) {
                            out.addAll(btBuffer)
                        }
                        btBuffer.clear()
                        inBt = false
                    }
                    else -> {
                        if (inBt) {
                            if (token.name == "Tm" && operands.size >= 4) {
                                val b = (operands[1] as? COSNumber)?.floatValue() ?: 0f
                                val c = (operands[2] as? COSNumber)?.floatValue() ?: 0f
                                if (kotlin.math.abs(b) > 0.08f || kotlin.math.abs(c) > 0.08f) {
                                    hasRotatedTm = true
                                }
                            } else if (token.name == "Tf" && operands.size >= 2) {
                                val fs = (operands[1] as? COSNumber)?.floatValue() ?: 0f
                                if (fs >= 20f) hasLargeFont = true
                            }
                            btBuffer.addAll(operands)
                            btBuffer.add(token)
                        } else {
                            out.addAll(operands)
                            out.add(token)
                        }
                    }
                }
                operands.clear()
            } else {
                operands.add(token)
            }
        }
        if (btBuffer.isNotEmpty()) out.addAll(btBuffer)
        return out
    }

    private fun resolveWatermarkFont(fontName: String, isBold: Boolean, isItalic: Boolean): PDFont {
        val lower = fontName.lowercase()
        return when {
            lower.contains("times") || lower.contains("georgia") || lower.contains("serif") -> when {
                isBold && isItalic -> PDType1Font.TIMES_BOLD_ITALIC
                isBold -> PDType1Font.TIMES_BOLD
                isItalic -> PDType1Font.TIMES_ITALIC
                else -> PDType1Font.TIMES_ROMAN
            }
            lower.contains("courier") || lower.contains("mono") -> when {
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

    internal fun applyWatermarkInDoc(
        doc: PDDocument,
        config: WatermarkConfig,
        context: Context? = null
    ) {
        val pagesToApply = config.targetPages ?: (0 until doc.numberOfPages).toSet()
                val gs = PDExtendedGraphicsState().apply {
                    nonStrokingAlphaConstant = config.opacity.coerceIn(0.05f, 1f)
                }
                val radians = Math.toRadians(config.rotationDegrees.toDouble())
                val font = resolveWatermarkFont(config.fontName, config.isBold, config.isItalic)
                val cleanText = config.text.replace(Regex("[^\\x20-\\x7E\\n]"), " ").ifBlank { "WATERMARK" }

                val wmImageBmp = if (context != null && !config.imageUri.isNullOrBlank()) {
                    runCatching {
                        context.contentResolver.openInputStream(Uri.parse(config.imageUri))?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    }.getOrNull()
                } else null
                val wmPdfImg = wmImageBmp?.let { LosslessFactory.createFromImage(doc, it) }

                for (pIdx in pagesToApply) {
                    if (pIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pIdx)
                    // Strip any prior watermark on this page before applying the updated one
                    stripWatermarkFromPage(doc, page)

                    val pw = page.mediaBox.width
                    val ph = page.mediaBox.height
                    val appendMode = if (config.isBehindContent) {
                        PDPageContentStream.AppendMode.PREPEND
                    } else {
                        PDPageContentStream.AppendMode.APPEND
                    }
                    PDPageContentStream(doc, page, appendMode, true, true).use { cs ->
                        cs.beginMarkedContent(COSName.getPDFName("ProPdfWatermark"))
                        cs.saveGraphicsState()
                        cs.setGraphicsStateParameters(gs)

                        val centers = if (config.isTiled) {
                            val dx = config.xNorm - 0.5f
                            val dy = config.yNorm - 0.5f
                            listOf(0.22f, 0.5f, 0.78f).flatMap { xn ->
                                listOf(0.2f, 0.5f, 0.8f).map { yn -> (xn + dx).coerceIn(0.05f, 0.95f) to (yn + dy).coerceIn(0.05f, 0.95f) }
                            }
                        } else {
                            listOf(config.xNorm.coerceIn(0.05f, 0.95f) to config.yNorm.coerceIn(0.05f, 0.95f))
                        }

                        if (wmPdfImg != null) {
                            val imgW = pw * config.imageScale.coerceIn(0.08f, 0.9f)
                            val imgH = imgW * (wmPdfImg.height.toFloat() / wmPdfImg.width.coerceAtLeast(1))
                            for ((xn, yn) in centers) {
                                val cx = pw * xn
                                val cy = ph * (1f - yn)
                                val m = Matrix.getRotateInstance(-radians, cx, cy)
                                cs.saveGraphicsState()
                                cs.transform(m)
                                cs.drawImage(wmPdfImg, -imgW / 2f, -imgH / 2f, imgW, imgH)
                                cs.restoreGraphicsState()
                            }
                        } else {
                            cs.setNonStrokingColor(
                                Color.red(config.colorArgb),
                                Color.green(config.colorArgb),
                                Color.blue(config.colorArgb)
                            )
                            val lines = cleanText.split('\n')
                            val lineHeight = config.fontSize * 1.2f
                            val totalH = lines.size * lineHeight
                            for ((xn, yn) in centers) {
                                val cx = pw * xn
                                val cy = ph * (1f - yn)
                                lines.forEachIndexed { idx, lineTxt ->
                                    val safeLine = lineTxt.ifEmpty { " " }
                                    val textW = font.getStringWidth(safeLine) / 1000f * config.fontSize
                                    val yOff = (totalH / 2f) - ((idx + 0.78f) * lineHeight)
                                    val m = Matrix.getRotateInstance(-radians, cx, cy)
                                    m.concatenate(Matrix.getTranslateInstance(-textW / 2f, yOff))
                                    cs.beginText()
                                    cs.setFont(font, config.fontSize)
                                    cs.setTextMatrix(m)
                                    cs.showText(safeLine)
                                    cs.endText()
                                }
                            }
                        }
                        cs.restoreGraphicsState()
                        cs.endMarkedContent()
                    }
                }
                wmImageBmp?.recycle()

                val meta = JSONObject().apply {
                    put("text", config.text)
                    put("imageUri", config.imageUri ?: "")
                    put("imageScale", config.imageScale.toDouble())
                    put("fontName", config.fontName)
                    put("fontSize", config.fontSize.toDouble())
                    put("isBold", config.isBold)
                    put("isItalic", config.isItalic)
                    put("opacity", config.opacity.toDouble())
                    put("rotationDegrees", config.rotationDegrees.toDouble())
                    put("colorArgb", config.colorArgb)
                    put("xNorm", config.xNorm.toDouble())
                    put("yNorm", config.yNorm.toDouble())
                    put("positionPreset", config.positionPreset.name)
                    put("isTiled", config.isTiled)
                    put("isBehindContent", config.isBehindContent)
                    put("pageScope", config.pageScope.name)
                    put("customPagesText", config.customPagesText)
                    put("pages", JSONArray(pagesToApply.toList()))
                }
                doc.documentInformation?.setCustomMetadataValue("ProPdfWatermark", meta.toString())
    }

    suspend fun addWatermark(
        sourceFile: File,
        outputFile: File,
        config: WatermarkConfig,
        context: Context? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile).use { doc ->
                applyWatermarkInDoc(doc, config, context)
                doc.save(outputFile)
            }
            outputFile
        }
    }

    /**
     * Permanent redaction: rasterizes pages that contain redactions, paints solid black
     * over the redacted boxes, and replaces the page stream so underlying text cannot be extracted.
     */
    suspend fun redactPdf(
        context: Context,
        sourceFile: File,
        outputFile: File,
        redactionsByPage: Map<Int, List<RectF>>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val tempOut = File(context.cacheDir, "tmp_redact_${System.currentTimeMillis()}.pdf")
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument.load(sourceFile).use { srcDoc ->
                        PDDocument().use { outDoc ->
                            val paint = Paint().apply {
                                color = Color.BLACK
                                style = Paint.Style.FILL
                            }
                            for (i in 0 until srcDoc.numberOfPages) {
                                val boxes = redactionsByPage[i]
                                if (boxes.isNullOrEmpty()) {
                                    outDoc.importPage(srcDoc.getPage(i))
                                } else {
                                    val srcPage = srcDoc.getPage(i)
                                    val pw = srcPage.mediaBox.width
                                    val ph = srcPage.mediaBox.height

                                    renderer.openPage(i).use { rPage ->
                                        val wPx = (rPage.width * 2).coerceAtLeast(1080)
                                        val hPx = (rPage.height * 2).coerceAtLeast(1440)
                                        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(Color.WHITE)
                                        rPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                        val canvas = Canvas(bmp)
                                        for (normRect in boxes) {
                                            canvas.drawRect(
                                                normRect.left * wPx,
                                                normRect.top * hPx,
                                                normRect.right * wPx,
                                                normRect.bottom * hPx,
                                                paint
                                            )
                                        }

                                        val newPage = PDPage(PDRectangle(pw, ph))
                                        outDoc.addPage(newPage)
                                        val pdImg = JPEGFactory.createFromImage(outDoc, bmp, 0.9f)
                                        PDPageContentStream(outDoc, newPage).use { cs ->
                                            cs.drawImage(pdImg, 0f, 0f, pw, ph)
                                        }
                                        bmp.recycle()
                                    }
                                }
                            }
                            outDoc.save(tempOut)
                        }
                    }
                }
            }
            tempOut.copyTo(outputFile, overwrite = true)
            tempOut.delete()
            outputFile
        }
    }

    suspend fun compressPdf(
        sourceFile: File,
        outputFile: File,
        preset: CompressionPreset
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument().use { outDoc ->
                        val scale = preset.dpi / 72f
                        val quality = preset.jpegQuality / 100f
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val wPx = (page.width * scale).toInt().coerceAtLeast(200)
                                val hPx = (page.height * scale).toInt().coerceAtLeast(200)
                                val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val pdfPage = PDPage(PDRectangle(page.width.toFloat(), page.height.toFloat()))
                                outDoc.addPage(pdfPage)
                                val pdImg = JPEGFactory.createFromImage(outDoc, bmp, quality)
                                PDPageContentStream(outDoc, pdfPage).use { cs ->
                                    cs.drawImage(pdImg, 0f, 0f, page.width.toFloat(), page.height.toFloat())
                                }
                                bmp.recycle()
                            }
                        }
                        outDoc.save(outputFile)
                    }
                }
            }
            outputFile
        }
    }
}
