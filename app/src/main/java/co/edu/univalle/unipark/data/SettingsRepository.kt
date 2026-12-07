package co.edu.univalle.unipark.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "unipark_settings")

class SettingsRepository(private val context: Context) {
    private object PreferencesKeys {
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val GUARD_PARKING_ID = stringPreferencesKey("guard_parking_id")
    }

    val biometricLock: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.BIOMETRIC_LOCK] ?: false
        }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BIOMETRIC_LOCK] = enabled
        }
    }

    val guardParkingId: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.GUARD_PARKING_ID]
        }

    suspend fun setGuardParkingId(parkingId: String?) {
        context.dataStore.edit { preferences ->
            if (parkingId != null) {
                preferences[PreferencesKeys.GUARD_PARKING_ID] = parkingId
            } else {
                preferences.remove(PreferencesKeys.GUARD_PARKING_ID)
            }
        }
    }
}
