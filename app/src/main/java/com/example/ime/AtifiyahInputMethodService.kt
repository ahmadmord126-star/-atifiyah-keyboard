package com.example.ime

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.example.data.ATIFIYAH_BUILTIN_ID
import com.example.data.ATIFIYAH_DEFAULT_KEYS
import com.example.data.AppDatabase
import com.example.data.KeyboardLayer
import com.example.data.KeyboardLayout
import com.example.data.KeyboardPreferences
import com.example.data.KeyboardRepository
import com.example.ui.theme.AtifiyahTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class AtifiyahInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var repository: KeyboardRepository
    private lateinit var preferences: KeyboardPreferences

    private val layoutsFlow = MutableStateFlow(listOf(fallbackAtifiyahLayout()))
    private var currentLayer by mutableStateOf(KeyboardLayer.NORMAL)
    private var currentImeAction by mutableIntStateOf(EditorInfo.IME_ACTION_UNSPECIFIED)
    private var typedWhileUpper = false

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val db = AppDatabase.getInstance(applicationContext)
        repository = KeyboardRepository(db.keyboardDao())
        preferences = KeyboardPreferences.getInstance(applicationContext)

        serviceScope.launch {
            repository.ensureSeeded()
            repository.keyboards.collect { list ->
                if (list.isNotEmpty()) {
                    layoutsFlow.value = list
                }
            }
        }
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@AtifiyahInputMethodService)
            setViewTreeViewModelStoreOwner(this@AtifiyahInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@AtifiyahInputMethodService)

            setContent {
                val settings by preferences.settings.collectAsState()
                val layouts by layoutsFlow.collectAsState()
                val activeLayout = layouts.firstOrNull { it.id == settings.activeKeyboardId }
                    ?: layouts.firstOrNull()
                    ?: fallbackAtifiyahLayout()

                AtifiyahTheme(
                    themeMode = settings.themeMode,
                    applySystemBars = false
                ) {
                    CustomKeyboardView(
                        layout = activeLayout,
                        allLayoutsCount = layouts.size,
                        layer = currentLayer,
                        settings = settings,
                        imeAction = currentImeAction,
                        applyNavigationBarPadding = true,
                        onCommitText = { text -> handleCommitText(text) },
                        onBackspace = { handleBackspace() },
                        onEnter = { handleEnter() },
                        onShiftCycle = { handleShiftCycle() },
                        onSwitchLanguage = { handleSwitchLanguage(layouts, activeLayout.id) }
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentImeAction = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        typedWhileUpper = false
        if (currentLayer == KeyboardLayer.UPPER) {
            currentLayer = KeyboardLayer.NORMAL
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleCommitText(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        if (currentLayer == KeyboardLayer.UPPER) {
            typedWhileUpper = true
        }
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
            val deleteCount = if (before.isNotEmpty()) {
                val iter = java.text.BreakIterator.getCharacterInstance()
                iter.setText(before)
                val end = iter.last()
                val start = iter.previous()
                if (start != java.text.BreakIterator.DONE && end > start) end - start else 1
            } else {
                1
            }
            ic.deleteSurroundingText(deleteCount, 0)
        }
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val action = currentImeAction
        val handled = when (action) {
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_NEXT,
            EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(action)
            else -> false
        }
        if (!handled) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun handleShiftCycle() {
        currentLayer = when (currentLayer) {
            KeyboardLayer.NORMAL -> {
                typedWhileUpper = false
                KeyboardLayer.UPPER
            }
            KeyboardLayer.UPPER -> {
                if (typedWhileUpper) {
                    typedWhileUpper = false
                    KeyboardLayer.NORMAL
                } else {
                    KeyboardLayer.SYMBOLS
                }
            }
            KeyboardLayer.SYMBOLS -> {
                typedWhileUpper = false
                KeyboardLayer.NORMAL
            }
        }
    }

    private fun handleSwitchLanguage(layouts: List<KeyboardLayout>, currentId: String) {
        if (layouts.size <= 1) return
        val index = layouts.indexOfFirst { it.id == currentId }
        val next = layouts[(index + 1) % layouts.size]
        preferences.setActiveKeyboardId(next.id)
        currentLayer = KeyboardLayer.NORMAL
        typedWhileUpper = false
    }

    private fun fallbackAtifiyahLayout(): KeyboardLayout = KeyboardLayout(
        id = ATIFIYAH_BUILTIN_ID,
        name = "اللغة الاتيفية",
        shortLabel = "AT",
        rows = ATIFIYAH_DEFAULT_KEYS,
        isBuiltIn = true,
        sortOrder = 0
    )
}
