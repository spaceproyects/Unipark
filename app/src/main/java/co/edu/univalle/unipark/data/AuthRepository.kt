package co.edu.univalle.unipark.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import co.edu.univalle.unipark.domain.Role

class AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        auth.useAppLanguage()
    }

    fun authState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email, pass).await()
    }

    /**
     * Crea la cuenta y espera a que termine, para que la pantalla muestre cualquier error
     * (correo ya registrado, sin conexión...). El correo de verificación se envía aparte:
     * si falla, la cuenta ya existe y se puede reenviar desde Inicio.
     */
    suspend fun register(email: String, pass: String) {
        val result = auth.createUserWithEmailAndPassword(email, pass).await()
        val user = result.user ?: return
        appScope.launch {
            try {
                user.sendEmailVerification().await()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun signInWithGoogle(idToken: String) {
        val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).await()
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    suspend fun resendVerification() {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    suspend fun reload(): Boolean {
        val user = auth.currentUser ?: return false
        user.reload().await()
        user.getIdToken(true).await()
        return user.isEmailVerified
    }

    suspend fun tokenRole(forceRefresh: Boolean = false): Role {
        val user = auth.currentUser ?: return Role.ESTUDIANTE
        val result = user.getIdToken(forceRefresh).await()
        val roleStr = result.claims["role"] as? String
        return Role.from(roleStr)
    }


    fun isPasswordAccount(): Boolean {
        val user = auth.currentUser ?: return false
        return user.providerData.any { it.providerId == "password" }
    }

    fun signOut() {
        auth.signOut()
    }

    fun currentUser(): FirebaseUser? = auth.currentUser
}
