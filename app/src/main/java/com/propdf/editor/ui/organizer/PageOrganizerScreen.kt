package com.propdf.editor.ui.organizer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.propdf.editor.data.FileRepository
import com.propdf.editor.domain.PdfEngine
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageOrganizerScreen(
    filePath: String,
    pdfEngine: PdfEngine,
    fileRepository: FileRepository,
    onBack: () -> Unit
) {
    val file = remember(filePath) { File(filePath) }
    val pageOrder = remember { mutableStateListOf<Int>() }
    val rotations = remember { mutableStateMapOf<Int, Int>() }
    val thumbnails = remember { mutableStateMapOf<Int, Bitmap>() }
    var isBusy by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(filePath) {
        isBusy = true
        val count = pdfEngine.getPageCount(file)
        pageOrder.clear()
        pageOrder.addAll(0 until count)
        for (i in 0 until count) {
            pdfEngine.renderPage(file, i, 360)?.let { thumbnails[i] = it }
        }
        isBusy = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Organize Pages (${pageOrder.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            isBusy = true
                            pdfEngine.insertBlankPage(file, pageOrder.lastOrNull() ?: 0)
                                .onSuccess {
                                    val newCount = pdfEngine.getPageCount(file)
                                    val newIdx = newCount - 1
                                    pageOrder.add(newIdx)
                                    pdfEngine.renderPage(file, newIdx, 360)?.let { thumbnails[newIdx] = it }
                                    snackbarHostState.showSnackbar("Blank page added")
                                }
                            isBusy = false
                        }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Insert Blank Page")
                    }
                    IconButton(onClick = {
                        scope.launch {
                            isBusy = true
                            pdfEngine.reorganizePages(file, pageOrder.toList(), rotations.toMap(), file)
                                .onSuccess {
                                    fileRepository.registerPdfFile(file, file.name)
                                    snackbarHostState.showSnackbar("Pages saved")
                                    onBack()
                                }
                                .onFailure {
                                    snackbarHostState.showSnackbar("Error: ${it.message}")
                                }
                            isBusy = false
                        }
                    }) {
                        Icon(Icons.Default.Save, contentDescription = "Save Order")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(pageOrder, key = { idx, origPage -> "${idx}_$origPage" }) { index, origPage ->
                    val rot = rotations[origPage] ?: 0
                    Card {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.75f)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = thumbnails[origPage]
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Page ${origPage + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { rotationZ = rot.toFloat() }
                                    )
                                } else {
                                    Text("p.${origPage + 1}", color = Color.Gray)
                                }
                            }
                            Text(
                                "Page ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val item = pageOrder.removeAt(index)
                                            pageOrder.add(index - 1, item)
                                        }
                                    },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Move Left")
                                }
                                IconButton(onClick = {
                                    rotations[origPage] = (rot + 90) % 360
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, "Rotate")
                                }
                                IconButton(
                                    onClick = {
                                        if (pageOrder.size > 1) pageOrder.removeAt(index)
                                    },
                                    enabled = pageOrder.size > 1
                                ) {
                                    Icon(Icons.Default.Delete, "Delete")
                                }
                                IconButton(
                                    onClick = {
                                        if (index < pageOrder.lastIndex) {
                                            val item = pageOrder.removeAt(index)
                                            pageOrder.add(index + 1, item)
                                        }
                                    },
                                    enabled = index < pageOrder.lastIndex
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Move Right")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
