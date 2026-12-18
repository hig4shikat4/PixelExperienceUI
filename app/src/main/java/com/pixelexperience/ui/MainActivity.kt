package com.pixelexperience.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.pixelexperience.ui.common.ServiceController
import com.pixelexperience.ui.ui.theme.PixelTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Oculta a barra de status do sistema enquanto o app está aberto.
        // Ela continua sob controle do Android e pode aparecer temporariamente
        // quando o usuário desliza a partir da borda superior.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Garante que os módulos que o usuário deixou ligados estejam rodando.
        lifecycleScope.launch { ServiceController.restore(applicationContext) }

        setContent {
            PixelTheme {
                HomeScreen(viewModel)
            }
        }
    }
}
