package top.msfxp.schedule.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.AppThemeStyle
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.data.model.ScheduleGridDensity
import top.msfxp.schedule.data.model.parseCoursePaletteJson
import top.msfxp.schedule.data.model.serializeCoursePalette
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.platform.CustomWallpaperEntry
import top.msfxp.schedule.platform.PlatformWallpaperStorage
import top.msfxp.schedule.util.AppLogger
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.personalization_wallpaper_clear_success
import top.msfxp.schedule.shared.resources.personalization_wallpaper_set_fail
import top.msfxp.schedule.shared.resources.personalization_wallpaper_set_success
import top.msfxp.schedule.util.ioDispatcher

// 个性化反馈提示枚举
enum class PersonalizationMessage(val res: StringResource) {
    WallpaperSetSuccess(Res.string.personalization_wallpaper_set_success),
    WallpaperSetFail(Res.string.personalization_wallpaper_set_fail),
    WallpaperClearSuccess(Res.string.personalization_wallpaper_clear_success)
}

// 个性化设置界面状态
data class PersonalizationUiState(
    val themeStyle: AppThemeStyle = AppThemeStyle.MORNING_BLUE,
    val materialTier: AppMaterialTier = AppMaterialTier.GLASS,
    val scheduleGridDensity: ScheduleGridDensity = ScheduleGridDensity.STANDARD,
    val showGridLines: Boolean = true,
    val hasCustomWallpaper: Boolean = false,
    val wallpaperMaskDim: Float = 0.15f,
    val courseCardAlpha: Float = 0.95f,
    val courseColors: List<CourseColor> = DefaultCourseColors,
    val message: PersonalizationMessage? = null
)

// 双端共享个性化视图模型
class PersonalizationViewModel(
    private val settingsRepository: SettingsRepository,
    private val wallpaperStorage: PlatformWallpaperStorage
) : ViewModel() {

    private val _message = MutableStateFlow<PersonalizationMessage?>(null)
    private val _customWallpapers = MutableStateFlow<List<CustomWallpaperEntry>>(emptyList())
    private var pendingThemeStyle: AppThemeStyle? = null
    private var themeUpdateJob: Job? = null

    val customWallpapers: StateFlow<List<CustomWallpaperEntry>> = _customWallpapers
    val wallpaperBitmapFlow: StateFlow<ImageBitmap?> = settingsRepository.wallpaperBitmapFlow

    init {
        viewModelScope.launch(ioDispatcher) {
            _customWallpapers.value = wallpaperStorage.listCustomWallpapers()
        }
    }

    val uiState: StateFlow<PersonalizationUiState> = combine(
        settingsRepository.appSettingsFlow,
        _message
    ) { settings, msg ->
        val fileExists = settings.hasCustomWallpaper && wallpaperStorage.hasWallpaperFile()
        PersonalizationUiState(
            themeStyle = settings.themeStyle,
            materialTier = settings.materialTier,
            scheduleGridDensity = settings.scheduleGridDensity,
            showGridLines = settings.showGridLines,
            hasCustomWallpaper = fileExists,
            wallpaperMaskDim = settings.wallpaperMaskDim,
            courseCardAlpha = settings.courseCardAlpha,
            courseColors = parseCoursePaletteJson(settings.customCourseColorsJson),
            message = msg
        )
    }.flowOn(ioDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = run {
            val initialSettings = settingsRepository.currentSettings
            val hasLoadedWallpaper = initialSettings.hasCustomWallpaper && settingsRepository.wallpaperBitmapFlow.value != null
            PersonalizationUiState(
                themeStyle = initialSettings.themeStyle,
                materialTier = initialSettings.materialTier,
                scheduleGridDensity = initialSettings.scheduleGridDensity,
                showGridLines = initialSettings.showGridLines,
                hasCustomWallpaper = hasLoadedWallpaper,
                wallpaperMaskDim = initialSettings.wallpaperMaskDim,
                courseCardAlpha = initialSettings.courseCardAlpha,
                courseColors = parseCoursePaletteJson(initialSettings.customCourseColorsJson)
            )
        }
    )

    // 切换全局界面材质档位
    fun updateMaterialTier(tier: AppMaterialTier) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.updateMaterialTier(tier)
        }
    }

    // 切换全局主题风格
    fun updateThemeStyle(style: AppThemeStyle) {
        pendingThemeStyle = style
        if (themeUpdateJob?.isActive == true) return
        themeUpdateJob = viewModelScope.launch {
            while (true) {
                val target = pendingThemeStyle ?: break
                pendingThemeStyle = null
                settingsRepository.updateThemeStyle(target)
                if (pendingThemeStyle == null) break
            }
        }
    }

    // 切换课表节次高度档位
    fun updateScheduleGridDensity(density: ScheduleGridDensity) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.updateScheduleGridDensity(density)
        }
    }

    // 切换课表背景网格虚线显示
    fun updateShowGridLines(enabled: Boolean) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.updateShowGridLines(enabled)
        }
    }

    // 保存裁剪后的壁纸字节
    fun saveCroppedWallpaper(bytes: ByteArray?) {
        viewModelScope.launch(ioDispatcher) {
            val success = bytes != null && bytes.isNotEmpty() && settingsRepository.saveWallpaperBytes(bytes)
            if (success) {
                _message.value = PersonalizationMessage.WallpaperSetSuccess
            } else {
                AppLogger.w("PersonalizationVM", "Save wallpaper bytes failed (empty=${bytes == null || bytes.isEmpty()})")
                _message.value = PersonalizationMessage.WallpaperSetFail
            }
        }
    }

    // 报告选图或解码失败
    fun notifyWallpaperSetFailed() {
        AppLogger.w("PersonalizationVM", "Wallpaper selection or decode failed")
        _message.value = PersonalizationMessage.WallpaperSetFail
    }

    // 清除课表壁纸
    fun clearWallpaper() {
        viewModelScope.launch(ioDispatcher) {
            if (settingsRepository.clearWallpaper()) {
                _message.value = PersonalizationMessage.WallpaperClearSuccess
            }
        }
    }

    private var saveDimJob: Job? = null
    private var saveAlphaJob: Job? = null

    // 防抖更新壁纸暗度遮罩
    fun updateWallpaperMaskDim(dim: Float) {
        val clamped = dim.coerceIn(0f, 0.85f)
        saveDimJob?.cancel()
        saveDimJob = viewModelScope.launch(ioDispatcher) {
            delay(200)
            settingsRepository.updateWallpaperMaskDim(clamped)
        }
    }

    // 防抖更新课程卡片不透明度
    fun updateCourseCardAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0.4f, 1f)
        saveAlphaJob?.cancel()
        saveAlphaJob = viewModelScope.launch(ioDispatcher) {
            delay(200)
            settingsRepository.updateCourseCardAlpha(clamped)
        }
    }

    // 修改指定槽位配色
    fun updateSlotColor(index: Int, newColor: Color) {
        viewModelScope.launch {
            val currentList = uiState.value.courseColors.toMutableList()
            if (index in currentList.indices) {
                currentList[index] = CourseColor.fromColor(newColor)
                settingsRepository.updateCustomCourseColors(serializeCoursePalette(currentList))
            }
        }
    }

    // 一次性应用编辑器草稿并落盘
    fun applyDraft(
        materialTier: AppMaterialTier,
        scheduleGridDensity: ScheduleGridDensity,
        showGridLines: Boolean,
        wallpaperMaskDim: Float,
        courseCardAlpha: Float,
        courseColors: List<CourseColor>,
        pendingWallpaperBytes: ByteArray?,
        shouldClearWallpaper: Boolean,
        onFinished: () -> Unit
    ) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.updatePersonalizationDraft(
                materialTier = materialTier,
                scheduleGridDensity = scheduleGridDensity,
                showGridLines = showGridLines,
                wallpaperMaskDim = wallpaperMaskDim.coerceIn(0f, 0.85f),
                courseCardAlpha = courseCardAlpha.coerceIn(0.4f, 1f),
                customCourseColorsJson = serializeCoursePalette(courseColors)
            )
            when {
                pendingWallpaperBytes != null && pendingWallpaperBytes.isNotEmpty() -> {
                    val success = settingsRepository.saveWallpaperBytes(pendingWallpaperBytes)
                    if (!success) {
                        _message.value = PersonalizationMessage.WallpaperSetFail
                    }
                }
                shouldClearWallpaper -> settingsRepository.clearWallpaper()
            }
            onFinished()
        }
    }

    // 添加自定义壁纸到壁纸库
    fun addCustomWallpaperToLibrary(bytes: ByteArray, onAdded: (CustomWallpaperEntry?) -> Unit = {}) {
        viewModelScope.launch(ioDispatcher) {
            val entry = wallpaperStorage.addCustomWallpaper(bytes)
            if (entry != null) {
                _customWallpapers.value = listOf(entry) + _customWallpapers.value.filterNot { it.id == entry.id }
            }
            onAdded(entry)
        }
    }

    // 删除壁纸库中的指定自定义壁纸
    fun deleteCustomWallpaperFromLibrary(id: String) {
        viewModelScope.launch(ioDispatcher) {
            if (wallpaperStorage.deleteCustomWallpaper(id)) {
                _customWallpapers.value = _customWallpapers.value.filterNot { it.id == id }
            }
        }
    }

    // 读取指定自定义壁纸原始字节
    suspend fun readCustomWallpaperBytes(id: String): ByteArray? {
        return wallpaperStorage.readCustomWallpaperBytes(id)
    }

    // 清除反馈提示
    fun clearMessage() {
        _message.value = null
    }
}
