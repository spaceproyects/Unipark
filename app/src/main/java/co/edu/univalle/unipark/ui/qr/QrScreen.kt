package co.edu.univalle.unipark.ui.qr

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import co.edu.univalle.unipark.data.QrFormat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.domain.UserProfile
import co.edu.univalle.unipark.ui.components.*

@Composable
fun QrScreen(profile: UserProfile, onScanned: () -> Unit = {}) {
    val context = LocalContext.current
    val activity = context as? Activity
    val viewModel: QrViewModel = viewModel()

    val qrBitmap by viewModel.qrBitmap.collectAsStateWithLifecycle()
    val remainingMillis by viewModel.remainingMillis.collectAsStateWithLifecycle()
    val isExpired by viewModel.isExpired.collectAsStateWithLifecycle()
    val scannedSuccessfully by viewModel.scannedSuccessfully.collectAsStateWithLifecycle()

    // Cuando el guardia escanea el código, se sale de esta pantalla y se vuelve a Inicio.
    LaunchedEffect(scannedSuccessfully) {
        if (scannedSuccessfully) onScanned()
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: -1f
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window?.attributes = window?.attributes?.apply { screenBrightness = 1.0f }

        viewModel.loadToken(profile)
        viewModel.observeNotifications(profile.uid)

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            window?.attributes = window?.attributes?.apply { screenBrightness = originalBrightness }
        }
    }

    ScreenSurface {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val subtitle = if (profile.dentro) "Para SALIR" else "Para ENTRAR"
            Text(text = "Código QR de Acceso", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(32.dp))

            if (scannedSuccessfully) {
                ResultBanner(success = true, message = "¡Código escaneado con éxito!")
                Spacer(modifier = Modifier.height(24.dp))
            }

            AppCard {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (scannedSuccessfully) {
                        Box(
                            modifier = Modifier.size(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("¡Código escaneado!", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Tu acceso fue registrado con éxito.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        PrimaryButton(text = "Generar nuevo QR", onClick = { viewModel.issueNewToken(forceNew = true) })
                    } else if (qrBitmap != null && !isExpired) {
                        // El bitmap ya trae la zona silenciosa blanca; se dibuja sin suavizado
                        // para que los bordes de los módulos queden nítidos.
                        Image(
                            bitmap = qrBitmap!!.asImageBitmap(),
                            contentDescription = "Código QR",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .size(260.dp)
                                .background(Color.White)
                        )
                        Spacer(modifier = Modifier.height(24.dp))

                        val totalDuration = QrFormat.TTL_SECONDS * 1000f
                        val progress = (remainingMillis.toFloat() / totalDuration).coerceIn(0f, 1f)
                        val isLowTime = remainingMillis <= 30000L
                        val progressColor = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = progressColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Expira en ${remainingMillis / 1000}s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isExpired) {
                        Box(
                            modifier = Modifier.size(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("QR expirado", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        PrimaryButton(text = "Generar nuevo QR", onClick = { viewModel.issueNewToken(forceNew = true) })
                    } else {
                        Box(
                            modifier = Modifier.size(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
