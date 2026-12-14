package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.floor

private const val A4_WIDTH_PT = 595f
private const val A4_HEIGHT_PT = 842f
private const val POINTS_PER_CM = 72f / 2.54f
private val PrintDark = Color(0xFF121416)
private val PrintPanel = Color(0xFF202428)
private val PrintGold = Color(0xFFD6B66A)
private val PrintWhite = Color(0xFFF5F3ED)

private data class PrintPlacement(val left: Float, val top: Float, val width: Float, val height: Float)
private data class PrintGrid(val columns: Int, val rows: Int, val capacity: Int, val placements: List<PrintPlacement>)

private fun centeredCrop(bitmap: Bitmap, targetRatio: Float): Rect {
    val sourceRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
    return if (sourceRatio > targetRatio) {
        val width = (bitmap.height * targetRatio).toInt().coerceIn(1, bitmap.width)
        val left = (bitmap.width - width) / 2
        Rect(left, 0, left + width, bitmap.height)
    } else {
        val height = (bitmap.width / targetRatio).toInt().coerceIn(1, bitmap.height)
        // Prioriza la parte superior: conserva espacio sobre la cabeza,
        // igual que el encuadre de carnet corregido en el editor.
        val discardedHeight = bitmap.height - height
        val top = (discardedHeight * 0.25f).toInt().coerceIn(0, discardedHeight)
        Rect(0, top, bitmap.width, top + height)
    }
}

private fun createPrintGrid(photoWidthCm: Float, photoHeightCm: Float, marginCm: Float, gapCm: Float): PrintGrid {
    val photoW = photoWidthCm * POINTS_PER_CM
    val photoH = photoHeightCm * POINTS_PER_CM
    val margin = marginCm * POINTS_PER_CM
    val gap = gapCm * POINTS_PER_CM
    val usableW = A4_WIDTH_PT - margin * 2f
    val usableH = A4_HEIGHT_PT - margin * 2f
    val columns = floor((usableW + gap) / (photoW + gap)).toInt().coerceAtLeast(1)
    val rows = floor((usableH + gap) / (photoH + gap)).toInt().coerceAtLeast(1)
    val placements = buildList {
        for (row in 0 until rows) for (column in 0 until columns) {
            add(PrintPlacement(margin + column * (photoW + gap), margin + row * (photoH + gap), photoW, photoH))
        }
    }
    return PrintGrid(columns, rows, columns * rows, placements)
}

@Composable
fun PrintLayoutScreen(bitmap: Bitmap, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoWidth by remember { mutableFloatStateOf(4f) }
    var photoHeight by remember { mutableFloatStateOf(4f) }
    var copies by remember { mutableFloatStateOf(8f) }
    var margin by remember { mutableFloatStateOf(0.5f) }
    var gap by remember { mutableFloatStateOf(0.2f) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val grid = remember(photoWidth, photoHeight, margin, gap) { createPrintGrid(photoWidth, photoHeight, margin, gap) }
    val pages = (copies.toInt() + grid.capacity - 1) / grid.capacity
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val sourceCrop = remember(bitmap, photoWidth, photoHeight) { centeredCrop(bitmap, photoWidth / photoHeight) }
    val sourceCropOffset = IntOffset(sourceCrop.left, sourceCrop.top)
    val sourceCropSize = IntSize(sourceCrop.width(), sourceCrop.height())

    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            saving = true
            message = "Preparando hoja(s) A4..."
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    var document: PdfDocument? = null
                    try {
                        val pdf = PdfDocument()
                        document = pdf
                        val sourceRect = centeredCrop(bitmap, photoWidth / photoHeight)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        var remaining = copies.toInt()
                        for (pageNumber in 1..pages) {
                            val info = PdfDocument.PageInfo.Builder(A4_WIDTH_PT.toInt(), A4_HEIGHT_PT.toInt(), pageNumber).create()
                            val page = pdf.startPage(info)
                            page.canvas.drawColor(android.graphics.Color.WHITE)
                            val onPage = minOf(remaining, grid.capacity)
                            for (index in 0 until onPage) {
                                val p = grid.placements[index]
                                page.canvas.drawBitmap(bitmap, sourceRect, RectF(p.left, p.top, p.left + p.width, p.top + p.height), paint)
                            }
                            document.finishPage(page)
                            remaining -= onPage
                        }
                        val output = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("No se pudo abrir el destino")
                        output.use { pdf.writeTo(it) }
                        true
                    } catch (_: Exception) {
                        false
                    } finally {
                        document?.close()
                    }
                }
                saving = false
                message = if (success) "¡PDF listo para imprimir!" else "No se pudo crear el PDF. Intentá nuevamente."
            }
        }
    }

    Column(Modifier.fillMaxSize().background(PrintDark).verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("ESTUDIO DE IMPRESIÓN", color = PrintGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Prepará tus fotografías en papel A4", color = PrintWhite.copy(alpha = 0.7f), fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = PrintPanel), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text("VISTA PREVIA · A4", color = PrintGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Canvas(Modifier.fillMaxWidth().aspectRatio(A4_WIDTH_PT / A4_HEIGHT_PT)) {
                    drawRect(Color.White)
                    val scaleX = size.width / A4_WIDTH_PT
                    val scaleY = size.height / A4_HEIGHT_PT
                    val visible = minOf(copies.toInt(), grid.capacity)
                    for (index in 0 until visible) {
                        val p = grid.placements[index]
                        drawImage(imageBitmap, srcOffset = sourceCropOffset, srcSize = sourceCropSize, dstOffset = IntOffset((p.left * scaleX).toInt(), (p.top * scaleY).toInt()), dstSize = IntSize((p.width * scaleX).toInt().coerceAtLeast(1), (p.height * scaleY).toInt().coerceAtLeast(1)))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("${copies.toInt()} copias solicitadas · ${grid.capacity} por hoja · $pages hoja(s)", color = PrintWhite, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("TAMAÑO DE FOTOGRAFÍA", color = PrintGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(Triple("4×4", 4f, 4f), Triple("3×4", 3f, 4f), Triple("4×6", 4f, 6f)).forEach { preset ->
                OutlinedButton(onClick = { photoWidth = preset.second; photoHeight = preset.third }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(preset.first, color = PrintWhite)
                }
            }
        }
        Text("Ancho: ${String.format(Locale.US, "%.1f", photoWidth)} cm · Alto: ${String.format(Locale.US, "%.1f", photoHeight)} cm", color = PrintWhite, fontSize = 13.sp)
        PrintSlider("Ancho (cm)", photoWidth, 2f, 8f) { photoWidth = it }
        PrintSlider("Alto (cm)", photoHeight, 2f, 10f) { photoHeight = it }
        PrintSlider("Cantidad de copias", copies, 1f, 40f) { copies = it }
        PrintSlider("Margen de hoja (cm)", margin, 0f, 2f) { margin = it }
        PrintSlider("Separación (cm)", gap, 0f, 1f) { gap = it }
        Card(colors = CardDefaults.cardColors(containerColor = PrintPanel), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text("RESUMEN DE IMPRESIÓN", color = PrintGold, fontWeight = FontWeight.Bold)
                Text("Hoja: A4 · 21 × 29,7 cm", color = PrintWhite, fontSize = 13.sp)
                Text("Distribución: ${grid.columns} columnas × ${grid.rows} filas", color = PrintWhite, fontSize = 13.sp)
                Text("Capacidad: ${grid.capacity} fotos por hoja", color = PrintWhite, fontSize = 13.sp)
                Text("Páginas necesarias: $pages", color = PrintWhite, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { message = ""; savePdfLauncher.launch("Gea-piks-impresion-${System.currentTimeMillis()}.pdf") }, enabled = !saving, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PrintGold)) {
            Text(if (saving) "Generando PDF..." else "Generar PDF para imprimir", color = PrintDark)
        }
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = PrintGold, fontSize = 13.sp)
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver al inicio", color = PrintWhite) }
        Text("El PDF conserva las medidas físicas configuradas. Al imprimir, elegí tamaño real o escala 100%.", color = PrintWhite.copy(alpha = 0.58f), fontSize = 11.sp)
    }
}

@Composable
private fun PrintSlider(label: String, value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = PrintWhite, fontSize = 13.sp)
            Text(String.format(Locale.US, "%.1f", value), color = PrintGold, fontSize = 13.sp)
        }
        Slider(value = value, onValueChange = onChange, valueRange = min..max)
    }
}
