<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import {
  MiuixCard,
  MiuixArrowPreference,
  MiuixSwitchPreference,
  MiuixSlider,
  MiuixButton,
  MiuixSmallTitle,
  MiuixDivider,
  useTheme,
  setThemeMode,
} from 'miuix-vue'
import {
  WEEK_DAYS_BY_WEEK,
  TIME_SLOTS,
  DEFAULT_COURSE_COLORS,
  WEEK_META_LIST,
  SEMESTERS,
  PREVIEW_COURSES,
} from '../data/previewSchedule'

const { theme } = useTheme()

const currentPage = ref('schedule') // 'schedule' | 'settings' | 'overview' | 'personalization'
const currentWeek = ref(16)
const selectedSemesterId = ref('561')
const isSyncing = ref(false)

// 所有抽屉状态均限定在手机屏幕框内渲染
const activeSheet = ref(null) // null | 'week' | 'detail' | 'semester'
const selectedCourse = ref(null)

// 手机内部轻提示 Toast
const toastMessage = ref('')
let toastTimer = null

// 个性化设置
const cardAlpha = ref(96)
const wallpaperDim = ref(0)
const isDark = computed({
  get: () => theme.value === 'dark',
  set: (val) => setThemeMode(val ? 'dark' : 'light'),
})

const currentWeekDays = computed(() => WEEK_DAYS_BY_WEEK[currentWeek.value] || WEEK_DAYS_BY_WEEK[16])
const currentSemester = computed(() => SEMESTERS.find((s) => s.id === selectedSemesterId.value) || SEMESTERS[1])

const weekCourses = computed(() =>
  PREVIEW_COURSES.filter((c) => c.weekFilter.includes(currentWeek.value)),
)

const overviewCourses = computed(() => {
  const seen = new Set()
  return PREVIEW_COURSES.filter((c) => {
    if (c.isExam || seen.has(c.name)) return false
    seen.add(c.name)
    return true
  })
})

function courseColorHex(colorIndex) {
  const entry = DEFAULT_COURSE_COLORS[colorIndex % DEFAULT_COURSE_COLORS.length]
  return theme.value === 'dark' ? entry.dark : entry.light
}

function cardStyle(course) {
  return {
    gridColumn: course.day + 2,
    gridRow: `${course.startSlot} / span ${course.span}`,
    backgroundColor: courseColorHex(course.colorIndex),
    opacity: cardAlpha.value / 100,
  }
}

function showPhoneToast(msg) {
  toastMessage.value = msg
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toastMessage.value = ''
  }, 2400)
}

function closeSheet() {
  activeSheet.value = null
}

function selectWeek(week) {
  if (week !== 16 && week !== 17) {
    showPhoneToast(`演示版仅展示第 16 / 17 周课表`)
    return
  }
  currentWeek.value = week
  closeSheet()
}

function selectSemester(sem) {
  selectedSemesterId.value = sem.id
  closeSheet()
  showPhoneToast(`已切换至 ${sem.label}（演示）`)
}

function openCourse(course) {
  selectedCourse.value = course
  activeSheet.value = 'detail'
}

function navigateToBuilding() {
  if (!selectedCourse.value) return
  closeSheet()
  showPhoneToast(`已模拟唤起地图导航：${selectedCourse.value.location}`)
}

function simulateSync() {
  if (isSyncing.value) return
  isSyncing.value = true
  setTimeout(() => {
    isSyncing.value = false
    showPhoneToast(`同步成功：共 ${overviewCourses.value.length} 门课程`)
  }, 600)
}

function notifyFeature(label) {
  showPhoneToast(`演示预览：安装应用后可使用「${label}」`)
}

function handleKeydown(e) {
  if (e.key === 'Escape' && activeSheet.value) {
    closeSheet()
  }
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
  if (toastTimer) clearTimeout(toastTimer)
})
</script>

<template>
  <div class="preview-wrapper">
    <div class="preview-phone-stage">
      <div class="preview-phone">
      <div class="preview-screen">
        <!-- HyperOS 居中打孔屏状态栏 -->
        <div class="preview-statusbar">
          <span class="statusbar-time">20:27</span>
          <div class="statusbar-punchhole"></div>
          <span class="statusbar-icons">5G · 85</span>
        </div>

        <!-- 页面 1: 周课表主视图（对照真实截图） -->
        <template v-if="currentPage === 'schedule'">
          <div class="preview-appbar">
            <button type="button" class="preview-date-btn" @click="activeSheet = 'week'">
              <div class="preview-title">2026/12/23</div>
              <div class="preview-subtitle">
                第 {{ currentWeek }} 周 {{ currentWeek === 16 ? '周三' : '当前为第 16 周' }}
              </div>
            </button>

            <div class="preview-appbar-actions">
              <button type="button" class="appbar-icon-btn" :disabled="isSyncing" title="同步课表" aria-label="同步课表"
                @click="simulateSync">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"
                  stroke-linecap="round" stroke-linejoin="round" :class="{ 'spin-icon': isSyncing }">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                  <polyline points="7 10 12 15 17 10"></polyline>
                  <line x1="12" y1="15" x2="12" y2="3"></line>
                </svg>
              </button>
              <button type="button" class="appbar-icon-btn" title="设置" aria-label="设置"
                @click="currentPage = 'settings'">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"
                  stroke-linecap="round" stroke-linejoin="round">
                  <polygon points="12 2 20 6.5 20 17.5 12 22 4 17.5 4 6.5 12 2"></polygon>
                  <circle cx="12" cy="12" r="3"></circle>
                </svg>
              </button>
            </div>
          </div>

          <div class="preview-body schedule-scroll-area">
            <div class="schedule-header-row">
              <div class="slot-col-header">
                <span>12</span>
                <span class="slot-col-unit">月</span>
              </div>
              <div v-for="day in currentWeekDays" :key="day.label"
                :class="['day-header', { 'day-header--today': day.isToday }]">
                <span class="day-label">{{ day.label }}</span>
                <span class="day-date">{{ day.date }}</span>
              </div>
            </div>

            <div class="schedule-grid-shell">
              <div class="schedule-grid">
                <div v-for="slot in TIME_SLOTS" :key="slot.index"
                  :class="['slot-cell', { 'slot-cell--now': slot.index === 10 && currentWeek === 16 }]"
                  :style="{ gridColumn: 1, gridRow: slot.index }">
                  <span class="slot-idx">{{ slot.index }}</span>
                  <span class="slot-time">{{ slot.start }}</span>
                  <span class="slot-time">{{ slot.end }}</span>
                </div>

                <!-- 虚线背景格 (7天 x 11节) -->
                <template v-for="slot in TIME_SLOTS" :key="`bg-${slot.index}`">
                  <div v-for="dayIdx in 7" :key="`cell-${slot.index}-${dayIdx}`" class="grid-bg-cell"
                    :style="{ gridColumn: dayIdx + 1, gridRow: slot.index }"></div>
                </template>

                <button v-for="course in weekCourses" :key="course.id" type="button" class="course-block"
                  :style="cardStyle(course)" @click="openCourse(course)">
                  <span v-if="course.badge" class="course-badge">{{ course.badge }}</span>
                  <span class="course-name">{{ course.name }}</span>
                  <span class="course-loc">{{ course.location }}</span>
                  <span v-if="course.seatShort" class="course-seat">{{ course.seatShort }}座位</span>
                </button>
              </div>
            </div>
          </div>
        </template>

        <!-- 页面 2: 设置页（对照真实截图） -->
        <template v-else-if="currentPage === 'settings'">
          <div class="subpage-appbar">
            <button type="button" class="appbar-icon-btn" aria-label="返回" @click="currentPage = 'schedule'">
              <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                stroke-linecap="round" stroke-linejoin="round">
                <polyline points="15 18 9 12 15 6"></polyline>
              </svg>
            </button>
            <div class="subpage-title">设置</div>
            <span class="subpage-spacer"></span>
          </div>

          <div class="preview-body settings-pane">
            <!-- 匿名演示账号卡 -->
            <MiuixCard class="settings-card">
              <div class="profile-row" @click="notifyFeature('教务登录')">
                <div class="profile-avatar">重</div>
                <div class="profile-info">
                  <div class="profile-top-line">
                    <span class="profile-name">重科同学</span>
                    <span class="profile-id">(2026000001)</span>
                  </div>
                  <span class="profile-major-pill">软件工程（演示）</span>
                </div>
                <svg class="profile-logout-icon" width="18" height="18" viewBox="0 0 24 24" fill="none"
                  stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
                  <polyline points="16 17 21 12 16 7"></polyline>
                  <line x1="21" y1="12" x2="9" y2="12"></line>
                </svg>
              </div>
            </MiuixCard>

            <!-- 双栏统计入口卡 -->
            <MiuixCard class="settings-card">
              <div class="overview-entry-row">
                <button type="button" class="overview-entry-btn" @click="currentPage = 'overview'">
                  <span class="overview-entry-val">{{ overviewCourses.length }}</span>
                  <span class="overview-entry-label">课程总览 ›</span>
                </button>
                <span class="overview-entry-divider"></span>
                <button type="button" class="overview-entry-btn" @click="activeSheet = 'semester'">
                  <span class="overview-entry-val overview-entry-val--sm">{{ currentSemester.short }}</span>
                  <span class="overview-entry-label">当前学期 ›</span>
                </button>
              </div>
            </MiuixCard>

            <MiuixSmallTitle>课表常规</MiuixSmallTitle>
            <MiuixCard class="settings-card">
              <MiuixArrowPreference title="行课起始日期" summary="2026-09-07（第 1 周周一）" @click="notifyFeature('设置行课起始日期')" />
              <MiuixDivider />
              <MiuixArrowPreference title="个性化设置" summary="壁纸、课程配色自定义"
                @click="currentPage = 'personalization'" />
            </MiuixCard>

            <MiuixSmallTitle>通知与自动化</MiuixSmallTitle>
            <MiuixCard class="settings-card">
              <MiuixArrowPreference title="课前通知提醒" summary="上课前发送横幅通知课程与地点" @click="notifyFeature('课前通知提醒')" />
              <MiuixDivider />
              <MiuixArrowPreference title="同步日历日程" summary="将课表导入手机系统日历" @click="notifyFeature('同步日历日程')" />
              <MiuixDivider />
              <MiuixArrowPreference title="自动化功能" summary="上课期间自动切换为勿扰或静音" @click="notifyFeature('自动化功能')" />
              <MiuixDivider />
              <MiuixArrowPreference title="权限管理" summary="通知、日历、闹钟与后台保活权限" @click="notifyFeature('权限管理')" />
            </MiuixCard>
          </div>
        </template>

        <!-- 页面 3: 课程总览（对照真实截图） -->
        <template v-else-if="currentPage === 'overview'">
          <div class="subpage-appbar">
            <button type="button" class="appbar-icon-btn" aria-label="返回" @click="currentPage = 'settings'">
              <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                stroke-linecap="round" stroke-linejoin="round">
                <polyline points="15 18 9 12 15 6"></polyline>
              </svg>
            </button>
            <div class="subpage-title">课程总览</div>
            <button type="button" class="appbar-icon-btn" aria-label="搜索" @click="notifyFeature('搜索课程')">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                stroke-linecap="round" stroke-linejoin="round">
                <circle cx="11" cy="11" r="8"></circle>
                <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
              </svg>
            </button>
          </div>

          <div class="preview-body overview-pane">
            <MiuixCard v-for="course in overviewCourses" :key="course.id" press-feedback="sink"
              class="overview-course-card" @click="openCourse(course)">
              <div class="ov-card-inner">
                <div class="ov-header">
                  <span class="ov-color-bar" :style="{ backgroundColor: courseColorHex(course.colorIndex) }"></span>
                  <span class="ov-name">{{ course.name }}</span>
                  <span class="ov-teacher">{{ course.teacher }}</span>
                </div>

                <div class="ov-tag-row">
                  <span class="mini-tag mini-tag--purple">{{ course.category }}</span>
                  <span v-if="course.hasTheory && course.hasPractical" class="mini-tag mini-tag--green">理论 + 实践</span>
                  <span class="mini-tag mini-tag--blue">{{ course.credit }}</span>
                </div>

                <div class="ov-section-title">理论教学</div>
                <div class="ov-item-row">
                  <div class="ov-item-left">
                    <div class="ov-item-main">{{ course.dayText }}</div>
                    <div class="ov-item-sub">教室 <b>{{ course.location }}</b></div>
                  </div>
                  <span class="ov-week-pill" :style="{ backgroundColor: courseColorHex(course.colorIndex) }">
                    {{ course.weeks }}
                  </span>
                </div>

                <template v-if="course.exam">
                  <div class="ov-section-title-row">
                    <span class="ov-section-title">考试安排</span>
                    <span class="ov-section-meta">{{ course.exam.mode }}</span>
                  </div>
                  <div class="ov-item-row">
                    <div class="ov-item-left">
                      <div class="ov-item-main">{{ course.exam.date }} {{ course.exam.time }}</div>
                      <div class="ov-item-sub">{{ course.exam.location }} · {{ course.exam.seat }} · {{ course.exam.status }}</div>
                    </div>
                    <span class="ov-week-pill" :style="{ backgroundColor: courseColorHex(course.colorIndex) }">
                      第{{ course.exam.week }}周
                    </span>
                  </div>
                </template>

                <template v-if="course.score">
                  <div class="ov-section-title">课程成绩</div>
                  <div class="ov-item-row">
                    <div class="ov-score-left">
                      <b>{{ course.score }} 分</b>
                      <span class="ov-score-sub">平时 {{ course.usualScore }} · 期末 {{ course.finalScore }}</span>
                    </div>
                    <span class="ov-week-pill" :style="{ backgroundColor: courseColorHex(course.colorIndex) }">
                      绩点 {{ course.gpa }}
                    </span>
                  </div>
                </template>
              </div>
            </MiuixCard>
          </div>
        </template>

        <!-- 页面 4: 个性化设置 -->
        <template v-else-if="currentPage === 'personalization'">
          <div class="subpage-appbar">
            <button type="button" class="appbar-icon-btn" aria-label="返回" @click="currentPage = 'settings'">
              <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                stroke-linecap="round" stroke-linejoin="round">
                <polyline points="15 18 9 12 15 6"></polyline>
              </svg>
            </button>
            <div class="subpage-title">个性化设置</div>
            <span class="subpage-spacer"></span>
          </div>

          <div class="preview-body settings-pane">
            <MiuixSmallTitle>外观</MiuixSmallTitle>
            <MiuixCard class="settings-card">
              <MiuixSwitchPreference v-model="isDark" title="深色模式" summary="与官网顶栏主题实时联动" />
              <MiuixDivider />
              <div class="slider-pref-row">
                <div class="slider-pref-head">
                  <span class="slider-pref-title">课程卡片不透明度</span>
                  <span class="slider-pref-val">{{ cardAlpha }}%</span>
                </div>
                <MiuixSlider v-model="cardAlpha" :min="50" :max="100" :step="1" />
              </div>
              <MiuixDivider />
              <div class="slider-pref-row">
                <div class="slider-pref-head">
                  <span class="slider-pref-title">壁纸暗度（演示）</span>
                  <span class="slider-pref-val">{{ wallpaperDim }}%</span>
                </div>
                <MiuixSlider v-model="wallpaperDim" :min="0" :max="80" :step="1" />
              </div>
            </MiuixCard>

            <MiuixSmallTitle>默认课程配色 (16色)</MiuixSmallTitle>
            <MiuixCard class="settings-card">
              <div class="palette-grid">
                <div v-for="(c, idx) in DEFAULT_COURSE_COLORS" :key="idx" class="palette-swatch"
                  :style="{ backgroundColor: theme === 'dark' ? c.dark : c.light }"
                  :title="`色块 #${idx + 1}`"></div>
              </div>
            </MiuixCard>
          </div>
        </template>

        <!-- ===== 以下所有底部抽屉与提示均严格限定在手机屏幕内 ===== -->
        <Transition name="sheet-fade">
          <div v-if="activeSheet" class="phone-sheet-backdrop" @click.self="closeSheet">
            <!-- 抽屉 1: 选择教学周次 (4x5 网格) -->
            <div v-if="activeSheet === 'week'" class="phone-bottom-sheet">
              <div class="sheet-handle"></div>
              <div class="sheet-title">选择教学周次</div>
              <div class="week-grid">
                <button v-for="item in WEEK_META_LIST" :key="item.week" type="button"
                  :class="[
                    'week-grid-cell',
                    {
                      'week-grid-cell--selected': item.week === currentWeek,
                      'week-grid-cell--current': item.isCurrent && item.week !== currentWeek,
                      'week-grid-cell--demo': item.week === 16 || item.week === 17,
                    },
                  ]"
                  @click="selectWeek(item.week)">
                  <span class="week-grid-name">
                    <span v-if="item.isCurrent" class="week-current-dot"></span>
                    第 {{ item.week }} 周
                  </span>
                  <span class="week-grid-sub">
                    {{ item.count > 0 ? `${item.isCurrent ? '本周 · ' : ''}${item.count} 项` : '无课程' }}
                  </span>
                </button>
              </div>
            </div>

            <!-- 抽屉 2: 课程 / 考试详情 -->
            <div v-else-if="activeSheet === 'detail' && selectedCourse" class="phone-bottom-sheet">
              <div class="sheet-handle"></div>
              <div class="sheet-header-row">
                <span class="sheet-header-spacer"></span>
                <div class="sheet-title">{{ selectedCourse.isExam ? '考试详情' : '课程详情' }}</div>
                <button type="button" class="sheet-edit-btn" aria-label="编辑"
                  @click="notifyFeature('调课与配色编辑')">
                  <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                    stroke-linecap="round" stroke-linejoin="round">
                    <path d="M12 20h9"></path>
                    <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"></path>
                  </svg>
                </button>
              </div>

              <div class="detail-hero-row">
                <span class="detail-color-bar"
                  :style="{ backgroundColor: courseColorHex(selectedCourse.colorIndex) }"></span>
                <div class="detail-hero-title">{{ selectedCourse.name }}</div>
              </div>

              <div class="detail-badge-line">
                <span class="mini-tag mini-tag--purple">{{ selectedCourse.category }}</span>
                <span class="detail-badge-sub">{{ selectedCourse.dayText }}</span>
              </div>

              <div class="detail-loc-row">
                <div>
                  <div class="detail-meta-label">{{ selectedCourse.isExam ? '考试地点' : '上课地点' }}</div>
                  <div class="detail-loc-text">{{ selectedCourse.location }}</div>
                </div>
                <button type="button" class="detail-nav-circle"
                  :style="{ backgroundColor: courseColorHex(selectedCourse.colorIndex) }"
                  aria-label="步行导航" title="步行导航" @click="navigateToBuilding">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                    stroke-linecap="round" stroke-linejoin="round">
                    <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path>
                    <circle cx="12" cy="10" r="3"></circle>
                  </svg>
                </button>
              </div>

              <div class="detail-info-grid">
                <div>
                  <div class="detail-meta-label">{{ selectedCourse.isExam ? '考试时间' : '任课教师' }}</div>
                  <div class="detail-meta-val">{{ selectedCourse.isExam ? selectedCourse.timeText : selectedCourse.teacher }}</div>
                </div>
                <div>
                  <div class="detail-meta-label">{{ selectedCourse.isExam ? '座位号' : '上课时间' }}</div>
                  <div class="detail-meta-val">{{ selectedCourse.isExam ? selectedCourse.seat : selectedCourse.timeText }}</div>
                </div>
                <div>
                  <div class="detail-meta-label">{{ selectedCourse.isExam ? '课程序号' : '课程性质' }}</div>
                  <div class="detail-meta-val">{{ selectedCourse.isExam ? selectedCourse.code : selectedCourse.category }}</div>
                </div>
                <div>
                  <div class="detail-meta-label">{{ selectedCourse.isExam ? '考试情况' : '课程学分' }}</div>
                  <div class="detail-meta-val">{{ selectedCourse.isExam ? selectedCourse.status : selectedCourse.credit }}</div>
                </div>
              </div>

              <div class="detail-weeks-title">{{ selectedCourse.isExam ? '考试周次' : '行课周次' }}</div>
              <div class="detail-weeks-matrix">
                <div v-for="w in 20" :key="w"
                  :class="['matrix-week', { 'matrix-week--active': selectedCourse.activeWeeks?.includes(w) }]"
                  :style="selectedCourse.activeWeeks?.includes(w) ? { backgroundColor: courseColorHex(selectedCourse.colorIndex) } : null">
                  {{ w }}
                  <span v-if="w === currentWeek && selectedCourse.activeWeeks?.includes(w)" class="matrix-dot"></span>
                </div>
              </div>
            </div>

            <!-- 抽屉 3: 切换学期 -->
            <div v-else-if="activeSheet === 'semester'" class="phone-bottom-sheet">
              <div class="sheet-handle"></div>
              <div class="sheet-title">切换学期</div>
              <div class="semester-list">
                <button v-for="sem in SEMESTERS" :key="sem.id" type="button"
                  :class="['semester-item', { 'semester-item--active': sem.id === selectedSemesterId }]"
                  @click="selectSemester(sem)">
                  <span class="semester-name">{{ sem.label }}</span>
                  <span class="semester-code">学期代码：{{ sem.code }}</span>
                </button>
              </div>
            </div>
          </div>
        </Transition>

        <!-- 手机内轻提示 Toast -->
        <Transition name="toast-fade">
          <div v-if="toastMessage" class="phone-toast">{{ toastMessage }}</div>
        </Transition>
      </div>
    </div>
    </div>

    <div class="preview-aside">
      <h3 class="preview-aside-title">交互演示</h3>
      <p class="preview-aside-desc">
        使用示例课表数据，可直接体验查课、选周次、详情抽屉与主题切换。
      </p>
      <div class="preview-aside-actions">
        <MiuixButton :type="currentPage === 'schedule' ? 'primary' : 'default'" @click="currentPage = 'schedule'">
          课表
        </MiuixButton>
        <MiuixButton :type="currentPage === 'overview' ? 'primary' : 'default'" @click="currentPage = 'overview'">
          课程总览
        </MiuixButton>
        <MiuixButton :type="currentPage === 'settings' || currentPage === 'personalization' ? 'primary' : 'default'"
          @click="currentPage = 'settings'">
          设置
        </MiuixButton>
      </div>
    </div>
  </div>
</template>
