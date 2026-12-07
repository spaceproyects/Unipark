package co.edu.univalle.unipark.domain

import java.util.Date
import kotlin.math.max

enum class Role(val label: String) {
    ESTUDIANTE("Estudiante"),
    DOCENTE("Docente"),
    ADMINISTRATIVO("Administrativo"),
    GUARDIA("Guardia"),
    ADMIN("Administrador");

    val isGuard: Boolean
        get() = this == GUARDIA || this == ADMIN

    val isAdmin: Boolean
        get() = this == ADMIN

    val selfAssignable: Boolean
        get() = this == ESTUDIANTE || this == DOCENTE || this == ADMINISTRATIVO

    companion object {
        fun from(value: String?): Role {
            // trim(): un espacio o salto de línea de más (editando en la consola) no debe cambiar el rol.
            val v = value?.trim() ?: return ESTUDIANTE
            return entries.find { it.name.equals(v, true) || it.label.equals(v, true) } ?: ESTUDIANTE
        }
    }
}

enum class VehicleType(val label: String) {
    AUTOMOVIL("Automóvil"),
    MOTOCICLETA("Motocicleta"),
    CAMIONETA("Camioneta"),
    BICICLETA("Bicicleta"),
    OTRO("Otro");

    companion object {
        fun from(value: String?): VehicleType {
            if (value == null) return AUTOMOVIL
            return entries.find { it.name.equals(value, true) || it.label.equals(value, true) } ?: AUTOMOVIL
        }
    }
}

data class Vehicle(
    val placa: String,
    val modelo: String,
    val tipo: VehicleType,
    val color: String
)

data class UserProfile(
    val uid: String,
    val nombre: String,
    val cedula: String,
    val email: String,
    val rol: Role,
    val facultad: String,
    val vehiculo: Vehicle?,
    val dentro: Boolean,
    val parkingActualId: String?,
    val parkingActualNombre: String?,
    val activeQrTokenId: String?,
    val createdAt: Date?
) {
    val firstName: String
        get() = nombre.trim().split("\\s+".toRegex()).firstOrNull() ?: nombre

    val shortName: String
        get() {
            val parts = nombre.trim().split("\\s+".toRegex())
            return if (parts.size >= 2) "${parts[0]} ${parts[1]}" else nombre
        }

    val initials: String
        get() {
            val parts = nombre.trim().split("\\s+".toRegex())
            return parts.mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("")
        }

    val canUseQr: Boolean
        get() = vehiculo != null && !rol.isGuard
}

enum class AccessType(val label: String) {
    ENTRADA("Entrada"),
    SALIDA("Salida");

    companion object {
        fun from(value: String?): AccessType {
            return entries.find { it.name.equals(value, true) || it.label.equals(value, true) } ?: ENTRADA
        }
    }
}

enum class AccessStatus(val label: String) {
    AUTORIZADO("Autorizado"),
    DENEGADO("Denegado");

    companion object {
        fun from(value: String?): AccessStatus {
            return entries.find { it.name.equals(value, true) || it.label.equals(value, true) } ?: AUTORIZADO
        }
    }
}

enum class AccessMethod(val label: String) {
    QR("QR"),
    PLACA("Placa");

    companion object {
        fun from(value: String?): AccessMethod {
            return entries.find { it.name.equals(value, true) || it.label.equals(value, true) } ?: QR
        }
    }
}

data class AccessEvent(
    val id: String,
    val placa: String,
    val uid: String?,
    val nombre: String,
    val tipo: AccessType,
    val estado: AccessStatus,
    val metodo: AccessMethod,
    val motivo: String?,
    val guardNombre: String?,
    val parkingNombre: String?,
    val createdAt: Date?
)

data class Parking(
    val id: String,
    val nombre: String,
    val capacidad: Int,
    val ocupados: Int
) {
    val disponibles: Int
        get() = (capacidad - ocupados).coerceAtLeast(0)

    val ocupacion: Float
        get() = if (capacidad > 0) (ocupados.toFloat() / capacidad).coerceIn(0f, 1f) else 0f
}

data class ScanNotification(
    val id: String,
    val titulo: String,
    val mensaje: String,
    val tokenId: String?,
    val createdAt: Date?,
    val read: Boolean
)

data class QrToken(
    val qr: String,
    val tokenId: String,
    val expiresAtMillis: Long,
    val clockOffsetMillis: Long
) {
    fun remainingMillis(deviceNow: Long): Long {
        return max(0L, expiresAtMillis - (deviceNow + clockOffsetMillis))
    }
}

data class GuardResult(
    val autorizado: Boolean,
    val tipo: AccessType?,
    val motivo: String,
    val nombre: String?,
    val placa: String?,
    val modelo: String?,
    val tipoVehiculo: VehicleType?,
    val color: String?,
    val rol: Role?,
    val parkingNombre: String?,
    val ocupados: Int?,
    val capacidad: Int?,
    val advertencia: String?
)

object Catalogs {
    val facultades = listOf(
        "Facultad de Ingeniería",
        "Facultad de Ciencias Naturales y Exactas",
        "Facultad de Ciencias de la Administración",
        "Facultad de Salud",
        "Facultad de Humanidades",
        "Facultad de Artes Integradas",
        "Facultad de Ciencias Sociales y Económicas",
        "Instituto de Psicología",
        "Instituto de Educación y Pedagogía"
    )

    val defaultParkings = listOf(
        "Parqueadero Principal - Bloque A" to 120,
        "Parqueadero Norte - Bloque C" to 80,
        "Parqueadero Sur - Biblioteca" to 60,
        "Parqueadero Este - Meléndez" to 100
    )
}
