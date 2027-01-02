package top.msfxp.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import top.msfxp.schedule.data.model.AppThemeStyle
import top.msfxp.schedule.data.repository.SettingsRepository
import top.msfxp.schedule.navigation.Route
import top.msfxp.schedule.platform.PlatformExternalActions
import top.msfxp.schedule.platform.PlatformSubScreens
import top.msfxp.schedule.ui.courses.CourseGradesScreen
import top.msfxp.schedule.ui.courses.CourseOverviewScreen
import top.msfxp.schedule.ui.login.CqustLoginScreen
import top.msfxp.schedule.ui.schedule.WeeklyScheduleScreen
import top.msfxp.schedule.ui.settings.SettingsScreen
import top.msfxp.schedule.ui.settings.subscreens.AboutScreen
import top.msfxp.schedule.ui.settings.subscreens.DiagnosticLogsScreen
import top.msfxp.schedule.ui.settings.subscreens.PersonalizationScreen
import top.msfxp.schedule.ui.settings.subscreens.ScheduleThemeEditorScreen
import top.msfxp.schedule.ui.settings.subscreens.WidgetSettingsScreen
import top.msfxp.schedule.ui.theme.LocalMaterialTier
import top.msfxp.schedule.ui.theme.LocalAppThemeStyle
import top.msfxp.schedule.ui.theme.LocalAppThemeDimens
import top.msfxp.schedule.ui.theme.MagicOsDimens
import top.msfxp.schedule.ui.theme.HyperOsDimens
import top.msfxp.schedule.ui.theme.magicOsDarkColorScheme
import top.msfxp.schedule.ui.theme.magicOsLightColorScheme
import top.msfxp.schedule.ui.theme.magicOsTextStyles
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

// 桌面长按快捷方式触发动作
enum class AppShortcutAction {
    REFRESH_SCHEDULE,
    OPEN_WIDGETS,
    OPEN_GRADES
}

// 应用跨平台根导航组件
@Composable
fun App(
    platformSubScreens: PlatformSubScreens,
    shortcutAction: AppShortcutAction? = null,
    onShortcutConsumed: () -> Unit = {}
) {
    val settingsRepository = koinInject<SettingsRepository>()
    val materialTier by remember(settingsRepository) {
        settingsRepository.appSettingsFlow
            .map { it.materialTier }
            .distinctUntilChanged()
    }.collectAsState(initial = settingsRepository.currentSettings.materialTier)
    val themeStyle by remember(settingsRepository) {
        settingsRepository.appSettingsFlow
            .map { it.themeStyle }
            .distinctUntilChanged()
    }.collectAsState(initial = settingsRepository.currentSettings.themeStyle)
    val themeController = remember(themeStyle) {
        ThemeController(
            colorSchemeMode = ColorSchemeMode.System,
            lightColors = if (themeStyle == AppThemeStyle.MAGIC_OS) magicOsLightColorScheme() else lightColorScheme(),
            darkColors = if (themeStyle == AppThemeStyle.MAGIC_OS) magicOsDarkColorScheme() else darkColorScheme()
        )
    }
    val themeTextStyles = remember(themeStyle) {
        if (themeStyle == AppThemeStyle.MAGIC_OS) magicOsTextStyles() else defaultTextStyles()
    }
    val themeMotionAlpha = remember { Animatable(1f) }
    val themeMotionOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    var isInitialTheme by remember { mutableStateOf(true) }

    // 连点时从当前进度继续收拢，避免多层主题界面叠加
    LaunchedEffect(themeStyle) {
        if (isInitialTheme) {
            isInitialTheme = false
            return@LaunchedEffect
        }
        val restOffset = with(density) { 19.dp.toPx() }
        if (themeMotionOffsetY.value == 0f) {
            themeMotionOffsetY.snapTo(restOffset)
            themeMotionAlpha.snapTo(0.55f)
        }
        coroutineScope {
            launch {
                themeMotionAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 300, delayMillis = 20, easing = FastOutSlowInEasing)
                )
            }
            launch {
                themeMotionOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        }
    }
    val initialRoutes = when (shortcutAction) {
        AppShortcutAction.OPEN_WIDGETS -> if (PlatformExternalActions.isWidgetExtensionAvailable()) {
            arrayOf<Route>(Route.Schedule, Route.WidgetSettings)
        } else {
            arrayOf<Route>(Route.Schedule)
        }
        AppShortcutAction.OPEN_GRADES -> arrayOf<Route>(Route.Schedule, Route.CourseGrades)
        AppShortcutAction.REFRESH_SCHEDULE, null -> arrayOf<Route>(Route.Schedule)
    }
    val backStack = rememberNavBackStack<Route>(*initialRoutes)
    var externalRefreshToken by remember { mutableIntStateOf(0) }
    // 目标页已在栈顶时忽略，防止同路由重复入栈崩溃
    val navigate: (Route) -> Unit = remember {
        { route -> if (backStack.lastOrNull() != route) backStack.add(route) }
    }

    LaunchedEffect(shortcutAction) {
        fun resetToSchedule() {
            while (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }
        when (shortcutAction) {
            AppShortcutAction.REFRESH_SCHEDULE -> {
                resetToSchedule()
                externalRefreshToken++
                onShortcutConsumed()
            }
            AppShortcutAction.OPEN_WIDGETS -> {
                if (PlatformExternalActions.isWidgetExtensionAvailable() &&
                    backStack.lastOrNull() != Route.WidgetSettings
                ) {
                    resetToSchedule()
                    navigate(Route.WidgetSettings)
                }
                onShortcutConsumed()
            }
            AppShortcutAction.OPEN_GRADES -> {
                if (backStack.lastOrNull() != Route.CourseGrades) {
                    resetToSchedule()
                    navigate(Route.CourseGrades)
                }
                onShortcutConsumed()
            }
            null -> Unit
        }
    }

    val darkTheme = isSystemInDarkTheme()
    val transitionBackdrop = when (themeStyle) {
        AppThemeStyle.MAGIC_OS -> if (darkTheme) Color(0xFF0B1019) else Color(0xFFF2F5FA)
        AppThemeStyle.HYPER_OS -> if (darkTheme) Color.Black else Color(0xFFF7F7F7)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(transitionBackdrop)
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = themeMotionAlpha.value
                translationY = themeMotionOffsetY.value
            }
    ) {
        MiuixTheme(controller = themeController, textStyles = themeTextStyles) {
        CompositionLocalProvider(
            LocalMaterialTier provides materialTier,
            LocalAppThemeStyle provides themeStyle,
            LocalAppThemeDimens provides if (themeStyle == AppThemeStyle.MAGIC_OS) MagicOsDimens else HyperOsDimens
        ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MiuixTheme.colorScheme.background
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() }
            ) {
                // 主课表页面
                entry<Route.Schedule> {
                    WeeklyScheduleScreen(
                        onNavigateToSettings = {
                            navigate(Route.Settings)
                        },
                        onNavigateToLogin = {
                            navigate(Route.Login)
                        },
                        externalRefreshToken = externalRefreshToken
                    )
                }

                // 设置主页面
                entry<Route.Settings> {
                    SettingsScreen(
                        onNavigateToLogin = {
                            navigate(Route.Login)
                        },
                        onNavigateToOverview = {
                            navigate(Route.CourseOverview)
                        },
                        onNavigateToPreClassReminder = {
                            navigate(Route.PreClassReminderSettings)
                        },
                        onNavigateToCalendarSync = {
                            navigate(Route.CalendarSyncSettings)
                        },
                        onNavigateToClassAutomation = {
                            navigate(Route.ClassAutomationSettings)
                        },
                        onNavigateToPermissions = {
                            navigate(Route.PermissionManagement)
                        },
                        onNavigateToPersonalization = {
                            navigate(Route.PersonalizationSettings)
                        },
                        onNavigateToWidgets = {
                            navigate(Route.WidgetSettings)
                        },
                        onNavigateToAbout = {
                            navigate(Route.About)
                        },
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }

                // 个性化设置页面
                entry<Route.PersonalizationSettings> {
                    PersonalizationScreen(
                        onOpenEditor = {
                            navigate(Route.ScheduleThemeEditor)
                        },
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }

                // 沉浸式课表外观编辑器三级全屏页面
                entry<Route.ScheduleThemeEditor> {
                    ScheduleThemeEditorScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }

                // 桌面小部件预览与设置页面
                entry<Route.WidgetSettings> {
                    WidgetSettingsScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }

                // 课前通知提醒页面
                entry<Route.PreClassReminderSettings> {
                    platformSubScreens.preClassReminder {
                        backStack.removeLastOrNull()
                    }
                }

                // 日历日程同步页面
                entry<Route.CalendarSyncSettings> {
                    platformSubScreens.calendarSync {
                        backStack.removeLastOrNull()
                    }
                }

                // 课中自动化设置页面
                entry<Route.ClassAutomationSettings> {
                    val classAutomation = requireNotNull(platformSubScreens.classAutomation) {
                        "当前平台未注册课中自动化页面"
                    }
                    classAutomation(
                        { backStack.removeLastOrNull() },
                        { navigate(Route.PermissionManagement) }
                    )
                }

                // 权限管理页面
                entry<Route.PermissionManagement> {
                    val permissionManagement = requireNotNull(platformSubScreens.permissionManagement) {
                        "当前平台未注册权限管理页面"
                    }
                    permissionManagement {
                        backStack.removeLastOrNull()
                    }
                }

                // 教务登录页面
                entry<Route.Login> {
                    CqustLoginScreen(
                        onLoginSuccess = {
                            backStack.removeLastOrNull()
                        },
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }

                // 课程总览列表页面
                entry<Route.CourseOverview> {
                    CourseOverviewScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        },
                        onNavigateToGrades = {
                            navigate(Route.CourseGrades)
                        },
                        onNavigateToLogin = {
                            navigate(Route.Login)
                        }
                    )
                }

                // 课程成绩三级列表页面
                entry<Route.CourseGrades> {
                    CourseGradesScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        },
                        onNavigateToLogin = {
                            navigate(Route.Login)
                        }
                    )
                }

                // 关于应用二级页面
                entry<Route.About> {
                    AboutScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        },
                        onNavigateToLogs = {
                            navigate(Route.DiagnosticLogs)
                        }
                    )
                }

                // 诊断日志二级页面
                entry<Route.DiagnosticLogs> {
                    DiagnosticLogsScreen(
                        onBack = {
                            backStack.removeLastOrNull()
                        }
                    )
                }
            }
        }
        }
        }
        }
    }
}
