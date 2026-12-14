package co.edu.univalle.unipark.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrBitmap {
    /**
     * Genera el QR con módulos de tamaño entero y nítidos.
     *
     * - Corrección M: el texto es corto y en una pantalla no hay manchas; con H el código salía
     *   más denso (módulos más pequeños) y costaba leerlo.
     * - Zona silenciosa de 4 módulos, la que pide el estándar.
     * - Cada módulo mide exactamente [pixelsPerModule] píxeles, sin bordes borrosos.
     */
    fun create(text: String, pixelsPerModule: Int = 16): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        // Con tamaño 0 la matriz sale con un píxel por módulo.
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
        val modules = matrix.width
        val size = modules * pixelsPerModule
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val my = y / pixelsPerModule
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x / pixelsPerModule, my]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
