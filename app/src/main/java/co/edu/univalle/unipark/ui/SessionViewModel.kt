package co.edu.univalle.unipark.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.UserProfile
import co.edu.univalle.unipark.ui.components.AppMessages
import co.edu.univalle.unipark.data.userMessage

sealed interface SessionState {
    object Loading : SessionState
    object SignedOut : SessionState
    data class NeedsProfile(val email: String, val displayName: String) : SessionState
    data class Ready(val profile: UserProfile) : SessionState
    data class Failed(val message: String) : SessionState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SessionViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container

    private val authRepo = container?.authRepository
    private val userRepo = container?.userRepository
    private val settingsRepo = container?.settingsRepository

    private val _retryTrigger = MutableStateFlow(0)
    private var welcomedThisSession = false

    val biometricLock: StateFlow<Boolean?> = settingsRepo?.biometricLock
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        ?: flowOf(false).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val emailVerified: Boolean
        get() = authRepo?.currentUser()?.isEmailVerified ?: false

    val state: StateFlow<SessionState> = _retryTrigger.flatMapLatest {
        if (authRepo == null || userRepo == null) {
            flowOf(SessionState.Failed("Firebase no está configurado."))
        } else {
            authRepo.authState().flatMapLatest { user ->
                if (user == null) {
                    welcomedThisSession = false
                    flowOf(SessionState.SignedOut)
                } else {
                    userRepo.observeProfile(user.uid).map { profile ->
                        if (profile == null) {
                            SessionState.NeedsProfile(
                                email = user.email ?: "",
                                displayName = user.displayName ?: ""
                            )
                        } else {
                            if (!welcomedThisSession) {
                                welcomedThisSession = true
                                AppMessages.success("Hola, ${profile.firstName}. ¡Bienvenido a Unipark!")
                            }
                            viewModelScope.launch {
                                try {
                                    val tokenRole = authRepo.tokenRole(false)
                                    if (tokenRole != profile.rol) {
                                        authRepo.tokenRole(true)
                                    }
                                    FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                                        if (task.isSuccessful) {
                                            val fcmToken = task.result
                                            viewModelScope.launch {
                                                try {
                                                    userRepo.addFcmToken(user.uid, fcmToken)
                                                } catch (_: Exception) {} // silent FCM
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    AppMessages.error(e.userMessage())
                                }
                            }
                            SessionState.Ready(profile)
                        }
                    }
                }
            }
        }
    }.catch { e ->
        AppMessages.error(e.userMessage())
        emit(SessionState.Failed(e.localizedMessage ?: "Error desconocido"))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Loading)

    fun retry() {
        _retryTrigger.value++
    }

    fun signOut() {
        viewModelScope.launch {
            val user = authRepo?.currentUser()
            if (user != null && userRepo != null) {
                try {
                    withTimeoutOrNull(3000L) {
                        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val fcmToken = task.result
                                viewModelScope.launch {
                                    try {
                                        userRepo.removeFcmToken(user.uid, fcmToken)
                                    } catch (_: Exception) {} // silent FCM
                                }
                            }
                        }
                    }
                } catch (_: Exception) {} // silent FCM
            }
            authRepo?.signOut()
            AppMessages.info("Sesión cerrada.")
        }
    }

    suspend fun refreshEmailVerification(): Boolean {
        val verified = authRepo?.reload() ?: false
        if (verified) {
            AppMessages.success("¡Correo verificado!")
        } else {
            AppMessages.info("Aún no aparece verificado. Abre el enlace del correo y vuelve a intentar.")
        }
        return verified
    }

    fun resendVerification() {
        viewModelScope.launch {
            try {
                authRepo?.resendVerification()
                AppMessages.success("Te reenviamos el correo de verificación.")
            } catch (e: Exception) {
                AppMessages.error(e.userMessage())
            }
        }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        settingsRepo?.setBiometricLock(enabled)
        if (enabled) {
            AppMessages.success("Bloqueo con huella activado.")
        } else {
            AppMessages.info("Bloqueo con huella desactivado.")
        }
    }
}
