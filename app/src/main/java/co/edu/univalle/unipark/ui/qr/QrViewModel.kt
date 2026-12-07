package co.edu.univalle.unipark.ui.qr

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.QrToken
import co.edu.univalle.unipark.domain.UserProfile
import co.edu.univalle.unipark.data.QrFormat
import co.edu.univalle.unipark.util.QrBitmap
import co.edu.univalle.unipark.ui.components.AppMessages
import co.edu.univalle.unipark.data.userMessage

class QrViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container
    private val qrRepo = container?.qrRepository
    private val userRepo = container?.userRepository

    private val _token = MutableStateFlow<QrToken?>(null)
    val token: StateFlow<QrToken?> = _token.asStateFlow()

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _remainingMillis = MutableStateFlow(0L)
    val remainingMillis: StateFlow<Long> = _remainingMillis.asStateFlow()

    private val _isExpired = MutableStateFlow(false)
    val isExpired: StateFlow<Boolean> = _isExpired.asStateFlow()

    private val _scannedSuccessfully = MutableStateFlow(false)
    val scannedSuccessfully: StateFlow<Boolean> = _scannedSuccessfully.asStateFlow()

    private var autoRenewCount = 0
    private var countdownJob: Job? = null
    private var notificationJob: Job? = null

    fun loadToken(profile: UserProfile) {
        viewModelScope.launch {
            if (!profile.canUseQr) return@launch
            if (profile.activeQrTokenId != null) {
                val now = System.currentTimeMillis()
                val token = QrToken(
                    qr = QrFormat.encode(profile.activeQrTokenId),
                    tokenId = profile.activeQrTokenId,
                    expiresAtMillis = if (profile.dentro) now + 86400000L else now + QrFormat.TTL_SECONDS * 1000L,
                    clockOffsetMillis = 0L
                )
                _token.value = token
                generateBitmap(token.qr)
                startCountdown(token)
            } else {
                issueNewToken()
            }
        }
    }

    fun issueNewToken(forceNew: Boolean = false) {
        viewModelScope.launch {
            try {
                autoRenewCount = 0
                _isExpired.value = false
                _scannedSuccessfully.value = false
                val t = if (forceNew) qrRepo?.issueToken() else qrRepo?.getOrCreateToken()
                if (t != null) {
                    _token.value = t
                    generateBitmap(t.qr)
                    startCountdown(t)
                    if (forceNew) {
                        AppMessages.success("Código QR generado correctamente.")
                    }
                }
            } catch (e: Exception) {
                AppMessages.error(e.userMessage())
            }
        }
    }

    private suspend fun generateBitmap(qrText: String) {
        val bmp = withContext(Dispatchers.Default) {
            QrBitmap.create(qrText)
        }
        _qrBitmap.value = bmp
    }

    private fun startCountdown(token: QrToken) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                val rem = token.remainingMillis(System.currentTimeMillis())
                _remainingMillis.value = rem
                if (rem <= 0) {
                    if (autoRenewCount < 3) {
                        autoRenewCount++
                        try {
                            val t = qrRepo?.getOrCreateToken()
                            if (t != null) {
                                _token.value = t
                                generateBitmap(t.qr)
                                continue
                            }
                        } catch (e: Exception) {
                            AppMessages.error(e.userMessage())
                        }
                    }
                    _isExpired.value = true
                    break
                }
                delay(250L)
            }
        }
    }

    fun observeNotifications(uid: String) {
        notificationJob?.cancel()
        notificationJob = viewModelScope.launch {
            userRepo?.observeNotifications(uid)?.collect { notifications ->
                val currentTokenId = _token.value?.tokenId
                if (currentTokenId != null) {
                    val matched = notifications.any { it.tokenId == currentTokenId }
                    if (matched) {
                        _scannedSuccessfully.value = true
                        _qrBitmap.value = null // Hace desaparecer el QR de la pantalla
                        _token.value = null
                        val matchedNotif = notifications.find { it.tokenId == currentTokenId }
                        AppMessages.success(matchedNotif?.mensaje ?: "Acceso registrado con éxito.")
                        countdownJob?.cancel()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        notificationJob?.cancel()
    }
}
