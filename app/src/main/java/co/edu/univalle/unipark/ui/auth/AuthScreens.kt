package co.edu.univalle.unipark.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import co.edu.univalle.unipark.BuildConfig
import co.edu.univalle.unipark.R
import co.edu.univalle.unipark.UniparkApp
import co.edu.univalle.unipark.data.userMessage
import co.edu.univalle.unipark.domain.*
import co.edu.univalle.unipark.ui.components.*
import co.edu.univalle.unipark.util.findActivity
import co.edu.univalle.unipark.data.AuthRepository
import co.edu.univalle.unipark.data.UserFacingException
import android.app.Activity
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.launch

private suspend fun signInWithGoogle(activity: Activity, authRepo: AuthRepository?): Boolean {
    if (authRepo == null) throw UserFacingException("Firebase no está configurado.")
    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
        throw UserFacingException("Configura 'unipark.googleWebClientId' en el archivo local.properties.")
    }
    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = try {
        CredentialManager.create(activity).getCredential(activity, request).credential
    } catch (_: GetCredentialCancellationException) {
        return false
    } catch (_: NoCredentialException) {
        throw UserFacingException("No hay una cuenta de Google en este dispositivo. Agrégala en Ajustes.")
    } catch (e: Exception) {
        throw UserFacingException("No se pudo iniciar sesión con Google: ${e.localizedMessage ?: e.message}")
    }
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        authRepo.signInWithGoogle(google.idToken)
        AppMessages.success("Sesión iniciada con Google.")
        return true
    }
    throw UserFacingException("Credencial de Google no válida.")
}

@Composable
fun AuthFlow(onNavigateToCompleteProfile: () -> Unit) {
    var isRegister by remember { mutableStateOf(false) }

    if (isRegister) {
        RegisterScreen(
            onBackToLogin = { isRegister = false },
            onRegistered = {}
        )
    } else {
        LoginScreen(
            onNavigateToRegister = { isRegister = true }
        )
    }
}

@Composable
fun LoginScreen(onNavigateToRegister: () -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as? UniparkApp
    val authRepo = app?.container?.authRepository

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetSentMessage by remember { mutableStateOf<String?>(null) }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(painter = painterResource(R.drawable.logo_unipark), contentDescription = "Logo de Unipark", modifier = Modifier.size(96.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Unipark", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Control de Acceso Vehicular Univalle", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(32.dp))

            if (errorMessage != null) {
                ResultBanner(success = false, message = errorMessage!!)
                Spacer(modifier = Modifier.height(16.dp))
            }

            AppTextField(
                value = email,
                onValueChange = { email = it },
                label = "Correo electrónico",
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email)
            )
            Spacer(modifier = Modifier.height(16.dp))

            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = "Contraseña"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { showForgotPasswordDialog = true }) {
                    Text("¿Olvidaste tu contraseña?")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            PrimaryButton(
                text = "Iniciar Sesión",
                onClick = {
                    if (email.isBlank() || password.isBlank()) {
                        val msg = "Por favor complete todos los campos."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    scope.launch {
                        loading = true
                        errorMessage = null
                        try {
                            authRepo?.signIn(email.trim(), password)
                            AppMessages.success("¡Bienvenido de nuevo!")
                        } catch (e: Exception) {
                            val msg = e.userMessage()
                            errorMessage = msg
                            AppMessages.error(msg)
                        } finally {
                            loading = false
                        }
                    }
                },
                loading = loading
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    scope.launch {
                        loading = true
                        errorMessage = null
                        try {
                            signInWithGoogle(activity, authRepo)
                        } catch (e: Exception) {
                            val msg = e.userMessage()
                            errorMessage = msg
                            AppMessages.error(msg)
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Continuar con Google")
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("¿No tienes cuenta?")
                TextButton(onClick = onNavigateToRegister) {
                    Text("Regístrate")
                }
            }
        }
    }

    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showForgotPasswordDialog = false
                resetSentMessage = null
                resetEmail = ""
            },
            title = { Text("Recuperar contraseña") },
            text = {
                Column {
                    Text("Ingresa tu correo electrónico para restablecer tu contraseña.")
                    Spacer(modifier = Modifier.height(8.dp))
                    AppTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = "Correo electrónico"
                    )
                    if (resetSentMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(resetSentMessage!!, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (resetEmail.isNotBlank()) {
                        scope.launch {
                            try {
                                authRepo?.sendPasswordReset(resetEmail.trim())
                            } catch (e: Exception) {
                                AppMessages.error(e.userMessage())
                            }
                            val infoMsg = "Si el correo está registrado, te llegará un enlace para restablecer la contraseña."
                            resetSentMessage = infoMsg
                            AppMessages.info(infoMsg)
                        }
                    }
                }) {
                    Text("Enviar")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showForgotPasswordDialog = false
                    resetSentMessage = null
                    resetEmail = ""
                }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
fun RegisterScreen(onBackToLogin: () -> Unit, onRegistered: () -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as? UniparkApp
    val authRepo = app?.container?.authRepository

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val passwordIssues = remember(password) { PasswordPolicy.issues(password) }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "Crear Cuenta", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Paso 1 de 2: Credenciales", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(24.dp))

            if (errorMessage != null) {
                ResultBanner(success = false, message = errorMessage!!)
                Spacer(modifier = Modifier.height(16.dp))
            }

            AppTextField(
                value = email,
                onValueChange = { email = it },
                label = "Correo electrónico",
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email)
            )
            Spacer(modifier = Modifier.height(16.dp))

            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = "Contraseña"
            )
            if (password.isNotEmpty() && passwordIssues.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Column {
                    passwordIssues.forEach { issue ->
                        Text(text = "• $issue", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            PasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = "Confirmar contraseña"
            )
            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = "Continuar",
                onClick = {
                    if (email.isBlank() || password.isBlank() || confirmPassword.isBlank()) {
                        val msg = "Complete todos los campos."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    if (password != confirmPassword) {
                        val msg = "Las contraseñas no coinciden."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    if (!PasswordPolicy.isStrong(password)) {
                        val msg = "La contraseña no cumple con los requisitos de seguridad."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    scope.launch {
                        loading = true
                        errorMessage = null
                        try {
                            authRepo?.register(email.trim(), password)
                            AppMessages.success("Cuenta creada. Te enviamos un correo de verificación a ${email.trim()}. Revisa también la carpeta de spam.")
                            onRegistered()
                        } catch (e: Exception) {
                            val msg = e.userMessage()
                            errorMessage = msg
                            AppMessages.error(msg)
                        } finally {
                            loading = false
                        }
                    }
                },
                loading = loading
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    scope.launch {
                        loading = true
                        errorMessage = null
                        try {
                            signInWithGoogle(activity, authRepo)
                        } catch (e: Exception) {
                            val msg = e.userMessage()
                            errorMessage = msg
                            AppMessages.error(msg)
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Registrarme con Google")
            }

            Spacer(modifier = Modifier.height(24.dp))

            TextButton(onClick = onBackToLogin) {
                Text("¿Ya tienes cuenta? Inicia sesión")
            }
        }
    }
}

@Composable
fun CompleteProfileScreen(initialEmail: String, initialName: String, onCompleted: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as? UniparkApp
    val userRepo = app?.container?.userRepository

    var nombre by remember { mutableStateOf(initialName) }
    var cedula by remember { mutableStateOf("") }
    var rol by remember { mutableStateOf(Role.ESTUDIANTE) }
    var facultad by remember { mutableStateOf(Catalogs.facultades.first()) }
    var hasVehicle by remember { mutableStateOf(false) }
    var vehicleType by remember { mutableStateOf(VehicleType.AUTOMOVIL) }
    var placa by remember { mutableStateOf("") }
    var modelo by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var authorizedData by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Completar Perfil", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onSignOut) {
                    Text("Usar otra cuenta")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Paso 2 de 2: Información institucional y vehículo", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(24.dp))

            if (errorMessage != null) {
                ResultBanner(success = false, message = errorMessage!!)
                Spacer(modifier = Modifier.height(16.dp))
            }

            AppTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = "Nombre completo (Nombres y Apellidos)"
            )
            Spacer(modifier = Modifier.height(16.dp))

            AppTextField(
                value = cedula,
                onValueChange = { cedula = it },
                label = "Cédula",
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(modifier = Modifier.height(16.dp))

            DropdownField(
                selectedValue = rol,
                options = Role.entries.filter { it.selfAssignable },
                label = "Rol",
                itemLabel = { it.label },
                onSelected = { rol = it }
            )
            Spacer(modifier = Modifier.height(16.dp))

            DropdownField(
                selectedValue = facultad,
                options = Catalogs.facultades,
                label = "Facultad / Dependencia",
                itemLabel = { it },
                onSelected = { facultad = it }
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("¿Registrar vehículo?", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = hasVehicle, onCheckedChange = { hasVehicle = it })
            }

            if (hasVehicle) {
                Spacer(modifier = Modifier.height(8.dp))
                DropdownField(
                    selectedValue = vehicleType,
                    options = VehicleType.entries,
                    label = "Tipo de vehículo",
                    itemLabel = { it.label },
                    onSelected = { vehicleType = it }
                )
                Spacer(modifier = Modifier.height(16.dp))

                AppTextField(
                    value = placa,
                    onValueChange = { placa = it },
                    label = "Placa (${PlateValidator.hint(vehicleType)})"
                )
                Spacer(modifier = Modifier.height(16.dp))

                AppTextField(
                    value = modelo,
                    onValueChange = { modelo = it },
                    label = "Modelo (Ej: Chevrolet Spark 2020)"
                )
                Spacer(modifier = Modifier.height(16.dp))

                AppTextField(
                    value = color,
                    onValueChange = { color = it },
                    label = "Color"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = authorizedData, onCheckedChange = { authorizedData = it })
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Autorizo el tratamiento de mis datos personales (Ley 1581 de 2012)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = "Guardar y Continuar",
                onClick = {
                    if (!FieldValidator.isName(nombre)) {
                        val msg = "Ingrese su nombre completo (mínimo nombre y apellido)."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    if (!FieldValidator.isCedula(cedula)) {
                        val msg = "Cédula inválida (5 a 12 dígitos)."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }
                    val vehicleObj = if (hasVehicle) {
                        val normPlate = PlateValidator.normalize(placa)
                        if (!PlateValidator.isValid(normPlate, vehicleType)) {
                            val msg = "Placa inválida para el tipo de vehículo seleccionado."
                            errorMessage = msg
                            AppMessages.error(msg)
                            return@PrimaryButton
                        }
                        if (modelo.isBlank() || color.isBlank()) {
                            val msg = "Complete los datos del vehículo."
                            errorMessage = msg
                            AppMessages.error(msg)
                            return@PrimaryButton
                        }
                        Vehicle(placa = normPlate, modelo = modelo.trim(), tipo = vehicleType, color = color.trim())
                    } else null

                    if (!authorizedData) {
                        val msg = "Debe autorizar el tratamiento de datos personales."
                        errorMessage = msg
                        AppMessages.error(msg)
                        return@PrimaryButton
                    }

                    scope.launch {
                        loading = true
                        errorMessage = null
                        try {
                            userRepo?.registerProfile(
                                nombre = nombre.trim(),
                                cedula = cedula.trim(),
                                rol = rol,
                                facultad = facultad,
                                vehiculo = vehicleObj
                            )
                            AppMessages.success("¡Perfil completado! Ya puedes usar Unipark.")
                            onCompleted()
                        } catch (e: Exception) {
                            val msg = e.userMessage()
                            errorMessage = msg
                            AppMessages.error(msg)
                        } finally {
                            loading = false
                        }
                    }
                },
                loading = loading,
                enabled = authorizedData
            )
        }
    }
}
