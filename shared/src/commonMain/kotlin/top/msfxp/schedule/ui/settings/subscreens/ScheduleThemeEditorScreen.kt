package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.CourseColor
import top.msfxp.schedule.data.model.ScheduleGridDensity
import top.msfxp.schedule.platform.CustomWallpaperEntry
import top.msfxp.schedule.platform.MAX_CUSTOM_WALLPAPERS
import top.msfxp.schedule.platform.PlatformCropSource
import top.msfxp.schedule.platform.decodeImageBitmap
import top.msfxp.schedule.platform.rememberPlatformWallpaperPicker
import top.msfxp.schedule.platform.wallpaperCropDialogProperties
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.crop_wallpaper_loading
import top.msfxp.schedule.shared.resources.personalization_apply
import top.msfxp.schedule.shared.resources.personalization_card_alpha_title
import top.msfxp.schedule.shared.resources.personalization_grid_density_comfortable
import top.msfxp.schedule.shared.resources.personalization_grid_density_compact
import top.msfxp.schedule.shared.resources.personalization_grid_density_standard
import top.msfxp.schedule.shared.resources.personalization_grid_density_title
import top.msfxp.schedule.shared.resources.personalization_grid_lines_title
import top.msfxp.schedule.shared.resources.personalization_preset_album
import top.msfxp.schedule.shared.resources.personalization_preset_doodle_cream
import top.msfxp.schedule.shared.resources.personalization_preset_doodle_mint
import top.msfxp.schedule.shared.resources.personalization_preset_doodle_sky
import top.msfxp.schedule.shared.resources.personalization_preset_mint
import top.msfxp.schedule.shared.resources.personalization_preset_none
import top.msfxp.schedule.shared.resources.personalization_preset_sakura
import top.msfxp.schedule.shared.resources.personalization_preset_sky
import top.msfxp.schedule.shared.resources.personalization_preset_sunset
import top.msfxp.schedule.shared.resources.personalization_tool_style
import top.msfxp.schedule.shared.resources.personalization_tool_wallpaper
import top.msfxp.schedule.shared.resources.personalization_wallpaper_add
import top.msfxp.schedule.shared.resources.personalization_wallpaper_custom_item
import top.msfxp.schedule.shared.resources.personalization_wallpaper_limit_toast
import top.msfxp.schedule.shared.resources.personalization_wallpaper_mask_dim_title
import top.msfxp.schedule.shared.resources.preset_wallpaper_doodle_cream
import top.msfxp.schedule.shared.resources.preset_wallpaper_doodle_mint
import top.msfxp.schedule.shared.resources.preset_wallpaper_doodle_sky
import top.msfxp.schedule.shared.resources.preset_wallpaper_mint
import top.msfxp.schedule.shared.resources.preset_wallpaper_sakura
import top.msfxp.schedule.shared.resources.preset_wallpaper_sky
import top.msfxp.schedule.shared.resources.preset_wallpaper_sunset
import top.msfxp.schedule.ui.schedule.WeeklyScheduleViewModel
import top.msfxp.schedule.ui.settings.PersonalizationViewModel
import top.msfxp.schedule.ui.theme.AppBottomSheet
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDropdownPreference
import top.msfxp.schedule.ui.theme.AppGlassCard
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.yukonga.miuix.kmp.basic.IconButton
import top.msfxp.schedule.util.plusWeeks
import top.msfxp.schedule.util.previousOrSameMonday
import top.msfxp.schedule.util.todayLocalDate
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val EditorBackgroundColor = Color(0xFF1A1A1A)
private val EditorToolFillColor = Color(0xFF333333)

private data class PresetWallpaperItem(
    val id: String,
    val labelRes: StringResource,
    val drawableRes: DrawableResource,
    val resourcePath: String
)

private val PresetWallpapers = listOf(
    PresetWallpaperItem("doodle_cream", Res.string.personalization_preset_doodle_cream, Res.drawable.preset_wallpaper_doodle_cream, "drawable/preset_wallpaper_doodle_cream.jpg"),
    PresetWallpaperItem("doodle_mint", Res.string.personalization_preset_doodle_mint, Res.drawable.preset_wallpaper_doodle_mint, "drawable/preset_wallpaper_doodle_mint.jpg"),
    PresetWallpaperItem("doodle_sky", Res.string.personalization_preset_doodle_sky, Res.drawable.preset_wallpaper_doodle_sky, "drawable/preset_wallpaper_doodle_sky.jpg"),
    PresetWallpaperItem("sky", Res.string.personalization_preset_sky, Res.drawable.preset_wallpaper_sky, "drawable/preset_wallpaper_sky.jpg"),
    PresetWallpaperItem("sakura", Res.string.personalization_preset_sakura, Res.drawable.preset_wallpaper_sakura, "drawable/preset_wallpaper_sakura.jpg"),
    PresetWallpaperItem("mint", Res.string.personalization_preset_mint, Res.drawable.preset_wallpaper_mint, "drawable/preset_wallpaper_mint.jpg"),
    PresetWallpaperItem("sunset", Res.string.personalization_preset_sunset, Res.drawable.preset_wallpaper_sunset, "drawable/preset_wallpaper_sunset.jpg")
)

private enum class EditorSheet {
    WALLPAPER,
    STYLE
}

// 沉浸式课表外观编辑器，草稿模式点应用后落盘
@OptIn(ExperimentalResourceApi::class)
@Composable
fun ScheduleThemeEditorScreen(
    onBack: () -> Unit,
    viewModel: PersonalizationViewModel = koinViewModel(),
    scheduleViewModel: WeeklyScheduleViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scheduleState by scheduleViewModel.uiState.collectAsState()
    val persistedWallpaper by viewModel.wallpaperBitmapFlow.collectAsState()
    val customWallpapers by viewModel.customWallpapers.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val limitToastText = stringResource(Res.string.personalization_wallpaper_limit_toast, MAX_CUSTOM_WALLPAPERS)

    // 草稿状态：仅在点击「应用」后统一写入 Repository
    var draftGridDensity by remember { mutableStateOf(uiState.scheduleGridDensity) }
    var draftShowGridLines by remember { mutableStateOf(uiState.showGridLines) }
    var draftMaskDim by remember { mutableFloatStateOf(uiState.wallpaperMaskDim) }
    var draftCardAlpha by remember { mutableFloatStateOf(uiState.courseCardAlpha) }
    var pendingWallpaperBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingWallpaperPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var shouldClearWallpaper by remember { mutableStateOf(false) }
    var selectedPresetId by remember { mutableStateOf<String?>(null) }
    var selectedCustomId by remember { mutableStateOf<String?>(null) }

    var activeSheet by remember { mutableStateOf<EditorSheet?>(null) }
    var cropSource by remember { mutableStateOf<PlatformCropSource?>(null) }
    var isDecodingCropImage by remember { mutableStateOf(false) }

    val displayWallpaper = when {
        pendingWallpaperPreview != null -> pendingWallpaperPreview
        shouldClearWallpaper -> null
        else -> persistedWallpaper
    }
    val hasDraftWallpaper = displayWallpaper != null

    val wallpaperPicker = rememberPlatformWallpaperPicker(
        onDecodingStateChange = { isDecodingCropImage = it },
        onImageReady = { cropSource = it },
        onError = { viewModel.notifyWallpaperSetFailed() }
    )

    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            val text = getString(msg.res)
            scope.launch { snackbarHostState.showSnackbar(text) }
            viewModel.clearMessage()
        }
    }

    val editorBackdrop = rememberLayerBackdrop(backgroundColor = EditorBackgroundColor)

    CompositionLocalProvider(LocalBackdrop provides editorBackdrop) {
    Scaffold(
        containerColor = EditorBackgroundColor,
        snackbarHost = { AppSnackbarHost(state = snackbarHostState) }
    ) {
        val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(editorBackdrop)
                .background(EditorBackgroundColor)
        ) {
            val screenWidth = maxWidth
            val screenHeight = maxHeight
            val screenAspectRatio = if (screenHeight.value > 0f) {
                (screenWidth.value / screenHeight.value).coerceIn(0.38f, 0.85f)
            } else {
                9f / 20f
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EditorBackgroundColor)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // 顶栏：取消 / 应用
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EditorToolFillColor)
                        .clickable { onBack() }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.common_cancel),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary)
                        .clickable {
                            viewModel.applyDraft(
                                materialTier = uiState.materialTier,
                                scheduleGridDensity = draftGridDensity,
                                showGridLines = draftShowGridLines,
                                wallpaperMaskDim = draftMaskDim,
                                courseCardAlpha = draftCardAlpha,
                                courseColors = uiState.courseColors,
                                pendingWallpaperBytes = pendingWallpaperBytes,
                                shouldClearWallpaper = shouldClearWallpaper,
                                onFinished = { scope.launch { onBack() } }
                            )
                        }
                        .padding(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.personalization_apply),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            // 居中大圆角真实周课表预览画布
            val previewWeek = scheduleState.currentWeekNumber
            val previewMonday = remember(scheduleState.semesterStartDate, previewWeek) {
                val start = scheduleState.semesterStartDate
                if (start != null) start.plusWeeks((previewWeek - 1).coerceAtLeast(0))
                else todayLocalDate().previousOrSameMonday()
            }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                val maxPreviewWidth = maxWidth
                val maxPreviewHeight = maxHeight
                val fitHeight = if (maxPreviewWidth.value / screenAspectRatio <= maxPreviewHeight.value) {
                    maxPreviewWidth / screenAspectRatio
                } else {
                    maxPreviewHeight
                }
                val fitWidth = fitHeight * screenAspectRatio
                val previewScale = if (screenWidth.value > 0f) {
                    (fitWidth.value / screenWidth.value).coerceIn(0.45f, 1f)
                } else {
                    0.76f
                }

                PersonalizationPreviewCard(
                    pageMondayDate = previewMonday,
                    weekNumber = previewWeek,
                    timeSlots = scheduleState.timeSlots,
                    cells = scheduleState.weekCellsMap[previewWeek].orEmpty(),
                    unarrangedCourses = scheduleState.weekUnarrangedMap[previewWeek].orEmpty(),
                    wallpaperBitmap = displayWallpaper,
                    hasCustomWallpaper = hasDraftWallpaper,
                    materialTier = uiState.materialTier,
                    gridDensity = draftGridDensity,
                    showGridLines = draftShowGridLines,
                    maskDim = draftMaskDim,
                    cardAlpha = draftCardAlpha,
                    courseColors = uiState.courseColors,
                    previewScale = previewScale,
                    topInset = statusBarTopPadding,
                    bottomInset = navigationBarBottomPadding,
                    modifier = Modifier.size(width = fitWidth, height = fitHeight)
                )
            }

            // 底部 2 颗悬浮圆形工具按钮：壁纸 / 外观
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorToolButton(
                    icon = rememberSymbolPainter(MiuixIcons.Symbol.Image),
                    label = stringResource(Res.string.personalization_tool_wallpaper),
                    isActive = activeSheet == EditorSheet.WALLPAPER,
                    onClick = { activeSheet = EditorSheet.WALLPAPER }
                )
                EditorToolButton(
                    icon = rememberSymbolPainter(MiuixIcons.Symbol.Settings),
                    label = stringResource(Res.string.personalization_tool_style),
                    isActive = activeSheet == EditorSheet.STYLE,
                    onClick = { activeSheet = EditorSheet.STYLE }
                )
            }
        }
        }

        // 抽屉 1：壁纸选择与相册导入
        AppBottomSheet(
            show = activeSheet == EditorSheet.WALLPAPER,
            title = stringResource(Res.string.personalization_tool_wallpaper),
            enableWindowDim = false,
            insideMargin = DpSize(16.dp, 0.dp),
            startAction = {
                IconButton(onClick = { activeSheet = null }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                        contentDescription = stringResource(Res.string.common_cancel),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            endAction = {
                IconButton(
                    onClick = {
                        if (customWallpapers.size >= MAX_CUSTOM_WALLPAPERS) {
                            scope.launch { snackbarHostState.showSnackbar(limitToastText) }
                        } else {
                            wallpaperPicker.launchPickImage()
                        }
                    }
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                        contentDescription = stringResource(Res.string.personalization_wallpaper_add),
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            onDismissRequest = { activeSheet = null }
        ) {
            val entries = mutableListOf<WallpaperGridItem>(WallpaperGridItem.None)
            PresetWallpapers.forEach { entries.add(WallpaperGridItem.Preset(it)) }
            customWallpapers.forEach { entries.add(WallpaperGridItem.Custom(it)) }
            val rows = entries.chunked(3)

            val wallpaperScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 368.dp)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fadePx = 16.dp.toPx()
                        val fadeStrength = (wallpaperScrollState.value / fadePx).coerceIn(0f, 1f)
                        if (fadeStrength > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 1f - fadeStrength),
                                        Color.Black
                                    ),
                                    startY = 0f,
                                    endY = fadePx
                                ),
                                topLeft = Offset.Zero,
                                size = Size(size.width, fadePx),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    }
                    .verticalScroll(wallpaperScrollState)
                    .padding(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            when (item) {
                                WallpaperGridItem.None -> DefaultWallpaperTile(
                                    label = stringResource(Res.string.personalization_preset_none),
                                    isSelected = !hasDraftWallpaper,
                                    courseColors = uiState.courseColors,
                                    onClick = {
                                        pendingWallpaperBytes = null
                                        pendingWallpaperPreview = null
                                        shouldClearWallpaper = true
                                        selectedPresetId = null
                                        selectedCustomId = null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                is WallpaperGridItem.Preset -> PresetWallpaperTile(
                                    item = item.preset,
                                    isSelected = selectedPresetId == item.preset.id,
                                    onClick = {
                                        scope.launch {
                                            val bytes = Res.readBytes(item.preset.resourcePath)
                                            pendingWallpaperBytes = bytes
                                            pendingWallpaperPreview = decodeImageBitmap(bytes)
                                            shouldClearWallpaper = false
                                            selectedPresetId = item.preset.id
                                            selectedCustomId = null
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                is WallpaperGridItem.Custom -> CustomWallpaperTile(
                                    entry = item.entry,
                                    isSelected = selectedCustomId == item.entry.id,
                                    onClick = {
                                        scope.launch {
                                            val bytes = viewModel.readCustomWallpaperBytes(item.entry.id)
                                            if (bytes != null) {
                                                pendingWallpaperBytes = bytes
                                                pendingWallpaperPreview = item.entry.bitmap
                                                shouldClearWallpaper = false
                                                selectedPresetId = null
                                                selectedCustomId = item.entry.id
                                            }
                                        }
                                    },
                                    onDelete = {
                                        viewModel.deleteCustomWallpaperFromLibrary(item.entry.id)
                                        if (selectedCustomId == item.entry.id) {
                                            selectedCustomId = null
                                            pendingWallpaperBytes = null
                                            pendingWallpaperPreview = null
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 抽屉 2：外观参数调节
        AppBottomSheet(
            show = activeSheet == EditorSheet.STYLE,
            title = stringResource(Res.string.personalization_tool_style),
            enableWindowDim = false,
            insideMargin = DpSize(16.dp, 0.dp),
            startAction = {
                IconButton(onClick = { activeSheet = null }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                        contentDescription = stringResource(Res.string.common_cancel),
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            onDismissRequest = { activeSheet = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val densityOptions = ScheduleGridDensity.entries
                val densityLabels = listOf(
                    stringResource(Res.string.personalization_grid_density_compact),
                    stringResource(Res.string.personalization_grid_density_standard),
                    stringResource(Res.string.personalization_grid_density_comfortable)
                )
                val selectedDensityIndex = densityOptions.indexOf(draftGridDensity).coerceAtLeast(0)
                AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                    AppDropdownPreference(
                        title = stringResource(Res.string.personalization_grid_density_title),
                        items = densityLabels,
                        selectedIndex = selectedDensityIndex,
                        onSelectedIndexChange = { index ->
                            draftGridDensity = densityOptions.getOrElse(index) { ScheduleGridDensity.STANDARD }
                        }
                    )
                }
                AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = stringResource(Res.string.personalization_grid_lines_title),
                        checked = draftShowGridLines,
                        onCheckedChange = { draftShowGridLines = it }
                    )
                }
                if (hasDraftWallpaper) {
                    AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                        SliderPreference(
                            title = stringResource(
                                Res.string.personalization_wallpaper_mask_dim_title,
                                (draftMaskDim * 100).roundToInt()
                            ),
                            value = draftMaskDim,
                            valueRange = 0f..0.85f,
                            onValueChange = { draftMaskDim = it }
                        )
                    }
                }
                AppGlassCard(modifier = Modifier.fillMaxWidth()) {
                    SliderPreference(
                        title = stringResource(
                            Res.string.personalization_card_alpha_title,
                            (draftCardAlpha * 100).roundToInt()
                        ),
                        value = draftCardAlpha,
                        valueRange = 0.4f..1f,
                        onValueChange = { draftCardAlpha = it }
                    )
                }
            }
        }

        // 图像载入中提示弹窗
        AppDialog(
            show = isDecodingCropImage,
            title = stringResource(Res.string.crop_wallpaper_loading),
            onDismissRequest = {}
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.crop_wallpaper_loading),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
    }

    // 壁纸区域框选全屏弹窗
    val activeCropSource = cropSource
    if (activeCropSource != null) {
        WallpaperCropDialog(
            sourceImage = activeCropSource.preview,
            onConfirm = { region ->
                cropSource = null
                scope.launch {
                    val bytes = wallpaperPicker.cropToJpegBytes(activeCropSource, region)
                    if (bytes != null && bytes.isNotEmpty()) {
                        viewModel.addCustomWallpaperToLibrary(bytes) { added ->
                            pendingWallpaperBytes = bytes
                            pendingWallpaperPreview = added?.bitmap ?: decodeImageBitmap(bytes)
                            shouldClearWallpaper = false
                            selectedPresetId = null
                            selectedCustomId = added?.id
                        }
                    } else {
                        viewModel.notifyWallpaperSetFailed()
                    }
                }
            },
            onDismissRequest = { cropSource = null },
            dialogProperties = wallpaperCropDialogProperties()
        )
    }
}

private sealed interface WallpaperGridItem {
    data object None : WallpaperGridItem
    data class Preset(val preset: PresetWallpaperItem) : WallpaperGridItem
    data class Custom(val entry: CustomWallpaperEntry) : WallpaperGridItem
}

@Composable
private fun CustomWallpaperTile(
    entry: CustomWallpaperEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(Res.string.personalization_wallpaper_custom_item)
    val borderColor = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .squircleClip(14.dp)
                .clickable(onClick = onClick)
                .squircleBorder(
                    width = if (isSelected) 2.dp else 0.dp,
                    color = borderColor,
                    cornerRadius = 14.dp
                )
        ) {
            Image(
                bitmap = entry.bitmap,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun DefaultWallpaperTile(
    label: String,
    isSelected: Boolean,
    courseColors: List<CourseColor>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.outline.copy(alpha = 0.22f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .squircleClip(14.dp)
                .clickable(onClick = onClick)
                .squircleBorder(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = borderColor,
                    cornerRadius = 14.dp
                )
        ) {
            DefaultScheduleThumbnail(
                courseColors = courseColors,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun PresetWallpaperTile(
    item: PresetWallpaperItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(item.labelRes)
    val borderColor = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .squircleClip(14.dp)
                .clickable(onClick = onClick)
                .squircleBorder(
                    width = if (isSelected) 2.dp else 0.dp,
                    color = borderColor,
                    cornerRadius = 14.dp
                )
        ) {
            Image(
                painter = painterResource(item.drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun EditorToolButton(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (isActive) MiuixTheme.colorScheme.primary else EditorToolFillColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
            color = Color.White.copy(alpha = if (isActive) 1f else 0.78f)
        )
    }
}
