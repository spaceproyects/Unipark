package co.edu.univalle.unipark.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.data.userMessage
import co.edu.univalle.unipark.ui.components.AppMessages

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container
    private val adminRepo = container?.adminRepository
    private val parkingRepo = container?.parkingRepository

    val users: StateFlow<List<UserProfile>> = adminRepo?.observeUsers()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        ?: flowOf<List<UserProfile>>(emptyList()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parkings: StateFlow<List<Parking>> = parkingRepo?.observeParkings()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        ?: flowOf<List<Parking>>(emptyList()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isSuccess = MutableStateFlow(false)
    val isSuccess: StateFlow<Boolean> = _isSuccess.asStateFlow()

    fun setUserRole(uid: String, rol: Role, nombre: String, currentUserId: String) {
        if (uid == currentUserId) {
            val msg = "No puedes cambiar tu propio rol."
            _message.value = msg
            AppMessages.error(msg)
            _isSuccess.value = false
            return
        }
        viewModelScope.launch {
            try {
                adminRepo?.setUserRole(uid, rol)
                val msg = "Rol de $nombre actualizado a ${rol.label}."
                _message.value = msg
                AppMessages.success(msg)
                _isSuccess.value = true
            } catch (e: Exception) {
                val msg = e.userMessage()
                _message.value = msg
                AppMessages.error(msg)
                _isSuccess.value = false
            }
        }
    }

    fun upsertParking(id: String?, nombre: String, capacidad: Int) {
        if (nombre.trim().length < 3) {
            val msg = "El nombre del parqueadero debe tener al menos 3 caracteres."
            _message.value = msg
            AppMessages.error(msg)
            _isSuccess.value = false
            return
        }
        if (capacidad !in 1..5000) {
            val msg = "La capacidad debe estar entre 1 y 5000."
            _message.value = msg
            AppMessages.error(msg)
            _isSuccess.value = false
            return
        }
        viewModelScope.launch {
            try {
                adminRepo?.upsertParking(id, nombre.trim(), capacidad)
                val msg = "Parqueadero guardado."
                _message.value = msg
                AppMessages.success(msg)
                _isSuccess.value = true
            } catch (e: Exception) {
                val msg = e.userMessage()
                _message.value = msg
                AppMessages.error(msg)
                _isSuccess.value = false
            }
        }
    }

    fun createDefaultParkings() {
        viewModelScope.launch {
            try {
                Catalogs.defaultParkings.forEach { (name, cap) ->
                    adminRepo?.upsertParking(null, name, cap)
                }
                val msg = "Parqueaderos creados."
                _message.value = msg
                AppMessages.success(msg)
                _isSuccess.value = true
            } catch (e: Exception) {
                val msg = e.userMessage()
                _message.value = msg
                AppMessages.error(msg)
                _isSuccess.value = false
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
