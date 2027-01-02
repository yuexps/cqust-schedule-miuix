package top.msfxp.schedule.ui.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.EXAM_MODE_WRITTEN
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.findSectionTimeSlot
import top.msfxp.schedule.data.model.formatWeeksSummary
import top.msfxp.schedule.data.model.getCourseColor
import top.msfxp.schedule.shared.resources.Res
import top.msfxp.schedule.shared.resources.common_back
import top.msfxp.schedule.shared.resources.common_cancel
import top.msfxp.schedule.shared.resources.course_empty_data
import top.msfxp.schedule.shared.resources.course_label_classroom
import top.msfxp.schedule.shared.resources.course_overview_section_practical
import top.msfxp.schedule.shared.resources.course_overview_section_theory
import top.msfxp.schedule.shared.resources.course_overview_title
import top.msfxp.schedule.shared.resources.course_pending_location
import top.msfxp.schedule.shared.resources.course_practice_training
import top.msfxp.schedule.shared.resources.course_search_action
import top.msfxp.schedule.shared.resources.course_search_empty
import top.msfxp.schedule.shared.resources.course_search_placeholder
import top.msfxp.schedule.shared.resources.course_section_format
import top.msfxp.schedule.shared.resources.day_friday
import top.msfxp.schedule.shared.resources.day_monday
import top.msfxp.schedule.shared.resources.day_number_format
import top.msfxp.schedule.shared.resources.day_saturday
import top.msfxp.schedule.shared.resources.day_sunday
import top.msfxp.schedule.shared.resources.day_thursday
import top.msfxp.schedule.shared.resources.day_tuesday
import top.msfxp.schedule.shared.resources.day_wednesday
import top.msfxp.schedule.shared.resources.exam_date_format
import top.msfxp.schedule.shared.resources.exam_datetime_format
import top.msfxp.schedule.shared.resources.exam_mode_non_standard
import top.msfxp.schedule.shared.resources.exam_mode_written
import top.msfxp.schedule.shared.resources.exam_seat_number_format
import top.msfxp.schedule.shared.resources.exam_type_label
import top.msfxp.schedule.shared.resources.exam_week_format
import top.msfxp.schedule.shared.resources.pull_to_refresh_complete
import top.msfxp.schedule.shared.resources.pull_to_refresh_pulling
import top.msfxp.schedule.shared.resources.pull_to_refresh_refreshing
import top.msfxp.schedule.shared.resources.pull_to_refresh_release
import top.msfxp.schedule.ui.theme.appThemeDimens
import top.msfxp.schedule.ui.theme.AppIconButton
import top.msfxp.schedule.ui.theme.AppSmallTopAppBar
import top.msfxp.schedule.ui.theme.AppSnackbarHost
import top.msfxp.schedule.ui.theme.LocalBackdrop
import top.msfxp.schedule.ui.theme.magicOsBackground
import top.msfxp.schedule.ui.theme.magicOsCardSurface
import top.msfxp.schedule.ui.theme.appLayerBackdrop
import top.msfxp.schedule.util.isoDayOfWeekNumber
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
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
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

// 课程总览界面
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun CourseOverviewScreen(
    onBack: () -> Unit,
    onNavigateToGrades: () -> Unit = {},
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

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }

    val query = searchQuery.trim()
    val filteredCourses = if (query.isEmpty()) emptyList() else uiState.courses.filter { it.matchesSearch(query) }
    val filteredUnmatchedExams =
        if (query.isEmpty()) emptyList() else uiState.unmatchedExams.filter { it.matchesSearch(query) }
    val filteredUnmatchedGrades =
        if (query.isEmpty()) emptyList() else uiState.unmatchedGrades.filter { it.matchesSearch(query) }
    val exitSearch = {
        searchQuery = ""
        isSearching = false
        focusManager.clearFocus()
    }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            searchFocusRequester.requestFocus()
        }
    }

    val dayNames = listOf(
        stringResource(Res.string.day_monday),
        stringResource(Res.string.day_tuesday),
        stringResource(Res.string.day_wednesday),
        stringResource(Res.string.day_thursday),
        stringResource(Res.string.day_friday),
        stringResource(Res.string.day_saturday),
        stringResource(Res.string.day_sunday)
    )

    val refreshTexts = listOf(
        stringResource(Res.string.pull_to_refresh_pulling),
        stringResource(Res.string.pull_to_refresh_release),
        stringResource(Res.string.pull_to_refresh_refreshing),
        stringResource(Res.string.pull_to_refresh_complete)
    )

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val listState = rememberLazyListState()
    val isContentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    CompositionLocalProvider(LocalBackdrop provides backdrop) {
    Scaffold(
        snackbarHost = { AppSnackbarHost(state = snackbarHostState) },
        topBar = {
            if (!isSearching) {
                AppSmallTopAppBar(
                    title = stringResource(Res.string.course_overview_title),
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
                    },
                    actions = {
                        AppIconButton(onClick = { isSearching = true }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                contentDescription = stringResource(Res.string.course_search_action),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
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
                // 顶部精简三栏指标卡
                if (uiState.courses.isNotEmpty() || uiState.gradeSummary != null) {
                    item(key = "summary") {
                        Box(modifier = Modifier.animateItem()) {
                            OverviewSummaryCard(
                                theoryCount = uiState.theoryCount,
                                practicalCount = uiState.practicalCount,
                                totalCredits = uiState.totalCredits,
                                gradeSummary = uiState.gradeSummary,
                                onGradesClick = if (uiState.gradeSummary != null) onNavigateToGrades else null
                            )
                        }
                    }
                }

                courseOverviewItems(
                    courses = uiState.courses,
                    unmatchedExams = uiState.unmatchedExams,
                    unmatchedGrades = uiState.unmatchedGrades,
                    courseColors = uiState.courseColors,
                    dayNames = dayNames,
                    emptyTextRes = Res.string.course_empty_data
                )
                }
                }

            if (!isSearching) {
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(listState),
                    trackPadding = innerPadding,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            if (isSearching) {
                SearchBar(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface)
                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                        .imePadding(),
                    inputField = {
                        InputField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            onSearch = { focusManager.clearFocus() },
                            expanded = true,
                            onExpandedChange = { if (!it) exitSearch() },
                            label = stringResource(Res.string.course_search_placeholder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                        )
                    },
                    expanded = true,
                    onExpandedChange = { if (!it) exitSearch() },
                    outsideEndAction = {
                        Text(
                            text = stringResource(Res.string.common_cancel),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .squircleClip(8.dp)
                                .clickable { exitSearch() }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary
                        )
                    },
                    content = {
                        if (query.isNotEmpty()) {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                courseOverviewItems(
                                    courses = filteredCourses,
                                    unmatchedExams = filteredUnmatchedExams,
                                    unmatchedGrades = filteredUnmatchedGrades,
                                    courseColors = uiState.courseColors,
                                    dayNames = dayNames,
                                    emptyTextRes = Res.string.course_search_empty
                                )
                            }
                        }
                    }
                )
            }
        }
        }
        }
    }
    }
}

// 复用课程总览与搜索结果的列表项渲染
private fun LazyListScope.courseOverviewItems(
    courses: List<CourseGroupItem>,
    unmatchedExams: List<ExamRecord>,
    unmatchedGrades: List<CourseGradeRecord>,
    courseColors: List<top.msfxp.schedule.data.model.CourseColor>,
    dayNames: List<String>,
    emptyTextRes: org.jetbrains.compose.resources.StringResource
) {
    if (courses.isEmpty() && unmatchedGrades.isEmpty() && unmatchedExams.isEmpty()) {
        item(key = "empty") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 80.dp)
                    .animateItem(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(emptyTextRes),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    } else {
        items(courses, key = { it.courseId }) { item ->
            val courseThemeColor = courseColors.getCourseColor(item.colorIndex).light
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .magicOsCardSurface()
                    .animateItem(),
                cornerRadius = appThemeDimens().cardCorner
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 课程头部信息
                    CourseCardHeader(
                        item = item,
                        courseThemeColor = courseThemeColor
                    )

                    // 课程时段展示
                    if (item.hasTheory) {
                        CourseSlotSection(
                            title = stringResource(Res.string.course_overview_section_theory),
                            slots = item.theorySlots,
                            courseThemeColor = courseThemeColor,
                            dayNames = dayNames
                        )
                    }
                    if (item.hasPractical) {
                        CourseSlotSection(
                            title = stringResource(Res.string.course_overview_section_practical),
                            slots = item.practicalSlots,
                            trailingText = item.practicalTeacher,
                            courseThemeColor = courseThemeColor,
                            dayNames = dayNames
                        )
                    }

                    if (item.hasExam) {
                        CourseExamSection(
                            exams = item.exams,
                            dayNames = dayNames,
                            courseThemeColor = courseThemeColor
                        )
                    }

                    item.grade?.let { grade ->
                        CourseGradeSection(
                            grade = grade,
                            courseThemeColor = courseThemeColor
                        )
                    }
                }
            }
        }
    }

    // 未匹配课程的考试记录
    if (unmatchedExams.isNotEmpty()) {
        item(key = "unmatched_exams") {
            Box(modifier = Modifier.animateItem()) {
                UnmatchedExamCard(exams = unmatchedExams, dayNames = dayNames)
            }
        }
    }

    // 未匹配课程的成绩记录，如免修转换课程
    if (unmatchedGrades.isNotEmpty()) {
        item(key = "unmatched_grades") {
            Box(modifier = Modifier.animateItem()) {
                UnmatchedGradeCard(grades = unmatchedGrades)
            }
        }
    }

    item {
        Spacer(modifier = Modifier.height(16.dp))
    }
}

// 课程搜索匹配：课程名、课程号与教师姓名
private fun CourseGroupItem.matchesSearch(query: String): Boolean =
    name.matchesSearchText(query) ||
        courseCode.matchesSearchText(query) ||
        theoryTeacher.matchesSearchText(query) ||
        practicalTeacher.matchesSearchText(query)

// 未匹配记录按课程名或课程号匹配
private fun ExamRecord.matchesSearch(query: String): Boolean =
    courseName.matchesSearchText(query) || courseCode.matchesSearchText(query)

private fun CourseGradeRecord.matchesSearch(query: String): Boolean =
    courseName.matchesSearchText(query) || courseCode.matchesSearchText(query)

private fun String.matchesSearchText(query: String): Boolean = contains(query, ignoreCase = true)

// 课程时段区块：标题与时段列表
@Composable
private fun CourseSlotSection(
    title: String,
    slots: List<top.msfxp.schedule.data.model.CompressedCourseSlot>,
    courseThemeColor: Color,
    dayNames: List<String>,
    trailingText: String = ""
) {
    if (slots.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onSurface
            )
            if (trailingText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MiuixTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = trailingText,
                        style = MiuixTheme.textStyles.footnote2.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
        CourseSlotListBlock(
            slots = slots,
            courseThemeColor = courseThemeColor,
            dayNames = dayNames
        )
    }
}

// 课程时段列表块
@Composable
private fun CourseSlotListBlock(
    slots: List<top.msfxp.schedule.data.model.CompressedCourseSlot>,
    courseThemeColor: Color,
    dayNames: List<String>,
    modifier: Modifier = Modifier
) {
    if (slots.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .squircleClip(12.dp)
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slots.forEach { slotItem ->
            val isUnarranged = slotItem.day == 0 || slotItem.startSection == 0
            val dayStr = if (isUnarranged) stringResource(Res.string.course_pending_location)
            else dayNames.getOrElse(slotItem.day - 1) { stringResource(Res.string.day_number_format, slotItem.day) }
            val slotStart = findSectionTimeSlot(slotItem.startSection)
            val slotEnd = findSectionTimeSlot(slotItem.endSection) ?: slotStart
            val secStr = when {
                isUnarranged -> stringResource(Res.string.course_practice_training)
                slotItem.startSection < 0 && slotStart != null && slotEnd != null ->
                    "${slotStart.startTime} - ${slotEnd.endTime}"
                else -> stringResource(Res.string.course_section_format, slotItem.startSection, slotItem.endSection)
            }
            val weeksStr = slotItem.weeks.formatWeeksSummary()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = dayStr,
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Text(
                            text = secStr,
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        if (slotItem.projectName.isNotBlank()) {
                            Text(
                                text = slotItem.projectName,
                                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                                color = courseThemeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.course_label_classroom),
                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Text(
                            text = slotItem.displayLocation.ifBlank { stringResource(Res.string.course_pending_location) },
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 周次标签
                Box(
                    modifier = Modifier
                        .squircleClip(10.dp)
                        .background(courseThemeColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = weeksStr,
                        style = MiuixTheme.textStyles.footnote2.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

// 课程卡内考试安排区块
@Composable
private fun CourseExamSection(
    exams: List<ExamRecord>,
    dayNames: List<String>,
    courseThemeColor: Color,
    modifier: Modifier = Modifier
) {
    if (exams.isEmpty()) return
    val sharedMode = exams.map { it.examMode }.distinct().singleOrNull()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.exam_type_label),
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onSurface
            )
            if (sharedMode != null) ExamModeLabel(sharedMode)
        }
        exams.forEach { exam ->
            ExamInfoBlock(
                exam = exam,
                dayNames = dayNames,
                showModeBadge = sharedMode == null,
                courseThemeColor = courseThemeColor
            )
        }
    }
}

// 考试形式标签
@Composable
private fun ExamModeLabel(mode: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = stringResource(
                if (mode == EXAM_MODE_WRITTEN) Res.string.exam_mode_written
                else Res.string.exam_mode_non_standard
            ),
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

// 单条考试信息
@Composable
private fun ExamInfoBlock(
    exam: ExamRecord,
    dayNames: List<String>,
    showModeBadge: Boolean,
    courseThemeColor: Color = MiuixTheme.colorScheme.primary
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .squircleClip(12.dp)
            .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (exam.isScheduled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        Res.string.exam_datetime_format,
                        formatExamDate(exam.examDate),
                        examWeekdayText(exam, dayNames),
                        exam.startTime.orEmpty(),
                        exam.endTime.orEmpty()
                    ),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (showModeBadge) ExamModeLabel(exam.examMode)
                exam.week?.let { week ->
                    Box(
                        modifier = Modifier
                            .squircleClip(10.dp)
                            .background(courseThemeColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.exam_week_format, week),
                            style = MiuixTheme.textStyles.footnote2.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
            ExamDetailLine(exam = exam)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = exam.remark,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f)
                )
                if (showModeBadge) ExamModeLabel(exam.examMode)
            }
        }
    }
}

// 未匹配课程的考试独立卡片
@Composable
private fun UnmatchedExamCard(
    exams: List<ExamRecord>,
    dayNames: List<String>
) {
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
            Text(
                text = stringResource(Res.string.exam_type_label),
                style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onSurface
            )
            exams.forEach { exam ->
                Text(
                    text = exam.courseName,
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface
                )
                ExamInfoBlock(exam = exam, dayNames = dayNames, showModeBadge = true)
            }
        }
    }
}

// 格式化考试日期
@Composable
private fun formatExamDate(examDate: String?): String {
    val date = examDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: return stringResource(Res.string.course_pending_location)
    return stringResource(Res.string.exam_date_format, date.month.number, date.day)
}

// 解析考试星期文案
private fun examWeekdayText(exam: ExamRecord, dayNames: List<String>): String {
    val weekdayIndex = exam.examDateValue?.isoDayOfWeekNumber ?: exam.weekday ?: 0
    return dayNames.getOrElse(weekdayIndex - 1) { "" }
}

// 组装考试地点、座位与状态
@Composable
private fun ExamDetailLine(exam: ExamRecord) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = exam.displayPosition.ifBlank { stringResource(Res.string.course_pending_location) },
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
            color = MiuixTheme.colorScheme.onSurface
        )
        val seatNo = exam.seatNo
        if (!seatNo.isNullOrBlank()) {
            Text(
                text = "· " + stringResource(Res.string.exam_seat_number_format, seatNo),
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onSurface
            )
        }
        if (!exam.status.isNullOrBlank()) {
            Text(
                text = "· " + exam.status,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}
