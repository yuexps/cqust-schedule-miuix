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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.personalization_glass_effect_summary
import top.msfxp.schedule.shared.resources.personalization_glass_effect_title
import top.msfxp.schedule.shared.resources.personalization_open_editor_summary
import top.msfxp.schedule.shared.resources.personalization_open_editor_title
import top.msfxp.schedule.shared.resources.personalization_section_material
import top.msfxp.schedule.shared.resources.personalization_section_palette
import top.msfxp.schedule.shared.resources.personalization_section_wallpaper
import top.msfxp.schedule.shared.resources.personalization_title
import top.msfxp.schedule.shared.resources.personalization_wallpaper_custom_status
import top.msfxp.schedule.shared.resources.personalization_wallpaper_default_status
import top.msfxp.schedule.ui.settings.PersonalizationViewModel
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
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

// 跨平台个性化设置二级页（全局开关、快捷调色板与全屏外观编辑器入口）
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
                    .overScrollVertical()
                    .scrollEndHaptic()
            ) {
                // 分组一：全局外观与材质开关
                item {
                    SmallTitle(text = stringResource(Res.string.personalization_section_material))
                    Card(modifier = Modifier.fillMaxWidth()) {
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

                // 分组二：课表壁纸与全屏外观编辑器入口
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
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MiuixTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Image),
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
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
                                onClick = onOpenEditor
                            ) {
                                Text(text = stringResource(Res.string.personalization_open_editor_title))
                            }
                        }
                    }
                }

                // 分组三：快捷课程配色（4x4 色块网格）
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
