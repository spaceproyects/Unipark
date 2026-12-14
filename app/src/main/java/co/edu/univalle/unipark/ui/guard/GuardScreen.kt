package co.edu.univalle.unipark.ui.guard

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*
import co.edu.univalle.unipark.util.vibrate

@Composable
fun GuardScreen() {
    val context = LocalContext.current
    val viewModel: GuardViewModel = viewModel()
    val parkings by viewModel.parkings.collectAsStateWithLifecycle()
    val guardParkingId by viewModel.guardParkingId.collectAsStateWithLifecycle()
    val guardResult by viewModel.guardResult.collectAsStateWithLifecycle()

    val selectedParking = parkings.find { it.id == guardParkingId } ?: parkings.firstOrNull()

    var scanningActive by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }

    var plateInput by remember { mutableStateOf("") }
    var showDenyDialog by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scanningActive = true
        }
    }

    LaunchedEffect(guardResult) {
        guardResult?.let {
            context.vibrate(it.autorizado)
        }
    }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ScreenHeader(title = "Panel de Guardia")

            if (parkings.isNotEmpty()) {
                DropdownField(
                    selectedValue = selectedParking,
                    options = parkings,
                    label = "Parqueadero de Turno",
                    itemLabel = { "${it.nombre} (${it.disponibles} libres)" },
                    onSelected = { viewModel.setGuardParking(it.id) }
                )
            }

            if (selectedParking != null) {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ocupación", style = MaterialTheme.typography.titleMedium)
                            Text("${selectedParking.ocupados} / ${selectedParking.capacidad}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { selectedParking.ocupacion },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                    }
                }
            }

            if (!scanningActive && guardResult == null) {
                PrimaryButton(
                    text = "Escanear QR",
                    onClick = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
            } else if (scanningActive && guardResult == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                ) {
                    QrScannerView(
                        modifier = Modifier.fillMaxSize(),
                        torchEnabled = torchEnabled,
                        onQrScanned = { qr ->
                            scanningActive = false
                            if (selectedParking != null) {
                                viewModel.onQrDetected(qr, selectedParking.id)
                            } else {
                                AppMessages.error("Selecciona el parqueadero de turno antes de escanear.")
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(48.dp)
                            .border(2.dp, Color.White, MaterialTheme.shapes.medium)
                    )
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Linterna",
                            tint = Color.White
                        )
                    }
                }
                OutlinedButton(
                    onClick = { scanningActive = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancelar escaneo")
                }
            }

            if (guardResult != null) {
                val res = guardResult!!
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResultBanner(success = res.autorizado, message = res.motivo)
                        if (!res.nombre.isNullOrBlank()) DetailRow(label = "Conductor", value = res.nombre)
                        if (!res.placa.isNullOrBlank()) DetailRow(label = "Placa", value = res.placa)
                        if (!res.modelo.isNullOrBlank()) DetailRow(label = "Vehículo", value = res.modelo)
                        if (!res.parkingNombre.isNullOrBlank()) DetailRow(label = "Parqueadero", value = res.parkingNombre)
                        if (res.ocupados != null && res.capacidad != null) DetailRow(label = "Ocupación", value = "${res.ocupados} / ${res.capacidad}")
                        if (!res.advertencia.isNullOrBlank()) {
                            Text("Advertencia: ${res.advertencia}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.clearResult()
                                    scanningActive = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Escanear otro")
                            }
                            OutlinedButton(
                                onClick = { viewModel.clearResult() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cerrar")
                            }
                        }
                    }
                }
            }

            SectionTitle("Validación por Placa")
            AppCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppTextField(
                        value = plateInput,
                        onValueChange = { plateInput = it },
                        label = "Placa del vehículo"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (selectedParking != null && plateInput.isNotBlank()) {
                                    viewModel.plateAction(plateInput.trim(), selectedParking.id, "ENTRADA")
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = plateInput.isNotBlank() && selectedParking != null
                        ) {
                            Text("Entrada")
                        }
                        Button(
                            onClick = {
                                if (selectedParking != null && plateInput.isNotBlank()) {
                                    viewModel.plateAction(plateInput.trim(), selectedParking.id, "SALIDA")
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = plateInput.isNotBlank() && selectedParking != null
                        ) {
                            Text("Salida")
                        }
                    }
                    Button(
                        onClick = { showDenyDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = plateInput.isNotBlank() && selectedParking != null
                    ) {
                        Text("Denegar paso")
                    }
                }
            }
        }
    }

    if (showDenyDialog) {
        val reasons = listOf("Vehículo sin autorización", "Documentación vencida", "Prohibición vigente", "Otro motivo")
        AlertDialog(
            onDismissRequest = { showDenyDialog = false },
            title = { Text("Motivo de denegación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reasons.forEach { r ->
                        OutlinedButton(
                            onClick = {
                                showDenyDialog = false
                                if (selectedParking != null) {
                                    viewModel.plateAction(plateInput.trim(), selectedParking.id, "DENEGAR", r)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(r)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDenyDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
