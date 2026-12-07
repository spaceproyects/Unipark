package co.edu.univalle.unipark.domain

object PlateValidator {
    fun normalize(placa: String?): String {
        return placa?.uppercase()?.replace(Regex("[^A-Z0-9]"), "") ?: ""
    }

    fun isValid(placa: String?, tipo: VehicleType?): Boolean {
        val norm = normalize(placa)
        return when (tipo) {
            VehicleType.AUTOMOVIL, VehicleType.CAMIONETA -> norm.matches(Regex("^[A-Z]{3}\\d{3}$"))
            VehicleType.MOTOCICLETA -> norm.matches(Regex("^[A-Z]{3}\\d{2}[A-Z]?$"))
            VehicleType.BICICLETA, VehicleType.OTRO, null -> norm.matches(Regex("^[A-Z0-9]{4,10}$"))
        }
    }

    fun hint(tipo: VehicleType?): String {
        return when (tipo) {
            VehicleType.AUTOMOVIL, VehicleType.CAMIONETA -> "ABC-123"
            VehicleType.MOTOCICLETA -> "ABC-12A o ABC-12"
            VehicleType.BICICLETA, VehicleType.OTRO -> "Ej: BICI01"
            null -> "ABC-123"
        }
    }

    fun format(placa: String?): String {
        val norm = normalize(placa)
        if (norm.length == 6 && norm.substring(0, 3).all { it.isUpperCase() } && norm.substring(3).all { it.isDigit() }) {
            return "${norm.substring(0, 3)}-${norm.substring(3)}"
        }
        if (norm.length == 5 && norm.substring(0, 3).all { it.isUpperCase() } && norm.substring(3).all { it.isDigit() }) {
            return "${norm.substring(0, 3)}-${norm.substring(3)}"
        }
        if (norm.length == 6 && norm.substring(0, 3).all { it.isUpperCase() } && norm.substring(3, 5).all { it.isDigit() } && norm[5].isUpperCase()) {
            return "${norm.substring(0, 3)}-${norm.substring(3)}"
        }
        return norm
    }
}

object PasswordPolicy {
    fun issues(password: String): List<String> {
        val issues = mutableListOf<String>()
        if (password.length < 8) {
            issues.add("La contraseña debe tener al menos 8 caracteres.")
        }
        if (!password.any { it.isUpperCase() }) {
            issues.add("Debe contener al menos una letra mayúscula.")
        }
        if (!password.any { it.isLowerCase() }) {
            issues.add("Debe contener al menos una letra minúscula.")
        }
        if (!password.any { it.isDigit() }) {
            issues.add("Debe contener al menos un número.")
        }
        if (!password.any { !it.isLetterOrDigit() }) {
            issues.add("Debe contener al menos un carácter especial/símbolo.")
        }
        if (password.contains(' ')) {
            issues.add("No debe contener espacios en blanco.")
        }
        return issues
    }

    fun isStrong(password: String): Boolean {
        return issues(password).isEmpty()
    }

    fun errorMessage(password: String): String {
        return issues(password).joinToString("\n")
    }
}

object FieldValidator {
    fun isEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        val regex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$")
        return email.trim().matches(regex)
    }

    fun isCedula(cedula: String?): Boolean {
        if (cedula.isNullOrBlank()) return false
        return cedula.trim().matches(Regex("^\\d{5,12}$"))
    }

    fun isName(nombre: String?): Boolean {
        if (nombre.isNullOrBlank()) return false
        val trimmed = nombre.trim()
        return trimmed.length >= 3 && trimmed.contains(" ")
    }
}
