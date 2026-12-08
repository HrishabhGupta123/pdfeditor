package com.propdf.editor.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.propdf.editor.data.db.SignatureEntity

@Composable
fun SignaturePadDialog(
    savedSignatures: List<SignatureEntity>,
    onSelectSaved: (SignatureEntity) -> Unit,
    onDeleteSaved: (SignatureEntity) -> Unit = {},
    onSaveNew: (label: String, bitmap: Bitmap, saveToLibrary: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(1) } // 0 = Type, 1 = Draw, 2 = Image
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 260)) }
    var typedName by remember { mutableStateOf("") }
    var selectedTypeStyle by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("My Signature") }
    var inkColorInt by remember { mutableIntStateOf(Color.BLACK) }
    var saveToLibrary by remember { mutableStateOf(true) }

    var rawPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var extractedPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var extractSensitivity by remember { mutableFloatStateOf(0.55f) }

    LaunchedEffect(rawPhotoBitmap, inkColorInt, extractSensitivity) {
        val raw = rawPhotoBitmap
        extractedPhotoBitmap = if (raw != null) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                extractSignatureFromPhoto(raw, inkColorInt, extractSensitivity)
            }
        } else null
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val raw = BitmapFactory.decodeStream(input, null, opts)
                    if (raw != null) {
                        rawPhotoBitmap = raw
                        activeTab = 2
                    }
                }
            }
        }
    }

    val canApply = when (activeTab) {
        0 -> typedName.isNotBlank()
        1 -> strokes.isNotEmpty()
        else -> extractedPhotoBitmap != null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (savedSignatures.isNotEmpty()) {
                    Text("Saved Signatures (tap to place):", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedSignatures, key = { it.id }) { sig ->
                            val bmp = remember(sig.imagePath) { BitmapFactory.decodeFile(sig.imagePath) }
                            if (bmp != null) {
                                Box {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .border(1.dp, MaterialTheme.colorScheme.outline)
                                            .clickable { onSelectSaved(sig) }
                                            .padding(6.dp)
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = sig.label,
                                            modifier = Modifier.size(88.dp, 46.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .background(androidx.compose.ui.graphics.Color(0xFFEF4444), CircleShape)
                                            .clickable { onDeleteSaved(sig) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Delete signature",
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Type | Draw | Image tabs (Adobe-style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Type") },
                        leadingIcon = { Icon(Icons.Default.Keyboard, null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Draw") },
                        leadingIcon = { Icon(Icons.Default.Draw, null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text("Image") },
                        leadingIcon = { Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp)) }
                    )
                }

                // Ink Color picker
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Color:", style = MaterialTheme.typography.labelMedium)
                    listOf(Color.BLACK, 0xFF1E3A8A.toInt(), 0xFFDC2626.toInt(), 0xFF065F46.toInt(), 0xFF6D28D9.toInt()).forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(androidx.compose.ui.graphics.Color(col), CircleShape)
                                .border(
                                    width = if (inkColorInt == col) 2.5.dp else 1.dp,
                                    color = if (inkColorInt == col) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { inkColorInt = col }
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        var showStyleMenu by remember { mutableStateOf(false) }
                        val sampleText = typedName.trim().ifBlank { "Signature" }
                        OutlinedTextField(
                            value = typedName,
                            onValueChange = { typedName = it },
                            label = { Text("Type your name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val typedPreview = remember(typedName, inkColorInt, selectedTypeStyle) {
                            if (typedName.isBlank()) null
                            else renderTypedSignatureToBitmap(typedName.trim(), inkColorInt, selectedTypeStyle)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(androidx.compose.ui.graphics.Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outline),
                            contentAlignment = Alignment.Center
                        ) {
                            if (typedPreview != null) {
                                Image(
                                    bitmap = typedPreview.asImageBitmap(),
                                    contentDescription = "Signature preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                )
                            } else {
                                Text(
                                    text = "Signature Preview",
                                    color = androidx.compose.ui.graphics.Color(inkColorInt).copy(alpha = 0.35f),
                                    fontSize = 24.sp,
                                    fontFamily = FontFamily.Cursive,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = { showStyleMenu = true },
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                Text("Change style")
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Change style")
                            }
                            DropdownMenu(
                                expanded = showStyleMenu,
                                onDismissRequest = { showStyleMenu = false },
                                modifier = Modifier.background(androidx.compose.ui.graphics.Color.White)
                            ) {
                                (0..4).forEach { styleIdx ->
                                    val styleBmp = remember(sampleText, inkColorInt, styleIdx) {
                                        renderTypedSignatureToBitmap(sampleText, inkColorInt, styleIdx)
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Image(
                                                bitmap = styleBmp.asImageBitmap(),
                                                contentDescription = "Style ${styleIdx + 1}",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp)
                                            )
                                        },
                                        onClick = {
                                            selectedTypeStyle = styleIdx
                                            showStyleMenu = false
                                        },
                                        modifier = if (selectedTypeStyle == styleIdx) {
                                            Modifier.background(androidx.compose.ui.graphics.Color(0xFFE5E7EB))
                                        } else Modifier
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .clipToBounds()
                                .background(androidx.compose.ui.graphics.Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outline)
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val clamped = Offset(
                                                offset.x.coerceIn(0f, size.width.toFloat()),
                                                offset.y.coerceIn(0f, size.height.toFloat())
                                            )
                                            currentStroke = listOf(clamped)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val clamped = Offset(
                                                change.position.x.coerceIn(0f, size.width.toFloat()),
                                                change.position.y.coerceIn(0f, size.height.toFloat())
                                            )
                                            currentStroke = currentStroke + clamped
                                        },
                                        onDragEnd = {
                                            if (currentStroke.isNotEmpty()) {
                                                strokes.add(currentStroke)
                                                currentStroke = emptyList()
                                            }
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val allStrokes = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() })
                                val strokeCol = androidx.compose.ui.graphics.Color(inkColorInt)
                                for (stroke in allStrokes) {
                                    for (i in 0 until stroke.size - 1) {
                                        drawLine(
                                            color = strokeCol,
                                            start = stroke[i],
                                            end = stroke[i + 1],
                                            strokeWidth = 6f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Transparent signature scan", style = MaterialTheme.typography.labelMedium)
                            OutlinedButton(onClick = { photoPicker.launch("image/*") }) {
                                Text(if (rawPhotoBitmap == null) "Pick Photo" else "Change")
                            }
                        }
                        val preview = extractedPhotoBitmap
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(androidx.compose.ui.graphics.Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outline),
                            contentAlignment = Alignment.Center
                        ) {
                            if (preview != null) {
                                Image(
                                    bitmap = preview.asImageBitmap(),
                                    contentDescription = "Extracted signature",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                )
                            } else {
                                Text("Pick a photo of your signature", color = androidx.compose.ui.graphics.Color.Gray, fontSize = 12.sp)
                            }
                        }
                        if (rawPhotoBitmap != null) {
                            Text("Ink sensitivity", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = extractSensitivity,
                                onValueChange = { extractSensitivity = it },
                                valueRange = 0.25f..0.85f
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { saveToLibrary = !saveToLibrary }
                ) {
                    Checkbox(checked = saveToLibrary, onCheckedChange = { saveToLibrary = it })
                    Text("Save signature", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val bmp = when (activeTab) {
                        0 -> renderTypedSignatureToBitmap(typedName.trim(), inkColorInt, selectedTypeStyle)
                        1 -> renderStrokesToBitmap(strokes, canvasSize, inkColorInt)
                        else -> extractedPhotoBitmap ?: return@TextButton
                    }
                    val sigLabel = when (activeTab) {
                        0 -> typedName.trim().take(18)
                        2 -> "Photo Sign"
                        else -> label.ifBlank { "Signature" }
                    }
                    onSaveNew(sigLabel, bmp, saveToLibrary)
                },
                enabled = canApply
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                if (activeTab == 1) {
                    TextButton(onClick = { strokes.clear() }) { Text("Clear") }
                    Spacer(Modifier.size(4.dp))
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

/**
 * Adaptive local-background signature extractor:
 * Compares each pixel against its local grid neighborhood's paper brightness (75th percentile)
 * so uneven shadows on camera photos do NOT turn the whole image black, then recolors ink
 * pixels with [targetInkColor] and crops tightly to the signature bounds.
 */
private fun extractSignatureFromPhoto(
    src: Bitmap,
    targetInkColor: Int,
    sensitivity: Float = 0.55f
): Bitmap {
    val maxDim = 640
    val scale = if (src.width > maxDim || src.height > maxDim) {
        maxDim.toFloat() / maxOf(src.width, src.height)
    } else 1f
    val w = (src.width * scale).toInt().coerceAtLeast(1)
    val h = (src.height * scale).toInt().coerceAtLeast(1)
    val scaledTmp = if (scale < 1f) Bitmap.createScaledBitmap(src, w, h, true) else src
    val pixels = IntArray(w * h)
    scaledTmp.getPixels(pixels, 0, w, 0, 0, w, h)
    if (scaledTmp !== src) scaledTmp.recycle()

    // Compute luminance per pixel and local 8x8 grid background luminance
    val lumArr = FloatArray(w * h)
    for (i in pixels.indices) {
        val p = pixels[i]
        lumArr[i] = 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
    }

    val gridCols = 8
    val gridRows = 8
    val cellW = (w / gridCols).coerceAtLeast(1)
    val cellH = (h / gridRows).coerceAtLeast(1)
    val cellBgLum = FloatArray(gridRows * gridCols)
    for (gr in 0 until gridRows) {
        for (gc in 0 until gridCols) {
            val x0 = gc * cellW
            val y0 = gr * cellH
            val x1 = if (gc == gridCols - 1) w else (x0 + cellW).coerceAtMost(w)
            val y1 = if (gr == gridRows - 1) h else (y0 + cellH).coerceAtMost(h)
            val samples = ArrayList<Float>((x1 - x0) * (y1 - y0) / 4 + 1)
            var y = y0
            while (y < y1) {
                var x = x0
                while (x < x1) {
                    samples.add(lumArr[y * w + x])
                    x += 2
                }
                y += 2
            }
            if (samples.isEmpty()) {
                cellBgLum[gr * gridCols + gc] = 220f
            } else {
                samples.sort()
                cellBgLum[gr * gridCols + gc] = samples[(samples.size * 0.75f).toInt().coerceIn(0, samples.lastIndex)]
            }
        }
    }

    // Threshold margin: higher sensitivity -> smaller margin needed to count as ink
    val margin = (18f + (1f - sensitivity) * 40f).coerceIn(14f, 55f)
    val targetR = Color.red(targetInkColor)
    val targetG = Color.green(targetInkColor)
    val targetB = Color.blue(targetInkColor)

    var minInkX = w
    var minInkY = h
    var maxInkX = -1
    var maxInkY = -1

    for (y in 0 until h) {
        val gr = (y / cellH).coerceIn(0, gridRows - 1)
        for (x in 0 until w) {
            val idx = y * w + x
            val srcA = Color.alpha(pixels[idx])
            if (srcA < 20) {
                pixels[idx] = Color.TRANSPARENT
                continue
            }
            val gc = (x / cellW).coerceIn(0, gridCols - 1)
            val localBg = cellBgLum[gr * gridCols + gc]
            val diff = localBg - lumArr[idx]
            if (diff <= margin) {
                pixels[idx] = Color.TRANSPARENT
            } else {
                val strength = ((diff - margin) / 55f).coerceIn(0f, 1f)
                val newA = (strength * srcA).toInt().coerceIn(0, 255)
                pixels[idx] = Color.argb(newA, targetR, targetG, targetB)
                if (newA > 25) {
                    if (x < minInkX) minInkX = x
                    if (x > maxInkX) maxInkX = x
                    if (y < minInkY) minInkY = y
                    if (y > maxInkY) maxInkY = y
                }
            }
        }
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setHasAlpha(true)
        setPixels(pixels, 0, w, 0, 0, w, h)
    }

    if (maxInkX > minInkX + 4 && maxInkY > minInkY + 4) {
        val pad = 8
        val cl = (minInkX - pad).coerceAtLeast(0)
        val ct = (minInkY - pad).coerceAtLeast(0)
        val cw = (maxInkX - minInkX + pad * 2).coerceAtMost(w - cl)
        val ch = (maxInkY - minInkY + pad * 2).coerceAtMost(h - ct)
        val cropped = Bitmap.createBitmap(out, cl, ct, cw, ch).apply {
            setHasAlpha(true)
        }
        if (cropped !== out) out.recycle()
        return cropped
    }
    return out
}

private fun renderTypedSignatureToBitmap(name: String, inkColor: Int, styleIndex: Int = 0): Bitmap {
    val paint = Paint().apply {
        color = inkColor
        isAntiAlias = true
        when (styleIndex) {
            0 -> { // Clean cursive pen
                typeface = Typeface.create("cursive", Typeface.NORMAL)
                textSize = 86f
                textSkewX = -0.18f
            }
            1 -> { // Bold flowing cursive
                typeface = Typeface.create("cursive", Typeface.BOLD)
                textSize = 84f
                textSkewX = -0.24f
                letterSpacing = -0.04f
            }
            2 -> { // Casual slanted handwriting
                typeface = Typeface.create("casual", Typeface.ITALIC)
                textSize = 74f
                textSkewX = -0.18f
            }
            3 -> { // Tight slanted brush script
                typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC)
                textSize = 84f
                textSkewX = -0.34f
                letterSpacing = -0.06f
            }
            else -> { // Classic slanted serif
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textSize = 74f
                textSkewX = -0.26f
                letterSpacing = -0.02f
            }
        }
    }
    val textW = paint.measureText(name).toInt().coerceAtLeast(120)
    val w = textW + 72
    val h = 140
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setHasAlpha(true) }
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.TRANSPARENT)
    canvas.drawText(name, 32f, 96f, paint)
    return bmp
}

private fun renderStrokesToBitmap(strokes: List<List<Offset>>, size: IntSize, inkColor: Int): Bitmap {
    val w = size.width.coerceAtLeast(300)
    val h = size.height.coerceAtLeast(150)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.TRANSPARENT)
    val paint = Paint().apply {
        color = inkColor
        strokeWidth = 7f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    for (stroke in strokes) {
        if (stroke.size < 2) continue
        val path = Path()
        path.moveTo(stroke.first().x, stroke.first().y)
        for (pt in stroke.drop(1)) {
            path.lineTo(pt.x, pt.y)
        }
        canvas.drawPath(path, paint)
    }
    return bmp
}
