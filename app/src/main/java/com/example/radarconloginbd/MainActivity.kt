// ERROR 3 CORREGIDO: El paquete ahora coincide con el nombre del archivo
package com.example.radarconloginbd

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.radarconloginbd.ui.login.ForgotPasswordScreen // <-- MODIFICACIÓN 1
import com.example.radarconloginbd.ui.login.LoginScreen
import com.example.radarconloginbd.ui.radar.HistoryScreen
import com.example.radarconloginbd.ui.radar.RadarScreen
import com.example.radarconloginbd.ui.register.RegisterScreen
import com.example.radarconloginbd.ui.theme.RadarConLoginBDTheme
import com.google.firebase.FirebaseApp

object Destinations {
    const val REGISTER_ROUTE = "register"
    const val LOGIN_ROUTE = "login"
    const val RADAR_ROUTE = "radar"
    const val HISTORY_ROUTE = "history"
    const val FORGOT_PASSWORD_ROUTE = "forgot_password" // <-- MODIFICACIÓN 2
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent {
            RadarConLoginBDTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val showMessage: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    NavHost(navController = navController, startDestination = Destinations.LOGIN_ROUTE) {
        composable(route = Destinations.REGISTER_ROUTE) {
            RegisterScreen(
                onShowMessage = showMessage,
                onRegistrationSuccess = {
                    showMessage("Registro exitoso.")
                    navController.navigate(Destinations.RADAR_ROUTE) {
                        popUpTo(Destinations.REGISTER_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToLogin = { navController.navigate(Destinations.LOGIN_ROUTE) }
            )
        }
        composable(route = Destinations.LOGIN_ROUTE) {
            LoginScreen( // <-- MODIFICACIÓN 3
                onShowMessage = showMessage,
                onLoginSuccess = {
                    showMessage("Inicio de sesión exitoso.")
                    navController.navigate(Destinations.RADAR_ROUTE) {
                        popUpTo(Destinations.LOGIN_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToRegister = { navController.navigate(Destinations.REGISTER_ROUTE) },
                // Le pasamos la acción para navegar a la nueva pantalla
                onNavigateToForgotPassword = { navController.navigate(Destinations.FORGOT_PASSWORD_ROUTE) }
            )
        }
        composable(route = Destinations.RADAR_ROUTE) {
            RadarScreen(
                onShowMessage = showMessage,
                onNavigateToLogin = {
                    navController.navigate(Destinations.LOGIN_ROUTE) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    }
                },
                onNavigateToHistory = { navController.navigate(Destinations.HISTORY_ROUTE) }
            )
        }
        composable(route = Destinations.HISTORY_ROUTE) {
            HistoryScreen(onNavigateBack = { navController.popBackStack() })
        }

        // --- AÑADE ESTE NUEVO DESTINO --- // <-- MODIFICACIÓN 4
        composable(route = Destinations.FORGOT_PASSWORD_ROUTE) {
            ForgotPasswordScreen(
                onNavigateBack = { navController.popBackStack() },
                onShowMessage = showMessage
            )
        }
    }
}
