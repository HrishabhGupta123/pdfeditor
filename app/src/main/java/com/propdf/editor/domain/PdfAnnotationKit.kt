package com.propdf.editor.domain

import android.graphics.Color
import android.graphics.RectF
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLine
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationSquareCircle
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modular Annotator Kit: reads, writes, and deletes standard PDF annotations (`page.annotations`)
 * with local-space `/AP` appearance streams so Android PdfRenderer, Adobe Acrobat, Foxit, and
 * Chrome all render annotations at the exact coordinates.
 */
class PdfAnnotationKit {

    private fun pdColor(argb: Int): PDColor {
        val r = Color.red(argb) / 255f
        val g = Color.green(argb) / 255f
        val b = Color.blue(argb) / 255f
        return PDColor(floatArrayOf(r, g, b), PDDeviceRGB.INSTANCE)
    }

    private fun attachAppearance(
        doc: PDDocument,
        rect: PDRectangle,
        draw: (PDPageContentStream) -> Unit
    ): PDAppearanceDictionary {
        // Use local (0, 0, width, height) BBox so PDF viewers map the appearance stream
        // directly into the annotation's `rect` without double-offsetting coordinates.
        val localBBox = PDRectangle(0f, 0f, rect.width.coerceAtLeast(1f), rect.height.coerceAtLeast(1f))
        val apStream = PDAppearanceStream(doc).apply {
            cosObject.setName(COSName.TYPE, "XObject")
            cosObject.setName(COSName.SUBTYPE, "Form")
            cosObject.setInt(COSName.FORMTYPE, 1)
            bBox = localBBox
            resources = PDResources()
            setMatrix(com.tom_roush.harmony.awt.geom.AffineTransform())
        }
        PDPageContentStream(doc, apStream).use { apCs ->
            draw(apCs)
        }
        return PDAppearanceDictionary().apply {
            setNormalAppearance(apStream)
        }
    }

    private fun drawEllipse(cs: PDPageContentStream, left: Float, bottom: Float, w: Float, h: Float) {
        val rx = w / 2f
        val ry = h / 2f
        val cx = left + rx
        val cy = bottom + ry
        val steps = 36
        for (i in 0..steps) {
            val angle = (2.0 * Math.PI * i / steps)
            val x = cx + (rx * cos(angle)).toFloat()
            val y = cy + (ry * sin(angle)).toFloat()
            if (i == 0) cs.moveTo(x, y) else cs.lineTo(x, y)
        }
        cs.closePath()
    }

    /**
     * Writes an annotation overlay (`InkStroke` or `BoxAnnotation`) as a standard PDF annotation
     * with an `/AP` normal appearance stream. Returns `true` if handled as a native annotation.
     */
    fun applyAnnotationOverlay(doc: PDDocument, page: PDPage, overlay: PdfOverlay): Boolean {
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)

        when (overlay) {
            is PdfOverlay.InkStroke -> {
                if (overlay.points.size < 2) return true
                val strokeW = (overlay.strokeWidthNorm * pw).coerceAtLeast(1.5f)
                val pad = strokeW + 2f
                val minX = (overlay.points.minOf { it.first } * pw - pad).coerceAtLeast(0f)
                val maxX = (overlay.points.maxOf { it.first } * pw + pad).coerceAtMost(pw)
                val minY = (overlay.points.minOf { (1f - it.second) } * ph - pad).coerceAtLeast(0f)
                val maxY = (overlay.points.maxOf { (1f - it.second) } * ph + pad).coerceAtMost(ph)
                val rect = PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(4f), (maxY - minY).coerceAtLeast(4f))

                val inkList = COSArray().apply {
                    val strokeArr = COSArray()
                    overlay.points.forEach { (nx, ny) ->
                        strokeArr.add(COSFloat(nx * pw))
                        strokeArr.add(COSFloat((1f - ny) * ph))
                    }
                    add(strokeArr)
                }

                val alpha = if (overlay.isHighlighter) 0.35f else 1f
                val ann = PDAnnotationMarkup().apply {
                    cosObject.setName(COSName.SUBTYPE, "Ink")
                    cosObject.setItem(COSName.getPDFName("InkList"), inkList)
                    annotationName = overlay.id
                    isPrinted = true
                    isPrinted = true
                    rectangle = rect
                    color = pdColor(overlay.colorArgb)
                    constantOpacity = alpha
                    borderStyle = PDBorderStyleDictionary().apply { width = strokeW }
                    appearance = attachAppearance(doc, rect) { apCs ->
                        val gs = PDExtendedGraphicsState().apply {
                            nonStrokingAlphaConstant = alpha
                            strokingAlphaConstant = alpha
                        }
                        apCs.setGraphicsStateParameters(gs)
                        apCs.setStrokingColor(
                            Color.red(overlay.colorArgb),
                            Color.green(overlay.colorArgb),
                            Color.blue(overlay.colorArgb)
                        )
                        apCs.setLineWidth(strokeW)
                        apCs.setLineCapStyle(1)
                        apCs.setLineJoinStyle(1)
                        val first = overlay.points.first()
                        apCs.moveTo(first.first * pw - minX, (1f - first.second) * ph - minY)
                        for (pt in overlay.points.drop(1)) {
                            apCs.lineTo(pt.first * pw - minX, (1f - pt.second) * ph - minY)
                        }
                        apCs.stroke()
                    }
                }
                page.annotations.add(ann)
                return true
            }

            is PdfOverlay.BoxAnnotation -> {
                val left = overlay.rect.left * pw
                val right = overlay.rect.right * pw
                val top = (1f - overlay.rect.top) * ph
                val bottom = (1f - overlay.rect.bottom) * ph
                val w = (right - left).coerceAtLeast(4f)
                val h = (top - bottom).coerceAtLeast(4f)

                when (overlay.type) {
                    AnnotationTool.HIGHLIGHT,
                    AnnotationTool.UNDERLINE,
                    AnnotationTool.STRIKETHROUGH -> {
                        val subType = when (overlay.type) {
                            AnnotationTool.HIGHLIGHT -> PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT
                            AnnotationTool.UNDERLINE -> PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE
                            else -> PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT
                        }
                        val rect = PDRectangle(left, bottom, w, h)
                        val quads = floatArrayOf(
                            left, top,
                            left + w, top,
                            left, bottom,
                            left + w, bottom
                        )
                        val alpha = if (overlay.type == AnnotationTool.HIGHLIGHT) 0.35f else 1f
                        val ann = PDAnnotationTextMarkup(subType).apply {
                            annotationName = overlay.id
                    isPrinted = true
                    isPrinted = true
                            rectangle = rect
                            quadPoints = quads
                            color = pdColor(overlay.colorArgb)
                            constantOpacity = alpha
                            appearance = attachAppearance(doc, rect) { apCs ->
                                val gs = PDExtendedGraphicsState().apply {
                                    nonStrokingAlphaConstant = alpha
                                    strokingAlphaConstant = alpha
                                }
                                apCs.setGraphicsStateParameters(gs)
                                when (overlay.type) {
                                    AnnotationTool.HIGHLIGHT -> {
                                        apCs.setNonStrokingColor(
                                            Color.red(overlay.colorArgb),
                                            Color.green(overlay.colorArgb),
                                            Color.blue(overlay.colorArgb)
                                        )
                                        apCs.addRect(0f, 0f, w, h)
                                        apCs.fill()
                                    }
                                    AnnotationTool.UNDERLINE -> {
                                        apCs.setStrokingColor(
                                            Color.red(overlay.colorArgb),
                                            Color.green(overlay.colorArgb),
                                            Color.blue(overlay.colorArgb)
                                        )
                                        apCs.setLineWidth(2f)
                                        apCs.moveTo(0f, 1.5f)
                                        apCs.lineTo(w, 1.5f)
                                        apCs.stroke()
                                    }
                                    else -> {
                                        apCs.setStrokingColor(
                                            Color.red(overlay.colorArgb),
                                            Color.green(overlay.colorArgb),
                                            Color.blue(overlay.colorArgb)
                                        )
                                        apCs.setLineWidth(2f)
                                        val midY = h / 2f
                                        apCs.moveTo(0f, midY)
                                        apCs.lineTo(w, midY)
                                        apCs.stroke()
                                    }
                                }
                            }
                        }
                        page.annotations.add(ann)
                        return true
                    }

                    AnnotationTool.RECTANGLE,
                    AnnotationTool.CIRCLE -> {
                        val subType = if (overlay.type == AnnotationTool.RECTANGLE) {
                            PDAnnotationSquareCircle.SUB_TYPE_SQUARE
                        } else {
                            PDAnnotationSquareCircle.SUB_TYPE_CIRCLE
                        }
                        val pad = 3f
                        val rectX = (left - pad).coerceAtLeast(0f)
                        val rectY = (bottom - pad).coerceAtLeast(0f)
                        val rect = PDRectangle(rectX, rectY, w + pad * 2f, h + pad * 2f)
                        val localL = left - rectX
                        val localB = bottom - rectY
                        val ann = PDAnnotationSquareCircle(subType).apply {
                            annotationName = overlay.id
                    isPrinted = true
                    isPrinted = true
                            rectangle = rect
                            color = pdColor(overlay.colorArgb)
                            borderStyle = PDBorderStyleDictionary().apply { width = 2.5f }
                            appearance = attachAppearance(doc, rect) { apCs ->
                                apCs.setStrokingColor(
                                    Color.red(overlay.colorArgb),
                                    Color.green(overlay.colorArgb),
                                    Color.blue(overlay.colorArgb)
                                )
                                apCs.setLineWidth(2.5f)
                                if (overlay.type == AnnotationTool.RECTANGLE) {
                                    apCs.addRect(localL, localB, w, h)
                                } else {
                                    drawEllipse(apCs, localL, localB, w, h)
                                }
                                apCs.stroke()
                            }
                        }
                        page.annotations.add(ann)
                        return true
                    }

                    AnnotationTool.ARROW -> {
                        val pad = 6f
                        val rectX = (left - pad).coerceAtLeast(0f)
                        val rectY = (bottom - pad).coerceAtLeast(0f)
                        val rect = PDRectangle(rectX, rectY, w + pad * 2f, h + pad * 2f)
                        val x1 = left - rectX
                        val y1 = top - rectY
                        val x2 = (left + w) - rectX
                        val y2 = bottom - rectY
                        val ann = PDAnnotationLine().apply {
                            annotationName = overlay.id
                    isPrinted = true
                    isPrinted = true
                            rectangle = rect
                            line = floatArrayOf(left, top, left + w, bottom)
                            color = pdColor(overlay.colorArgb)
                            borderStyle = PDBorderStyleDictionary().apply { width = 2.5f }
                            appearance = attachAppearance(doc, rect) { apCs ->
                                apCs.setStrokingColor(
                                    Color.red(overlay.colorArgb),
                                    Color.green(overlay.colorArgb),
                                    Color.blue(overlay.colorArgb)
                                )
                                apCs.setLineWidth(2.5f)
                                apCs.setLineCapStyle(1)
                                apCs.moveTo(x1, y1)
                                apCs.lineTo(x2, y2)
                                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                                val headLen = 10.0
                                val a1 = angle + Math.toRadians(150.0)
                                val a2 = angle - Math.toRadians(150.0)
                                apCs.moveTo(x2, y2)
                                apCs.lineTo((x2 + headLen * cos(a1)).toFloat(), (y2 + headLen * sin(a1)).toFloat())
                                apCs.moveTo(x2, y2)
                                apCs.lineTo((x2 + headLen * cos(a2)).toFloat(), (y2 + headLen * sin(a2)).toFloat())
                                apCs.stroke()
                            }
                        }
                        page.annotations.add(ann)
                        return true
                    }

                    AnnotationTool.STICKY_NOTE -> {
                        val noteRect = PDRectangle(left, bottom, 24f, 24f)
                        val note = PDAnnotationText().apply {
                            annotationName = overlay.id
                    isPrinted = true
                    isPrinted = true
                            rectangle = noteRect
                            contents = overlay.noteText
                            titlePopup = "Note"
                            name = PDAnnotationText.NAME_COMMENT
                            color = pdColor(overlay.colorArgb)
                            appearance = attachAppearance(doc, noteRect) { apCs ->
                                apCs.setNonStrokingColor(
                                    Color.red(overlay.colorArgb),
                                    Color.green(overlay.colorArgb),
                                    Color.blue(overlay.colorArgb)
                                )
                                apCs.addRect(2f, 2f, 20f, 20f)
                                apCs.fill()
                                apCs.setStrokingColor(60, 60, 60)
                                apCs.setLineWidth(1f)
                                apCs.addRect(2f, 2f, 20f, 20f)
                                apCs.stroke()
                            }
                        }
                        page.annotations.add(note)
                        return true
                    }

                    else -> return false
                }
            }

            else -> return false
        }
    }

    /**
     * Reads standard PDF annotations (`Highlight`, `Underline`, `StrikeOut`, `Ink`, `Line`,
     * `Square`, `Circle`, `Text`) from a page so erasers work on both our annotations and
     * external PDF annotations (Adobe Acrobat, Foxit, Chrome, etc.).
     */
    fun extractPageAnnotations(doc: PDDocument, pageIndex: Int): List<PdfSavedAnnotation> {
        if (pageIndex !in 0 until doc.numberOfPages) return emptyList()
        val page = doc.getPage(pageIndex)
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)
        val out = mutableListOf<PdfSavedAnnotation>()
        page.annotations.forEachIndexed { idx, ann ->
            val sub = ann.subtype.orEmpty()
            val kind = when {
                sub.equals("Highlight", true) ||
                    sub.equals("Underline", true) ||
                    sub.equals("StrikeOut", true) ||
                    sub.equals("Squiggly", true) -> PdfAnnotationKind.MARKUP
                sub.equals("Ink", true) ||
                    sub.equals("Line", true) ||
                    sub.equals("Square", true) ||
                    sub.equals("Circle", true) -> PdfAnnotationKind.INK
                sub.equals("Text", true) -> PdfAnnotationKind.NOTE
                else -> null
            } ?: return@forEachIndexed
            val r = ann.rectangle ?: return@forEachIndexed
            val norm = RectF(
                (r.lowerLeftX / pw).coerceIn(0f, 1f),
                (1f - r.upperRightY / ph).coerceIn(0f, 1f),
                (r.upperRightX / pw).coerceIn(0f, 1f),
                (1f - r.lowerLeftY / ph).coerceIn(0f, 1f)
            )
            val id = ann.annotationName?.takeIf { it.isNotBlank() } ?: "native_ann_${pageIndex}_$idx"
            val comps = ann.color?.components
            val argb = if (comps != null && comps.size >= 3) {
                Color.rgb(
                    (comps[0] * 255f).toInt().coerceIn(0, 255),
                    (comps[1] * 255f).toInt().coerceIn(0, 255),
                    (comps[2] * 255f).toInt().coerceIn(0, 255)
                )
            } else 0xFFFACC15.toInt()
            out.add(
                PdfSavedAnnotation(
                    id = id,
                    pageIndex = pageIndex,
                    kind = kind,
                    rect = norm,
                    colorArgb = argb,
                    noteText = ann.contents.orEmpty(),
                    subtype = sub
                )
            )
        }
        return out
    }

    /**
     * Removes matching native PDF annotations from `page.annotations`.
     */
    fun removeAnnotationsInDoc(
        doc: PDDocument,
        pageIndex: Int,
        deletions: List<PdfOverlay.DeleteNativeAnnotation>
    ) {
        if (deletions.isEmpty() || pageIndex !in 0 until doc.numberOfPages) return
        val page = doc.getPage(pageIndex)
        val pw = page.mediaBox.width.coerceAtLeast(1f)
        val ph = page.mediaBox.height.coerceAtLeast(1f)
        val remaining = page.annotations.filterNot { ann ->
            val sub = ann.subtype.orEmpty()
            val name = ann.annotationName.orEmpty()
            val r = ann.rectangle
            deletions.any { del ->
                if (del.annotationId.isNotBlank() && name == del.annotationId) {
                    true
                } else if (r != null) {
                    val norm = RectF(
                        (r.lowerLeftX / pw).coerceIn(0f, 1f),
                        (1f - r.upperRightY / ph).coerceIn(0f, 1f),
                        (r.upperRightX / pw).coerceIn(0f, 1f),
                        (1f - r.lowerLeftY / ph).coerceIn(0f, 1f)
                    )
                    val kindMatches = when (del.kind) {
                        PdfAnnotationKind.MARKUP -> sub.equals("Highlight", true) || sub.equals("Underline", true) || sub.equals("StrikeOut", true) || sub.equals("Squiggly", true)
                        PdfAnnotationKind.INK -> sub.equals("Ink", true) || sub.equals("Line", true) || sub.equals("Square", true) || sub.equals("Circle", true)
                        PdfAnnotationKind.NOTE -> sub.equals("Text", true)
                    }
                    kindMatches && RectF.intersects(norm, del.rect)
                } else false
            }
        }
        page.annotations = remaining.toMutableList()
    }
}