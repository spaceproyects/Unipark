package co.edu.univalle.unipark.data

import co.edu.univalle.unipark.domain.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Perfil del usuario. Las escrituras van directo a Firestore y las reglas
 * (firebase/firestore.rules) validan cada campo, la unicidad de cédula y placa, y el rol.
 */
class UserRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private fun users() = firestore.collection("users")
    private fun plates() = firestore.collection("plates")

    fun observeProfile(uid: String): Flow<UserProfile?> {
        return users().document(uid).snapshotFlow().map { it?.toUserProfile() }
    }

    suspend fun registerProfile(
        nombre: String,
        cedula: String,
        rol: Role,
        facultad: String,
        vehiculo: Vehicle?
    ) {
        val user = auth.currentUser ?: throw UserFacingException("Debes iniciar sesión.")
        val uid = user.uid
        val email = user.email ?: throw UserFacingException("Tu cuenta no tiene correo asociado.")
        if (vehiculo != null) ensurePlateAvailable(vehiculo.placa, uid)

        val batch = firestore.batch()
        batch.set(
            users().document(uid),
            mapOf(
                "nombre" to nombre,
                "cedula" to cedula,
                "email" to email,
                // Guardia y Admin solo los asigna un administrador.
                "rol" to (if (rol.selfAssignable) rol else Role.ESTUDIANTE).name,
                "facultad" to facultad,
                "vehiculo" to vehiculo?.toMap(),
                "dentro" to false,
                "parkingActualId" to null,
                "parkingActualNombre" to null,
                "activeQrTokenId" to null,
                "lastEventId" to null,
                "fcmTokens" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        // Crear un documento que ya existe está prohibido por las reglas: así se garantiza la unicidad.
        batch.set(firestore.collection("cedulas").document(cedula), mapOf("uid" to uid))
        if (vehiculo != null) batch.set(plates().document(vehiculo.placa), mapOf("uid" to uid))

        try {
            batch.commit().await()
        } catch (e: Exception) {
            if (e.isPermissionDenied()) {
                throw UserFacingException("Esa cédula ya está registrada en otra cuenta, o algún dato no es válido.")
            }
            throw e
        }
    }

    suspend fun updateVehicle(vehiculo: Vehicle?) {
        val uid = auth.currentUser?.uid ?: throw UserFacingException("Debes iniciar sesión.")
        val userRef = users().document(uid)
        val current = userRef.get().await().toUserProfile()
            ?: throw UserFacingException("Perfil no encontrado.")
        if (current.dentro) {
            throw UserFacingException("No puedes cambiar el vehículo mientras está dentro del parqueadero.")
        }

        val oldPlate = current.vehiculo?.placa
        val newPlate = vehiculo?.placa
        val batch = firestore.batch()
        if (oldPlate != newPlate) {
            if (newPlate != null) {
                ensurePlateAvailable(newPlate, uid)
                batch.set(plates().document(newPlate), mapOf("uid" to uid))
            }
            if (oldPlate != null) batch.delete(plates().document(oldPlate))
        }
        // Cualquier QR emitido con el vehículo anterior queda inválido.
        batch.update(userRef, mapOf("vehiculo" to vehiculo?.toMap(), "activeQrTokenId" to null))

        try {
            batch.commit().await()
        } catch (e: Exception) {
            if (e.isPermissionDenied()) throw UserFacingException("No se pudo actualizar el vehículo. Revisa los datos.")
            throw e
        }
    }

    private suspend fun ensurePlateAvailable(placa: String, uid: String) {
        val snap = plates().document(placa).get().await()
        if (snap.exists() && snap.getString("uid") != uid) {
            throw UserFacingException(
                "La placa ${PlateValidator.format(placa)} ya está registrada por otra persona. Si es tuya, acércate a seguridad."
            )
        }
    }

    suspend fun addFcmToken(uid: String, token: String) {
        users().document(uid).update("fcmTokens", FieldValue.arrayUnion(token)).await()
    }

    suspend fun removeFcmToken(uid: String, token: String) {
        users().document(uid).update("fcmTokens", FieldValue.arrayRemove(token)).await()
    }

    fun observeNotifications(uid: String): Flow<List<ScanNotification>> {
        return users().document(uid)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshotFlow()
            .map { snapshot ->
                snapshot?.documents?.mapNotNull { it.toScanNotification() } ?: emptyList()
            }
    }

    suspend fun markNotificationRead(uid: String, notificationId: String) {
        users().document(uid)
            .collection("notifications").document(notificationId)
            .update("read", true)
            .await()
    }
}

internal fun Vehicle.toMap(): Map<String, Any> = mapOf(
    "placa" to placa,
    "modelo" to modelo,
    "tipo" to tipo.name,
    "color" to color
)
