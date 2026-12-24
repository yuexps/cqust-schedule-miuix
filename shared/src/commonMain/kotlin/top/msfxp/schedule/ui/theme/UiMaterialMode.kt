package top.msfxp.schedule.ui.theme

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.msfxp.schedule.data.model.AppMaterialTier
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassBottomSheetSurface
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.layout.SheetMotion
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 用户在个性化设置中选择的界面材质档位
val LocalMaterialTier = compositionLocalOf { AppMaterialTier.SOFT_GLASS }

// 当前页面记录的背景采样源，供顶栏与浮层按需读取
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

// 结合用户设置与当前设备能力解析实际生效的材质档位
@Composable
fun currentMaterialTier(): AppMaterialTier {
    val selected = LocalMaterialTier.current
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurSupported = remember { isRenderEffectSupported() }
    return when (selected) {
        AppMaterialTier.SOFT_GLASS -> when {
            shaderSupported -> AppMaterialTier.SOFT_GLASS
            blurSupported -> AppMaterialTier.FROSTED
            else -> AppMaterialTier.SOLID
        }
        AppMaterialTier.FROSTED -> if (blurSupported) AppMaterialTier.FROSTED else AppMaterialTier.SOLID
        AppMaterialTier.SOLID -> AppMaterialTier.SOLID
    }
}

// 统一大标题顶栏：按材质档位切换柔光玻璃、清透磨砂与纯色样式
@Composable
fun AppTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    largeTitle: String = title,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    backdrop: Backdrop? = LocalBackdrop.current,
    defaultWindowInsetsPadding: Boolean = true,
) {
    val tier = currentMaterialTier()
    if (tier != AppMaterialTier.SOLID) {
        val isFrosted = tier == AppMaterialTier.FROSTED
        val stroke = if (isFrosted) null else GlassTopAppBarDefaults.buttonStroke()
        val shadow = if (isFrosted) null else GlassShadows.Regular
        val resolvedBackdrop = backdrop
        if (isContentScrolled != null) {
            GlassTopAppBar(
                title = title,
                largeTitle = largeTitle,
                modifier = modifier,
                expandable = true,
                backdrop = resolvedBackdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = isContentScrolled,
                stroke = stroke,
                buttonShadow = shadow,
                navigationIcon = navigationIcon,
                actions = actions,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            )
        } else {
            GlassTopAppBar(
                title = title,
                largeTitle = largeTitle,
                modifier = modifier,
                expandable = true,
                backdrop = resolvedBackdrop,
                scrollBehavior = scrollBehavior,
                stroke = stroke,
                buttonShadow = shadow,
                navigationIcon = navigationIcon,
                actions = actions,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            )
        }
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            color = color,
            largeTitle = largeTitle,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        )
    }
}

// 统一紧凑顶栏：按材质档位切换柔光玻璃、清透磨砂与纯色样式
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
    val tier = currentMaterialTier()
    if (tier != AppMaterialTier.SOLID) {
        val isFrosted = tier == AppMaterialTier.FROSTED
        val stroke = if (isFrosted) null else GlassTopAppBarDefaults.buttonStroke()
        val shadow = if (isFrosted) null else GlassShadows.Regular
        if (isContentScrolled != null) {
            GlassTopAppBar(
                title = title,
                modifier = modifier,
                expandable = false,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = isContentScrolled,
                stroke = stroke,
                buttonShadow = shadow,
                navigationIcon = navigationIcon,
                actions = actions,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            )
        } else {
            GlassTopAppBar(
                title = title,
                modifier = modifier,
                expandable = false,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                stroke = stroke,
                buttonShadow = shadow,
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
}

// 统一顶栏与抽屉图标按钮：柔光/磨砂模式下自动渲染 GlassIconButton
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop? = LocalBackdrop.current,
    content: @Composable () -> Unit,
) {
    val tier = currentMaterialTier()
    if (tier != AppMaterialTier.SOLID) {
        GlassIconButton(
            onClick = { if (enabled) onClick() },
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
    val tier = currentMaterialTier()
    val useGlassSurface = tier != AppMaterialTier.SOLID
    val useGlassMotion = tier == AppMaterialTier.SOFT_GLASS
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        dimColor = if (useGlassSurface) GlassDialogDefaults.ScrimColor else MiuixTheme.colorScheme.windowDimming,
        motion = if (useGlassMotion) DialogMotion.Glass else DialogMotion.Default,
        surface = if (useGlassSurface) {
            if (useGlassMotion) glassDialogSurface(backdrop = backdrop)
            else glassDialogSurface(backdrop = backdrop, stroke = null)
        } else null,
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
    enableNestedScroll: Boolean = true,
    insideMargin: DpSize = DpSize(16.dp, 0.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    content: @Composable () -> Unit,
) {
    val tier = currentMaterialTier()
    val useGlassSurface = tier != AppMaterialTier.SOLID
    val useGlassMotion = tier == AppMaterialTier.SOFT_GLASS
    OverlayBottomSheet(
        show = show,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        allowDismiss = allowDismiss,
        enableNestedScroll = enableNestedScroll,
        insideMargin = insideMargin,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        motion = if (useGlassMotion) SheetMotion.Glass else SheetMotion.Default,
        surface = if (useGlassSurface) {
            if (useGlassMotion) glassBottomSheetSurface(backdrop = backdrop)
            else glassBottomSheetSurface(backdrop = backdrop, stroke = null)
        } else null,
        content = content,
    )
}

// 玻璃抽屉/弹窗内部卡片：柔光与磨砂档位使用 GlassCard 半透明填充，纯色档位使用普通 Card
@Composable
fun AppGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (currentMaterialTier() != AppMaterialTier.SOLID) {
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

// 玻璃抽屉/弹窗内部容器背景色：非纯色档位返回 GlassCard 半透明填充色
@Composable
fun appGlassCardColor(fallback: Color = MiuixTheme.colorScheme.surfaceContainer): Color {
    return if (currentMaterialTier() != AppMaterialTier.SOLID) {
        GlassCardDefaults.color()
    } else {
        fallback
    }
}

// 统一弹窗操作按钮：柔光与磨砂档位使用 GlassDialogButton，纯色档位回退普通 Button
@Composable
fun AppDialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
    content: @Composable RowScope.() -> Unit,
) {
    if (currentMaterialTier() != AppMaterialTier.SOLID) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = role,
            content = content,
        )
    } else {
        val colors = when (role) {
            GlassDialogButtonRole.Primary -> ButtonDefaults.buttonColorsPrimary()
            GlassDialogButtonRole.Destructive -> ButtonDefaults.buttonColors()
            GlassDialogButtonRole.Normal -> ButtonDefaults.buttonColors()
        }
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            content = content,
        )
    }
}

// 统一弹窗输入框：柔光与磨砂档位使用 GlassTextField，纯色档位回退普通 TextField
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
    if (currentMaterialTier() != AppMaterialTier.SOLID) {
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
