package top.msfxp.schedule.ui.settings.subscreens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import top.yukonga.miuix.kmp.squircle.squircleBorder
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.AppMaterialTier
import top.msfxp.schedule.data.model.AppThemeStyle
import top.msfxp.schedule.data.model.DefaultCourseColors
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.personalization_glass_effect_summary
import top.msfxp.schedule.shared.resources.personalization_glass_effect_title
import top.msfxp.schedule.shared.resources.personalization_open_editor_summary
import top.msfxp.schedule.shared.resources.personalization_open_editor_title
import top.msfxp.schedule.shared.resources.personalization_section_material
import top.msfxp.schedule.shared.resources.personalization_section_palette
import top.msfxp.schedule.shared.resources.personalization_section_theme
import top.msfxp.schedule.shared.resources.personalization_section_wallpaper
import top.msfxp.schedule.shared.resources.personalization_title
import top.msfxp.schedule.shared.resources.personalization_wallpaper_custom_status
import top.msfxp.schedule.shared.resources.personalization_wallpaper_default_status
import top.msfxp.schedule.shared.resources.theme_style_hyper_summary
import top.msfxp.schedule.shared.resources.theme_style_hyper_title
import top.msfxp.schedule.shared.resources.theme_style_in_use
import top.msfxp.schedule.shared.resources.theme_style_magic_summary
import top.msfxp.schedule.shared.resources.theme_style_magic_title
import top.msfxp.schedule.ui.settings.PersonalizationViewModel
import top.msfxp.schedule.ui.theme.appThemeDimens
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.MagicOsSectionTitle
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.msfxp.schedule.ui.theme.magicOsCardSurface
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

// 个性化设置二级页
@Composable
fun PersonalizationScreen(
    onOpenEditor: () -> Unit,
    onBack: () -> Unit,
    viewModel: PersonalizationViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val wallpaperBitmap by viewModel.wallpaperBitmapFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            val text = getString(msg.res)
            scope.launch { snackbarHostState.showSnackbar(text) }
            viewModel.clearMessage()
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()
    val isContentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
            topBar = {
                AppSmallTopAppBar(
                    title = stringResource(Res.string.personalization_title),
                    isContentScrolled = isContentScrolled,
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
                overscrollEffect = null,
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .appLayerBackdrop(backdrop)
                    .magicOsBackground()
                    .overScrollVertical()
                    .scrollEndHaptic()
            ) {
                // 分组一：主题风格切换
                item {
                    MagicOsSectionTitle(text = stringResource(Res.string.personalization_section_theme))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .magicOsCardSurface(),
                        cornerRadius = appThemeDimens().cardCorner
                    ) {
                        ThemeStyleSelector(
                            selectedStyle = uiState.themeStyle,
                            onStyleSelected = viewModel::updateThemeStyle,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 分组二：全局外观与材质开关
                item {
                    MagicOsSectionTitle(text = stringResource(Res.string.personalization_section_material))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .magicOsCardSurface(),
                        cornerRadius = appThemeDimens().cardCorner
                    ) {
                        SwitchPreference(
                            title = stringResource(Res.string.personalization_glass_effect_title),
                            summary = stringResource(Res.string.personalization_glass_effect_summary),
                            checked = uiState.materialTier == AppMaterialTier.GLASS,
                            onCheckedChange = { enabled ->
                                viewModel.updateMaterialTier(
                                    if (enabled) AppMaterialTier.GLASS else AppMaterialTier.SOLID
                                )
                            }
                        )
                    }
                }

                // 分组三：课表壁纸与全屏外观编辑器入口
                item {
                    MagicOsSectionTitle(text = stringResource(Res.string.personalization_section_wallpaper))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .magicOsCardSurface(),
                        cornerRadius = appThemeDimens().cardCorner
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val currentWallpaper = wallpaperBitmap
                                if (currentWallpaper != null && uiState.hasCustomWallpaper) {
                                    Image(
                                        bitmap = currentWallpaper,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .squircleClip(16.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    DefaultScheduleThumbnail(
                                        courseColors = uiState.courseColors,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .squircleClip(16.dp)
                                            .squircleBorder(
                                                width = 1.dp,
                                                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.16f),
                                                cornerRadius = appThemeDimens().cardCorner
                                            )
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    Text(
                                        text = stringResource(Res.string.personalization_open_editor_summary),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    )
                                }
                            }

                            Button(
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = appThemeDimens().cardCorner,
                                minHeight = 50.dp,
                                onClick = onOpenEditor
                            ) {
                                Text(text = stringResource(Res.string.personalization_open_editor_title))
                            }
                        }
                    }
                }

                // 分组四：快捷课程配色网格
                item {
                    MagicOsSectionTitle(text = stringResource(Res.string.personalization_section_palette))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .magicOsCardSurface(),
                        cornerRadius = appThemeDimens().cardCorner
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
                                                .height(48.dp)
                                                .squircleClip(14.dp)
                                                .background(itemColor)
                                                .squircleBorder(
                                                    width = 1.dp,
                                                    color = Color.White.copy(alpha = 0.35f),
                                                    cornerRadius = 14.dp
                                                )
                                                .clickable { editingSlotIndex = idx },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MiuixTheme.textStyles.footnote2.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemColor.luminance() > 0.38f) Color(0xFF10203A) else Color.White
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

            // 颜色修改弹窗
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
        }
    }
}

// 两种主题风格的选择卡片，点击后立即全局生效
@Composable
private fun ThemeStyleSelector(
    selectedStyle: AppThemeStyle,
    onStyleSelected: (AppThemeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppThemeStyle.entries.forEach { style ->
            val selected = style == selectedStyle
            val optionShape = RoundedCornerShape(18.dp)
            val title = when (style) {
                AppThemeStyle.MAGIC_OS -> stringResource(Res.string.theme_style_magic_title)
                AppThemeStyle.HYPER_OS -> stringResource(Res.string.theme_style_hyper_title)
            }
            val summary = when (style) {
                AppThemeStyle.MAGIC_OS -> stringResource(Res.string.theme_style_magic_summary)
                AppThemeStyle.HYPER_OS -> stringResource(Res.string.theme_style_hyper_summary)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(optionShape)
                    .background(
                        if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MiuixTheme.colorScheme.primary
                        else MiuixTheme.colorScheme.outline.copy(alpha = 0.65f),
                        shape = optionShape
                    )
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onStyleSelected(style) }
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ThemeStylePreview(style = style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MiuixTheme.colorScheme.primary)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.theme_style_in_use),
                                style = MiuixTheme.textStyles.footnote2.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MiuixTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

// 主题选项内的微型界面示意
@Composable
private fun ThemeStylePreview(
    style: AppThemeStyle,
    modifier: Modifier = Modifier
) {
    val previewShape = RoundedCornerShape(14.dp)
    val backgroundModifier = when (style) {
        AppThemeStyle.MAGIC_OS -> Modifier.background(
            brush = Brush.linearGradient(
                listOf(Color(0xFFE7F0FF), Color(0xFFF2EDFF), Color(0xFFFFF0F8))
            ),
            shape = previewShape
        )
        AppThemeStyle.HYPER_OS -> Modifier.background(Color(0xFFF7F7F7), previewShape)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(previewShape)
            .then(backgroundModifier)
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (style == AppThemeStyle.MAGIC_OS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.88f))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C65F5))
                )
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(Color(0xFFCBD8F6), RoundedCornerShape(2.dp))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(13.dp)
                        .background(Color(0x73FFA0B5), RoundedCornerShape(5.dp))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(13.dp)
                        .background(Color(0x738FB4FF), RoundedCornerShape(5.dp))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(13.dp)
                        .background(Color(0x73B6A2FF), RoundedCornerShape(5.dp))
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3482FF))
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .background(Color(0xFFE4E4E4), RoundedCornerShape(1.dp))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(13.dp)
                        .background(Color.White, RoundedCornerShape(5.dp))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(13.dp)
                        .background(Color(0x1A3482FF), RoundedCornerShape(5.dp))
                )
            }
        }
    }
}
