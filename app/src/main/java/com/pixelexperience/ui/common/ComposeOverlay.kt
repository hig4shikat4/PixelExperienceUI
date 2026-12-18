package com.pixelexperience.ui.common

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Hospeda conteúdo Jetpack Compose fora de uma Activity (em janelas adicionadas ao WindowManager
 * por um Service). O Compose exige LifecycleOwner + SavedStateRegistryOwner na árvore de views;
 * esta classe fornece os três owners e controla o ciclo de vida.
 */
class ComposeOverlay(
    private val context: Context,
    private val content: @Composable () -> Unit,
) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    init {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    /** Cria a view raiz. Chame antes de `WindowManager.addView`. */
    fun createView(): View {
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        return ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@ComposeOverlay)
            setViewTreeSavedStateRegistryOwner(this@ComposeOverlay)
            setViewTreeViewModelStoreOwner(this@ComposeOverlay)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent(content)
        }
    }

    fun destroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
