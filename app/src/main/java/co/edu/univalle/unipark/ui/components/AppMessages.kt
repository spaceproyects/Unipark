package co.edu.univalle.unipark.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import co.edu.univalle.unipark.ui.theme.LocalStatusColors

enum class MessageType { SUCCESS, ERROR, INFO }

data class UiMessage(val text: String, val type: MessageType)

object AppMessages {
    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    fun success(text: String) {
        _messages.tryEmit(UiMessage(text, MessageType.SUCCESS))
    }

    fun error(text: String) {
        _messages.tryEmit(UiMessage(text, MessageType.ERROR))
    }

    fun info(text: String) {
        _messages.tryEmit(UiMessage(text, MessageType.INFO))
    }
}

@Composable
fun AppSnackbarHost(modifier: Modifier = Modifier) {
    val snackbarHostState = remember { SnackbarHostState() }
    val statusColors = LocalStatusColors.current

    LaunchedEffect(Unit) {
        AppMessages.messages.collect { msg ->
            val duration = if (msg.type == MessageType.ERROR) SnackbarDuration.Long else SnackbarDuration.Short
            snackbarHostState.showSnackbar(
                message = msg.text,
                actionLabel = "OK",
                duration = duration
            )
        }
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .imePadding()
    ) {
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        ) { data ->
            val containerColor = when {
                data.visuals.message.contains("¡Bienvenido", true) ||
                data.visuals.message.contains("Sesión iniciada", true) ||
                data.visuals.message.contains("Cuenta creada", true) ||
                data.visuals.message.contains("completado", true) ||
                data.visuals.message.contains("verificado", true) ||
                data.visuals.message.contains("actualizado", true) ||
                data.visuals.message.contains("guardado", true) ||
                data.visuals.message.contains("creados", true) ||
                data.visuals.message.contains("activado", true) ||
                data.visuals.message.contains("desactivado", true) ||
                data.visuals.message.contains("éxito", true) -> statusColors.successContainer

                data.visuals.message.contains("error", true) ||
                data.visuals.message.contains("fallo", true) ||
                data.visuals.message.contains("inválid", true) ||
                data.visuals.message.contains("no se pudo", true) ||
                data.visuals.message.contains("debe", true) -> MaterialTheme.colorScheme.errorContainer

                else -> MaterialTheme.colorScheme.inverseSurface
            }

            val contentColor = when (containerColor) {
                statusColors.successContainer -> statusColors.onSuccessContainer
                MaterialTheme.colorScheme.errorContainer -> MaterialTheme.colorScheme.onErrorContainer
                else -> MaterialTheme.colorScheme.inverseOnSurface
            }

            Snackbar(
                snackbarData = data,
                containerColor = containerColor,
                contentColor = contentColor,
                actionColor = contentColor
            )
        }
    }
}
