package co.edu.univalle.unipark

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import co.edu.univalle.unipark.ui.UniparkRoot
import co.edu.univalle.unipark.ui.theme.UniparkTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as? UniparkApp
        val container = app?.container

        setContent {
            UniparkTheme {
                UniparkRoot(container = container)
            }
        }
    }
}
