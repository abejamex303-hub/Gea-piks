package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editorMode by remember { mutableStateOf("automatic") }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var cropRatio by remember { mutableStateOf<Float?>(null) }
    var cropZoom by remember { mutableFloatStateOf(1f) }
    var cropOffsetX by remember { mutableFloatStateOf(0f) }
    var cropOffsetY by remember { mutableFloatStateOf(0f) }
    var cropPreviewWidthPx by remember { mutableFloatStateOf(0f) }
    var saving by remember { mutableStateOf(false) }
    var autoEnhancing by remember { mutableStateOf(false) }
    var retouchPreview by remember { mutableStateOf<Bitmap?>(null) }
    var noiseReduction by remember { mutableFloatStateOf(0.18f) }
    var sharpness by remember { mutableFloatStateOf(0.25f) }
    var applyingRetouch by remember { mutableStateOf(false) }
    var skinStrength by remember { mutableFloatStateOf(0.22f) }
    var applyingSkinRetouch by remember { mutableStateOf(false) }
    var tutorProcessing by remember { mutableStateOf(false) }
    var sceneAnalyzing by remember { mutableStateOf(false) }
    var sceneMessage by remember { mutableStateOf("") }
    var sceneIsLandscape by remember { mutableStateOf(false) }
    var sceneIsPortrait by remember { mutableStateOf(false) }
    var sceneIsProduct by remember { mutableStateOf(false) }
    var productLook by remember { mutableStateOf(ProductLook.CATALOG) }
    var nightLook by remember { mutableStateOf(NightLook.NATURAL) }
    var restorationLook by remember { mutableStateOf(RestorationLook.CLEAN) }
    var whiteBalanceLook by remember { mutableStateOf(WhiteBalanceLook.AUTO) }
    var proExposure by remember { mutableFloatStateOf(0f) }
    var proShadows by remember { mutableFloatStateOf(0.12f) }
    var proHighlights by remember { mutableFloatStateOf(0.08f) }
    var proContrast by remember { mutableFloatStateOf(1f) }
    var proVibrance by remember { mutableFloatStateOf(1.08f) }
    var proTemperature by remember { mutableFloatStateOf(0f) }
    var proClarity by remember { mutableFloatStateOf(0.12f) }
    var proVignette by remember { mutableFloatStateOf(0f) }
    var perspectiveHorizontal by remember { mutableFloatStateOf(0f) }
    var perspectiveVertical by remember { mutableFloatStateOf(0f) }
    var portraitLook by remember { mutableStateOf(PortraitLook.STUDIO) }
    var landscapeLook by remember { mutableStateOf(LandscapeLook.CANON) }
    var showOriginalPreview by remember { mutableStateOf(false) }
    var detectingFaces by remember { mutableStateOf(false) }
    var faceMessage by remember { mutableStateOf("") }
    var removingBackground by remember { mutableStateOf(false) }
    var backgroundMessage by remember { mutableStateOf("") }
    var backgroundPreview by remember { mutableStateOf<Bitmap?>(null) }
    var customRed by remember { mutableFloatStateOf(220f) }
    var customGreen by remember { mutableFloatStateOf(220f) }
    var customBlue by remember { mutableFloatStateOf(220f) }
    var loadingCustomBackground by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun applyBackground(color: Int?, blur: Boolean, label: String, custom: Bitmap? = null) {
        retouchPreview = null
        removingBackground = true
        backgroundMessage = "Aplicando fondo $label en el dispositivo..."
        scope.launch {
            try {
                backgroundPreview = withContext(Dispatchers.Default) {
                    BackgroundSegmentationEngine.replaceBackground(bitmap, color, blur, custom)
                }
                backgroundMessage = "Fondo $label aplicado. Podés guardar el resultado."
                custom?.recycle()
            } catch (_: Exception) {
                backgroundMessage = "No se pudo cambiar el fondo. Probá con una foto más clara y nítida."
            } finally {
                if (custom != null && !custom.isRecycled) custom.recycle()
                removingBackground = false
            }
        }
    }

    val customBackgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadingCustomBackground = true
            backgroundMessage = "Preparando imagen de fondo..."
            scope.launch {
                val custom = withContext(Dispatchers.IO) {
                    decodeBackgroundBitmap(context, uri, 2048)
                }
                loadingCustomBackground = false
                if (custom != null) {
                    applyBackground(null, false, "personalizado", custom)
                } else {
                    backgroundMessage = "No se pudo abrir esa imagen. Elegí otra fotografía."
                }
            }
        }
    }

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

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        if (uri != null) {
            saving = true
            message = "Guardando fotografía..."
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        val edited = renderEditedBitmap(retouchPreview ?: backgroundPreview ?: bitmap, brightness, contrast, saturation, rotation, cropRatio, cropZoom, cropOffsetX, cropOffsetY, cropPreviewWidthPx)
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            edited.compress(Bitmap.CompressFormat.JPEG, 95, output)
                        } ?: false
                    } catch (_: Exception) {
                        false
                    }
                }
                saving = false
                message = if (saved) "¡Fotografía guardada correctamente!" else "No se pudo guardar. Probá nuevamente."
            }
        }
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
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { editorMode = "automatic" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (editorMode == "automatic") EditorGold else EditorPanel
                )
            ) {
                Text("✨ Automático", color = if (editorMode == "automatic") EditorDark else EditorWhite)
            }
            OutlinedButton(
                onClick = { editorMode = "professional" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (editorMode == "professional") EditorPanel else Color.Transparent
                )
            ) {
                Text("🎛 Profesional", color = if (editorMode == "professional") EditorGold else EditorWhite)
            }
        }
        Text(
            if (editorMode == "automatic") "Edición guiada: Gea-piks toma las decisiones por vos."
            else "Controles avanzados: vos decidís cada ajuste.",
            color = EditorWhite.copy(alpha = 0.62f),
            fontSize = 11.sp
        )
        Spacer(Modifier.height(14.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(18.dp)
        ) {
            Image(
                bitmap = (if (showOriginalPreview) bitmap else (retouchPreview ?: backgroundPreview ?: bitmap)).asImageBitmap(),
                contentDescription = "Vista previa de la fotografía",
                modifier = Modifier
                     .fillMaxWidth()
                    .onSizeChanged { cropPreviewWidthPx = it.width.toFloat() }
                    .then(if (cropRatio != null) Modifier.aspectRatio(cropRatio!!) else Modifier.heightIn(min = 220.dp, max = 420.dp))
                     .pointerInput(cropRatio) {
                        if (cropRatio != null) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                cropZoom = (cropZoom * zoomChange).coerceIn(1f, 4f)
                                cropOffsetX += pan.x
                                cropOffsetY += pan.y
                            }
                        }
                    }
                    .graphicsLayer {
                        rotationZ = rotation
                        scaleX = if (cropRatio != null) cropZoom else 1f
                        scaleY = if (cropRatio != null) cropZoom else 1f
                        translationX = if (cropRatio != null) cropOffsetX else 0f
                        translationY = if (cropRatio != null) cropOffsetY else 0f
                    },
                contentScale = if (cropRatio != null) ContentScale.Crop else ContentScale.Fit,
                alignment = if (cropRatio == 1f) androidx.compose.ui.BiasAlignment(0f, -0.8f) else androidx.compose.ui.Alignment.Center,
                colorFilter = ColorFilter.colorMatrix(colorMatrix)
            )
        }

        if (retouchPreview != null || backgroundPreview != null) {
            OutlinedButton(
                onClick = { showOriginalPreview = !showOriginalPreview },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (showOriginalPreview) "Ver edición aplicada" else "Comparar con original", color = EditorWhite)
            }
            Text(
                if (showOriginalPreview) "Vista original: los cambios siguen conservados." else "Vista editada: revisá el resultado antes de guardar.",
                color = EditorGold,
                fontSize = 11.sp
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("MODO TUTOR", color = EditorGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Gea-piks analiza la foto y aplica mejoras suaves automáticamente. La original nunca se modifica.", color = EditorWhite.copy(alpha = 0.72f), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        tutorProcessing = true
                        showOriginalPreview = false
                        message = "El Modo Tutor está analizando tu fotografía..."
                        scope.launch {
                            var intermediate: Bitmap? = null
                            try {
                                val adjustment = withContext(Dispatchers.Default) {
                                    analyzePhotoForAutoEnhancement(bitmap)
                                }
                                val faces = FaceDetectionEngine.detect(bitmap)
                                intermediate = withContext(Dispatchers.Default) {
                                    PhotoRetouchEngine.apply(bitmap, 0.10f, 0.12f)
                                }
                                val finalImage = if (faces.isNotEmpty()) {
                                    withContext(Dispatchers.Default) {
                                        SkinRetouchEngine.apply(intermediate!!, faces, 0.16f)
                                    }
                                } else intermediate!!.copy(Bitmap.Config.ARGB_8888, true)
                                retouchPreview = finalImage
                                brightness = adjustment.first.coerceIn(-0.10f, 0.10f)
                                contrast = adjustment.second.coerceIn(0.94f, 1.08f)
                                saturation = 1.03f
                                message = if (faces.isEmpty()) {
                                    "Mejora automática lista. No se detectó un rostro; se aplicó solo una mejora general suave."
                                } else {
                                    "¡Listo! Se mejoró luz, detalle y piel con ajustes suaves. Revisá antes de guardar."
                                }
                            } catch (_: Exception) {
                                message = "No se pudo completar el Modo Tutor. Tu foto original sigue intacta."
                            } finally {
                                if (intermediate != null && !intermediate!!.isRecycled) intermediate!!.recycle()
                                tutorProcessing = false
                            }
                        }
                    },
                    enabled = !tutorProcessing && !saving && !removingBackground && !loadingCustomBackground && !applyingRetouch && !applyingSkinRetouch,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) {
                    Text(if (tutorProcessing) "Analizando y mejorando..." else "✨ Mejorar mi foto paso a paso", color = EditorDark)
                }
            }
        }

        if (sceneMessage.isNotEmpty()) {
            Text(sceneMessage, color = EditorGold, fontSize = 13.sp)
        }
        OutlinedButton(
            onClick = {
                sceneAnalyzing = true
                sceneMessage = "Analizando el tipo de fotografía en el dispositivo..."
                scope.launch {
                    try {
                        val faces = FaceDetectionEngine.detect(bitmap)
                        val result = withContext(Dispatchers.Default) {
                            PhotoSceneAnalyzer.analyze(bitmap, faces.size)
                        }
                        sceneMessage = "Tipo de foto: ${result.label}. ${result.recommendation}"
                        sceneIsLandscape = result.label.contains("paisaje", ignoreCase = true)
                        sceneIsPortrait = faces.isNotEmpty()
                        sceneIsProduct = result.label.contains("producto", ignoreCase = true) || result.label.contains("objeto", ignoreCase = true)
                    } catch (_: Exception) {
                        sceneMessage = "No se pudo identificar la escena. La fotografía original sigue intacta."
                    } finally {
                        sceneAnalyzing = false
                    }
                }
            },
            enabled = !sceneAnalyzing && !tutorProcessing && !saving && !removingBackground && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (sceneAnalyzing) "Analizando escena..." else "🔎 Identificar tipo de fotografía", color = EditorWhite)
        }

        if (editorMode == "automatic") {
        if (sceneIsPortrait) {
            Spacer(Modifier.height(8.dp))
            Text("PERFIL DE RETRATO", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Mejora luz y tonos de piel sin cambiar rasgos ni proporciones.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PortraitLook.values().forEach { look ->
                    OutlinedButton(
                        onClick = { portraitLook = look },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text(
                            if (portraitLook == look) "✓ ${look.title}" else look.title,
                            color = if (portraitLook == look) EditorGold else EditorWhite,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Button(
                onClick = {
                    applyingRetouch = true
                    showOriginalPreview = false
                    message = "Mejorando iluminación y tonos del retrato..."
                    scope.launch {
                        try {
                            val source = backgroundPreview ?: bitmap
                            val faces = FaceDetectionEngine.detect(source)
                            if (faces.isEmpty()) {
                                message = "No se detectó un rostro. La foto original sigue intacta."
                            } else {
                                val result = withContext(Dispatchers.Default) {
                                    PortraitEnhancementEngine.apply(source, faces, portraitLook)
                                }
                                retouchPreview = result
                                message = "Perfil de retrato aplicado. Compará con el original antes de guardar."
                            }
                        } catch (_: Exception) {
                            message = "No se pudo mejorar el retrato. La foto original sigue intacta."
                        } finally {
                            applyingRetouch = false
                        }
                    }
                },
                enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
            ) {
                Text("✨ Mejorar retrato", color = EditorDark)
            }
        }

        if (sceneIsProduct) {
            Spacer(Modifier.height(8.dp))
            Text("PERFIL DE PRODUCTO", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Priorizá color fiel, textura y presentación limpia.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProductLook.values().forEach { look ->
                    OutlinedButton(
                        onClick = { productLook = look },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text(
                            if (productLook == look) "✓ ${look.title}" else look.title,
                            color = if (productLook == look) EditorGold else EditorWhite,
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Button(
                onClick = {
                    applyingRetouch = true
                    showOriginalPreview = false
                    message = "Preparando acabado de producto..."
                    scope.launch {
                        try {
                            val source = backgroundPreview ?: bitmap
                            val result = withContext(Dispatchers.Default) {
                                ProductEnhancementEngine.apply(source, productLook)
                            }
                            retouchPreview = result
                            message = "Acabado de producto aplicado. Revisá que el color siga fiel al original."
                        } catch (_: Exception) {
                            message = "No se pudo aplicar el acabado. La foto original sigue intacta."
                        } finally {
                            applyingRetouch = false
                        }
                    }
                },
                enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
            ) {
                Text("📦 Mejorar producto", color = EditorDark)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("FOTOGRAFÍA NOCTURNA", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Recuperá luz en sombras con un ajuste local y moderado. No inventa detalles ni modifica rasgos.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NightLook.values().forEach { look ->
                        OutlinedButton(
                            onClick = { nightLook = look },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                if (nightLook == look) "✓ ${look.title}" else look.title,
                                color = if (nightLook == look) EditorGold else EditorWhite,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        applyingRetouch = true
                        showOriginalPreview = false
                        message = "Recuperando luz y sombras en el dispositivo..."
                        scope.launch {
                            try {
                                val source = retouchPreview ?: backgroundPreview ?: bitmap
                                val result = withContext(Dispatchers.Default) {
                                    NightEnhancementEngine.apply(source, nightLook)
                                }
                                retouchPreview = result
                                message = "Mejora nocturna aplicada. Compará luces y sombras con el original antes de guardar."
                            } catch (_: Exception) {
                                message = "No se pudo mejorar la foto nocturna. La original sigue intacta."
                            } finally {
                                applyingRetouch = false
                            }
                        }
                    },
                    enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) {
                    Text("🌙 Mejorar foto con poca luz", color = EditorDark)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("RESTAURACIÓN FOTOGRÁFICA", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Reducí ruido y recuperá contraste y detalle con un proceso local. No reconstruye partes faltantes ni modifica rasgos.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RestorationLook.values().forEach { look ->
                        OutlinedButton(
                            onClick = { restorationLook = look },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 3.dp)
                        ) {
                            Text(
                                if (restorationLook == look) "✓ ${look.title}" else look.title,
                                color = if (restorationLook == look) EditorGold else EditorWhite,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        applyingRetouch = true
                        showOriginalPreview = false
                        message = "Restaurando fotografía en el dispositivo..."
                        scope.launch {
                            try {
                                val source = retouchPreview ?: backgroundPreview ?: bitmap
                                val result = withContext(Dispatchers.Default) {
                                    PhotoRestorationEngine.apply(source, restorationLook)
                                }
                                retouchPreview = result
                                message = "Restauración aplicada. Compará el resultado con el original antes de guardar."
                            } catch (_: Exception) {
                                message = "No se pudo restaurar la fotografía. La original sigue intacta."
                            } finally {
                                applyingRetouch = false
                            }
                        }
                    },
                    enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) {
                    Text("✨ Restaurar fotografía", color = EditorDark)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("BALANCE DE BLANCOS", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Corregí dominantes amarillas o azules y ajustá la temperatura de color sin conexión.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WhiteBalanceLook.values().forEach { look ->
                        OutlinedButton(
                            onClick = { whiteBalanceLook = look },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 3.dp)
                        ) {
                            Text(
                                if (whiteBalanceLook == look) "✓ ${look.title}" else look.title,
                                color = if (whiteBalanceLook == look) EditorGold else EditorWhite,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        applyingRetouch = true
                        showOriginalPreview = false
                        message = "Corrigiendo temperatura y dominantes de color..."
                        scope.launch {
                            try {
                                val source = retouchPreview ?: backgroundPreview ?: bitmap
                                val result = withContext(Dispatchers.Default) {
                                    WhiteBalanceEngine.apply(source, whiteBalanceLook)
                                }
                                retouchPreview = result
                                message = "Balance de blancos aplicado. Compará con el original antes de guardar."
                            } catch (_: Exception) {
                                message = "No se pudo corregir el balance de blancos. La original sigue intacta."
                            } finally {
                                applyingRetouch = false
                            }
                        }
                    },
                    enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) {
                    Text("🎨 Corregir balance de blancos", color = EditorDark)
                }
            }
        }

        }

        if (editorMode == "professional") {
        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("ESTUDIO PROFESIONAL · LUZ Y COLOR", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Controles avanzados locales: exposición, sombras, altas luces, contraste tonal, color, microcontraste y viñeta.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
                EditorSlider("Exposición", proExposure, -1f, 1f) { proExposure = it }
                EditorSlider("Recuperar sombras", proShadows, 0f, 0.55f) { proShadows = it }
                EditorSlider("Recuperar altas luces", proHighlights, 0f, 0.55f) { proHighlights = it }
                EditorSlider("Contraste tonal", proContrast, 0.75f, 1.35f) { proContrast = it }
                EditorSlider("Intensidad de color", proVibrance, 0.5f, 1.6f) { proVibrance = it }
                EditorSlider("Temperatura", proTemperature, -1f, 1f) { proTemperature = it }
                EditorSlider("Microcontraste", proClarity, 0f, 0.65f) { proClarity = it }
                EditorSlider("Viñeta", proVignette, 0f, 0.65f) { proVignette = it }
                Button(
                    onClick = {
                        applyingRetouch = true
                        showOriginalPreview = false
                        message = "Aplicando acabado profesional de luz y color..."
                        scope.launch {
                            try {
                                val source = retouchPreview ?: backgroundPreview ?: bitmap
                                val result = withContext(Dispatchers.Default) {
                                    ProfessionalAdjustmentEngine.apply(
                                        source, proExposure, proShadows, proHighlights,
                                        proContrast, proVibrance, proTemperature,
                                        proVignette, proClarity
                                    )
                                }
                                retouchPreview = result
                                message = "Acabado profesional aplicado. Compará con el original antes de guardar."
                            } catch (_: Exception) {
                                message = "No se pudo aplicar el acabado profesional. La foto original sigue intacta."
                            } finally {
                                applyingRetouch = false
                            }
                        }
                    },
                    enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground && !loadingCustomBackground,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) {
                    Text(if (applyingRetouch) "Procesando..." else "Aplicar acabado profesional", color = EditorDark)
                }
                OutlinedButton(
                    onClick = {
                        proExposure = 0f
                        proShadows = 0.12f
                        proHighlights = 0.08f
                        proContrast = 1f
                        proVibrance = 1.08f
                        proTemperature = 0f
                        proClarity = 0.12f
                        proVignette = 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Restablecer controles profesionales", color = EditorWhite) }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = EditorPanel),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("PERSPECTIVA Y ENCUADRE", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Corrección trapezoidal suave para edificios, objetos y documentos. Los bordes pueden quedar oscuros; ajustá con moderación.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
                EditorSlider("Perspectiva horizontal", perspectiveHorizontal, -1f, 1f) { perspectiveHorizontal = it }
                EditorSlider("Perspectiva vertical", perspectiveVertical, -1f, 1f) { perspectiveVertical = it }
                Button(
                    onClick = {
                        applyingRetouch = true
                        showOriginalPreview = false
                        message = "Corrigiendo perspectiva en el dispositivo..."
                        scope.launch {
                            try {
                                val source = retouchPreview ?: backgroundPreview ?: bitmap
                                val result = withContext(Dispatchers.Default) {
                                    PerspectiveCorrectionEngine.apply(source, perspectiveHorizontal, perspectiveVertical)
                                }
                                retouchPreview = result
                                message = "Corrección de perspectiva aplicada. Revisá los bordes y compará con el original."
                            } catch (_: Exception) {
                                message = "No se pudo corregir la perspectiva. La fotografía original sigue intacta."
                            } finally {
                                applyingRetouch = false
                            }
                        }
                    },
                    enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
                ) { Text("Aplicar corrección de perspectiva", color = EditorDark) }
                OutlinedButton(
                    onClick = {
                        perspectiveHorizontal = 0f
                        perspectiveVertical = 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Centrar perspectiva", color = EditorWhite) }
            }
        }

        }

        if (editorMode == "automatic" && sceneIsLandscape) {
            Spacer(Modifier.height(8.dp))
            Text("PERFIL DE PAISAJE", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Elegí el acabado antes de aplicar la mejora.", color = EditorWhite.copy(alpha = 0.65f), fontSize = 11.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LandscapeLook.values().forEach { look ->
                    OutlinedButton(
                        onClick = { landscapeLook = look },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text(
                            if (landscapeLook == look) "✓ ${look.title}" else look.title,
                            color = if (landscapeLook == look) EditorGold else EditorWhite,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Button(
                onClick = {
                    applyingRetouch = true
                    showOriginalPreview = false
                    message = "Mejorando cielo, sombras y colores del paisaje..."
                    scope.launch {
                        try {
                            val source = retouchPreview ?: backgroundPreview ?: bitmap
                            val result = withContext(Dispatchers.Default) {
                                LandscapeEnhancementEngine.apply(source, landscapeLook)
                            }
                            retouchPreview = result
                            message = "Mejora de paisaje aplicada. Compará con el original antes de guardar."
                        } catch (_: Exception) {
                            message = "No se pudo mejorar el paisaje. La foto original sigue intacta."
                        } finally {
                            applyingRetouch = false
                        }
                    }
                },
                enabled = !applyingRetouch && !tutorProcessing && !saving && !removingBackground,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
            ) {
                Text("🌄 Mejorar este paisaje", color = EditorDark)
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                autoEnhancing = true
                message = "Analizando luz y color en el dispositivo..."
                scope.launch {
                    val adjustment = withContext(Dispatchers.Default) {
                        analyzePhotoForAutoEnhancement(bitmap)
                    }
                    brightness = adjustment.first
                    contrast = adjustment.second
                    saturation = adjustment.third
                    autoEnhancing = false
                    message = "Mejora automática aplicada. Podés ajustar los controles manualmente."
                }
            },
            enabled = !autoEnhancing && !saving && !removingBackground && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
        ) {
            Text(if (autoEnhancing) "Analizando fotografía..." else "✨ Mejorar automáticamente", color = EditorDark)
        }
        Text(
            "Análisis local de luz y color. Tu fotografía no se sube a internet.",
            color = EditorWhite.copy(alpha = 0.58f),
            fontSize = 11.sp
        )

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                detectingFaces = true
                faceMessage = "Buscando rostros en el dispositivo..."
                scope.launch {
                    try {
                        val faces = FaceDetectionEngine.detect(bitmap)
                        faceMessage = when (faces.size) {
                            0 -> "No se detectaron rostros. Probá con una foto más clara y frontal."
                            1 -> "Se detectó 1 rostro."
                            else -> "Se detectaron ${faces.size} rostros."
                        }
                    } catch (_: Exception) {
                        faceMessage = "No se pudo analizar esta fotografía. Intentá nuevamente."
                    } finally {
                        detectingFaces = false
                    }
                }
            },
            enabled = !detectingFaces && !saving && !autoEnhancing && !removingBackground && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (detectingFaces) "Detectando rostros..." else "Detectar rostros")
        }
        if (faceMessage.isNotEmpty()) {
            Text(faceMessage, color = EditorGold, fontSize = 13.sp)
        }
        Text("Detección facial local. No retoca ni cambia el rostro.", color = EditorWhite.copy(alpha = 0.58f), fontSize = 11.sp)

        if (editorMode == "professional") {
        Spacer(Modifier.height(10.dp))
        Text("FONDO DE LA FOTOGRAFÍA", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Elegí un acabado. El recorte se realiza localmente.", color = EditorWhite.copy(alpha = 0.58f), fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { applyBackground(android.graphics.Color.WHITE, false, "blanco") },
                enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces,
                modifier = Modifier.weight(1f)
            ) { Text("Blanco", color = EditorWhite) }
            OutlinedButton(
                onClick = { applyBackground(android.graphics.Color.rgb(245, 232, 210), false, "crema") },
                enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces,
                modifier = Modifier.weight(1f)
            ) { Text("Crema", color = EditorWhite) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { applyBackground(android.graphics.Color.rgb(190, 218, 245), false, "celeste") },
                enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces,
                modifier = Modifier.weight(1f)
            ) { Text("Celeste", color = EditorWhite) }
            OutlinedButton(
                onClick = { applyBackground(android.graphics.Color.rgb(210, 214, 220), false, "gris") },
                enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces,
                modifier = Modifier.weight(1f)
            ) { Text("Gris", color = EditorWhite) }
        }
        OutlinedButton(
            onClick = { applyBackground(null, true, "desenfocado") },
            enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (removingBackground) "Procesando fondo..." else "Desenfocar fondo", color = EditorWhite) }
        Spacer(Modifier.height(10.dp))
        Text("FONDO PERSONALIZADO", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Elegí un color propio o usá otra fotografía como fondo.", color = EditorWhite.copy(alpha = 0.58f), fontSize = 11.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .background(Color(android.graphics.Color.rgb(customRed.toInt(), customGreen.toInt(), customBlue.toInt())), RoundedCornerShape(10.dp))
            )
            Button(
                onClick = {
                    val customColor = android.graphics.Color.rgb(customRed.toInt(), customGreen.toInt(), customBlue.toInt())
                    applyBackground(customColor, false, "personalizado")
                },
                enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces && !loadingCustomBackground,
                modifier = Modifier.weight(2f),
                colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
            ) { Text("Aplicar color", color = EditorDark) }
        }
        EditorSlider("Rojo", customRed, 0f, 255f) { customRed = it }
        EditorSlider("Verde", customGreen, 0f, 255f) { customGreen = it }
        EditorSlider("Azul", customBlue, 0f, 255f) { customBlue = it }
        OutlinedButton(
            onClick = {
                customBackgroundPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            enabled = !removingBackground && !saving && !autoEnhancing && !detectingFaces && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loadingCustomBackground) "Cargando imagen..." else "Elegir fotografía como fondo", color = EditorWhite)
        }
        if (backgroundMessage.isNotEmpty()) {
            Text(backgroundMessage, color = EditorGold, fontSize = 13.sp)
        }
        Text(
            "Separación de persona en el dispositivo. No se envía la foto a internet.",
            color = EditorWhite.copy(alpha = 0.58f),
            fontSize = 11.sp
        )
        if (backgroundPreview != null) {
            TextButton(
                onClick = {
                    backgroundPreview = null
                    backgroundMessage = "Se restauró la fotografía original."
                },
                enabled = !saving && !removingBackground,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Restaurar fondo original", color = EditorWhite) }
        }

        Spacer(Modifier.height(18.dp))
        Text("RETOQUE Y CALIDAD", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            "Reducción de ruido y nitidez con procesamiento clásico en el teléfono. No altera los rasgos del rostro.",
            color = EditorWhite.copy(alpha = 0.58f),
            fontSize = 11.sp
        )
        EditorSlider("Reducción de ruido", noiseReduction, 0f, 0.6f) { noiseReduction = it }
        EditorSlider("Nitidez", sharpness, 0f, 1.2f) { sharpness = it }
        Button(
            onClick = {
                applyingRetouch = true
                message = "Aplicando retoque en el dispositivo..."
                scope.launch {
                    val result = withContext(Dispatchers.Default) {
                        PhotoRetouchEngine.apply(backgroundPreview ?: bitmap, noiseReduction, sharpness)
                    }
                    retouchPreview = result
                    applyingRetouch = false
                    message = "Retoque aplicado. Podés guardar o seguir ajustando."
                }
            },
            enabled = !applyingRetouch && !saving && !autoEnhancing && !removingBackground && !detectingFaces && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
        ) {
            Text(if (applyingRetouch) "Procesando retoque..." else "Aplicar retoque", color = EditorDark)
        }
        TextButton(
            onClick = {
                retouchPreview = null
                noiseReduction = 0.18f
                sharpness = 0.25f
                message = "Se quitó el retoque aplicado."
            },
            enabled = retouchPreview != null && !applyingRetouch && !saving,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Quitar retoque", color = EditorWhite) }

        Spacer(Modifier.height(14.dp))
        Text("RETOQUE SELECTIVO DE PIEL", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            "Detecta el rostro localmente y suaviza textura fina con protección de bordes. No modifica proporciones ni rasgos.",
            color = EditorWhite.copy(alpha = 0.58f),
            fontSize = 11.sp
        )
        EditorSlider("Suavizado de piel", skinStrength, 0f, 0.65f) { skinStrength = it }
        Button(
            onClick = {
                applyingSkinRetouch = true
                message = "Detectando rostro y aplicando retoque selectivo..."
                scope.launch {
                    try {
                        val source = backgroundPreview ?: bitmap
                        val faces = FaceDetectionEngine.detect(source)
                        if (faces.isEmpty()) {
                            message = "No se encontró un rostro. Probá con una foto frontal y bien iluminada."
                        } else {
                            val result = withContext(Dispatchers.Default) {
                                SkinRetouchEngine.apply(source, faces, skinStrength)
                            }
                            retouchPreview = result
                            message = "Retoque de piel aplicado a ${faces.size} rostro(s). Revisá el resultado antes de guardar."
                        }
                    } catch (_: Exception) {
                        message = "No se pudo aplicar el retoque. Intentá con otra fotografía."
                    } finally {
                        applyingSkinRetouch = false
                    }
                }
            },
            enabled = !applyingSkinRetouch && !applyingRetouch && !saving && !autoEnhancing && !removingBackground && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
        ) {
            Text(if (applyingSkinRetouch) "Analizando rostro..." else "Aplicar suavizado de piel", color = EditorDark)
        }

        Spacer(Modifier.height(16.dp))
        Text("RECORTE PARA CARNET", color = EditorGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Elegí el formato. El encuadre se aplica al centro y no modifica los rasgos del rostro.", color = EditorWhite.copy(alpha = 0.58f), fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { cropRatio = 1f; cropZoom = 1f; cropOffsetX = 0f; cropOffsetY = 0f }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("4×4", color = EditorWhite) }
            OutlinedButton(onClick = { cropRatio = 0.75f; cropZoom = 1f; cropOffsetX = 0f; cropOffsetY = 0f }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("3×4", color = EditorWhite) }
            OutlinedButton(onClick = { cropRatio = 2f / 3f; cropZoom = 1f; cropOffsetX = 0f; cropOffsetY = 0f }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("4×6", color = EditorWhite) }
            OutlinedButton(onClick = { cropRatio = null; cropZoom = 1f; cropOffsetX = 0f; cropOffsetY = 0f }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Original", color = EditorWhite) }
        }
        Text(if (cropRatio != null) "Mové con un dedo y pellizcá con dos para ajustar. Zoom: ${String.format(Locale.US, "%.1f", cropZoom)}×" else "El recorte elegido se aplicará también al guardar.", color = EditorGold, fontSize = 12.sp)
        if (cropRatio != null) {
            TextButton(onClick = { cropZoom = 1f; cropOffsetX = 0f; cropOffsetY = 0f }, modifier = Modifier.fillMaxWidth()) {
                Text("Centrar encuadre", color = EditorWhite)
            }
        }

        Spacer(Modifier.height(16.dp))
        EditorSlider("Brillo", brightness, -0.5f, 0.5f) { brightness = it }
        EditorSlider("Contraste", contrast, 0.5f, 1.8f) { contrast = it }
        EditorSlider("Saturación", saturation, 0f, 2f) { saturation = it }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { rotation = (rotation + 90f) % 360f },
                enabled = !saving && !autoEnhancing,
                modifier = Modifier.weight(1f)
            ) { Text("Girar 90°", color = EditorWhite) }
            OutlinedButton(
                onClick = {
                    brightness = 0f
                    contrast = 1f
                    saturation = 1f
                    rotation = 0f
                    cropRatio = null
                    cropZoom = 1f
                    cropOffsetX = 0f
                    cropOffsetY = 0f
                    backgroundPreview = null
                    retouchPreview = null
                    showOriginalPreview = false
                    noiseReduction = 0.18f
                    sharpness = 0.25f
                    skinStrength = 0.22f
                    backgroundMessage = ""
                    message = ""
                },
                enabled = !saving && !autoEnhancing,
                modifier = Modifier.weight(1f)
            ) { Text("Restablecer", color = EditorWhite) }
        }

        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                message = ""
                saveLauncher.launch("Gea-piks-" + System.currentTimeMillis() + ".jpg")
            },
            enabled = !saving && !autoEnhancing && !removingBackground && !loadingCustomBackground,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorGold)
        ) {
            Text(if (saving) "Guardando..." else "Guardar fotografía", color = EditorDark)
        }

        if (message.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = if (message.startsWith("¡")) EditorGold else EditorWhite, fontSize = 13.sp)
        }

        TextButton(
            onClick = onChooseAnother,
            enabled = !saving && !autoEnhancing,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Elegir otra foto", color = EditorWhite) }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver al inicio", color = EditorWhite)
        }
        Text(
            "La imagen editada se guarda como JPG en la ubicación que elijas.",
            color = EditorWhite.copy(alpha = 0.55f),
            fontSize = 11.sp
        )
    }
}

/*
 * Lightweight on-device image analysis. It samples a small grid rather than
 * processing every pixel, keeping memory and CPU use modest on entry-level phones.
 */
private fun analyzePhotoForAutoEnhancement(source: Bitmap): Triple<Float, Float, Float> {
    val stepX = (source.width / 96).coerceAtLeast(1)
    val stepY = (source.height / 96).coerceAtLeast(1)
    var sum = 0.0
    var sumSquares = 0.0
    var count = 0

    var y = 0
    while (y < source.height) {
        var x = 0
        while (x < source.width) {
            val pixel = source.getPixel(x, y)
            val r = android.graphics.Color.red(pixel) / 255.0
            val g = android.graphics.Color.green(pixel) / 255.0
            val b = android.graphics.Color.blue(pixel) / 255.0
            val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
            sum += luminance
            sumSquares += luminance * luminance
            count++
            x += stepX
        }
        y += stepY
    }

    if (count == 0) return Triple(0f, 1f, 1f)
    val average = sum / count
    val variance = (sumSquares / count - average * average).coerceAtLeast(0.0)
    val deviation = kotlin.math.sqrt(variance)
    val suggestedBrightness = ((0.48 - average) * 0.65).toFloat().coerceIn(-0.18f, 0.18f)
    val suggestedContrast = if (deviation > 0.001) {
        (0.20 / deviation).toFloat().coerceIn(0.88f, 1.16f)
    } else {
        1f
    }
    return Triple(suggestedBrightness, suggestedContrast, 1.06f)
}

private fun renderEditedBitmap(
    source: Bitmap,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    rotation: Float,
    cropRatio: Float?,
    cropZoom: Float,
    cropOffsetX: Float,
    cropOffsetY: Float,
    cropPreviewWidthPx: Float
): Bitmap {
    val working = if (cropRatio != null && cropRatio > 0f) {
        val sourceRatio = source.width.toFloat() / source.height.toFloat()
        val baseWidth: Float
        val baseHeight: Float
        val baseLeft: Float
        val baseTop: Float
        if (sourceRatio > cropRatio) {
            baseHeight = source.height.toFloat()
            baseWidth = (source.height * cropRatio).coerceAtMost(source.width.toFloat())
            baseLeft = (source.width - baseWidth) / 2f
            baseTop = 0f
        } else {
            baseWidth = source.width.toFloat()
            baseHeight = (source.width / cropRatio).coerceAtMost(source.height.toFloat())
            baseLeft = 0f
            baseTop = if (cropRatio == 1f) (source.height - baseHeight) * 0.10f else (source.height - baseHeight) / 2f
        }
        val zoom = cropZoom.coerceIn(1f, 4f)
        val width = (baseWidth / zoom).coerceAtLeast(1f)
        val height = (baseHeight / zoom).coerceAtLeast(1f)
        val previewScale = (cropPreviewWidthPx / baseWidth).coerceAtLeast(0.0001f)
        val centerX = baseLeft + baseWidth / 2f - cropOffsetX / (previewScale * zoom)
        val centerY = baseTop + baseHeight / 2f - cropOffsetY / (previewScale * zoom)
        val left = (centerX - width / 2f).coerceIn(0f, source.width - width)
        val top = (centerY - height / 2f).coerceIn(0f, source.height - height)
        val x = left.toInt().coerceIn(0, source.width - 1)
        val y = top.toInt().coerceIn(0, source.height - 1)
        val w = width.toInt().coerceIn(1, source.width - x)
        val h = height.toInt().coerceIn(1, source.height - y)
        Bitmap.createBitmap(source, x, y, w, h)
    } else source
    val normalizedRotation = ((rotation.toInt() % 360) + 360) % 360
    val swapDimensions = normalizedRotation == 90 || normalizedRotation == 270
    val outputWidth = if (swapDimensions) working.height else working.width
    val outputHeight = if (swapDimensions) working.width else working.height
    val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)

    val color = AndroidColorMatrix().apply {
        setSaturation(saturation)
        val c = contrast
        val b = brightness * 255f
        postConcat(AndroidColorMatrix(floatArrayOf(
            c, 0f, 0f, 0f, b,
            0f, c, 0f, 0f, b,
            0f, 0f, c, 0f, b,
            0f, 0f, 0f, 1f, 0f
        )))
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(color)
    }
    val canvas = Canvas(output)
    canvas.translate(outputWidth / 2f, outputHeight / 2f)
    canvas.rotate(rotation)
    canvas.drawBitmap(working, -working.width / 2f, -working.height / 2f, paint)
    if (working !== source) working.recycle()
    return output
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = EditorWhite, fontWeight = FontWeight.SemiBold)
            Text(String.format(Locale.US, "%.2f", value), color = EditorGold)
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


private fun decodeBackgroundBitmap(
    context: android.content.Context,
    uri: android.net.Uri,
    maxDimension: Int
): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension * 2 ||
            bounds.outHeight / sample > maxDimension * 2
        ) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    } catch (_: Exception) {
        null
    }
}
