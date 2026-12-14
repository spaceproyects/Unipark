package co.edu.univalle.unipark.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import co.edu.univalle.unipark.domain.UserProfile
import co.edu.univalle.unipark.ui.home.HomeScreen
import co.edu.univalle.unipark.ui.qr.QrScreen
import co.edu.univalle.unipark.ui.guard.GuardScreen
import co.edu.univalle.unipark.ui.history.HistoryScreen
import co.edu.univalle.unipark.ui.profile.ProfileScreen
import co.edu.univalle.unipark.ui.admin.AdminScreen
import co.edu.univalle.unipark.ui.components.AppSnackbarHost

@Composable
fun MainScaffold(
    profile: UserProfile,
    emailVerified: Boolean,
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onRefreshEmail: suspend () -> Boolean,
    onResendVerification: () -> Unit
) {
    val navController = rememberNavController()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in listOf("inicio", "qr", "guard", "history", "profile")

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { AppSnackbarHost() },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == "inicio",
                        onClick = {
                            navController.navigate("inicio") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Inicio") },
                        label = { Text("Inicio") }
                    )
                    if (profile.canUseQr) {
                        NavigationBarItem(
                            selected = currentRoute == "qr",
                            onClick = {
                                navController.navigate("qr") {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.QrCode, contentDescription = "Mi QR") },
                            label = { Text("Mi QR") }
                        )
                    }
                    if (profile.rol.isGuard) {
                        NavigationBarItem(
                            selected = currentRoute == "guard",
                            onClick = {
                                navController.navigate("guard") {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Security, contentDescription = "Guardia") },
                            label = { Text("Guardia") }
                        )
                    }
                    NavigationBarItem(
                        selected = currentRoute == "history",
                        onClick = {
                            navController.navigate("history") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.History, contentDescription = "Historial") },
                        label = { Text("Historial") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "profile",
                        onClick = {
                            navController.navigate("profile") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Person, contentDescription = "Perfil") },
                        label = { Text("Perfil") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "inicio",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("inicio") {
                HomeScreen(
                    profile = profile,
                    emailVerified = emailVerified,
                    onRefreshEmail = onRefreshEmail,
                    onResendVerification = onResendVerification,
                    onNavigateToQr = { navController.navigate("qr") },
                    onNavigateToGuard = { navController.navigate("guard") },
                    onNavigateToHistory = { navController.navigate("history") }
                )
            }
            composable("qr") {
                if (!profile.canUseQr) {
                    LaunchedEffect(Unit) {
                        navController.navigate("inicio") { popUpTo("inicio") { inclusive = true } }
                    }
                } else {
                    QrScreen(
                        profile = profile,
                        // Tras el escaneo se vuelve a Inicio y se descarta esta pantalla (sin
                        // guardar su estado), así la próxima vez se genera un QR nuevo para salir.
                        onScanned = {
                            navController.navigate("inicio") {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
            composable("guard") {
                if (!profile.rol.isGuard) {
                    LaunchedEffect(Unit) {
                        navController.navigate("inicio") { popUpTo("inicio") { inclusive = true } }
                    }
                } else {
                    GuardScreen()
                }
            }
            composable("history") {
                HistoryScreen(profile = profile)
            }
            composable("profile") {
                ProfileScreen(
                    profile = profile,
                    biometricEnabled = biometricEnabled,
                    onToggleBiometric = onToggleBiometric,
                    onSignOut = onSignOut,
                    onNavigateToAdmin = { navController.navigate("admin") }
                )
            }
            composable("admin") {
                if (!profile.rol.isAdmin) {
                    LaunchedEffect(Unit) {
                        navController.navigate("inicio") { popUpTo("inicio") { inclusive = true } }
                    }
                } else {
                    AdminScreen(currentUserId = profile.uid, onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
