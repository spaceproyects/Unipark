package co.edu.univalle.unipark.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*

@Composable
fun AdminScreen(currentUserId: String, onBack: () -> Unit) {
    val viewModel: AdminViewModel = viewModel()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val parkings by viewModel.parkings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val isSuccess by viewModel.isSuccess.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var editingParking by remember { mutableStateOf<Parking?>(null) }
    var showParkingDialog by remember { mutableStateOf(false) }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                }
                Spacer(modifier = Modifier.width(8.dp))
                ScreenHeader(title = "Administración")
            }

            if (message != null) {
                ResultBanner(success = isSuccess, message = message!!)
            }

            SecondaryTabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = { Text("Usuarios") }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = { Text("Parqueaderos") }
                )
            }

            when (selectedTabIndex) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Buscar por nombre, correo, cédula o placa") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val filteredUsers = remember(users, searchQuery) {
                            users.filter { u ->
                                if (searchQuery.isBlank()) true
                                else u.nombre.contains(searchQuery, true) ||
                                        u.email.contains(searchQuery, true) ||
                                        u.cedula.contains(searchQuery, true) ||
                                        (u.vehiculo?.placa?.contains(searchQuery, true) == true)
                            }
                        }

                        if (filteredUsers.isEmpty()) {
                            EmptyState(title = "Sin usuarios", subtitle = "No se encontraron usuarios.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredUsers, key = { it.uid }) { user ->
                                    AppCard(
                                        onClick = {
                                            if (user.uid != currentUserId) {
                                                editingUser = user
                                            }
                                        }
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(user.nombre, style = MaterialTheme.typography.titleMedium)
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                StatusPill(text = user.rol.label, isSuccess = true)
                                                if (user.uid == currentUserId) {
                                                    Text("(Tú)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Lista de Parqueaderos", style = MaterialTheme.typography.titleMedium)
                            Button(onClick = {
                                editingParking = null
                                showParkingDialog = true
                            }) {
                                Text("Nuevo Parqueadero")
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        if (parkings.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                EmptyState(title = "Sin parqueaderos", subtitle = "No hay parqueaderos registrados.")
                                Spacer(modifier = Modifier.height(16.dp))
                                PrimaryButton(
                                    text = "Crear parqueaderos predeterminados",
                                    onClick = { viewModel.createDefaultParkings() }
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(parkings, key = { it.id }) { parking ->
                                    AppCard(onClick = {
                                        editingParking = parking
                                        showParkingDialog = true
                                    }) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(parking.nombre, style = MaterialTheme.typography.titleMedium)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            DetailRow(label = "Capacidad", value = parking.capacidad.toString())
                                            DetailRow(label = "Ocupados", value = parking.ocupados.toString())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingUser != null) {
        var selectedRole by remember { mutableStateOf(editingUser!!.rol) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Cambiar Rol de ${editingUser!!.nombre}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Role.entries.forEach { role ->
                        OutlinedButton(
                            onClick = { selectedRole = role },
                            modifier = Modifier.fillMaxWidth(),
                            colors = if (selectedRole == role) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else ButtonDefaults.outlinedButtonColors()
                        ) {
                            Text(role.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val u = editingUser!!
                    editingUser = null
                    viewModel.setUserRole(u.uid, selectedRole, u.nombre, currentUserId)
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Cancelar") }
            }
        )
    }

    if (showParkingDialog) {
        var name by remember { mutableStateOf(editingParking?.nombre ?: "") }
        var capacityStr by remember { mutableStateOf(editingParking?.capacidad?.toString() ?: "50") }

        AlertDialog(
            onDismissRequest = { showParkingDialog = false },
            title = { Text(if (editingParking == null) "Crear Parqueadero" else "Editar Parqueadero") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(value = name, onValueChange = { name = it }, label = "Nombre del parqueadero")
                    AppTextField(value = capacityStr, onValueChange = { capacityStr = it }, label = "Capacidad", keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cap = capacityStr.toIntOrNull() ?: 0
                    showParkingDialog = false
                    viewModel.upsertParking(editingParking?.id, name, cap)
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showParkingDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
