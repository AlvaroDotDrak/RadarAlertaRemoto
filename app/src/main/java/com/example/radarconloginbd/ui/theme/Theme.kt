package com.example.radarconloginbd.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Definimos el esquema de colores oscuro con nuestra nueva paleta.
private val DarkSecurityColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = DarkBlue,
    secondary = Slate,
    tertiary = LightNeonGreen,
    background = DarkBlue,
    surface = NavyBlue,
    onBackground = LightSlate,
    onSurface = LightSlate,
    onError = ErrorRed
)

@Composable
fun RadarConLoginBDTheme(
    // Forzamos el tema oscuro para mantener la estética de seguridad.
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // Usamos siempre nuestro esquema de colores personalizado.
    val colorScheme = DarkSecurityColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Hacemos que la barra de estado superior use el color de fondo de la app.
            window.statusBarColor = colorScheme.background.toArgb()
            // Le decimos al sistema que los iconos de la barra de estado (hora, batería) deben ser claros.
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography, // Usaremos la tipografía que definiremos en Type.kt
        shapes = Shapes,
        content = content
    )
}
