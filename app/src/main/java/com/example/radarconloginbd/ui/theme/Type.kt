package com.example.radarconloginbd.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Si has añadido una fuente personalizada como "Orbitron" en `res/font`:
// import com.example.radarconloginbd.R
// val Orbitron = FontFamily(Font(R.font.orbitron_regular))

// Define la tipografía de la aplicación.
val Typography = Typography(
        // Título principal, como "SYSTEM ACCESS".
        headlineMedium = TextStyle(
                // fontFamily = Orbitron, // Descomenta si usas una fuente personalizada.
                fontFamily = FontFamily.Monospace, // Una buena alternativa si no quieres descargar fuentes.
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = 1.5.sp // Espaciado entre letras para un look "tech".
        ),
        // Texto para botones.
        labelLarge = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
        ),
        // Texto de los campos de entrada.
        bodyLarge = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp
        )
)
