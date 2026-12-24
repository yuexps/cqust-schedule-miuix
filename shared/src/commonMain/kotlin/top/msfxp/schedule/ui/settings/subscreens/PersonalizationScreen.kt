package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.platform.PlatformCropSource
import top.msfxp.schedule.platform.rememberPlatformWallpaperPicker
import top.msfxp.schedule.platform.wallpaperCropDialogProperties
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.crop_wallpaper_loading
import top.msfxp.schedule.shared.resources.personalization_card_alpha_title
import top.msfxp.schedule.shared.resources.personalization_material_frosted
import top.msfxp.schedule.shared.resources.personalization_material_frosted_summary
import top.msfxp.schedule.shared.resources.personalization_material_soft_glass
import top.msfxp.schedule.shared.resources.personalization_material_soft_glass_summary
import top.msfxp.schedule.shared.resources.personalization_material_solid
import top.msfxp.schedule.shared.resources.personalization_material_solid_summary
import top.msfxp.schedule.shared.resources.personalization_material_tier_title
import top.msfxp.schedule.shared.resources.personalization_section_material
import top.msfxp.schedule.shared.resources.personalization_section_palette
import top.msfxp.schedule.shared.resources.personalization_section_wallpaper
import top.msfxp.schedule.shared.resources.personalization_title
import top.msfxp.schedule.shared.resources.personalization_wallpaper_change
import top.msfxp.schedule.shared.resources.personalization_wallpaper_clear
import top.msfxp.schedule.shared.resources.personalization_wallpaper_custom_status
import top.msfxp.schedule.shared.resources.personalization_wallpaper_default_status
import top.msfxp.schedule.shared.resources.personalization_wallpaper_mask_dim_title
import top.msfxp.schedule.shared.resources.personalization_wallpaper_select
import top.msfxp.schedule.ui.settings.PersonalizationViewModel
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.LocalBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.msfxp.schedule.ui.theme.AppDialog
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

// 跨平台通用个性化设置界面（课表壁纸与 16 色课程调色板）
@Composable
fun PersonalizationScreen(
    onBack: () -> Unit,
    viewModel: PersonalizationViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val wallpaperBitmap by viewModel.wallpaperBitmapFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var cropSource by remember { mutableStateOf<PlatformCropSource?>(null) }
    var isDecodingCropImage by remember { mutableStateOf(false) }

    var localMaskDim by remember { mutableFloatStateOf(uiState.wallpaperMaskDim) }
    var localCardAlpha by remember { mutableFloatStateOf(uiState.courseCardAlpha) }

    LaunchedEffect(uiState.hasCustomWallpaper) {
        localMaskDim = uiState.wallpaperMaskDim
        localCardAlpha = uiState.courseCardAlpha
    }

    val wallpaperPicker = rememberPlatformWallpaperPicker(
        onDecodingStateChange = { isDecodingCropImage = it },
        onImageReady = { cropSource = it },
        onError = { viewModel.notifyWallpaperSetFailed() }
    )

    // 监听操作反馈提示
    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            val text = getString(msg.res)
            scope.launch {
                snackbarHostState.showSnackbar(text)
            }
            viewModel.clearMessage()
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            AppSmallTopAppBar(
                title = stringResource(Res.string.personalization_title),
                isContentScrolled = listState.canScrollBackward,
                backdrop = backdrop,
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                            contentDescription = stringResource(Res.string.common_back),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(surfaceColor)
        ) {
            // 分组零：外观与材质
            item {
                SmallTitle(text = stringResource(Res.string.personalization_section_material))
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val tierItems = listOf(
                        stringResource(Res.string.personalization_material_soft_glass),
                        stringResource(Res.string.personalization_material_frosted),
                        stringResource(Res.string.personalization_material_solid)
                    )
                    val tierSummary = when (uiState.materialTier) {
                        AppMaterialTier.SOFT_GLASS -> stringResource(Res.string.personalization_material_soft_glass_summary)
                        AppMaterialTier.FROSTED -> stringResource(Res.string.personalization_material_frosted_summary)
                        AppMaterialTier.SOLID -> stringResource(Res.string.personalization_material_solid_summary)
                    }
                    OverlayDropdownPreference(
                        title = stringResource(Res.string.personalization_material_tier_title),
                        summary = tierSummary,
                        items = tierItems,
                        selectedIndex = uiState.materialTier.ordinal,
                        onSelectedIndexChange = { index ->
                            AppMaterialTier.entries.getOrNull(index)?.let { viewModel.updateMaterialTier(it) }
                        }
                    )
                }
            }

            // 分组一：课表壁纸设置
            item {
                SmallTitle(text = stringResource(Res.string.personalization_section_wallpaper))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleClip(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 壁纸预览与状态行
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            val currentWallpaper = wallpaperBitmap
                            if (currentWallpaper != null) {
                                Image(
                                    bitmap = currentWallpaper,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MiuixTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Image),
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (uiState.hasCustomWallpaper) {
                                        stringResource(Res.string.personalization_wallpaper_custom_status)
                                    } else {
                                        stringResource(Res.string.personalization_wallpaper_default_status)
                                    },
                                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                                    color = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // 操作按钮组
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.weight(1f),
                                onClick = { wallpaperPicker.launchPickImage() }
                            ) {
                                Text(
                                    text = if (uiState.hasCustomWallpaper) {
                                        stringResource(Res.string.personalization_wallpaper_change)
                                    } else {
                                        stringResource(Res.string.personalization_wallpaper_select)
                                    }
                                )
                            }

                            if (uiState.hasCustomWallpaper) {
                                TextButton(
                                    text = stringResource(Res.string.personalization_wallpaper_clear),
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.clearWallpaper() }
                                )
                            }
                        }

                        // 壁纸微调滑块组
                        if (uiState.hasCustomWallpaper) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SliderPreference(
                                    title = stringResource(
                                        Res.string.personalization_wallpaper_mask_dim_title,
                                        (localMaskDim * 100).roundToInt()
                                    ),
                                    value = localMaskDim,
                                    valueRange = 0f..0.85f,
                                    onValueChange = {
                                        localMaskDim = it
                                        viewModel.updateWallpaperMaskDim(it)
                                    }
                                )

                                SliderPreference(
                                    title = stringResource(
                                        Res.string.personalization_card_alpha_title,
                                        (localCardAlpha * 100).roundToInt()
                                    ),
                                    value = localCardAlpha,
                                    valueRange = 0.4f..1f,
                                    onValueChange = {
                                        localCardAlpha = it
                                        viewModel.updateCourseCardAlpha(it)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 分组二：课程配色（4x4 色块网格）
            item {
                SmallTitle(text = stringResource(Res.string.personalization_section_palette))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val colors = uiState.courseColors
                        for (row in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (col in 0 until 4) {
                                    val idx = row * 4 + col
                                    val itemColor = colors.getOrNull(idx)?.light ?: Color.Gray

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(itemColor)
                                            .border(
                                                width = 1.dp,
                                                color = Color.White.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { editingSlotIndex = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MiuixTheme.textStyles.footnote2.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 颜色修改抽屉（依托当前 Scaffold 宿主）
        val activeSlot = editingSlotIndex ?: 0
        ColorPickerDialog(
            show = editingSlotIndex != null,
            slotIndex = activeSlot,
            initialColor = uiState.courseColors.getOrNull(activeSlot)?.light ?: DefaultCourseColors[0].light,
            defaultColor = DefaultCourseColors.getOrElse(activeSlot) { DefaultCourseColors[0] },
            onDismissRequest = { editingSlotIndex = null },
            onConfirm = { chosenColor ->
                editingSlotIndex?.let { slot ->
                    viewModel.updateSlotColor(slot, chosenColor)
                }
            }
        )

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

    // 壁纸区域框选全屏弹窗
    val activeCropSource = cropSource
    if (activeCropSource != null) {
        WallpaperCropDialog(
            sourceImage = activeCropSource.preview,
            onConfirm = { region ->
                cropSource = null
                scope.launch {
                    val bytes = wallpaperPicker.cropToJpegBytes(activeCropSource, region)
                    viewModel.saveCroppedWallpaper(bytes)
                }
            },
            onDismissRequest = { cropSource = null },
            dialogProperties = wallpaperCropDialogProperties()
        )
    }
    }
}
