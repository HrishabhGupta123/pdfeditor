package com.propdf.editor.domain

import android.graphics.RectF
import java.io.File

object FontCatalog {
    val wordAndAdobeFonts = listOf(
        "Acumin Pro",
        "Adobe Caslon Pro",
        "Adobe Garamond Pro",
        "Adobe Jenson Pro",
        "Apple Chancery",
        "AppleGothic",
        "AppleMyungjo",
        "Aptos",
        "Aptos Display",
        "Aptos Mono",
        "Aptos Narrow",
        "Aptos Serif",
        "Arial",
        "Arial Black",
        "Arial Narrow",
        "Arial Unicode MS",
        "Arimo",
        "Avenir",
        "Avenir Next",
        "Avenir Next Condensed",
        "Bahnschrift",
        "Baskerville",
        "Bembo",
        "Bierstadt",
        "Bodoni MT",
        "Book Antiqua",
        "Bookman Old Style",
        "Brush Script MT",
        "Caladea",
        "Calibri",
        "Calibri Light",
        "Cambria",
        "Cambria Math",
        "Candara",
        "Carlito",
        "Cascadia Code",
        "Cascadia Mono",
        "Century",
        "Century Gothic",
        "Century Schoolbook",
        "Chaparral Pro",
        "Charter",
        "CMU Sans Serif",
        "CMU Serif",
        "CMU Typewriter Text",
        "Comic Sans MS",
        "Computer Modern",
        "Consolas",
        "Constantia",
        "Copperplate Gothic",
        "Corbel",
        "Courier",
        "Courier New",
        "Cousine",
        "DejaVu Sans",
        "DejaVu Sans Mono",
        "DejaVu Serif",
        "Didot",
        "DIN",
        "Droid Sans",
        "Droid Serif",
        "Dubai",
        "EB Garamond",
        "Ebrima",
        "FF DIN",
        "Fira Code",
        "Fira Sans",
        "Franklin Gothic",
        "Franklin Gothic Medium",
        "FreeMono",
        "FreeSans",
        "FreeSerif",
        "Frutiger",
        "Futura",
        "Gabriola",
        "Garamond",
        "Geneva",
        "Georgia",
        "Gill Sans",
        "Gotham",
        "Goudy Old Style",
        "Grandview",
        "Helvetica",
        "Helvetica LT Std",
        "Helvetica Neue",
        "Hiragino Kaku Gothic Pro",
        "Hiragino Mincho Pro",
        "Hiragino Sans",
        "Hoefler Text",
        "IBM Plex Mono",
        "IBM Plex Sans",
        "IBM Plex Serif",
        "Impact",
        "Inter",
        "JetBrains Mono",
        "Kepler Std",
        "Kozuka Gothic Pro",
        "Kozuka Mincho Pro",
        "Latin Modern Mono",
        "Latin Modern Roman",
        "Latin Modern Sans",
        "Lato",
        "Leelawadee UI",
        "Liberation Mono",
        "Liberation Sans",
        "Liberation Serif",
        "Lithos Pro",
        "Lora",
        "Lucida Bright",
        "Lucida Console",
        "Lucida Grande",
        "Lucida Sans",
        "Lucida Sans Unicode",
        "Malgun Gothic",
        "Mangal",
        "Marker Felt",
        "Meiryo",
        "Menlo",
        "Merriweather",
        "Microsoft JhengHei",
        "Microsoft Sans Serif",
        "Microsoft YaHei",
        "MingLiU",
        "Minion Pro",
        "Monaco",
        "Montserrat",
        "MS Gothic",
        "MS Mincho",
        "MS PGothic",
        "MS PMincho",
        "Myriad Pro",
        "Neue Haas Grotesk",
        "New York",
        "Nirmala UI",
        "Noteworthy",
        "Noto Sans",
        "Noto Sans Mono",
        "Noto Serif",
        "Nunito",
        "Open Sans",
        "Optima",
        "Oswald",
        "Palatino",
        "Palatino Linotype",
        "Papyrus",
        "Perpetua",
        "PingFang SC",
        "PingFang TC",
        "Playfair Display",
        "Poppins",
        "Proxima Nova",
        "PT Sans",
        "PT Serif",
        "Quicksand",
        "Raleway",
        "Roboto",
        "Rockwell",
        "Rubik",
        "Seaford",
        "Segoe Print",
        "Segoe Script",
        "Segoe UI",
        "Seravek",
        "SF Compact",
        "SF Mono",
        "SF Pro",
        "SF Pro Display",
        "SF Pro Text",
        "SimHei",
        "SimSun",
        "Sitka",
        "Sitka Display",
        "Sitka Text",
        "Skeena",
        "Skia",
        "Source Code Pro",
        "Source Sans 3",
        "Source Sans Pro",
        "Source Serif 4",
        "Source Serif Pro",
        "Sylfaen",
        "Symbol",
        "Tahoma",
        "Tenorite",
        "Thonburi",
        "Times",
        "Times New Roman",
        "Tinos",
        "Trajan Pro",
        "Trebuchet MS",
        "Ubuntu",
        "Univers",
        "Utopia",
        "Verdana",
        "Webdings",
        "Wingdings",
        "Work Sans",
        "Yu Gothic",
        "Yu Mincho",
        "Zapf Dingbats",
        "Zapfino"
    )

    private val systemFontFiles: Map<String, File> by lazy {
        val map = linkedMapOf<String, File>()
        listOf("/system/fonts", "/product/fonts").forEach { dirPath ->
            val dir = File(dirPath)
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { f ->
                    if (f.isFile && (f.name.endsWith(".ttf", true) || f.name.endsWith(".otf", true))) {
                        val clean = f.nameWithoutExtension
                            .replace("-Regular", "")
                            .replace("_", " ")
                            .replace("-", " ")
                            .trim()
                        if (clean.isNotBlank() && !map.containsKey(clean)) {
                            map[clean] = f
                        }
                    }
                }
            }
        }
        map
    }

    fun getAllFonts(extraDetectedFont: String = ""): List<String> {
        val allowedNoto = setOf("Noto Sans", "Noto Serif", "Noto Sans Mono")
        val combined = linkedSetOf<String>()
        combined.addAll(wordAndAdobeFonts)
        combined.addAll(
            systemFontFiles.keys.filter { name ->
                val isNoto = name.startsWith("Noto", ignoreCase = true)
                (!isNoto || allowedNoto.any { it.equals(name, ignoreCase = true) }) &&
                    !name.contains("Fallback", ignoreCase = true) &&
                    !name.contains("Emoji", ignoreCase = true)
            }
        )
        val sorted = combined.sortedBy { it.lowercase() }
        return if (extraDetectedFont.isNotBlank()) {
            listOf(extraDetectedFont) + sorted.filterNot { it.equals(extraDetectedFont, ignoreCase = true) }
        } else {
            sorted
        }
    }

    fun findSystemFontFile(fontName: String): File? {
        systemFontFiles[fontName]?.let { return it }
        val key = fontName.lowercase().replace(" ", "").replace("-", "").replace("_", "")
        if (key.isBlank()) return null
        return systemFontFiles.entries.firstOrNull { (k, _) ->
            k.lowercase().replace(" ", "").replace("-", "").replace("_", "") == key
        }?.value
    }

    fun findBundledAssetFont(fontName: String, isBold: Boolean = false): String? {
        val lower = fontName.lowercase()
        return when {
            lower.contains("calibri") || lower.contains("carlito") ->
                if (isBold) "fonts/Carlito-Bold.ttf" else "fonts/Carlito-Regular.ttf"
            lower.contains("cambria") || lower.contains("caladea") ||
                lower.contains("georgia") || lower.contains("constantia") ||
                lower.contains("sitka") -> "fonts/Caladea-Regular.ttf"
            lower.contains("times") || lower.contains("tinos") ||
                lower.contains("garamond") || lower.contains("palatino") ||
                lower.contains("book antiqua") || lower.contains("baskerville") ||
                lower.contains("bodoni") || lower.contains("bookman") ||
                lower.contains("century") || lower.contains("didot") ||
                lower.contains("goudy") || lower.contains("hoefler") ||
                lower.contains("lucida bright") || lower.contains("minion") ||
                lower.contains("perpetua") || lower.contains("rockwell") ||
                lower.contains("noto serif") || lower.contains("merriweather") ||
                lower.contains("playfair") || lower.contains("liberation serif") ||
                lower.contains("aptos serif") || lower.contains("source serif") ||
                lower.contains("ibm plex serif") || lower.contains("pt serif") ||
                lower.contains("dejavu serif") || lower.contains("droid serif") ||
                lower.contains("freeserif") || lower.contains("computer modern") ||
                lower.contains("cmu serif") || lower.contains("latin modern roman") ||
                lower.contains("charter") || lower.contains("new york") ||
                lower.contains("caslon") || lower.contains("jenson") ||
                lower.contains("bembo") || lower.contains("chaparral") ||
                lower.contains("kepler") || lower.contains("utopia") ||
                lower.contains("trajan") || lower.contains("lora") -> "fonts/Tinos-Regular.ttf"
            lower.contains("courier") || lower.contains("consolas") ||
                lower.contains("cousine") || lower.contains("mono") ||
                lower.contains("fira code") || lower.contains("source code") ||
                lower.contains("menlo") || lower.contains("monaco") ||
                lower.contains("lucida console") || lower.contains("cascadia") ||
                lower.contains("jetbrains") || lower.contains("typewriter") -> "fonts/Cousine-Regular.ttf"
            lower.contains("arial") || lower.contains("helvetica") ||
                lower.contains("arimo") || lower.contains("segoe") ||
                lower.contains("roboto") || lower.contains("noto sans") ||
                lower.contains("inter") || lower.contains("open sans") ||
                lower.contains("lato") || lower.contains("liberation sans") ||
                lower.contains("bahnschrift") || lower.contains("geneva") ||
                lower.contains("lucida grande") || lower.contains("lucida sans") ||
                lower.contains("microsoft sans") || lower.contains("myriad") ||
                lower.contains("copperplate") || lower.contains("papyrus") ||
                lower.contains("brush script") || lower.contains("comic sans") ||
                lower.contains("zapfino") || lower.contains("futura") ||
                lower.contains("gill sans") || lower.contains("optima") ||
                lower.contains("impact") || lower.contains("tahoma") ||
                lower.contains("verdana") || lower.contains("trebuchet") ||
                lower.contains("candara") || lower.contains("corbel") ||
                lower.contains("aptos") || lower.contains("bierstadt") ||
                lower.contains("grandview") || lower.contains("seaford") ||
                lower.contains("skeena") || lower.contains("tenorite") ||
                lower.contains("sf pro") || lower.contains("sf compact") ||
                lower.contains("avenir") || lower.contains("proxima") ||
                lower.contains("gotham") || lower.contains("frutiger") ||
                lower.contains("univers") || lower.contains("din") ||
                lower.contains("acumin") || lower.contains("neue haas") ||
                lower.contains("poppins") || lower.contains("raleway") ||
                lower.contains("rubik") || lower.contains("nunito") ||
                lower.contains("work sans") || lower.contains("quicksand") ||
                lower.contains("oswald") || lower.contains("montserrat") ||
                lower.contains("ubuntu") || lower.contains("dubai") ||
                lower.contains("ebrima") || lower.contains("nirmala") ||
                lower.contains("ibm plex sans") || lower.contains("dejavu sans") ||
                lower.contains("droid sans") || lower.contains("freesans") ||
                lower.contains("pt sans") || lower.contains("fira sans") -> "fonts/Arimo-Regular.ttf"
            else -> null
        }
    }

    private val fontAliases = mapOf(
        "timesnewroman" to "Times New Roman",
        "timesnewromanps" to "Times New Roman",
        "timesroman" to "Times",
        "arialunicode" to "Arial Unicode MS",
        "arialunicodems" to "Arial Unicode MS",
        "couriernewps" to "Courier New",
        "sfns" to "SF Pro",
        "sfnsdisplay" to "SF Pro Display",
        "sfnstext" to "SF Pro Text",
        "sfuitext" to "SF Pro Text",
        "sfuidisplay" to "SF Pro Display",
        "sfprotext" to "SF Pro Text",
        "sfprodisplay" to "SF Pro Display",
        "sfmono" to "SF Mono",
        "helveticaneue" to "Helvetica Neue",
        "myriadpro" to "Myriad Pro",
        "minionpro" to "Minion Pro",
        "proximanova" to "Proxima Nova",
        "microsoftyahei" to "Microsoft YaHei",
        "microsoftjhenghei" to "Microsoft JhengHei",
        "malgungothic" to "Malgun Gothic",
        "yugothic" to "Yu Gothic",
        "yumincho" to "Yu Mincho",
        "msgothic" to "MS Gothic",
        "msmincho" to "MS Mincho",
        "mspgothic" to "MS PGothic",
        "mspmincho" to "MS PMincho",
        "pingfangsc" to "PingFang SC",
        "pingfangtc" to "PingFang TC",
        "hiraginosans" to "Hiragino Sans"
    )

    fun normalizeDetectedFontName(raw: String): String {
        val baseRaw = raw.substringAfter('+', raw)
            .replace("PSMT", "")
            .replace("MT", "")
            .replace(",", " ")
            .trim()
        if (baseRaw.isBlank()) return "Arial"

        val baseCompactLower = baseRaw.lowercase().replace(" ", "").replace("-", "").replace("_", "")
        when {
            baseCompactLower.startsWith("cmr") || baseCompactLower.startsWith("cmbx") ||
                baseCompactLower.startsWith("cmti") || baseCompactLower.startsWith("cmsl") ||
                baseCompactLower.startsWith("cmss") || baseCompactLower.startsWith("cmtt") -> return "Computer Modern"
            baseCompactLower.startsWith("lmroman") -> return "Latin Modern Roman"
            baseCompactLower.startsWith("lmsans") -> return "Latin Modern Sans"
            baseCompactLower.startsWith("lmmono") -> return "Latin Modern Mono"
        }

        val stripped = baseRaw
            .replace(Regex("[-,_](BoldItalic|BoldOblique|SemiBoldItalic|DemiBoldItalic|ExtraBold|UltraBold|SemiBold|Semibold|DemiBold|Medium|Light|ExtraLight|UltraLight|Thin|Heavy|Black|Bold|Italic|Oblique|Slanted|Regular|Roman|Book|Normal|BdIt|Bd|It|Obl|Std|Pro|LT|PS|W[0-9]|[1-9]00)+$", RegexOption.IGNORE_CASE), "")
            .trim()
        if (stripped.isBlank()) return "Arial"

        val strippedCompact = stripped.lowercase().replace(" ", "").replace("-", "").replace("_", "")
        fontAliases[strippedCompact]?.let { return it }

        val exactMatch = wordAndAdobeFonts.firstOrNull {
            it.equals(stripped, ignoreCase = true) ||
                it.replace(" ", "").equals(strippedCompact, ignoreCase = true)
        }
        if (exactMatch != null) return exactMatch

        val containsMatch = wordAndAdobeFonts
            .sortedByDescending { it.length }
            .firstOrNull {
                val k = it.replace(" ", "")
                k.length >= 5 && strippedCompact.contains(k, ignoreCase = true)
            }
        return containsMatch ?: stripped
    }
}

data class PdfOutlineItem(
    val title: String,
    val pageIndex: Int,
    val level: Int
)

data class PdfSearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val matchCountOnPage: Int
)

enum class AnnotationTool {
    NONE,
    HIGHLIGHT,
    UNDERLINE,
    STRIKETHROUGH,
    INK,
    STICKY_NOTE,
    RECTANGLE,
    CIRCLE,
    ARROW,
    TEXT_BOX,
    EDIT_EXISTING_TEXT,
    EDIT_OBJECTS,
    EDIT_TABLES,
    IMAGE,
    SIGNATURE,
    STAMP,
    REDACT
}

enum class PdfTextAlign {
    LEFT, CENTER, RIGHT, JUSTIFY
}

data class ParagraphStyle(
    val fontName: String = "Times New Roman",
    val fontSizePt: Float = 12f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val isSuperscript: Boolean = false,
    val isSubscript: Boolean = false,
    val alignment: PdfTextAlign = PdfTextAlign.LEFT,
    val lineSpacing: Float = 0f,
    val paragraphSpacingPt: Float = 0f,
    val horizontalScalePct: Float = 100f,
    val charSpacing: Float = 0f,
    val colorArgb: Int = 0xFF000000.toInt(),
    val highlightColorArgb: Int = 0,
    val shadingColorArgb: Int = 0,
    val hasBorder: Boolean = false,
    val borderStyle: String = "NONE",
    val indentPt: Float = 0f,
    val detectedFontName: String = ""
)

data class StyledRun(
    val text: String,
    val style: ParagraphStyle = ParagraphStyle()
)

data class StyledParagraph(
    val text: String,
    val style: ParagraphStyle = ParagraphStyle(),
    val runs: List<StyledRun> = emptyList()
) {
    fun effectiveRuns(): List<StyledRun> =
        if (runs.isNotEmpty()) runs else listOf(StyledRun(text, style))
}

object RichTextOps {
    fun mergeAdjacentRuns(runs: List<StyledRun>): List<StyledRun> {
        if (runs.isEmpty()) return emptyList()
        val out = ArrayList<StyledRun>(runs.size)
        for (r in runs) {
            if (r.text.isEmpty()) continue
            val last = out.lastOrNull()
            if (last != null && last.style == r.style) {
                out[out.lastIndex] = last.copy(text = last.text + r.text)
            } else {
                out.add(r)
            }
        }
        return out
    }

    fun styleAtOffset(
        paragraphs: List<StyledParagraph>,
        offset: Int,
        fallback: ParagraphStyle
    ): ParagraphStyle {
        if (paragraphs.isEmpty()) return fallback
        var pos = 0
        for ((pIdx, p) in paragraphs.withIndex()) {
            val runs = p.effectiveRuns()
            for (r in runs) {
                val end = pos + r.text.length
                if (offset <= end) return r.style
                pos = end
            }
            if (pIdx < paragraphs.lastIndex) {
                if (offset == pos) return p.style
                pos += 1 // '\n'
            }
        }
        return paragraphs.lastOrNull()?.effectiveRuns()?.lastOrNull()?.style ?: fallback
    }

    fun runsInRange(
        paragraphs: List<StyledParagraph>,
        selStart: Int,
        selEnd: Int
    ): List<StyledRun> {
        val lo = minOf(selStart, selEnd).coerceAtLeast(0)
        val hi = maxOf(selStart, selEnd)
        if (lo >= hi || paragraphs.isEmpty()) return emptyList()
        val out = ArrayList<StyledRun>()
        var pos = 0
        for ((pIdx, p) in paragraphs.withIndex()) {
            for (r in p.effectiveRuns()) {
                val rStart = pos
                val rEnd = pos + r.text.length
                pos = rEnd
                if (rEnd > lo && rStart < hi) {
                    out.add(r)
                }
            }
            if (pIdx < paragraphs.lastIndex) pos += 1
        }
        return out
    }

    fun wordRangeAt(text: String, offset: Int): Pair<Int, Int> {
        if (text.isEmpty()) return 0 to 0
        var idx = offset.coerceIn(0, text.length)
        if (idx == text.length || (idx > 0 && text[idx].isWhitespace() && !text[idx - 1].isWhitespace())) {
            idx -= 1
        }
        if (idx < 0 || idx >= text.length || text[idx].isWhitespace()) return 0 to 0
        var start = idx
        while (start > 0 && !text[start - 1].isWhitespace()) start--
        var end = idx + 1
        while (end < text.length && !text[end].isWhitespace()) end++
        return start to end
    }

    /**
     * Applies a character-level style transform to [selStart, selEnd) in the flat '\n'-joined text.
     */
    fun applyStyleToSelection(
        paragraphs: List<StyledParagraph>,
        selStart: Int,
        selEnd: Int,
        fallback: ParagraphStyle,
        transform: (ParagraphStyle) -> ParagraphStyle
    ): List<StyledParagraph> {
        val lo = minOf(selStart, selEnd).coerceAtLeast(0)
        val hi = maxOf(selStart, selEnd)
        if (lo >= hi || paragraphs.isEmpty()) return paragraphs
        var pos = 0
        return paragraphs.mapIndexed { pIdx, para ->
            val runs = para.effectiveRuns()
            val newRuns = ArrayList<StyledRun>(runs.size + 2)
            for (r in runs) {
                val rStart = pos
                val rEnd = pos + r.text.length
                pos = rEnd
                if (rEnd <= lo || rStart >= hi) {
                    newRuns.add(r)
                } else {
                    val localLo = (lo - rStart).coerceIn(0, r.text.length)
                    val localHi = (hi - rStart).coerceIn(0, r.text.length)
                    if (localLo > 0) newRuns.add(StyledRun(r.text.substring(0, localLo), r.style))
                    if (localHi > localLo) newRuns.add(StyledRun(r.text.substring(localLo, localHi), transform(r.style)))
                    if (localHi < r.text.length) newRuns.add(StyledRun(r.text.substring(localHi), r.style))
                }
            }
            if (pIdx < paragraphs.lastIndex) pos += 1
            val merged = mergeAdjacentRuns(newRuns)
            val dominant = merged.maxByOrNull { it.text.length }?.style ?: para.style
            para.copy(
                text = merged.joinToString("") { it.text },
                style = dominant,
                runs = merged
            )
        }
    }

    /**
     * Updates StyledParagraphs/StyledRuns when the user edits plain text in BasicTextField,
     * preserving existing run styles around the edit and inheriting the cursor style for inserted text.
     */
    fun applyTextEdit(
        paragraphs: List<StyledParagraph>,
        oldText: String,
        newText: String,
        fallback: ParagraphStyle
    ): List<StyledParagraph> {
        if (oldText == newText) return paragraphs
        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        var oldEnd = oldText.length
        var newEnd = newText.length
        while (oldEnd > prefix && newEnd > prefix && oldText[oldEnd - 1] == newText[newEnd - 1]) {
            oldEnd--
            newEnd--
        }
        val inserted = newText.substring(prefix, newEnd)

        // Flatten paragraphs into char-aligned runs with '\n' markers
        val flatRuns = ArrayList<StyledRun>()
        paragraphs.forEachIndexed { pIdx, p ->
            flatRuns.addAll(p.effectiveRuns())
            if (pIdx < paragraphs.lastIndex) {
                flatRuns.add(StyledRun("\n", p.style))
            }
        }
        if (flatRuns.isEmpty()) {
            flatRuns.add(StyledRun(oldText, fallback))
        }

        val cursorStyle = styleAtOffset(paragraphs, prefix, fallback)
        val outRuns = ArrayList<StyledRun>(flatRuns.size + 2)
        var pos = 0
        var insertedDone = false
        for (r in flatRuns) {
            val rStart = pos
            val rEnd = pos + r.text.length
            pos = rEnd
            if (rEnd < prefix || (rEnd == prefix && r.text.isNotEmpty() && prefix < oldEnd)) {
                outRuns.add(r)
            } else if (rStart >= oldEnd) {
                if (!insertedDone) {
                    if (inserted.isNotEmpty()) outRuns.add(StyledRun(inserted, cursorStyle))
                    insertedDone = true
                }
                outRuns.add(r)
            } else {
                val keepBefore = (prefix - rStart).coerceIn(0, r.text.length)
                val keepAfter = (oldEnd - rStart).coerceIn(0, r.text.length)
                if (keepBefore > 0) outRuns.add(StyledRun(r.text.substring(0, keepBefore), r.style))
                if (!insertedDone) {
                    if (inserted.isNotEmpty()) outRuns.add(StyledRun(inserted, cursorStyle))
                    insertedDone = true
                }
                if (keepAfter < r.text.length) outRuns.add(StyledRun(r.text.substring(keepAfter), r.style))
            }
        }
        if (!insertedDone && inserted.isNotEmpty()) {
            outRuns.add(StyledRun(inserted, cursorStyle))
        }

        // Split flat runs back into StyledParagraphs on '\n'
        val result = ArrayList<StyledParagraph>()
        var curParaRuns = ArrayList<StyledRun>()
        var curParaBaseStyle = paragraphs.firstOrNull()?.style ?: fallback
        fun flushPara() {
            val merged = mergeAdjacentRuns(curParaRuns)
            val text = merged.joinToString("") { it.text }
            val style = merged.maxByOrNull { it.text.length }?.style ?: curParaBaseStyle
            result.add(StyledParagraph(text = text, style = style, runs = merged))
            curParaRuns = ArrayList()
            curParaBaseStyle = style
        }
        for (r in outRuns) {
            var idx = 0
            while (true) {
                val nl = r.text.indexOf('\n', idx)
                if (nl < 0) {
                    val tail = r.text.substring(idx)
                    if (tail.isNotEmpty()) curParaRuns.add(StyledRun(tail, r.style))
                    break
                } else {
                    val part = r.text.substring(idx, nl)
                    if (part.isNotEmpty()) curParaRuns.add(StyledRun(part, r.style))
                    curParaBaseStyle = r.style
                    flushPara()
                    idx = nl + 1
                }
            }
        }
        flushPara()
        return result
    }
}

enum class StampType(val label: String, val colorHex: Long) {
    APPROVED("APPROVED", 0xFF16A34A),
    CONFIDENTIAL("CONFIDENTIAL", 0xFFDC2626),
    DRAFT("DRAFT", 0xFFD97706),
    REVIEWED("REVIEWED", 0xFF2563EB),
    FINAL("FINAL", 0xFF7C3AED)
}

/**
 * Normalized coordinates (0f..1f relative to page width/height) so overlays
 * scale cleanly across any zoom level and map accurately to PDF points.
 */
sealed class PdfOverlay(open val id: String, open val pageIndex: Int) {
    data class InkStroke(
        override val id: String,
        override val pageIndex: Int,
        val points: List<Pair<Float, Float>>,
        val colorArgb: Int,
        val strokeWidthNorm: Float,
        val isHighlighter: Boolean = false
    ) : PdfOverlay(id, pageIndex)

    data class BoxAnnotation(
        override val id: String,
        override val pageIndex: Int,
        val type: AnnotationTool,
        val rect: RectF,
        val colorArgb: Int,
        val noteText: String = ""
    ) : PdfOverlay(id, pageIndex)

    data class TextOverlay(
        override val id: String,
        override val pageIndex: Int,
        val xNorm: Float,
        val yNorm: Float,
        val text: String,
        val fontSizeSp: Float = 14f,
        val colorArgb: Int = 0xFF000000.toInt()
    ) : PdfOverlay(id, pageIndex)

    data class ImageOverlay(
        override val id: String,
        override val pageIndex: Int,
        val rect: RectF,
        val imagePath: String,
        val isSignature: Boolean = false
    ) : PdfOverlay(id, pageIndex)

    data class StampOverlay(
        override val id: String,
        override val pageIndex: Int,
        val rect: RectF,
        val stamp: StampType
    ) : PdfOverlay(id, pageIndex)

    data class ReplaceTextBlock(
        override val id: String,
        override val pageIndex: Int,
        val blockId: String,
        val originalRect: RectF,
        val targetRect: RectF,
        val newText: String,
        val fontName: String = "Times New Roman",
        val fontSizePt: Float = 12f,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isUnderline: Boolean = false,
        val alignment: PdfTextAlign = PdfTextAlign.LEFT,
        val lineSpacing: Float = 1.17f,
        val colorArgb: Int = 0xFF000000.toInt(),
        val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
        val pageWidthPt: Float = 595f,
        val paragraphs: List<StyledParagraph> = emptyList()
    ) : PdfOverlay(id, pageIndex)

    data class MoveGraphicObject(
        override val id: String,
        override val pageIndex: Int,
        val objectId: String,
        val originalRect: RectF,
        val targetRect: RectF,
        val fillColorArgb: Int?,
        val strokeColorArgb: Int?,
        val isBehindText: Boolean = false,
        val isDeleted: Boolean = false,
        val isDuplicate: Boolean = false,
        val snapshotPath: String? = null
    ) : PdfOverlay(id, pageIndex)

    data class WatermarkOverlay(
        override val id: String,
        override val pageIndex: Int,
        val config: WatermarkConfig,
        val isDeleted: Boolean = false
    ) : PdfOverlay(id, pageIndex)

    data class LinkOverlay(
        override val id: String,
        override val pageIndex: Int,
        val link: PdfLinkAnnotation,
        val originalRect: RectF? = null,
        val isDeleted: Boolean = false
    ) : PdfOverlay(id, pageIndex)

    data class DeleteNativeAnnotation(
        override val id: String,
        override val pageIndex: Int,
        val annotationId: String,
        val rect: RectF,
        val kind: PdfAnnotationKind
    ) : PdfOverlay(id, pageIndex)
}

enum class PdfAnnotationKind {
    MARKUP,
    INK,
    NOTE
}

data class PdfSavedAnnotation(
    val id: String,
    val pageIndex: Int,
    val kind: PdfAnnotationKind,
    val rect: RectF,
    val colorArgb: Int,
    val noteText: String = "",
    val subtype: String = ""
)

enum class AnnotationRecordCategory(val label: String) {
    HIGHLIGHT("Highlight"),
    UNDERLINE("Underline"),
    STRIKETHROUGH("Strikethrough"),
    NOTE("Note"),
    DRAWING("Drawing")
}

data class AnnotationRecord(
    val id: String,
    val pageIndex: Int,
    val category: AnnotationRecordCategory,
    val colorArgb: Int,
    val textSnippet: String,
    val rect: RectF,
    val isSavedInPdf: Boolean,
    val nativeAnnotation: PdfSavedAnnotation? = null,
    val overlayId: String? = null
)

data class PdfTextBlock(
    val id: String,
    val pageIndex: Int,
    val rect: RectF,
    val text: String,
    val fontSizePt: Float,
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val pageWidthPt: Float = 595f,
    val initialParagraphs: List<StyledParagraph> = emptyList(),
    val charRects: List<RectF> = emptyList()
)

data class PdfGraphicObject(
    val id: String,
    val pageIndex: Int,
    val rect: RectF,
    val fillColorArgb: Int? = null,
    val strokeColorArgb: Int? = null,
    val label: String = "Box / Object"
)

data class PdfDetectedTable(
    val id: String,
    val pageIndex: Int,
    val rect: RectF,
    val rows: List<List<PdfTextBlock>>
)

data class AcroFormFieldInfo(
    val fullyQualifiedName: String,
    val fieldType: String, // "Text", "CheckBox", "Radio", "Choice", "Other"
    val value: String,
    val isChecked: Boolean = false,
    val options: List<String> = emptyList()
)

enum class CompressionPreset(val label: String, val jpegQuality: Int, val dpi: Float) {
    LOW("Low Compression (High Quality)", 85, 180f),
    MEDIUM("Balanced (Recommended)", 65, 130f),
    HIGH("Maximum Compression (Smallest Size)", 40, 96f)
}

enum class WatermarkPositionPreset(val label: String, val xNorm: Float, val yNorm: Float) {
    TOP_LEFT("Top Left", 0.2f, 0.15f),
    TOP_CENTER("Top Center", 0.5f, 0.15f),
    TOP_RIGHT("Top Right", 0.8f, 0.15f),
    MID_LEFT("Mid Left", 0.2f, 0.5f),
    CENTER("Center", 0.5f, 0.5f),
    MID_RIGHT("Mid Right", 0.8f, 0.5f),
    BOT_LEFT("Bottom Left", 0.2f, 0.85f),
    BOT_CENTER("Bottom Center", 0.5f, 0.85f),
    BOT_RIGHT("Bottom Right", 0.8f, 0.85f),
    CUSTOM("Custom", 0.5f, 0.5f)
}

enum class WatermarkPageScope(val label: String) {
    ALL("All Pages"),
    CURRENT("Current Page"),
    ODD("Odd Pages"),
    EVEN("Even Pages"),
    CUSTOM("Custom Range")
}

data class WatermarkConfig(
    val text: String = "",
    val imageUri: String? = null,
    val imageScale: Float = 0.35f,
    val fontName: String = "Helvetica",
    val fontSize: Float = 48f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val opacity: Float = 0.25f,
    val rotationDegrees: Float = 45f,
    val colorArgb: Int = 0xFFDC2626.toInt(),
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val positionPreset: WatermarkPositionPreset = WatermarkPositionPreset.CENTER,
    val isTiled: Boolean = false,
    val isBehindContent: Boolean = false,
    val pageScope: WatermarkPageScope = WatermarkPageScope.ALL,
    val customPagesText: String = "",
    val targetPages: Set<Int>? = null
)

data class DetectedWatermark(
    val isPresent: Boolean,
    val summary: String = "",
    val config: WatermarkConfig? = null,
    val detectedPages: Set<Int> = emptySet()
)

enum class PdfLinkTargetType(val label: String) {
    URL("Web URL / Email"),
    PAGE("Go to Page")
}

enum class PdfLinkStyle(val label: String) {
    INVISIBLE("Invisible"),
    UNDERLINE("Underline"),
    BOX("Box Border")
}

data class PdfLinkAnnotation(
    val id: String,
    val pageIndex: Int,
    val rect: RectF,
    val targetType: PdfLinkTargetType = PdfLinkTargetType.URL,
    val url: String = "",
    val targetPage: Int = 0,
    val labelText: String = "",
    val style: PdfLinkStyle = PdfLinkStyle.UNDERLINE,
    val colorArgb: Int = 0xFF2563EB.toInt()
)

data class LinkDraftConfig(
    val editingLinkId: String? = null,
    val originalRect: RectF? = null,
    val rect: RectF = RectF(0.25f, 0.45f, 0.75f, 0.51f),
    val targetType: PdfLinkTargetType = PdfLinkTargetType.URL,
    val url: String = "https://",
    val targetPage: Int = 0,
    val labelText: String = "",
    val style: PdfLinkStyle = PdfLinkStyle.UNDERLINE,
    val colorArgb: Int = 0xFF2563EB.toInt(),
    val pageScope: WatermarkPageScope = WatermarkPageScope.CURRENT,
    val customPagesText: String = ""
)

data class SensitiveMatch(
    val id: String,
    val label: String,
    val matchedText: String,
    val pageIndex: Int,
    val rect: RectF
)

enum class PageNumberFormat(val label: String) {
    NONE("None"),
    PLAIN("1, 2, 3"),
    PAGE_X("Page 1"),
    PAGE_X_OF_N("Page 1 of N"),
    X_SLASH_N("1 / N"),
    ROMAN("i, ii, iii")
}

enum class HFAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class HeaderFooterConfig(
    val applyHeader: Boolean = true,
    val applyFooter: Boolean = true,
    val headerLeft: String = "",
    val headerCenter: String = "",
    val headerRight: String = "",
    val footerLeft: String = "",
    val footerCenter: String = "",
    val footerRight: String = "",
    val pageNumberFormat: PageNumberFormat = PageNumberFormat.NONE,
    val pageNumberInHeader: Boolean = false,
    val pageNumberAlign: HFAlign = HFAlign.CENTER,
    val startNumber: Int = 1,
    val skipFirstPage: Boolean = false,
    val pageRange: String = "",
    val marginPt: Float = 24f,
    val sideMarginPt: Float = 36f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val fontSizePt: Float = 10f,
    val colorArgb: Int = 0xFF334155.toInt(),
    val showDividerLine: Boolean = false,
    val dividerColorArgb: Int = 0xFF94A3B8.toInt(),
    val logoImagePath: String? = null,
    val logoInHeader: Boolean = true,
    val logoAlign: HFAlign = HFAlign.LEFT,
    val logoWidthNorm: Float = 0.12f
)

data class DetectedHeaderFooter(
    val hasHeader: Boolean = false,
    val hasFooter: Boolean = false,
    val headerLeft: String = "",
    val headerCenter: String = "",
    val headerRight: String = "",
    val footerLeft: String = "",
    val footerCenter: String = "",
    val footerRight: String = "",
    val detectedNumberFormat: PageNumberFormat = PageNumberFormat.NONE,
    val numberInHeader: Boolean = false,
    val numberAlign: HFAlign = HFAlign.CENTER,
    val headerObjectCount: Int = 0,
    val footerObjectCount: Int = 0,
    val headerBottomNorm: Float = 0.11f,
    val footerTopNorm: Float = 0.89f
)
