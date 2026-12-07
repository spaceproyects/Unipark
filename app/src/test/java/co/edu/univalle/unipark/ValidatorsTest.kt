package co.edu.univalle.unipark

import co.edu.univalle.unipark.domain.*
import org.junit.Assert.*
import org.junit.Test

class ValidatorsTest {

    @Test
    fun testPlateValidator() {
        assertEquals("ABC123", PlateValidator.normalize("abc-123"))
        assertTrue(PlateValidator.isValid("ABC123", VehicleType.AUTOMOVIL))
        assertTrue(PlateValidator.isValid("XYZ789", VehicleType.CAMIONETA))
        assertTrue(PlateValidator.isValid("ABC12A", VehicleType.MOTOCICLETA))
        assertTrue(PlateValidator.isValid("ABC12", VehicleType.MOTOCICLETA))
        assertTrue(PlateValidator.isValid("BICI01", VehicleType.BICICLETA))
        assertFalse(PlateValidator.isValid("ABC1234", VehicleType.AUTOMOVIL))

        assertEquals("ABC-123", PlateValidator.format("ABC123"))
    }

    @Test
    fun testPasswordPolicy() {
        assertTrue(PasswordPolicy.isStrong("Password123!"))
        assertFalse(PasswordPolicy.isStrong("weak"))
        assertTrue(PasswordPolicy.issues("weak").isNotEmpty())
        assertNotNull(PasswordPolicy.errorMessage("weak"))
    }

    @Test
    fun testFieldValidator() {
        assertTrue(FieldValidator.isEmail("test@univalle.edu.co"))
        assertFalse(FieldValidator.isEmail("invalid-email"))

        assertTrue(FieldValidator.isCedula("12345678"))
        assertFalse(FieldValidator.isCedula("123"))

        assertTrue(FieldValidator.isName("Juan Perez"))
        assertFalse(FieldValidator.isName("Juan"))
    }
}
