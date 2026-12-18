package com.pixelexperience.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.pixelexperience.ui.common.ServiceController
import com.pixelexperience.ui.ui.theme.PixelTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Garante que os módulos que o usuário deixou ligados estejam rodando.
        lifecycleScope.launch { ServiceController.restore(applicationContext) }

        setContent {
            PixelTheme {
                HomeScreen(viewModel)
            }
        }
    }
}
