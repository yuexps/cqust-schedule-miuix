package top.msfxp.schedule.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.msfxp.schedule.data.model.AppMaterialTier
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glassBottomSheetSurface
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.layout.SheetMotion
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 个性化设置中的界面材质档位：玻璃或纯色
val LocalMaterialTier = compositionLocalOf { AppMaterialTier.GLASS }

// 当前页面记录的背景采样源，供顶栏与浮层按需读取
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

// 标记顶栏胶囊内部按钮，避免圆形按钮在胶囊中再次叠加底色
private val LocalInsideTopBarCapsule = compositionLocalOf { false }

// 结合用户设置与当前设备能力解析实际生效的材质档位
@Composable
fun currentMaterialTier(): AppMaterialTier {
    val selected = LocalMaterialTier.current
    val shaderSupported = remember { isRuntimeShaderSupported() }
    return if (selected == AppMaterialTier.GLASS && shaderSupported) {
        AppMaterialTier.GLASS
    } else {
        AppMaterialTier.SOLID
    }
}

// 仅在玻璃材质档位启用背景离屏录制，纯色模式跳过以节省 GPU 开销
@Composable
fun Modifier.appLayerBackdrop(backdrop: LayerBackdrop?): Modifier {
    return if (currentMaterialTier() == AppMaterialTier.GLASS && backdrop != null) {
        this.layerBackdrop(backdrop)
    } else {
        this
    }
}

// 统一紧凑顶栏：返回、标题与操作按钮收进同一枚悬浮半透明胶囊
@Composable
fun AppSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    backdrop: Backdrop? = LocalBackdrop.current,
    defaultWindowInsetsPadding: Boolean = true,
) {
    if (!isMagicOsTheme()) {
        if (currentMaterialTier() == AppMaterialTier.GLASS) {
            if (isContentScrolled != null) {
                GlassTopAppBar(
                    title = title,
                    modifier = modifier,
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                )
            } else {
                GlassTopAppBar(
                    title = title,
                    modifier = modifier,
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                )
            }
        } else {
            SmallTopAppBar(
                title = title,
                modifier = modifier,
                color = color,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            )
        }
        return
    }
    val scrollProgress by animateFloatAsState(
        targetValue = if (isContentScrolled == true) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "magic_top_bar_scroll_progress"
    )
    val scheme = MiuixTheme.colorScheme
    val fillAlpha = (if (isMagicOsDark()) 0.82f else 0.74f) + 0.16f * scrollProgress
    val capsuleFill = Brush.verticalGradient(
        listOf(
            scheme.surfaceContainer.copy(alpha = fillAlpha),
            scheme.surfaceContainer.copy(alpha = fillAlpha - 0.06f)
        )
    )
    val capsuleBorder = scheme.outline.copy(alpha = 0.64f + 0.16f * scrollProgress)
    val capsuleElevation = (3f + 3f * scrollProgress).dp

    CompositionLocalProvider(LocalInsideTopBarCapsule provides true) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .drawBehind {
                    if (scrollProgress > 0.001f) {
                        // 仅在状态栏与胶囊上沿之间渐隐，避免滚动内容干扰状态栏图标
                        val statusBarHeight = (size.height - 56.dp.toPx()).coerceAtLeast(0f)
                        val scrimHeight = (statusBarHeight + 22.dp.toPx()).coerceAtMost(size.height)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to scheme.background.copy(alpha = 0.98f * scrollProgress),
                                0.72f to scheme.background.copy(alpha = 0.90f * scrollProgress),
                                1f to Color.Transparent,
                                startY = 0f,
                                endY = scrimHeight
                            ),
                            size = Size(size.width, scrimHeight)
                        )
                    }
                }
                .then(
                    if (defaultWindowInsetsPadding) {
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    } else {
                        Modifier
                    }
                )
                .height(56.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(capsuleElevation, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(brush = capsuleFill, shape = CircleShape)
                    .border(0.75.dp, capsuleBorder, CircleShape)
                    .padding(start = 2.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp),
                    contentAlignment = Alignment.Center
                ) {
                    navigationIcon()
                }
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 2.dp, end = 8.dp),
                    style = MiuixTheme.textStyles.title3.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    content = actions
                )
            }
        }
    }
}

// 统一图标按钮：顶栏胶囊内保持无底色，其他位置使用半透明圆形底
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop? = LocalBackdrop.current,
    content: @Composable () -> Unit,
) {
    if (!isMagicOsTheme()) {
        if (currentMaterialTier() == AppMaterialTier.GLASS && enabled) {
            GlassIconButton(
                onClick = onClick,
                modifier = modifier,
                backdrop = backdrop,
                content = content,
            )
        } else {
            IconButton(
                onClick = onClick,
                enabled = enabled,
                modifier = modifier,
                content = content,
            )
        }
        return
    }
    val shape = CircleShape
    val isInsideTopBarCapsule = LocalInsideTopBarCapsule.current
    val fill = MiuixTheme.colorScheme.surfaceContainer.copy(
        alpha = if (isMagicOsDark()) 0.82f else 0.86f
    )
    Box(
        modifier = modifier
            .size(42.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .then(
                if (isInsideTopBarCapsule) {
                    Modifier
                } else {
                    Modifier
                        .background(fill)
                        .border(1.dp, MiuixTheme.colorScheme.outline.copy(alpha = 0.58f), shape)
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

// 统一对话框：保留 OverlayDialog 宿主并按档位切换玻璃表面与动效
@Composable
fun AppDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    onDismissFinished: (() -> Unit)? = null,
    outsideMargin: DpSize = DpSize(12.dp, 12.dp),
    insideMargin: DpSize = DpSize(24.dp, 24.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    content: @Composable () -> Unit,
) {
    val useGlass = currentMaterialTier() == AppMaterialTier.GLASS
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        dimColor = if (useGlass) GlassDialogDefaults.ScrimColor else MiuixTheme.colorScheme.windowDimming,
        motion = if (useGlass) DialogMotion.Glass else DialogMotion.Default,
        surface = if (useGlass) glassDialogSurface(backdrop = backdrop) else null,
        content = content,
    )
}

// 统一底部抽屉：保留 OverlayBottomSheet 宿主并按档位切换玻璃表面与动效
@Composable
fun AppBottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    allowDismiss: Boolean = true,
    enableWindowDim: Boolean = true,
    enableNestedScroll: Boolean = true,
    renderInRootScaffold: Boolean = true,
    insideMargin: DpSize = DpSize(16.dp, 0.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    content: @Composable () -> Unit,
) {
    val useGlass = currentMaterialTier() == AppMaterialTier.GLASS
    OverlayBottomSheet(
        show = show,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        allowDismiss = allowDismiss,
        enableWindowDim = enableWindowDim,
        enableNestedScroll = enableNestedScroll,
        renderInRootScaffold = renderInRootScaffold,
        insideMargin = insideMargin,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        motion = if (useGlass) SheetMotion.Glass else SheetMotion.Default,
        surface = if (useGlass) glassBottomSheetSurface(backdrop = backdrop) else null,
        content = content,
    )
}

// 玻璃抽屉/弹窗内部卡片：玻璃档位使用 GlassCard 半透明填充，纯色档位使用普通 Card
@Composable
fun AppGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (currentMaterialTier() == AppMaterialTier.GLASS) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            content = content,
        )
    }
}

// 玻璃抽屉/弹窗内部容器背景色：玻璃档位返回 GlassCard 半透明填充色
@Composable
fun appGlassCardColor(fallback: Color = MiuixTheme.colorScheme.surfaceContainer): Color {
    return if (currentMaterialTier() == AppMaterialTier.GLASS) {
        GlassCardDefaults.color()
    } else {
        fallback
    }
}

// 统一弹窗操作按钮：胶囊圆角与主次分明的语义色
@Composable
fun AppDialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
    content: @Composable RowScope.() -> Unit,
) {
    if (!isMagicOsTheme()) {
        if (currentMaterialTier() == AppMaterialTier.GLASS) {
            GlassDialogButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                role = role,
                content = content,
            )
        } else {
            val classicColors = when (role) {
                GlassDialogButtonRole.Primary -> ButtonDefaults.buttonColorsPrimary()
                GlassDialogButtonRole.Destructive, GlassDialogButtonRole.Normal -> ButtonDefaults.buttonColors()
            }
            Button(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                colors = classicColors,
                content = content,
            )
        }
        return
    }
    val colors = when (role) {
        GlassDialogButtonRole.Primary -> ButtonDefaults.buttonColorsPrimary()
        GlassDialogButtonRole.Destructive -> ButtonDefaults.buttonColors(
            color = MiuixTheme.colorScheme.error,
            disabledColor = MiuixTheme.colorScheme.disabledSecondaryVariant,
            contentColor = MiuixTheme.colorScheme.onError,
            disabledContentColor = MiuixTheme.colorScheme.disabledOnSecondaryVariant
        )
        GlassDialogButtonRole.Normal -> ButtonDefaults.buttonColors()
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        cornerRadius = MagicOsTokens.PillCorner,
        minHeight = 46.dp,
        content = content
    )
}

// 统一弹窗输入框：玻璃档位使用 GlassTextField，纯色档位回退普通 TextField
@Composable
fun AppGlassTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    outputTransformation: OutputTransformation? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    if (currentMaterialTier() == AppMaterialTier.GLASS) {
        GlassTextField(
            state = state,
            label = label,
            modifier = modifier,
            lineLimits = lineLimits,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            outputTransformation = outputTransformation,
            trailingIcon = trailingIcon,
        )
    } else {
        TextField(
            state = state,
            label = label,
            modifier = modifier,
            lineLimits = lineLimits,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            outputTransformation = outputTransformation,
            trailingIcon = trailingIcon,
        )
    }
}

// 统一下拉偏好设置项：玻璃档位使用 GlassDropdownPreference，纯色档位回退 OverlayDropdownPreference
@Composable
fun AppDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    backdrop: Backdrop? = LocalBackdrop.current,
) {
    if (currentMaterialTier() == AppMaterialTier.GLASS) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
            backdrop = backdrop,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
        )
    }
}

// 统一底部提示宿主：补充底部安全留白，避免无底栏页面提示贴近手势条
@Composable
fun AppSnackbarHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        state = state,
        modifier = modifier.padding(bottom = 16.dp),
    )
}
