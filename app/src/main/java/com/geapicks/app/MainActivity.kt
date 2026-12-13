
package com.geapicks.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Dark = Color(0xFF121416)
private val Panel = Color(0xFF202428)
private val Gold = Color(0xFFD6B66A)
private val White = Color(0xFFF5F3ED)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GeaPicksApp()
        }
    }
}

@Composable
fun GeaPicksApp() {
    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Dark)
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

            Spacer(modifier = Modifier.height(36.dp))

            Text(
                text = "¿Qué vamos a crear hoy?",
                color = White,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(22.dp))

            HomeOption("📸", "Foto carnet", "DNI, pasaporte y formato 4x4")
            HomeOption("✨", "Editor inteligente", "Mejorá luz, color y nitidez")
            HomeOption("🖼️", "Estudio fotográfico", "Fondos y retoques profesionales")
            HomeOption("🖨️", "Imprimir fotografías", "Prepará tus fotos para imprimir")

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "EDICIÓN LOCAL · PRIVACIDAD EN TU DISPOSITIVO",
                color = Gold.copy(alpha = 0.8f),
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
fun HomeOption(icon: String, title: String, description: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = icon, fontSize = 28.sp)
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
