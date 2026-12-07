package co.edu.univalle.unipark.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.AppMessages
import co.edu.univalle.unipark.data.userMessage

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container

    private val userRepo = container?.userRepository
    private val parkingRepo = container?.parkingRepository
    private val historyRepo = container?.historyRepository

    val parkings: StateFlow<List<Parking>> = parkingRepo?.observeParkings()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        ?: flowOf<List<Parking>>(emptyList()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun eventsFlow(uid: String, isGuard: Boolean): Flow<List<AccessEvent>> {
        return historyRepo?.observeEvents(uid = if (isGuard) null else uid, limit = 5)
            ?: flowOf(emptyList())
    }

    fun notificationsFlow(uid: String): Flow<List<ScanNotification>> {
        return userRepo?.observeNotifications(uid)
            ?: flowOf(emptyList())
    }

    fun markNotificationRead(uid: String, notificationId: String) {
        viewModelScope.launch {
            try {
                userRepo?.markNotificationRead(uid, notificationId)
                AppMessages.info("Notificación leída.")
            } catch (e: Exception) {
                AppMessages.error(e.userMessage())
            }
        }
    }
}
