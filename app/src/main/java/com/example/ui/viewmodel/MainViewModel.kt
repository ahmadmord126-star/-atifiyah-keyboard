package com.example.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GlyphAnalyzer
import com.example.data.ATIFIYAH_BUILTIN_ID
import com.example.data.ATIFIYAH_DEFAULT_KEYS
import com.example.data.AnalysisMode
import com.example.data.AppDatabase
import com.example.data.KeyHeightMode
import com.example.data.KeyboardLayout
import com.example.data.KeyboardPreferences
import com.example.data.KeyboardRepository
import com.example.data.KeyboardSettings
import com.example.data.SuggestionSource
import com.example.data.ThemeMode
import com.example.data.UnicodeSuggestion
import com.example.ime.AtifiyahInputMethodService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImeStatus(
    val isEnabled: Boolean = false,
    val isSelectedDefault: Boolean = false
)

sealed interface DrawAnalysisState {
    data object Idle : DrawAnalysisState
    data object Loading : DrawAnalysisState
    data class Success(
        val suggestions: List<UnicodeSuggestion>,
        val source: SuggestionSource,
        val fallbackNotice: String? = null
    ) : DrawAnalysisState
    data class Error(val message: String) : DrawAnalysisState
}

enum class AppTab {
    HOME,
    LANGUAGES,
    DRAW,
    SETTINGS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = KeyboardRepository(database.keyboardDao())
    private val preferences = KeyboardPreferences.getInstance(application)
    private val analyzer = GlyphAnalyzer()

    val settings: StateFlow<KeyboardSettings> = preferences.settings

    val keyboards: StateFlow<List<KeyboardLayout>> = repository.keyboards
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = listOf(
                KeyboardLayout(
                    id = ATIFIYAH_BUILTIN_ID,
                    name = "اللغة الاتيفية",
                    shortLabel = "AT",
                    rows = ATIFIYAH_DEFAULT_KEYS,
                    isBuiltIn = true,
                    sortOrder = 0
                )
            )
        )

    private val _imeStatus = MutableStateFlow(ImeStatus())
    val imeStatus: StateFlow<ImeStatus> = _imeStatus.asStateFlow()

    private val _analysisState = MutableStateFlow<DrawAnalysisState>(DrawAnalysisState.Idle)
    val analysisState: StateFlow<DrawAnalysisState> = _analysisState.asStateFlow()

    private val _activeTab = MutableStateFlow(AppTab.HOME)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _selectedDrawKeyboardId = MutableStateFlow(preferences.settings.value.activeKeyboardId)
    val selectedDrawKeyboardId: StateFlow<String> = _selectedDrawKeyboardId.asStateFlow()

    private val _selectedDrawRowIndex = MutableStateFlow(0)
    val selectedDrawRowIndex: StateFlow<Int> = _selectedDrawRowIndex.asStateFlow()

    private val _analysisMode = MutableStateFlow(preferences.settings.value.defaultAnalysisMode)
    val analysisMode: StateFlow<AnalysisMode> = _analysisMode.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        refreshImeStatus()
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun openDrawPadForKeyboard(keyboardId: String, rowIndex: Int = 0) {
        _selectedDrawKeyboardId.value = keyboardId
        _selectedDrawRowIndex.value = rowIndex.coerceAtLeast(0)
        _activeTab.value = AppTab.DRAW
    }

    fun setDrawTarget(keyboardId: String, rowIndex: Int) {
        _selectedDrawKeyboardId.value = keyboardId
        _selectedDrawRowIndex.value = rowIndex.coerceAtLeast(0)
    }

    fun setAnalysisMode(mode: AnalysisMode) {
        _analysisMode.value = mode
        preferences.setDefaultAnalysisMode(mode)
    }

    fun refreshImeStatus() {
        val ctx = getApplication<Application>()
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val targetComponent = ComponentName(ctx, AtifiyahInputMethodService::class.java)
        val targetId = targetComponent.flattenToShortString()
        val targetFullId = targetComponent.flattenToString()

        val enabled = imm?.enabledInputMethodList?.any { info ->
            info.packageName == ctx.packageName &&
                (info.id == targetId || info.id == targetFullId || info.serviceName == AtifiyahInputMethodService::class.java.name)
        } == true

        val defaultIme = try {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        } catch (_: Exception) {
            null
        }
        val isDefault = defaultIme == targetId ||
            defaultIme == targetFullId ||
            (defaultIme?.startsWith(ctx.packageName + "/") == true)

        _imeStatus.value = ImeStatus(isEnabled = enabled, isSelectedDefault = isDefault)
    }

    fun addKeyboard(name: String, shortLabel: String, rows: List<List<String>>) {
        viewModelScope.launch {
            val created = repository.addKeyboard(name, shortLabel, rows)
            preferences.setActiveKeyboardId(created.id)
            _selectedDrawKeyboardId.value = created.id
            emitMessage("تم حفظ كيبورد «${created.name}» وإضافته لقائمة التبديل")
        }
    }

    fun updateKeyboard(id: String, name: String, shortLabel: String, rows: List<List<String>>) {
        viewModelScope.launch {
            repository.updateKeyboard(id, name, shortLabel, rows)
            emitMessage("تم تحديث «$name» بنجاح")
        }
    }

    fun deleteKeyboard(layout: KeyboardLayout) {
        if (layout.isBuiltIn) return
        viewModelScope.launch {
            repository.deleteKeyboard(layout.id)
            if (preferences.settings.value.activeKeyboardId == layout.id) {
                preferences.setActiveKeyboardId(ATIFIYAH_BUILTIN_ID)
            }
            if (_selectedDrawKeyboardId.value == layout.id) {
                _selectedDrawKeyboardId.value = ATIFIYAH_BUILTIN_ID
            }
            emitMessage("تم حذف «${layout.name}»")
        }
    }

    fun duplicateKeyboard(layout: KeyboardLayout) {
        viewModelScope.launch {
            val copy = repository.duplicateKeyboard(layout)
            emitMessage("تم استنساخ الكيبورد باسم «${copy.name}»")
        }
    }

    fun resetAtifiyah() {
        viewModelScope.launch {
            repository.resetAtifiyah()
            emitMessage("تمت استعادة مصفوفة اللغة الاتيفية الأصلية")
        }
    }

    fun setActiveKeyboard(id: String) {
        preferences.setActiveKeyboardId(id)
    }

    fun cycleActiveKeyboard() {
        val list = keyboards.value
        if (list.size <= 1) return
        val currentId = preferences.settings.value.activeKeyboardId
        val idx = list.indexOfFirst { it.id == currentId }
        val next = list[(idx + 1) % list.size]
        preferences.setActiveKeyboardId(next.id)
    }

    fun addSymbolToTargetKeyboard(symbol: String, keyboardId: String, rowIndex: Int) {
        val clean = symbol.trim()
        if (clean.isEmpty()) {
            emitMessage("يرجى إدخال أو لصق رمز أولاً")
            return
        }
        viewModelScope.launch {
            val ok = repository.addKeyToKeyboard(keyboardId, rowIndex, clean)
            if (ok) {
                val targetName = keyboards.value.firstOrNull { it.id == keyboardId }?.name ?: "الكيبورد"
                emitMessage("تمت إضافة «$clean» إلى $targetName (الصف ${rowIndex + 1})")
            } else {
                emitMessage("تعذرت إضافة الرمز إلى الكيبورد المحدد")
            }
        }
    }

    fun analyzeDrawing(bitmap: Bitmap) {
        if (_analysisState.value is DrawAnalysisState.Loading) return
        _analysisState.value = DrawAnalysisState.Loading
        viewModelScope.launch {
            try {
                val result = analyzer.analyze(bitmap, _analysisMode.value)
                _analysisState.value = DrawAnalysisState.Success(
                    suggestions = result.suggestions,
                    source = result.source,
                    fallbackNotice = result.fallbackNotice
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _analysisState.value = DrawAnalysisState.Error(
                    e.localizedMessage ?: "حدث خطأ أثناء تحليل الرسمة"
                )
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun clearAnalysis() {
        _analysisState.value = DrawAnalysisState.Idle
    }

    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setHapticFeedback(enabled: Boolean) = preferences.setHapticFeedback(enabled)
    fun setSoundFeedback(enabled: Boolean) = preferences.setSoundFeedback(enabled)
    fun setShowKeyPreview(enabled: Boolean) = preferences.setShowKeyPreview(enabled)
    fun setKeyHeightMode(mode: KeyHeightMode) = preferences.setKeyHeightMode(mode)

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }
}
