package top.msfxp.schedule.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.platform.decodeImageBitmap
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.ic_graduation_cap
import top.msfxp.schedule.shared.resources.login_button_text
import top.msfxp.schedule.shared.resources.login_captcha_cancel
import top.msfxp.schedule.shared.resources.login_captcha_confirm
import top.msfxp.schedule.shared.resources.login_captcha_desc
import top.msfxp.schedule.shared.resources.login_captcha_image_desc
import top.msfxp.schedule.shared.resources.login_captcha_input_label
import top.msfxp.schedule.shared.resources.login_captcha_refresh_hint
import top.msfxp.schedule.shared.resources.login_captcha_title
import top.msfxp.schedule.shared.resources.login_disclaimer
import top.msfxp.schedule.shared.resources.login_header_school_name
import top.msfxp.schedule.shared.resources.login_header_sync_desc
import top.msfxp.schedule.shared.resources.login_hide_password
import top.msfxp.schedule.shared.resources.login_password_label
import top.msfxp.schedule.shared.resources.login_progress_default
import top.msfxp.schedule.shared.resources.login_show_password
import top.msfxp.schedule.shared.resources.login_student_id_label
import top.msfxp.schedule.shared.resources.login_title
import top.msfxp.schedule.ui.theme.AppDialog
import top.msfxp.schedule.ui.theme.AppDialogButton
import top.msfxp.schedule.ui.theme.AppGlassTextField
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.msfxp.schedule.ui.theme.magicOsHeroBrush
import top.msfxp.schedule.ui.theme.isMagicOsTheme
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.squircle.squircleClip

// 教务登录界面
@Composable
fun CqustLoginScreen(
    onLoginSuccess: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: CqustLoginViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    val studentIdState = rememberTextFieldState(uiState.studentId)
    val passwordState = rememberTextFieldState(uiState.passwordRaw)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isMagicTheme = isMagicOsTheme()

    LaunchedEffect(studentIdState) {
        snapshotFlow { studentIdState.text.toString() }.collect { text ->
            if (text != uiState.studentId) viewModel.onStudentIdChanged(text)
        }
    }
    LaunchedEffect(uiState.studentId) {
        if (uiState.studentId != studentIdState.text.toString()) {
            studentIdState.setTextAndPlaceCursorAtEnd(uiState.studentId)
        }
    }
    LaunchedEffect(passwordState) {
        snapshotFlow { passwordState.text.toString() }.collect { text ->
            if (text != uiState.passwordRaw) viewModel.onPasswordChanged(text)
        }
    }
    LaunchedEffect(uiState.passwordRaw) {
        if (uiState.passwordRaw != passwordState.text.toString()) {
            passwordState.setTextAndPlaceCursorAtEnd(uiState.passwordRaw)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            if (msg.isNotBlank()) {
                scope.launch {
                    snackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val scrollState = rememberScrollState()

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Scaffold(
        snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
        topBar = {
            AppSmallTopAppBar(
                title = stringResource(Res.string.login_title),
                isContentScrolled = scrollState.canScrollBackward,
                backdrop = backdrop,
                navigationIcon = {
                    if (onBack != null) {
                        AppIconButton(onClick = onBack) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                                contentDescription = stringResource(Res.string.common_back),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .appLayerBackdrop(backdrop)
                .magicOsBackground()
        ) {
            val contentMinHeight = (maxHeight - innerPadding.calculateTopPadding() - innerPadding.calculateBottomPadding())
                .coerceAtLeast(0.dp)
            val topSpacing = (contentMinHeight * 0.035f).coerceIn(10.dp, 28.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .imePadding()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp)
                    .heightIn(min = contentMinHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 登录表单内容
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(topSpacing))

                    // 学士帽标志图标容器
                    Box(
                        modifier = if (isMagicTheme) {
                            Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(magicOsHeroBrush())
                        } else {
                            Modifier
                                .size(76.dp)
                                .squircleClip(24.dp)
                                .background(
                                    MiuixTheme.colorScheme.primary.copy(
                                        alpha = if (isSystemInDarkTheme()) 0.20f else 0.12f
                                    )
                                )
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_graduation_cap),
                            contentDescription = null,
                            tint = if (isMagicTheme) Color.White else MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(if (isMagicTheme) 40.dp else 38.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // 学校大标题
                    Text(
                        text = stringResource(Res.string.login_header_school_name),
                        style = MiuixTheme.textStyles.title1.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isMagicTheme) 28.sp else 26.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // 业务副标题
                    Text(
                        text = stringResource(Res.string.login_header_sync_desc),
                        style = MiuixTheme.textStyles.body2.copy(
                            fontSize = 15.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(if (isMagicTheme) 26.dp else 32.dp))

                    // 半透明浮层表单，呼应 MagicOS 卡片式登录面板
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isMagicTheme) {
                                    Modifier
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f))
                                        .border(
                                            1.dp,
                                            MiuixTheme.colorScheme.outline.copy(alpha = 0.62f),
                                            RoundedCornerShape(28.dp)
                                        )
                                        .padding(18.dp)
                                } else {
                                    Modifier
                                }
                            ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                    // 学号输入框
                    TextField(
                        state = studentIdState,
                        label = stringResource(Res.string.login_student_id_label),
                        modifier = Modifier.fillMaxWidth(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        )
                    )

                    // 密码输入框
                    val maskOutputTransformation = remember {
                        OutputTransformation {
                            replace(0, length, "•".repeat(length))
                        }
                    }
                    TextField(
                        state = passwordState,
                        label = stringResource(Res.string.login_password_label),
                        modifier = Modifier.fillMaxWidth(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = if (passwordVisible) null else maskOutputTransformation,
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.padding(end = 2.dp)
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(if (passwordVisible) MiuixIcons.Symbol.Show else MiuixIcons.Symbol.Hide),
                                    contentDescription = stringResource(
                                        if (passwordVisible) Res.string.login_hide_password else Res.string.login_show_password
                                    ),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = {
                            focusManager.clearFocus()
                            if (uiState.studentId.isNotBlank() && uiState.passwordRaw.isNotBlank() && !uiState.isLoading) {
                                viewModel.performLogin(onLoginSuccess)
                            }
                        }
                    )

                    // 登录同步按钮
                    Button(
                        enabled = !uiState.isLoading && uiState.studentId.isNotBlank() && uiState.passwordRaw.isNotBlank(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.performLogin(onLoginSuccess)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = if (isMagicTheme) 24.dp else 16.dp,
                        minHeight = if (isMagicTheme) 52.dp else 48.dp,
                        insideMargin = if (isMagicTheme) {
                            PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        } else {
                            ButtonDefaults.InsideMargin
                        }
                    ) {
                        if (uiState.isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InfiniteProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MiuixTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = uiState.progressMessage.ifBlank { stringResource(Res.string.login_progress_default) },
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(Res.string.login_button_text),
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    }
                }

                // 底部免责声明
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 24.dp, top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(Res.string.login_disclaimer),
                        style = MiuixTheme.textStyles.footnote2.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        CaptchaDialog(
            uiState = uiState,
            onInputChange = viewModel::onCaptchaInputChanged,
            onRefresh = viewModel::refreshCaptcha,
            onDismiss = viewModel::dismissCaptchaDialog,
            onConfirm = {
                focusManager.clearFocus()
                viewModel.submitCaptcha(onLoginSuccess)
            }
        )
    }
    }
}

// 图形验证码输入对话框
@Composable
private fun CaptchaDialog(
    uiState: LoginUiState,
    onInputChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val challenge = uiState.captchaChallenge
    val captchaBitmap = remember(challenge?.imageBytes) {
        challenge?.imageBytes?.let(::decodeImageBitmap)
    }
    // 弹窗内同步维护输入文本，避免异步 StateFlow 重组把光标重置到开头
    val captchaState = rememberTextFieldState(uiState.captchaInput)
    LaunchedEffect(challenge) {
        if (uiState.captchaInput.isEmpty()) captchaState.clearText()
        else captchaState.setTextAndPlaceCursorAtEnd(uiState.captchaInput)
    }
    LaunchedEffect(captchaState) {
        snapshotFlow { captchaState.text.toString() }.collect { text ->
            onInputChange(text)
        }
    }
    LaunchedEffect(uiState.captchaInput) {
        if (uiState.captchaInput.isEmpty() && captchaState.text.isNotEmpty()) {
            captchaState.clearText()
        }
    }

    AppDialog(
        show = challenge != null,
        title = stringResource(Res.string.login_captcha_title),
        summary = stringResource(Res.string.login_captcha_desc),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .squircleClip(10.dp)
                        .clickable(enabled = !uiState.isRefreshingCaptcha, onClick = onRefresh),
                    contentAlignment = Alignment.CenterStart
                ) {
                    when {
                        uiState.isRefreshingCaptcha -> InfiniteProgressIndicator(modifier = Modifier.size(20.dp))
                        captchaBitmap != null -> Image(
                            bitmap = captchaBitmap,
                            contentDescription = stringResource(Res.string.login_captcha_image_desc),
                            contentScale = ContentScale.FillHeight,
                            modifier = Modifier
                                .fillMaxHeight()
                                .squircleClip(8.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(Res.string.login_captcha_refresh_hint),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .squircleClip(10.dp)
                        .clickable(enabled = !uiState.isRefreshingCaptcha, onClick = onRefresh)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            AppGlassTextField(
                state = captchaState,
                label = stringResource(Res.string.login_captcha_input_label),
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                onKeyboardAction = {
                    if (captchaState.text.isNotBlank() && !uiState.isLoading) {
                        onConfirm()
                    }
                }
            )

            uiState.captchaError?.takeIf { it.isNotBlank() }?.let { errText ->
                Text(
                    text = errText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color(0xFFD93025)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(Res.string.login_captcha_cancel),
                        style = MiuixTheme.textStyles.button
                    )
                }
                AppDialogButton(
                    onClick = onConfirm,
                    role = GlassDialogButtonRole.Primary,
                    enabled = !uiState.isLoading && captchaState.text.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(Res.string.login_captcha_confirm),
                        style = MiuixTheme.textStyles.button
                    )
                }
            }
        }
    }
}
