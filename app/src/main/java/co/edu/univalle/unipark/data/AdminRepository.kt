package co.edu.univalle.unipark.data

import co.edu.univalle.unipark.domain.Role
import co.edu.univalle.unipark.domain.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Funciones de administrador. Las reglas solo las permiten a usuarios con rol ADMIN. */
class AdminRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun observeUsers(): Flow<List<UserProfile>> {
        return firestore.collection("users")
            .orderBy("nombre", Query.Direction.ASCENDING)
            .snapshotFlow()
            .map { snapshot ->
                snapshot?.documents?.mapNotNull { it.toUserProfile() } ?: emptyList()
            }
    }

    suspend fun setUserRole(uid: String, rol: Role) {
        if (uid == auth.currentUser?.uid) throw UserFacingException("No puedes cambiar tu propio rol.")
        try {
            firestore.collection("users").document(uid).update("rol", rol.name).await()
        } catch (e: Exception) {
            if (e.isPermissionDenied()) throw UserFacingException("Solo un administrador puede cambiar roles.")
            throw e
        }
    }

    suspend fun upsertParking(id: String?, nombre: String, capacidad: Int) {
        val limpio = nombre.replace(Regex("[<>]"), "").trim().take(60)
        if (limpio.length < 3) throw UserFacingException("Nombre inválido.")
        if (capacidad !in 1..5000) throw UserFacingException("La capacidad debe estar entre 1 y 5000.")
        val parkings = firestore.collection("parkings")

        // Evita duplicados si se toca dos veces "crear predeterminados".
        val targetId = id ?: parkings.whereEqualTo("nombre", limpio).limit(1).get().await()
            .documents.firstOrNull()?.id
        try {
            if (targetId != null) {
                parkings.document(targetId).update(mapOf("nombre" to limpio, "capacidad" to capacidad)).await()
            } else {
                parkings.add(mapOf("nombre" to limpio, "capacidad" to capacidad, "ocupados" to 0)).await()
            }
        } catch (e: Exception) {
            if (e.isPermissionDenied()) throw UserFacingException("Solo un administrador puede editar parqueaderos.")
            throw e
        }
    }
}
