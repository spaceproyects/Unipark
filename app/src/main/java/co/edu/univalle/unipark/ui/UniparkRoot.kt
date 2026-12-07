package co.edu.univalle.unipark.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.univalle.unipark.ui.auth.*
import co.edu.univalle.unipark.ui.components.*
import co.edu.univalle.unipark.ui.navigation.MainScaffold
import co.edu.univalle.unipark.util.Biometrics
import co.edu.univalle.unipark.util.findActivity
import kotlinx.coroutines.launch

@Composable
fun UniparkRoot(container: Any?) {
    if (container == null) {
        ScreenSurface {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Firebase no está configurado.", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        return
    }

    val viewModel: SessionViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val biometricLock by viewModel.biometricLock.collectAsStateWithLifecycle()

    var unlocked by remember { mutableStateOf(false) }

    when (val s = state) {
        is SessionState.Loading -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "Unipark", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        is SessionState.SignedOut -> {
            unlocked = false
            AuthFlow(onNavigateToCompleteProfile = {})
        }
        is SessionState.NeedsProfile -> {
            CompleteProfileScreen(
                initialEmail = s.email,
                initialName = s.displayName,
                onCompleted = { viewModel.retry() },
                onSignOut = { viewModel.signOut() }
            )
        }
        is SessionState.Failed -> {
            ScreenSurface {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ResultBanner(success = false, message = s.message)
                    Spacer(modifier = Modifier.height(24.dp))
                    PrimaryButton(text = "Reintentar", onClick = { viewModel.retry() })
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(onClick = { viewModel.signOut() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Cerrar sesión")
                    }
                }
            }
        }
        is SessionState.Ready -> {
            if (biometricLock == true && !unlocked) {
                val context = LocalContext.current
                val activity = context.findActivity()

                LaunchedEffect(Unit) {
                    if (Biometrics.isAvailable(activity)) {
                        Biometrics.prompt(
                            activity = activity,
                            title = "Desbloquear Unipark",
                            subtitle = "Confirme su identidad para continuar",
                            onSuccess = { unlocked = true },
                            onError = { /* fallback */ }
                        )
                    } else {
                        unlocked = true
                    }
                }

                ScreenSurface {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Aplicación bloqueada", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(24.dp))
                        PrimaryButton(text = "Desbloquear", onClick = {
                            if (Biometrics.isAvailable(activity)) {
                                Biometrics.prompt(
                                    activity = activity,
                                    title = "Desbloquear Unipark",
                                    subtitle = "Confirme su identidad para continuar",
                                    onSuccess = { unlocked = true },
                                    onError = {}
                                )
                            } else {
                                unlocked = true
                            }
                        })
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(onClick = { viewModel.signOut() }) {
                            Text("Cerrar sesión")
                        }
                    }
                }
            } else {
                val scope = rememberCoroutineScope()
                MainScaffold(
                    profile = s.profile,
                    emailVerified = viewModel.emailVerified,
                    biometricEnabled = biometricLock == true,
                    onToggleBiometric = { enabled ->
                        scope.launch { viewModel.setBiometricLock(enabled) }
                    },
                    onSignOut = { viewModel.signOut() },
                    onRefreshEmail = { viewModel.refreshEmailVerification() },
                    onResendVerification = { viewModel.resendVerification() }
                )
            }
        }
    }
}
