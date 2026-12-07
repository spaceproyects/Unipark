package co.edu.univalle.unipark

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.google.firebase.FirebaseApp
import co.edu.univalle.unipark.data.AppContainer

class UniparkApp : Application() {
    var container: AppContainer? = null
        private set

    override fun onCreate() {
        super.onCreate()

        // Create notification channel "accesos" with high importance
        val channelId = "accesos"
        val channelName = "Accesos y Parqueaderos"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(channelId, channelName, importance).apply {
            description = "Notificaciones de accesos y estado de parqueaderos"
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager?.createNotificationChannel(channel)

        // Initialize FirebaseApp and AppContainer if firebase apps exist (google-services.json present)
        FirebaseApp.initializeApp(this)
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            container = AppContainer(this)
        }
    }
}
