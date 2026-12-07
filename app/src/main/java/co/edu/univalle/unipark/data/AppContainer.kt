package co.edu.univalle.unipark.data

import android.content.Context

class AppContainer(context: Context) {
    val authRepository = AuthRepository()
    val userRepository = UserRepository()
    val qrRepository = QrRepository()
    val guardRepository = GuardRepository()
    val historyRepository = HistoryRepository()
    val parkingRepository = ParkingRepository()
    val adminRepository = AdminRepository()
    val settingsRepository = SettingsRepository(context)
}
