package co.edu.univalle.unipark.data

import co.edu.univalle.unipark.domain.QrToken
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

/**
 * Formato del QR: "UNIPARK2.<tokenId>".
 *
 * El tokenId es un ID aleatorio de Firestore (20 caracteres, unos 119 bits), imposible de adivinar.
 * El QR no lleva datos personales. Es válido para entrada y salida mientras esté activo.
 */
object QrFormat {
    const val PREFIX = "UNIPARK2"
    const val TTL_SECONDS = 180L

    fun encode(tokenId: String) = "$PREFIX.$tokenId"

    /** Devuelve el tokenId, o null si el texto no es un QR de Unipark. */
    fun decode(qr: String): String? {
        val parts = qr.trim().split(".")
        if (parts.size != 2 || parts[0] != PREFIX) return null
        return parts[1].takeIf { it.matches(Regex("^[A-Za-z0-9]{20,40}$")) }
    }
}

class QrRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /** Último QR emitido en esta sesión de la app, con el desfase de reloj ya medido. */
    private var lastToken: QrToken? = null

    /**
     * Devuelve el QR vigente o emite uno nuevo.
     *
     * Solo se reutiliza un QR emitido en esta sesión, porque de él se conoce la hora real de
     * emisión y el desfase del reloj. Un QR viejo nunca se muestra con una cuenta regresiva
     * nueva: el servidor lo rechazaría como expirado.
     */
    suspend fun getOrCreateToken(): QrToken {
        val user = auth.currentUser ?: throw UserFacingException("Debes iniciar sesión.")
        val snap = firestore.collection("users").document(user.uid).get().await()
        if (!snap.exists()) throw UserFacingException("Completa tu perfil primero.")

        val cached = lastToken
        if (cached != null &&
            cached.tokenId == snap.getString("activeQrTokenId") &&
            cached.remainingMillis(System.currentTimeMillis()) > MIN_REMAINING_TO_REUSE
        ) {
            return cached
        }
        return issueToken()
    }

    suspend fun issueToken(): QrToken {
        return try {
            issueTokenOnce()
        } catch (e: UserFacingException) {
            // Las reglas exigen 3 s entre emisiones: si se pidió muy seguido, se reintenta una vez.
            delay(3500L)
            issueTokenOnce()
        }
    }

    private suspend fun issueTokenOnce(): QrToken {
        val user = auth.currentUser ?: throw UserFacingException("Debes iniciar sesión.")
        val uid = user.uid
        val userRef = firestore.collection("users").document(uid)
        
        val snap = userRef.get().await()
        if (!snap.exists()) throw UserFacingException("Completa tu perfil primero.")
        val placa = (snap.get("vehiculo") as? Map<*, *>)?.get("placa") as? String
            ?: throw UserFacingException("No tienes un vehículo registrado.")
        val previous = snap.getString("activeQrTokenId")

        val tokenRef = firestore.collection("qrTokens").document()
        val batch = firestore.batch()
        batch.set(
            tokenRef,
            mapOf(
                "uid" to uid,
                "placa" to placa,
                "issuedAt" to FieldValue.serverTimestamp(),
                "used" to false
            )
        )
        // Solo el último QR emitido es válido: emitir uno nuevo invalida y borra el anterior.
        batch.update(
            userRef,
            mapOf("activeQrTokenId" to tokenRef.id, "lastQrIssuedAt" to FieldValue.serverTimestamp())
        )
        if (previous != null) batch.delete(firestore.collection("qrTokens").document(previous))

        val start = System.currentTimeMillis()
        try {
            batch.commit().await()
        } catch (e: Exception) {
            if (e.isPermissionDenied()) {
                throw UserFacingException("No se pudo generar el QR. Espera unos segundos e inténtalo de nuevo.")
            }
            throw e
        }
        val end = System.currentTimeMillis()

        // issuedAt es la hora del servidor al guardar: con ella se corrige el desfase del reloj del teléfono.
        val issuedAt = try {
            tokenRef.get().await().getTimestamp("issuedAt")?.toDate()?.time
        } catch (_: Exception) {
            null
        }
        val deviceMid = (start + end) / 2
        val serverIssued = issuedAt ?: deviceMid

        return QrToken(
            qr = QrFormat.encode(tokenRef.id),
            tokenId = tokenRef.id,
            expiresAtMillis = serverIssued + TTL_MILLIS,
            clockOffsetMillis = serverIssued - deviceMid
        ).also { lastToken = it }
    }

    private companion object {
        const val TTL_MILLIS = QrFormat.TTL_SECONDS * 1000
        const val MIN_REMAINING_TO_REUSE = 20_000L
    }
}
