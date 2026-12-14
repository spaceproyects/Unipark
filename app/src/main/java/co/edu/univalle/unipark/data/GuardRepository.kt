package co.edu.univalle.unipark.data

import co.edu.univalle.unipark.domain.*
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await

/**
 * Validación del guardia (QR o placa). Todo ocurre en una transacción de Firestore:
 * se marca el QR como usado, se mueve el vehículo, se ajusta la ocupación, se guarda el
 * evento de auditoría y se avisa al usuario. Las reglas validan cada una de estas escrituras.
 */
class GuardRepository {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var guardCache: Pair<String, String>? = null

    private fun users() = db.collection("users")
    private fun parkings() = db.collection("parkings")

    /** uid y nombre del guardia; las reglas exigen que el evento lleve su nombre real. */
    private suspend fun guard(): Pair<String, String> {
        val uid = auth.currentUser?.uid ?: throw UserFacingException("Debes iniciar sesión.")
        guardCache?.takeIf { it.first == uid }?.let { return it }
        val nombre = users().document(uid).get().await().getString("nombre")
            ?: throw UserFacingException("No se encontró tu perfil de guardia.")
        return (uid to nombre).also { guardCache = it }
    }

    // ------------------------------------------------------------------ QR

    suspend fun validateQrToken(qr: String, parkingId: String): GuardResult {
        val tokenId = QrFormat.decode(qr) ?: return denied("Este código no pertenece a Unipark.")
        if (parkingId.isBlank()) throw UserFacingException("Selecciona el parqueadero de turno.")
        val (guardUid, guardNombre) = guard()
        val tokenRef = db.collection("qrTokens").document(tokenId)
        val parkingRef = parkings().document(parkingId)

        return try {
            db.runTransaction { tx ->
                val parking = tx.get(parkingRef).toParking()
                    ?: throw UserFacingException("Parqueadero no encontrado.")
                val tokenSnap = tx.get(tokenRef)
                if (!tokenSnap.exists()) {
                    return@runTransaction denied("QR no reconocido. Pide al usuario que genere uno nuevo.")
                }
                val ownerUid = tokenSnap.getString("uid").orEmpty()
                val tokenPlaca = tokenSnap.getString("placa").orEmpty()
                val used = tokenSnap.getBoolean("used") == true
                val issuedAt = tokenSnap.getTimestamp("issuedAt")

                val userRef = users().document(ownerUid)
                val userSnap = tx.get(userRef)
                val user = userSnap.toUserProfile()
                    ?: return@runTransaction denied("El usuario ya no existe.")
                val activeTokenId = userSnap.getString("activeQrTokenId")
                val current = readCurrentParking(tx, user, parkingId)

                val tipo = if (user.dentro) AccessType.SALIDA else AccessType.ENTRADA
                val base = EventBase(
                    placa = tokenPlaca, uid = ownerUid, nombre = user.nombre, tipo = tipo,
                    metodo = AccessMethod.QR, guardUid = guardUid, guardNombre = guardNombre,
                    parkingId = parkingId, parkingNombre = parking.nombre, tokenId = tokenId
                )
                fun deny(motivo: String): GuardResult {
                    writeEvent(tx, base, AccessStatus.DENEGADO, motivo)
                    return result(false, tipo, motivo, user, parking, parking.ocupados)
                }

                // Chequeo previo solo para QR claramente viejos. Usa el reloj de este teléfono, que
                // puede estar adelantado, así que el margen es amplio; la vigencia exacta (3 min)
                // la verifican las reglas con la hora del servidor.
                val obviouslyExpired = issuedAt == null ||
                    Timestamp.now().toDate().time > issuedAt.toDate().time + QrFormat.TTL_SECONDS * 1000 + CLOCK_MARGIN_MILLIS

                when {
                    obviouslyExpired -> deny("QR expirado. Pide al usuario que genere uno nuevo.")
                    used -> deny("Este QR ya fue utilizado.")
                    activeTokenId != tokenId -> deny("Este QR fue reemplazado por uno más reciente.")
                    user.vehiculo?.placa != tokenPlaca ->
                        deny("El vehículo del usuario cambió. Debe generar un QR nuevo.")
                    tipo == AccessType.ENTRADA && parking.ocupados >= parking.capacidad ->
                        deny("Parqueadero lleno.")
                    else -> {
                        tx.update(
                            tokenRef,
                            mapOf(
                                "used" to true,
                                "usedAt" to FieldValue.serverTimestamp(),
                                "usedBy" to guardUid,
                                "parkingId" to parkingId
                            )
                        )
                        val eventRef = writeEvent(tx, base, AccessStatus.AUTORIZADO, null)
                        val ocupados = applyMovement(tx, tipo, userRef, user, parkingRef, parking, current, eventRef.id)
                        val mensaje = if (tipo == AccessType.ENTRADA) "Bienvenido. Entrada registrada." else "Salida registrada. ¡Buen viaje!"
                        val mensajeNoti = if (tipo == AccessType.ENTRADA) "Entrada autorizada en ${parking.nombre}." else "Salida registrada. ¡Buen viaje!"
                        addNotification(
                            tx, ownerUid, if (tipo == AccessType.ENTRADA) "Entrada registrada" else "Salida registrada",
                            mensajeNoti, tokenId
                        )
                        result(
                            true, tipo,
                            mensaje,
                            user, parking, ocupados
                        )
                    }
                }
            }.await()
        } catch (e: Exception) {
            // Las reglas rechazan un QR vencido o reutilizado aunque el reloj de este teléfono esté mal.
            if (e.isPermissionDenied()) denied("QR expirado o no válido. Pide al usuario que genere uno nuevo.")
            else throw e
        }
    }

    // ------------------------------------------------------------------ Placa

    suspend fun guardPlateAction(
        placa: String,
        parkingId: String,
        accion: String,
        motivo: String? = null
    ): GuardResult {
        val p = PlateValidator.normalize(placa)
        if (p.length !in 4..10) throw UserFacingException("Placa inválida.")
        if (accion !in setOf("ENTRADA", "SALIDA", "DENEGAR")) throw UserFacingException("Acción inválida.")
        if (parkingId.isBlank()) throw UserFacingException("Selecciona el parqueadero de turno.")
        val motivoGuardia = motivo?.replace(Regex("[<>]"), "")?.trim()?.take(120).orEmpty()
        val (guardUid, guardNombre) = guard()
        val parkingRef = parkings().document(parkingId)
        val plateRef = db.collection("plates").document(p)

        return db.runTransaction { tx ->
            val parking = tx.get(parkingRef).toParking()
                ?: throw UserFacingException("Parqueadero no encontrado.")
            val plateSnap = tx.get(plateRef)
            val uid = if (plateSnap.exists()) plateSnap.getString("uid") else null
            val userRef = uid?.let { users().document(it) }
            val user = userRef?.let { tx.get(it).toUserProfile() }
            val current = user?.let { readCurrentParking(tx, it, parkingId) }

            val tipo = when (accion) {
                "DENEGAR" -> if (user?.dentro == true) AccessType.SALIDA else AccessType.ENTRADA
                "SALIDA" -> AccessType.SALIDA
                else -> AccessType.ENTRADA
            }
            val base = EventBase(
                placa = p, uid = uid, nombre = user?.nombre ?: "Desconocido", tipo = tipo,
                metodo = AccessMethod.PLACA, guardUid = guardUid, guardNombre = guardNombre,
                parkingId = parkingId, parkingNombre = parking.nombre, tokenId = null
            )
            fun deny(m: String): GuardResult {
                writeEvent(tx, base, AccessStatus.DENEGADO, m)
                return result(false, tipo, m, user, parking, parking.ocupados, placa = p)
            }

            if (accion == "DENEGAR") {
                return@runTransaction deny(
                    "Paso denegado por el guardia" + (if (motivoGuardia.isNotEmpty()) ": $motivoGuardia" else "") + "."
                )
            }
            if (user == null || userRef == null || current == null) {
                return@runTransaction deny("La placa ${PlateValidator.format(p)} no está registrada.")
            }

            var advertencia: String? = null
            if (tipo == AccessType.ENTRADA) {
                if (user.dentro && user.parkingActualId == parkingId) {
                    advertencia = "El vehículo ya figuraba dentro de este parqueadero."
                } else {
                    if (parking.ocupados >= parking.capacidad) return@runTransaction deny("Parqueadero lleno.")
                    if (user.dentro) {
                        advertencia = "Figuraba dentro de ${user.parkingActualNombre ?: "otro parqueadero"}; se corrigió el registro."
                    }
                }
            } else if (!user.dentro) {
                advertencia = "No registraba entrada. Se autorizó la salida igualmente."
            }

            val eventRef = writeEvent(tx, base, AccessStatus.AUTORIZADO, advertencia ?: "Validación manual por placa")
            val ocupados = applyMovement(tx, tipo, userRef, user, parkingRef, parking, current, eventRef.id)
            val entrada = tipo == AccessType.ENTRADA
            addNotification(
                tx, uid!!,
                if (entrada) "Entrada registrada" else "Salida registrada",
                if (entrada) "El guardia registró tu entrada por placa en ${parking.nombre}." else "El guardia registró tu salida por placa en ${parking.nombre}. ¡Buen viaje!",
                null
            )
            result(
                true, tipo,
                if (entrada) "Entrada registrada por placa." else "Salida registrada por placa. ¡Buen viaje!",
                user, parking, ocupados, placa = p, advertencia = advertencia
            )
        }.await()
    }

    // ------------------------------------------------------------------ Utilidades

    private data class EventBase(
        val placa: String,
        val uid: String?,
        val nombre: String,
        val tipo: AccessType,
        val metodo: AccessMethod,
        val guardUid: String,
        val guardNombre: String,
        val parkingId: String,
        val parkingNombre: String,
        val tokenId: String?
    )

    /** Parqueadero donde el usuario figuraba antes, si es distinto al de turno (hay que liberar ese cupo). */
    private class CurrentParking(val ref: DocumentReference?, val ocupados: Int)

    private fun readCurrentParking(tx: Transaction, user: UserProfile, parkingId: String): CurrentParking {
        val actualId = user.parkingActualId
        if (!user.dentro || actualId == null || actualId == parkingId) return CurrentParking(null, 0)
        val ref = parkings().document(actualId)
        val snap = tx.get(ref)
        return if (snap.exists()) CurrentParking(ref, snap.getLong("ocupados")?.toInt() ?: 0) else CurrentParking(null, 0)
    }

    private fun writeEvent(tx: Transaction, b: EventBase, estado: AccessStatus, motivo: String?): DocumentReference {
        val ref = db.collection("events").document()
        tx.set(
            ref,
            mapOf(
                "placa" to b.placa,
                "uid" to b.uid,
                "nombre" to b.nombre,
                "tipo" to b.tipo.name,
                "estado" to estado.name,
                "metodo" to b.metodo.name,
                "motivo" to motivo,
                "guardUid" to b.guardUid,
                "guardNombre" to b.guardNombre,
                "parkingId" to b.parkingId,
                "parkingNombre" to b.parkingNombre,
                "tokenId" to b.tokenId,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        return ref
    }

    /** Aplica la entrada o salida. Devuelve la ocupación resultante del parqueadero de turno. */
    private fun applyMovement(
        tx: Transaction,
        tipo: AccessType,
        userRef: DocumentReference,
        user: UserProfile,
        parkingRef: DocumentReference,
        parking: Parking,
        current: CurrentParking,
        eventId: String
    ): Int {
        var ocupados = parking.ocupados
        // Si figuraba dentro de otro parqueadero, se libera ese cupo.
        if (user.dentro && current.ref != null && current.ocupados > 0) {
            tx.update(current.ref, "ocupados", FieldValue.increment(-1))
        }

        if (tipo == AccessType.ENTRADA) {
            val alreadyHere = user.dentro && user.parkingActualId == parkingRef.id
            if (!alreadyHere) {
                tx.update(parkingRef, "ocupados", FieldValue.increment(1))
                ocupados += 1
            }
            tx.update(
                userRef,
                mapOf(
                    "dentro" to true,
                    "parkingActualId" to parkingRef.id,
                    "parkingActualNombre" to parking.nombre,
                    "activeQrTokenId" to null,
                    "lastEventId" to eventId
                )
            )
        } else {
            val wasHere = user.dentro && (user.parkingActualId == parkingRef.id || user.parkingActualId == null)
            if (wasHere && ocupados > 0) {
                tx.update(parkingRef, "ocupados", FieldValue.increment(-1))
                ocupados -= 1
            }
            tx.update(
                userRef,
                mapOf(
                    "dentro" to false,
                    "parkingActualId" to null,
                    "parkingActualNombre" to null,
                    "activeQrTokenId" to null,
                    "lastEventId" to eventId
                )
            )
        }
        return ocupados
    }

    private fun addNotification(tx: Transaction, uid: String, titulo: String, mensaje: String, tokenId: String?) {
        tx.set(
            users().document(uid).collection("notifications").document(),
            mapOf(
                "titulo" to titulo,
                "mensaje" to mensaje.take(200),
                "tokenId" to tokenId,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }

    private companion object {
        const val CLOCK_MARGIN_MILLIS = 10 * 60 * 1000L
    }

    private fun denied(motivo: String) = GuardResult(
        autorizado = false, tipo = null, motivo = motivo, nombre = null, placa = null, modelo = null,
        tipoVehiculo = null, color = null, rol = null, parkingNombre = null, ocupados = null,
        capacidad = null, advertencia = null
    )

    private fun result(
        autorizado: Boolean,
        tipo: AccessType?,
        motivo: String,
        user: UserProfile?,
        parking: Parking,
        ocupados: Int,
        placa: String? = null,
        advertencia: String? = null
    ) = GuardResult(
        autorizado = autorizado,
        tipo = tipo,
        motivo = motivo,
        nombre = user?.nombre,
        placa = user?.vehiculo?.placa ?: placa,
        modelo = user?.vehiculo?.modelo,
        tipoVehiculo = user?.vehiculo?.tipo,
        color = user?.vehiculo?.color,
        rol = user?.rol,
        parkingNombre = parking.nombre,
        ocupados = ocupados,
        capacidad = parking.capacidad,
        advertencia = advertencia
    )
}
