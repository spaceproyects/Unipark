package co.edu.univalle.unipark.ui.guard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.data.userMessage
import co.edu.univalle.unipark.ui.components.AppMessages

class GuardViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container
    private val guardRepo = container?.guardRepository
    private val parkingRepo = container?.parkingRepository
    private val settingsRepo = container?.settingsRepository

    val parkings: StateFlow<List<Parking>> = parkingRepo?.observeParkings()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        ?: flowOf<List<Parking>>(emptyList()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val guardParkingId: StateFlow<String?> = settingsRepo?.guardParkingId
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        ?: flowOf<String?>(null).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _guardResult = MutableStateFlow<GuardResult?>(null)
    val guardResult: StateFlow<GuardResult?> = _guardResult.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var lastScannedQr: String? = null
    private var lastScanTime = 0L
    private var isProcessing = false

    fun setGuardParking(parkingId: String) {
        viewModelScope.launch {
            settingsRepo?.setGuardParkingId(parkingId)
            AppMessages.info("Parqueadero de turno actualizado.")
        }
    }

    fun onQrDetected(qr: String, parkingId: String) {
        val now = System.currentTimeMillis()
        if (isProcessing) return
        if (qr == lastScannedQr && (now - lastScanTime) < 4000L) return

        lastScannedQr = qr
        lastScanTime = now
        validateQr(qr, parkingId)
    }

    fun validateQr(qr: String, parkingId: String) {
        viewModelScope.launch {
            isProcessing = true
            _loading.value = true
            try {
                val res = guardRepo?.validateQrToken(qr, parkingId)
                _guardResult.value = res
                if (res?.autorizado == true) {
                    AppMessages.success(res.motivo.ifBlank { "Acceso autorizado." })
                } else {
                    AppMessages.error(res?.motivo?.ifBlank { "Acceso denegado." } ?: "Acceso denegado.")
                }
            } catch (e: Exception) {
                val msg = e.userMessage()
                AppMessages.error(msg)
                _guardResult.value = GuardResult(
                    autorizado = false,
                    tipo = null,
                    motivo = msg,
                    nombre = null,
                    placa = null,
                    modelo = null,
                    tipoVehiculo = null,
                    color = null,
                    rol = null,
                    parkingNombre = null,
                    ocupados = null,
                    capacidad = null,
                    advertencia = null
                )
            } finally {
                _loading.value = false
                isProcessing = false
            }
        }
    }

    fun plateAction(placa: String, parkingId: String, accion: String, motivo: String? = null) {
        viewModelScope.launch {
            _loading.value = true
            try {
                val res = guardRepo?.guardPlateAction(placa, parkingId, accion, motivo)
                _guardResult.value = res
                if (res?.autorizado == true) {
                    AppMessages.success(res.motivo.ifBlank { "Acción de placa exitosa." })
                } else {
                    AppMessages.error(res?.motivo?.ifBlank { "Acción denegada." } ?: "Acción denegada.")
                }
            } catch (e: Exception) {
                val msg = e.userMessage()
                AppMessages.error(msg)
                _guardResult.value = GuardResult(
                    autorizado = false,
                    tipo = null,
                    motivo = msg,
                    nombre = null,
                    placa = placa,
                    modelo = null,
                    tipoVehiculo = null,
                    color = null,
                    rol = null,
                    parkingNombre = null,
                    ocupados = null,
                    capacidad = null,
                    advertencia = null
                )
            } finally {
                _loading.value = false
            }
        }
    }

    fun clearResult() {
        _guardResult.value = null
    }
}
