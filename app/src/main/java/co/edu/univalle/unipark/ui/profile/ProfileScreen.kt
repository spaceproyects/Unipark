package co.edu.univalle.unipark.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.BuildConfig
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*
import co.edu.univalle.unipark.util.Biometrics
import co.edu.univalle.unipark.util.findActivity

@Composable
fun ProfileScreen(
    profile: UserProfile,
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onNavigateToAdmin: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val viewModel: ProfileViewModel = viewModel()

    val message by viewModel.message.collectAsStateWithLifecycle()
    val isSuccess by viewModel.isSuccess.collectAsStateWithLifecycle()

    var showVehicleDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val hasBiometrics = remember { Biometrics.isAvailable(activity) }
    val maskedCedula = if (profile.cedula.length > 4) {
        "••••••" + profile.cedula.takeLast(4)
    } else {
        "••••"
    }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ScreenHeader(title = "Mi Perfil")

            if (message != null) {
                ResultBanner(success = isSuccess, message = message!!)
            }

            AppCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(initials = profile.initials, size = 64)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = profile.nombre, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = profile.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(imageVector = Icons.Default.Verified, contentDescription = "Verificado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            AppCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Información Personal")
                    DetailRow(label = "Cédula", value = maskedCedula)
                    DetailRow(label = "Rol", value = profile.rol.label)
                    DetailRow(label = "Facultad", value = profile.facultad)
                }
            }

            AppCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Vehículo")
                    if (profile.vehiculo != null) {
                        DetailRow(label = "Tipo", value = profile.vehiculo.tipo.label)
                        DetailRow(label = "Placa", value = profile.vehiculo.placa)
                        DetailRow(label = "Modelo", value = profile.vehiculo.modelo)
                        DetailRow(label = "Color", value = profile.vehiculo.color)
                    } else {
                        Text("No tiene vehículo registrado.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryButton(
                        text = if (profile.vehiculo != null) "Cambiar Vehículo" else "Registrar Vehículo",
                        onClick = {
                            if (profile.dentro) {
                                viewModel.updateVehicle(null, true)
                            } else {
                                showVehicleDialog = true
                            }
                        }
                    )
                }
            }

            if (hasBiometrics) {
                AppCard {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bloqueo con huella")
                        Switch(checked = biometricEnabled, onCheckedChange = onToggleBiometric)
                    }
                }
            }

            AppCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Seguridad", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (viewModel.isPasswordAccount()) {
                        OutlinedButton(
                            onClick = { viewModel.sendPasswordReset(profile.email) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cambiar contraseña")
                        }
                    } else {
                        Text("Su cuenta utiliza Google Sign-In. La contraseña se gestiona directamente a través de su cuenta de Google.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (profile.rol.isAdmin) {
                PrimaryButton(text = "Administración", onClick = onNavigateToAdmin)
            }

            OutlinedButton(
                onClick = { showSignOutDialog = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Cerrar sesión")
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Versión ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }

    if (showVehicleDialog) {
        VehicleDialog(
            initialVehicle = profile.vehiculo,
            onDismiss = { showVehicleDialog = false },
            onConfirm = { newVehicle ->
                showVehicleDialog = false
                viewModel.updateVehicle(newVehicle, profile.dentro)
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Está seguro de que desea cerrar sesión?") },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    onSignOut()
                }) {
                    Text("Cerrar sesión", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun VehicleDialog(
    initialVehicle: Vehicle?,
    onDismiss: () -> Unit,
    onConfirm: (Vehicle?) -> Unit
) {
    var vehicleType by remember { mutableStateOf(initialVehicle?.tipo ?: VehicleType.AUTOMOVIL) }
    var placa by remember { mutableStateOf(initialVehicle?.placa ?: "") }
    var modelo by remember { mutableStateOf(initialVehicle?.modelo ?: "") }
    var color by remember { mutableStateOf(initialVehicle?.color ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialVehicle == null) "Registrar Vehículo" else "Cambiar Vehículo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                DropdownField(
                    selectedValue = vehicleType,
                    options = VehicleType.entries,
                    label = "Tipo de vehículo",
                    itemLabel = { it.label },
                    onSelected = { vehicleType = it }
                )
                AppTextField(value = placa, onValueChange = { placa = it }, label = "Placa (${PlateValidator.hint(vehicleType)})")
                AppTextField(value = modelo, onValueChange = { modelo = it }, label = "Modelo")
                AppTextField(value = color, onValueChange = { color = it }, label = "Color")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val norm = PlateValidator.normalize(placa)
                if (!PlateValidator.isValid(norm, vehicleType)) {
                    errorMsg = "Placa inválida para el tipo de vehículo."
                    return@TextButton
                }
                if (modelo.isBlank() || color.isBlank()) {
                    errorMsg = "Complete todos los campos del vehículo."
                    return@TextButton
                }
                onConfirm(Vehicle(placa = norm, modelo = modelo.trim(), tipo = vehicleType, color = color.trim()))
            }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
