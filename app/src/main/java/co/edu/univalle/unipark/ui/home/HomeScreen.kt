package co.edu.univalle.unipark.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    profile: UserProfile,
    emailVerified: Boolean,
    onRefreshEmail: suspend () -> Boolean,
    onResendVerification: () -> Unit,
    onNavigateToQr: () -> Unit,
    onNavigateToGuard: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    val viewModel: HomeViewModel = viewModel()
    val scope = rememberCoroutineScope()
    val parkings by viewModel.parkings.collectAsStateWithLifecycle()
    val events by viewModel.eventsFlow(profile.uid, profile.rol.isGuard).collectAsStateWithLifecycle(emptyList())
    val notifications by viewModel.notificationsFlow(profile.uid).collectAsStateWithLifecycle(emptyList())

    val latestUnreadNotification = remember(notifications) {
        val fifteenMinutesAgo = System.currentTimeMillis() - 15 * 60 * 1000L
        notifications.firstOrNull { !it.read && (it.createdAt?.time ?: 0L) >= fifteenMinutesAgo }
    }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            HeroHeader(
                title = "Hola, ${profile.firstName}",
                subtitle = "${profile.rol.label} • ${profile.facultad}"
            )

            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val statusText = if (profile.dentro) {
                    val parkingName = profile.parkingActualNombre ?: "el campus"
                    "Tu vehículo está dentro de $parkingName"
                } else {
                    "Tu vehículo está fuera del campus"
                }
                ResultBanner(success = profile.dentro, message = statusText)

                if (!emailVerified) {
                    AppCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Verifica tu correo electrónico", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Para acceder a todas las funciones, por favor verifica tu cuenta.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { scope.launch { onRefreshEmail() } }) {
                                    Text("Ya lo verifiqué")
                                }
                                OutlinedButton(onClick = onResendVerification) {
                                    Text("Reenviar")
                                }
                            }
                        }
                    }
                }

                if (latestUnreadNotification != null) {
                    AppCard {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(latestUnreadNotification.titulo, style = MaterialTheme.typography.titleSmall)
                                Text(latestUnreadNotification.mensaje, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                viewModel.markNotificationRead(profile.uid, latestUnreadNotification.id)
                            }) {
                                Text("Entendido")
                            }
                        }
                    }
                }

                if (profile.vehiculo != null) {
                    AppCard {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(icon = vehicleIcon(profile.vehiculo.tipo), contentDescription = null)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Vehículo Registrado", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${profile.vehiculo.modelo} (${profile.vehiculo.color})", style = MaterialTheme.typography.titleMedium)
                                Text("Placa: ${profile.vehiculo.placa}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                SectionTitle("Acciones Rápidas")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profile.canUseQr) {
                        Button(onClick = onNavigateToQr, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.QrCode, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mi QR")
                        }
                    }
                    if (profile.rol.isGuard) {
                        Button(onClick = onNavigateToGuard, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Security, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardia")
                        }
                    }
                    OutlinedButton(onClick = onNavigateToHistory, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.History, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Historial")
                    }
                }

                SectionTitle("Cupos Disponibles")
                parkings.forEach { parking ->
                    AppCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(parking.nombre, style = MaterialTheme.typography.titleMedium)
                                Text("${parking.disponibles} libres / ${parking.capacidad}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val occ = parking.ocupacion
                            val progressColor = when {
                                occ >= 0.95f -> MaterialTheme.colorScheme.error
                                occ >= 0.75f -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            LinearProgressIndicator(
                                progress = { occ },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = progressColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                SectionTitle("Actividad Reciente")
                if (events.isEmpty()) {
                    EmptyState(title = "Sin actividad", subtitle = "No hay registros de acceso recientes.")
                } else {
                    events.forEach { event ->
                        EventRow(event = event)
                    }
                }
            }
        }
    }
}
