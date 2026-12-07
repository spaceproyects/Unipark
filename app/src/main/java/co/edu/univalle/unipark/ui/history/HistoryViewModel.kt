package co.edu.univalle.unipark.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.*
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.domain.*

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as? UniparkApp
    private val container = app?.container
    private val historyRepo = container?.historyRepository

    fun eventsFlow(uid: String, isGuard: Boolean): Flow<List<AccessEvent>> {
        return historyRepo?.observeEvents(uid = if (isGuard) null else uid, limit = 200)
            ?: flowOf(emptyList())
    }
}
