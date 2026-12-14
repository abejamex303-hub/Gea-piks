package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Dark = Color(0xFF121416)
private val Panel = Color(0xFF202428)
private val Gold = Color(0xFFD6B66A)
private val White = Color(0xFFF5F3ED)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                GeaPicksApp()
            }
        }
    }
}

@Composable
fun GeaPicksApp() {
    val context = LocalContext.current
    var selectedMode by remember { mutableStateOf("") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            errorMessage = ""
        }
    }

    val imageLauncher: () -> Unit = {
        launcher.launch(
            PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly
            )
        )
    }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri
        if (uri != null) {
            loading = true
            photoBitmap = null
            val result = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        val bounds = BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        var sample = 1
                        val maxDimension = maxOf(bounds.outWidth, bounds.outHeight)
                        while (maxDimension / sample > 2048) sample *= 2
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    }
                } catch (e: Exception) {
                    null
                }
            }
            photoBitmap = result
            errorMessage = if (result == null) {
                "No se pudo cargar la fotografía. Probá con otra imagen."
            } else {
                ""
            }
            loading = false
        } else {
            photoBitmap = null
        }
    }

    if (photoBitmap != null && selectedMode == "Imprimir fotografías") {
        PrintLayoutScreen(
            bitmap = photoBitmap!!,
            onBack = {
                selectedMode = ""
                selectedUri = null
                photoBitmap = null
                errorMessage = ""
            }
        )
    } else if (photoBitmap != null) {
        EditorScreen(
            bitmap = photoBitmap!!,
            onBack = {
                selectedMode = ""
                selectedUri = null
                photoBitmap = null
                errorMessage = ""
            },
            onChooseAnother = imageLauncher
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Dark)
                .padding(24.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "GEA PICK'S",
                color = Gold,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tu estudio fotográfico inteligente",
                color = White.copy(alpha = 0.7f),
                fontSize = 14.sp
            )
            Spacer(Modifier.height(30.dp))

            if (loading) {
                CircularProgressIndicator(color = Gold)
                Spacer(Modifier.height(12.dp))
                Text("Cargando fotografía...", color = White)
            } else if (selectedMode.isNotEmpty()) {
                Text(selectedMode, color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text(
                    errorMessage.ifEmpty { "Seleccioná una fotografía de tu galería." },
                    color = if (errorMessage.isEmpty()) White else Color.Red
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = imageLauncher,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold)
                ) {
                    Text("Elegir fotografía", color = Dark)
                }
                TextButton(
                    onClick = {
                        selectedMode = ""
                        selectedUri = null
                        errorMessage = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Volver al inicio", color = White)
                }
            } else {
                Text(
                    "¿Qué vamos a crear hoy?",
                    color = White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(22.dp))
                HomeOption("📸", "Foto carnet", "DNI, pasaporte y formato 4x4") {
                    selectedMode = "Foto carnet"
                    imageLauncher()
                }
                HomeOption("✨", "Editor inteligente", "Mejorá luz, color y nitidez") {
                    selectedMode = "Editor inteligente"
                    imageLauncher()
                }
                HomeOption("🖼️", "Estudio fotográfico", "Fondos y retoques profesionales") {
                    selectedMode = "Estudio fotográfico"
                    imageLauncher()
                }
                HomeOption("🖨️", "Imprimir fotografías", "Prepará tus fotos para imprimir") {
                    selectedMode = "Imprimir fotografías"
                    imageLauncher()
                }
            }

            Spacer(Modifier.weight(1f))
            Text(
                "EDICIÓN LOCAL · PRIVACIDAD EN TU DISPOSITIVO",
                color = Gold.copy(alpha = 0.8f),
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
fun HomeOption(
    icon: String,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 28.sp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(description, color = White.copy(alpha = 0.65f), fontSize = 12.sp)
            }
        }
    }
}
