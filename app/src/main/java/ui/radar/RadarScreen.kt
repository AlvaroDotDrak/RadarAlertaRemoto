package com.example.radarconloginbd.ui.radar

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val POLLING_INTERVAL_MS = 500L
private const val SWEEP_INTERVAL_MS = 50L
private const val MAX_DISTANCE_CM = 200f

data class RadarData(val angle: Float, val distance: Int, val timestamp: Long = System.currentTimeMillis())

data class DetectionRecord(
    val userId: String = "",
    val angle: Int = 0,
    val distance: Int = 0,
    @ServerTimestamp val timestamp: Date? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    onShowMessage: (String) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    var detectedPoints by remember { mutableStateOf<List<RadarData>>(emptyList()) }
    var connectionStatus by remember { mutableStateOf("Inicializando...") }
    var espIpAddress by remember { mutableStateOf("") }
    var showSettingsDialog by remember { mutableStateOf(false) }

    var isAutoSweepEnabled by remember { mutableStateOf(false) }
    var alarmDistance by remember { mutableStateOf(25f) }
    var isDemoMode by remember { mutableStateOf(false) }
    var manualServoAngle by remember { mutableStateOf(90f) }

    val scope = rememberCoroutineScope()
    val client = remember { OkHttpClient() }
    val auth = Firebase.auth
    val db = Firebase.firestore
    val context = LocalContext.current
    val sharedPreferences = remember { context.getSharedPreferences("RadarAppPrefs", Context.MODE_PRIVATE) }

    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_ALARM, 100)
        } catch (e: RuntimeException) {
            Log.e("RadarScreen", "Fallo al inicializar ToneGenerator", e)
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            toneGenerator?.release()
        }
    }

    fun sendCommand(endpoint: String, params: String) {
        if (espIpAddress.isBlank() && !isDemoMode) {
            onShowMessage("Error: La IP del ESP no está configurada.")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val url = "http://$espIpAddress/$endpoint?$params"
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.e("SendCommand", "Error ESP32 (${response.code}): ${response.body?.string()}")
                    }
                }
            } catch (e: Exception) {
                Log.e("SendCommand", "Error de red al enviar comando", e)
                withContext(Dispatchers.Main) { onShowMessage("Error de conexión al ESP32.") }
            }
        }
    }

    fun handleNewData(data: RadarData) {
        val now = System.currentTimeMillis()
        val updatedPoints = (detectedPoints + data).filter { now - it.timestamp < 4000 }
        detectedPoints = updatedPoints

        // Esta es la condición que guarda en la base de datos.
        // Si la distancia es menor que la distancia de la alarma, se guarda.
        if (data.distance in 1 until alarmDistance.toInt()) {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 200)
            val userId = auth.currentUser?.uid
            if (userId != null) {
                val detection = DetectionRecord(userId = userId, angle = data.angle.toInt(), distance = data.distance)
                db.collection("detections").add(detection)
                    .addOnSuccessListener { Log.i("Firestore", "Detección demo guardada.") }
                    .addOnFailureListener { e -> Log.w("Firestore", "Error al guardar detección demo.", e) }
            }
        }
    }

    DisposableEffect(isDemoMode, espIpAddress) {
        espIpAddress = sharedPreferences.getString("esp_ip_address", "") ?: ""
        val job = scope.launch(Dispatchers.IO) {
            if (isDemoMode) {
                withContext(Dispatchers.Main) { connectionStatus = "Modo Demo" }
                var demoAngle = 0f
                var sweepDir = 2f


                // Objetos simulados. ¡Algunos están cerca para activar la alarma!
                data class DemoObject(val angle: Float, val distance: Int)
                val demoObjects = listOf(
                    DemoObject(angle = 30f, distance = 15),  // <-- Este activará la alarma y se guardará en el historial.
                    DemoObject(angle = 80f, distance = 120), // Este no.
                    DemoObject(angle = 150f, distance = 20)  // <-- Este también se guardará en el historial.
                )

                while (isActive) {
                    demoAngle += sweepDir
                    if (demoAngle >= 180f || demoAngle <= 0f) sweepDir *= -1

                    // Comprueba si el ángulo de barrido pasa por encima de un objeto simulado.
                    val detectedObject = demoObjects.find { demoAngle in (it.angle - 4)..(it.angle + 4) }
                    val distance = detectedObject?.distance ?: 300 // Si no hay objeto, distancia lejana.

                    // Llama a handleNewData, que ahora guardará la detección si es cercana.
                    withContext(Dispatchers.Main) {
                        handleNewData(RadarData(angle = demoAngle, distance = distance))
                    }
                    delay(30) // Un pequeño retardo para que el barrido sea fluido.
                }
            } else {
                // ... (código del modo real sin cambios) ...
                while (isActive) {
                    if (espIpAddress.isNotBlank()) {
                        try {
                            val request = Request.Builder().url("http://$espIpAddress/data").build()
                            client.newCall(request).execute().use { response ->
                                val responseBody = response.body?.string()
                                if (response.isSuccessful && responseBody != null) {
                                    val json = JSONObject(responseBody)
                                    val data = RadarData(json.getInt("angle").toFloat(), json.getInt("distance"))
                                    withContext(Dispatchers.Main) {
                                        handleNewData(data)
                                        connectionStatus = "Conectado"
                                    }
                                } else {
                                    withContext(Dispatchers.Main) { connectionStatus = "Error HTTP ${response.code}" }
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("RadarScreen", "Fallo en el bucle de red", e)
                            withContext(Dispatchers.Main) { connectionStatus = "Error de Conexión" }
                        }
                    } else {
                        withContext(Dispatchers.Main) { connectionStatus = "IP no configurada" }
                    }
                    delay(if(isAutoSweepEnabled) SWEEP_INTERVAL_MS else POLLING_INTERVAL_MS)
                }
            }
        }
        onDispose { job.cancel() }
    }

    if (showSettingsDialog) {
        var tempIp by remember { mutableStateOf(espIpAddress) }
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Configurar IP del Dispositivo") },
            text = { OutlinedTextField(value = tempIp, onValueChange = { tempIp = it }, label = { Text("Dirección IP") }) },
            confirmButton = {
                Button(onClick = {
                    sharedPreferences.edit().putString("esp_ip_address", tempIp).apply()
                    espIpAddress = tempIp
                    showSettingsDialog = false
                    onShowMessage("IP guardada: $tempIp")
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Cancelar") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Control de Radar") }, actions = {
                IconButton(onClick = { showSettingsDialog = true }) { Icon(Icons.Default.Settings, "Ajustes") }
                IconButton(onClick = onNavigateToHistory) { Icon(Icons.Default.List, "Historial") }
                IconButton(onClick = { auth.signOut(); onNavigateToLogin() }) { Icon(Icons.Default.ExitToApp, "Cerrar Sesión") }
            })
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(connectionStatus, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(8.dp))
            RadarView(points = detectedPoints, modifier = Modifier.fillMaxWidth().weight(1f))
            Spacer(modifier = Modifier.height(16.dp))
            ControlsPanel(
                isAutoSweepEnabled, isDemoMode, alarmDistance, manualServoAngle,
                onAutoSweepChange = { isEnabled ->
                    isAutoSweepEnabled = isEnabled
                    sendCommand("autosweep", "mode=${if (isEnabled) 1 else 0}")
                },
                onDemoModeChange = { isDemoMode = it },
                onAlarmDistanceChange = { distance -> alarmDistance = distance },
                onAlarmDistanceChangeFinished = { sendCommand("setalarm", "distance=${alarmDistance.toInt()}") },
                onManualServoChange = { angle -> manualServoAngle = angle },
                onManualServoChangeFinished = { if (!isAutoSweepEnabled && !isDemoMode) sendCommand("servo", "angle=${manualServoAngle.toInt()}") }
            )
        }
    }
}

@Composable
fun ControlsPanel(
    isAutoSweepEnabled: Boolean,
    isDemoMode: Boolean,
    alarmDistance: Float,
    manualServoAngle: Float,
    onAutoSweepChange: (Boolean) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onAlarmDistanceChange: (Float) -> Unit,
    onAlarmDistanceChangeFinished: () -> Unit,
    onManualServoChange: (Float) -> Unit,
    onManualServoChangeFinished: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Modo Demo", modifier = Modifier.weight(1f))
            Switch(checked = isDemoMode, onCheckedChange = onDemoModeChange)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Barrido Automático", modifier = Modifier.weight(1f))
            Switch(checked = isAutoSweepEnabled, onCheckedChange = onAutoSweepChange, enabled = !isDemoMode)
        }
        Spacer(modifier = Modifier.height(16.dp))

        Text("Distancia de Alarma: ${alarmDistance.toInt()} cm")
        Slider(
            value = alarmDistance,
            onValueChange = { onAlarmDistanceChange(it) },
            onValueChangeFinished = onAlarmDistanceChangeFinished,
            valueRange = 0f..MAX_DISTANCE_CM,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text("Control Manual Servo: ${manualServoAngle.toInt()}°")
        Slider(
            value = manualServoAngle,
            onValueChange = { onManualServoChange(it) },
            onValueChangeFinished = onManualServoChangeFinished,
            valueRange = 0f..180f,
            enabled = !isAutoSweepEnabled && !isDemoMode,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun RadarView(points: List<RadarData>, modifier: Modifier = Modifier) {
    val radarColor = MaterialTheme.colorScheme.primary
    val objectColor = Color.Red
    val now = System.currentTimeMillis()

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2
        val center = Offset(size.width / 2, size.height / 2)

        for (i in 1..4) {
            drawCircle(color = radarColor, radius = radius * (i / 4f), center = center, style = Stroke(width = 1.dp.toPx()))
        }

        points.forEach { point ->
            val age = now - point.timestamp
            val alpha = (1f - (age / 4000f)).coerceIn(0f, 1f)

            if (point.distance > 0 && point.distance <= MAX_DISTANCE_CM) {
                val angleRad = Math.toRadians(point.angle.toDouble() - 90)
                val objectRadius = (point.distance / MAX_DISTANCE_CM) * radius
                val objectPosition = Offset(
                    center.x + objectRadius * cos(angleRad).toFloat(),
                    center.y + objectRadius * sin(angleRad).toFloat()
                )
                drawCircle(color = objectColor.copy(alpha = alpha), radius = 6.dp.toPx(), center = objectPosition)
            }
        }

        points.lastOrNull()?.let {
            val angleRad = Math.toRadians(it.angle.toDouble() - 90)
            val lineEnd = Offset(center.x + radius * cos(angleRad).toFloat(), center.y + radius * sin(angleRad).toFloat())
            drawLine(color = radarColor.copy(alpha = 0.5f), start = center, end = lineEnd, strokeWidth = 2.dp.toPx())
        }
    }
}