package com.geapicks.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val EditorDark = Color(0xFF121416)
private val EditorPanel = Color(0xFF202428)
private val EditorGold = Color(0xFFD6B66A)
private val EditorWhite = Color(0xFFF5F3ED)

@Composable
fun EditorScreen(
    bitmap: Bitmap,
    onBack: () -> Unit,
    onChooseAnother: () -> Unit
) {
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    val colorMatrix = remember(brightness, contrast, saturation) {
        val sat = ColorMatrix().apply { setToSaturation(saturation) }
        val c = contrast
        val b = brightness * 255f
        val tone = ColorMatrix(floatArrayOf(
            c, 0f, 0f, 0f, b,
            0f, c, 0f, 0f, b,
            0f, 0f, c, 0f, b,
            0f, 0f, 0f, 1f, 0f
        ))
        sat.apply { timesAssign(tone) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorDark)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("EDITOR FOTOGRÁFICO", color = EditorGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Ajustes de imagen · Vista previa", color = EditorWhite.copy(alpha = 0.7f), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(18.dp)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Vista previa de la fotografía",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 420.dp)
                    .graphicsLayer { rotationZ = rotation },
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(colorMatrix)
            )
        }

        Spacer(Modifier.height(20.dp))
        EditorSlider("Brillo", brightness, -0.5f, 0.5f, "0") { brightness = it }
        EditorSlider("Contraste", contrast, 0.5f, 1.8f, "1.0") { contrast = it }
        EditorSlider("Saturación", saturation, 0f, 2f, "1.0") { saturation = it }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { rotation = (rotation + 90f) % 360f },
                modifier = Modifier.weight(1f)
            ) { Text("Girar 90°", color = EditorWhite) }
            OutlinedButton(
                onClick = {
                    brightness = 0f
                    contrast = 1f
                    saturation = 1f
                    rotation = 0f
                },
                modifier = Modifier.weight(1f)
            ) { Text("Restablecer", color = EditorWhite) }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onChooseAnother,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
        ) { Text("Elegir otra foto", color = EditorDark) }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver al inicio", color = EditorWhite)
        }
        Text(
            "Los ajustes actuales son una vista previa; la exportación se incorporará en la siguiente etapa.",
            color = EditorWhite.copy(alpha = 0.55f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = EditorWhite, fontWeight = FontWeight.SemiBold)
            Text(String.format(java.util.Locale.US, "%.2f", value), color = EditorGold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = min..max,
            colors = SliderDefaults.colors(
                thumbColor = EditorGold,
                activeTrackColor = EditorGold
            )
        )
    }
}
