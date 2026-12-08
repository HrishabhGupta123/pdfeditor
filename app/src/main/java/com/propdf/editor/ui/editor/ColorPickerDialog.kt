package com.propdf.editor.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BasicColorsPalette = listOf(
    0xFFFF8080.toInt(), 0xFFFFFF80.toInt(), 0xFF80FF80.toInt(), 0xFF00FF80.toInt(),
    0xFF80FFFF.toInt(), 0xFF0080FF.toInt(), 0xFFFF80C0.toInt(), 0xFFFF80FF.toInt(),
    0xFFFF0000.toInt(), 0xFFFFFF00.toInt(), 0xFF80FF00.toInt(), 0xFF00FF40.toInt(),
    0xFF00FFFF.toInt(), 0xFF0080C0.toInt(), 0xFF8080C0.toInt(), 0xFFFF00FF.toInt(),
    0xFF804040.toInt(), 0xFFFF8040.toInt(), 0xFF00FF00.toInt(), 0xFF008080.toInt(),
    0xFF004080.toInt(), 0xFF8080FF.toInt(), 0xFF800040.toInt(), 0xFFFF0080.toInt(),
    0xFF800000.toInt(), 0xFFFF8000.toInt(), 0xFF008000.toInt(), 0xFF008040.toInt(),
    0xFF0000FF.toInt(), 0xFF0000A0.toInt(), 0xFF800080.toInt(), 0xFF8000FF.toInt(),
    0xFF400000.toInt(), 0xFF804000.toInt(), 0xFF004000.toInt(), 0xFF004040.toInt(),
    0xFF000080.toInt(), 0xFF000040.toInt(), 0xFF400040.toInt(), 0xFF400080.toInt(),
    0xFF000000.toInt(), 0xFF808000.toInt(), 0xFF808040.toInt(), 0xFF808080.toInt(),
    0xFF408080.toInt(), 0xFFC0C0C0.toInt(), 0xFF5C2D91.toInt(), 0xFFFFFFFF.toInt()
)

@Composable
fun ColorPickerDialog(
    initialColorArgb: Int,
    onColorSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialHsv = remember(initialColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val customColors = remember { mutableStateListOf<Int>() }

    val currentColorInt = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    val red = AndroidColor.red(currentColorInt)
    val green = AndroidColor.green(currentColorInt)
    val blue = AndroidColor.blue(currentColorInt)

    fun setFromRgb(r: Int, g: Int, b: Int) {
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Color", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Basic colors:", style = MaterialTheme.typography.labelMedium)
                // 8x6 Basic Colors grid
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicColorsPalette.chunked(8).forEach { rowColors ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowColors.forEach { c ->
                                val isSel = (c and 0xFFFFFF) == (currentColorInt and 0xFFFFFF)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(22.dp)
                                        .background(Color(c))
                                        .border(
                                            width = if (isSel) 2.dp else 0.7.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else Color.Gray
                                        )
                                        .clickable {
                                            val hsv = FloatArray(3)
                                            AndroidColor.colorToHSV(c, hsv)
                                            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                        }
                                )
                            }
                        }
                    }
                }

                // 2D Hue/Saturation Spectrum
                var specSize by remember { mutableStateOf(IntSize(1, 1)) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .border(1.dp, Color.Gray)
                        .onSizeChanged { specSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = ((offset.x / specSize.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                                sat = (1f - (offset.y / specSize.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / specSize.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                                sat = (1f - (change.position.y / specSize.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val hueStops = listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                        drawRect(brush = Brush.horizontalGradient(hueStops))
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xFF808080))
                            )
                        )
                        val cx = (hue / 360f) * size.width
                        val cy = (1f - sat) * size.height
                        drawCircle(Color.White, radius = 8f, center = Offset(cx, cy), style = Stroke(width = 3f))
                        drawCircle(Color.Black, radius = 5f, center = Offset(cx, cy), style = Stroke(width = 2f))
                    }
                }

                // Brightness / Luminance Slider
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lum", fontSize = 12.sp, modifier = Modifier.width(34.dp))
                    Slider(
                        value = value,
                        onValueChange = { value = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Preview + RGB inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(54.dp, 42.dp)
                                .background(Color(currentColorInt))
                                .border(1.dp, Color.Gray)
                        )
                        Text(
                            String.format("#%06X", 0xFFFFFF and currentColorInt),
                            fontSize = 10.sp
                        )
                    }

                    var rText by remember(red) { mutableStateOf("$red") }
                    var gText by remember(green) { mutableStateOf("$green") }
                    var bText by remember(blue) { mutableStateOf("$blue") }

                    OutlinedTextField(
                        value = rText,
                        onValueChange = {
                            rText = it
                            it.toIntOrNull()?.let { r -> setFromRgb(r, green, blue) }
                        },
                        label = { Text("R", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gText,
                        onValueChange = {
                            gText = it
                            it.toIntOrNull()?.let { g -> setFromRgb(red, g, blue) }
                        },
                        label = { Text("G", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bText,
                        onValueChange = {
                            bText = it
                            it.toIntOrNull()?.let { b -> setFromRgb(red, green, b) }
                        },
                        label = { Text("B", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Custom colors strip + Add button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Custom:", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(onClick = {
                        if (!customColors.contains(currentColorInt)) {
                            customColors.add(0, currentColorInt)
                        }
                    }) {
                        Text("Add to Custom Colors", fontSize = 11.sp)
                    }
                }
                if (customColors.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customColors) { cc ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .background(Color(cc))
                                    .border(1.dp, Color.Gray)
                                    .clickable {
                                        val hsv = FloatArray(3)
                                        AndroidColor.colorToHSV(cc, hsv)
                                        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                    }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onColorSelected(currentColorInt) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
