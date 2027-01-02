package top.msfxp.schedule.ui.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.grade_list_empty
import top.msfxp.schedule.shared.resources.grade_section_title
import top.msfxp.schedule.shared.resources.pull_to_refresh_complete
import top.msfxp.schedule.shared.resources.pull_to_refresh_pulling
import top.msfxp.schedule.shared.resources.pull_to_refresh_refreshing
import top.msfxp.schedule.shared.resources.pull_to_refresh_release
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

// 课程成绩三级列表页面
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun CourseGradesScreen(
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit = {},
    viewModel: CourseOverviewViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val pullToRefreshState = rememberPullToRefreshState()

    LaunchedEffect(uiState.syncMessage) {
        uiState.syncMessage?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearSyncMessage()
        }
    }

    val refreshTexts = listOf(
        stringResource(Res.string.pull_to_refresh_pulling),
        stringResource(Res.string.pull_to_refresh_release),
        stringResource(Res.string.pull_to_refresh_refreshing),
        stringResource(Res.string.pull_to_refresh_complete)
    )
    val gradedCourses = uiState.courses.filter { it.hasGrade }
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()
    val isContentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
            topBar = {
                AppSmallTopAppBar(
                    title = stringResource(Res.string.grade_section_title),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .appLayerBackdrop(backdrop)
                    .magicOsBackground()
            ) {
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        InfiniteProgressIndicator()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        PullToRefresh(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = { viewModel.refreshData(onNeedLogin = onNavigateToLogin) },
                            pullToRefreshState = pullToRefreshState,
                            contentPadding = innerPadding,
                            refreshTexts = refreshTexts,
                            modifier = Modifier.fillMaxSize()
                        ) {
                        LazyColumn(
                            state = listState,
                            overscrollEffect = null,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = innerPadding.calculateTopPadding() + 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .scrollEndHaptic()
                                .overScrollVertical()
                        ) {
                        if (gradedCourses.isEmpty() && uiState.unmatchedGrades.isEmpty()) {
                            item(key = "empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 80.dp)
                                        .animateItem(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(Res.string.grade_list_empty),
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    )
                                }
                            }
                        } else {
                            items(gradedCourses, key = { it.courseId }) { item ->
                                val grade = item.grade ?: return@items
                                val courseThemeColor = uiState.courseColors.getCourseColor(item.colorIndex).light
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .squircleClip(16.dp)
                                        .animateItem()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CourseCardHeader(
                                            item = item,
                                            courseThemeColor = courseThemeColor
                                        )
                                        CourseGradeSection(
                                            grade = grade,
                                            courseThemeColor = courseThemeColor,
                                            showTitle = false
                                        )
                                    }
                                }
                            }

                            if (uiState.unmatchedGrades.isNotEmpty()) {
                                item(key = "unmatched_grades") {
                                    Box(modifier = Modifier.animateItem()) {
                                        UnmatchedGradeCard(grades = uiState.unmatchedGrades)
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        }
                        }

                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(listState),
                        trackPadding = innerPadding,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
                }
            }
        }
    }
}
