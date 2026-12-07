package co.edu.univalle.unipark.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*

enum class HistoryFilter(val label: String) {
    TODOS("Todos"),
    ENTRADAS("Entradas"),
    SALIDAS("Salidas"),
    DENEGADOS("Denegados")
}

@Composable
fun HistoryScreen(profile: UserProfile) {
    val viewModel: HistoryViewModel = viewModel()
    val events by viewModel.eventsFlow(profile.uid, profile.rol.isGuard).collectAsStateWithLifecycle(emptyList())

    var selectedFilter by remember { mutableStateOf(HistoryFilter.TODOS) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredEvents = remember(events, selectedFilter, searchQuery) {
        events.filter { event ->
            val matchesFilter = when (selectedFilter) {
                HistoryFilter.TODOS -> true
                HistoryFilter.ENTRADAS -> event.tipo == AccessType.ENTRADA && event.estado == AccessStatus.AUTORIZADO
                HistoryFilter.SALIDAS -> event.tipo == AccessType.SALIDA && event.estado == AccessStatus.AUTORIZADO
                HistoryFilter.DENEGADOS -> event.estado == AccessStatus.DENEGADO
            }
            val matchesQuery = if (searchQuery.isBlank() || (!profile.rol.isGuard && !profile.rol.isAdmin)) {
                true
            } else {
                event.placa.contains(searchQuery, ignoreCase = true) || event.nombre.contains(searchQuery, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }
    }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            ScreenHeader(title = "Historial de Accesos")
            Spacer(modifier = Modifier.height(8.dp))

            if (profile.rol.isGuard || profile.rol.isAdmin) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Buscar por placa o nombre") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (filteredEvents.isEmpty()) {
                EmptyState(
                    title = "Sin registros",
                    subtitle = "No se encontraron eventos de acceso con los filtros seleccionados."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEvents, key = { it.id }) { event ->
                        EventRow(event = event)
                    }
                }
            }
        }
    }
}
