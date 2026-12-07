package co.edu.univalle.unipark.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.data.userMessage
import co.edu.univalle.unipark.ui.components.AppMessages

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container
    private val userRepo = container?.userRepository
    private val authRepo = container?.authRepository

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isSuccess = MutableStateFlow(false)
    val isSuccess: StateFlow<Boolean> = _isSuccess.asStateFlow()

    fun updateVehicle(vehicle: Vehicle?, dentro: Boolean) {
        if (dentro) {
            val msg = "No se puede cambiar el vehículo mientras esté dentro del parqueadero."
            _message.value = msg
            AppMessages.error(msg)
            _isSuccess.value = false
            return
        }
        viewModelScope.launch {
            try {
                userRepo?.updateVehicle(vehicle)
                val msg = "Vehículo actualizado."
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

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            try {
                authRepo?.sendPasswordReset(email)
            } catch (e: Exception) {
                AppMessages.error(e.userMessage())
            }
            val msg = "Si el correo está registrado, te llegará un enlace para restablecer la contraseña."
            _message.value = msg
            AppMessages.info(msg)
            _isSuccess.value = true
        }
    }

    fun isPasswordAccount(): Boolean {
        return authRepo?.isPasswordAccount() ?: false
    }

    fun clearMessage() {
        _message.value = null
    }
}
