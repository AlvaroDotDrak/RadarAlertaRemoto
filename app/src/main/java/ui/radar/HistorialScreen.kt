package com.example.radarconloginbd.ui.radar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.firestore.ktx.toObjects
import com.google.firebase.ktx.Firebase
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onNavigateBack: () -> Unit) {
    // Estado para guardar la lista de detecciones
    var detections by remember { mutableStateOf<List<DetectionRecord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Efecto que se ejecuta una sola vez para cargar los datos de Firestore
    LaunchedEffect(Unit) {
        val db = Firebase.firestore
        val userId = Firebase.auth.currentUser?.uid

        if (userId != null) {
            db.collection("detections")
                .whereEqualTo("userId", userId) // Filtra para mostrar solo las del usuario actual
                .orderBy("timestamp", Query.Direction.DESCENDING) // Muestra las más recientes primero
                .limit(50) // Limita a las últimas 50 detecciones para no sobrecargar
                .get()
                .addOnSuccessListener { result ->
                    detections = result.toObjects<DetectionRecord>()
                    isLoading = false
                }
                .addOnFailureListener {
                    // Manejar el error si lo deseas
                    isLoading = false
                }
        } else {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de Detecciones") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator()
            } else if (detections.isEmpty()) {
                Text("No se encontraron registros.")
            } else {
                // Lista que muestra cada registro
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(detections) { record ->
                        DetectionItem(record = record)
                    }
                }
            }
        }
    }
}

@Composable
fun DetectionItem(record: DetectionRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Distancia: ${record.distance} cm",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ángulo: ${record.angle}°",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            // Formatea la fecha para que sea legible
            Text(
                text = record.timestamp?.let {
                    val formatter = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
                    formatter.format(it)
                } ?: "Sin fecha",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
