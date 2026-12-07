package co.edu.univalle.unipark.data

import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import co.edu.univalle.unipark.domain.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

fun DocumentReference.snapshotFlow(): Flow<DocumentSnapshot?> = callbackFlow {
    val listener = addSnapshotListener { snapshot, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        trySend(snapshot)
    }
    awaitClose { listener.remove() }
}

fun Query.snapshotFlow(): Flow<QuerySnapshot?> = callbackFlow {
    val listener = addSnapshotListener { snapshot, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        trySend(snapshot)
    }
    awaitClose { listener.remove() }
}

fun DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    val uid = id
    val nombre = getString("nombre") ?: getString("name") ?: ""
    val cedula = getString("cedula") ?: ""
    val email = getString("email") ?: ""
    val rolStr = getString("rol") ?: getString("role") ?: "ESTUDIANTE"
    val rol = Role.from(rolStr)
    val facultad = getString("facultad") ?: ""
    
    val vehiculoMap = get("vehiculo") as? Map<*, *>
    val vehiculo = vehiculoMap?.let {
        Vehicle(
            placa = it["placa"] as? String ?: "",
            modelo = it["modelo"] as? String ?: "",
            tipo = VehicleType.from(it["tipo"] as? String),
            color = it["color"] as? String ?: ""
        )
    }
    
    val dentro = getBoolean("dentro") ?: false
    val parkingActualId = getString("parkingActualId")
    val parkingActualNombre = getString("parkingActualNombre")
    val activeQrTokenId = getString("activeQrTokenId")
    val createdAt = getDate("createdAt")

    return UserProfile(
        uid = uid,
        nombre = nombre,
        cedula = cedula,
        email = email,
        rol = rol,
        facultad = facultad,
        vehiculo = vehiculo,
        dentro = dentro,
        parkingActualId = parkingActualId,
        parkingActualNombre = parkingActualNombre,
        activeQrTokenId = activeQrTokenId,
        createdAt = createdAt
    )
}

fun DocumentSnapshot.toAccessEvent(): AccessEvent? {
    if (!exists()) return null
    return AccessEvent(
        id = id,
        placa = getString("placa") ?: "",
        uid = getString("uid"),
        nombre = getString("nombre") ?: "",
        tipo = AccessType.from(getString("tipo")),
        estado = AccessStatus.from(getString("estado")),
        metodo = AccessMethod.from(getString("metodo")),
        motivo = getString("motivo"),
        guardNombre = getString("guardNombre"),
        parkingNombre = getString("parkingNombre"),
        createdAt = getDate("createdAt")
    )
}

fun DocumentSnapshot.toParking(): Parking? {
    if (!exists()) return null
    return Parking(
        id = id,
        nombre = getString("nombre") ?: "",
        capacidad = getLong("capacidad")?.toInt() ?: 0,
        ocupados = getLong("ocupados")?.toInt() ?: 0
    )
}

fun DocumentSnapshot.toScanNotification(): ScanNotification? {
    if (!exists()) return null
    return ScanNotification(
        id = id,
        titulo = getString("titulo") ?: getString("title") ?: "",
        mensaje = getString("mensaje") ?: getString("message") ?: "",
        tokenId = getString("tokenId"),
        createdAt = getDate("createdAt"),
        read = getBoolean("read") ?: false
    )
}

/** Error con un mensaje en español listo para mostrar al usuario. */
class UserFacingException(message: String) : Exception(message)

/** true si Firestore rechazó la escritura por las reglas de seguridad. */
fun Throwable.isPermissionDenied(): Boolean {
    var e: Throwable? = this
    while (e != null) {
        if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return true
        e = e.cause
    }
    return false
}

fun Throwable.userMessage(): String {
    if (this !is UserFacingException) {
        // runTransaction envuelve las excepciones lanzadas dentro de la transacción.
        var e: Throwable? = cause
        while (e != null) {
            if (e is UserFacingException) return e.message ?: "Ocurrió un error."
            e = e.cause
        }
    }
    return when (this) {
        is FirebaseAuthException -> {
            when (errorCode) {
                "ERROR_INVALID_EMAIL", "invalid-email" -> "El correo electrónico no es válido."
                "ERROR_WRONG_PASSWORD", "wrong-password" -> "Contraseña incorrecta."
                "ERROR_USER_NOT_FOUND", "user-not-found" -> "No existe una cuenta registrada con este correo."
                "ERROR_USER_DISABLED", "user-disabled" -> "Esta cuenta ha sido deshabilitada."
                "ERROR_EMAIL_ALREADY_IN_USE", "email-already-in-use" -> "Ya existe una cuenta registrada con este correo."
                "ERROR_WEAK_PASSWORD", "weak-password" -> "La contraseña es muy débil."
                "ERROR_INVALID_CREDENTIAL", "invalid-credential" ->
                    "Correo o contraseña incorrectos. Si aún no tienes cuenta, toca \"Regístrate\"."
                "ERROR_TOO_MANY_REQUESTS", "too-many-requests" -> "Demasiados intentos fallidos. Intente más tarde."
                else -> message ?: "Error de autenticación."
            }
        }
        is UserFacingException -> message ?: "Ocurrió un error."
        is FirebaseFirestoreException -> {
            when (code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "No tienes permiso para esta acción o los datos no son válidos."
                FirebaseFirestoreException.Code.UNAVAILABLE -> "Servicio temporalmente no disponible."
                else -> message ?: "Error en la base de datos."
            }
        }
        is com.google.firebase.FirebaseNetworkException,
        is java.net.UnknownHostException, is java.net.ConnectException -> {
            "Sin conexión a internet. Verifique su red."
        }
        else -> {
            message ?: "Ocurrió un error inesperado."
        }
    }
}
