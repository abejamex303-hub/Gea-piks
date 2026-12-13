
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
                    context.contentResolver
                        .openInputStream(uri)
                        ?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                } catch (e: Exception) {
                    null
                }
            }

            photoBitmap = result

            errorMessage = if (result == null) {
                "No se pudo cargar la fotografía."
            } else {
                ""
            }

            loading = false

        } else {
            photoBitmap = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Dark)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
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

        Spacer(modifier = Modifier.height(30.dp))

        if (selectedMode.isEmpty()) {

            Text(
                text = "¿Qué vamos a crear hoy?",
                color = White,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(22.dp))

            HomeOption(
                icon = "📸",
                title = "Foto carnet",
                description = "DNI, pasaporte y formato 4x4"
            ) {
                selectedMode = "Foto carnet"
                imageLauncher()
            }

            HomeOption(
                icon = "✨",
                title = "Editor inteligente",
                description = "Mejorá luz, color y nitidez"
            ) {
                selectedMode = "Editor inteligente"
                imageLauncher()
            }

            HomeOption(
                icon = "🖼️",
                title = "Estudio fotográfico",
                description = "Fondos y retoques profesionales"
            ) {
                selectedMode = "Estudio fotográfico"
                imageLauncher()
            }

            HomeOption(
                icon = "🖨️",
                title = "Imprimir fotografías",
                description = "Prepará tus fotos para imprimir"
            ) {
                selectedMode = "Imprimir fotografías"
                imageLauncher()
            }

        } else {

            Text(
                text = selectedMode,
                color = Gold,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            when {

                loading -> {

                    CircularProgressIndicator(color = Gold)

                    Text(
                        text = "Cargando fotografía...",
                        color = White
                    )
                }

                photoBitmap != null -> {

                    Image(
                        bitmap = photoBitmap!!.asImageBitmap(),
                        contentDescription = "Fotografía seleccionada",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        contentScale = ContentScale.Fit
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Fotografía cargada correctamente",
                        color = Gold
                    )
                }

                errorMessage.isNotEmpty() -> {

                    Text(
                        text = errorMessage,
                        color = Color.Red
                    )
                }

                else -> {

                    Text(
                        text = "Seleccioná una fotografía de tu galería.",
                        color = White
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = imageLauncher,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold
                )
            ) {
                Text(
                    text = "Elegir otra fotografía",
                    color = Dark
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    selectedMode = ""
                    selectedUri = null
                    photoBitmap = null
                    errorMessage = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Volver al inicio",
                    color = White
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "EDICIÓN LOCAL · PRIVACIDAD EN TU DISPOSITIVO",
            color = Gold.copy(alpha = 0.8f),
            fontSize = 10.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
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
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Panel
        )
    ) {

        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = icon,
                fontSize = 28.sp
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column {

                Text(
                    text = title,
                    color = White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = description,
                    color = White.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
