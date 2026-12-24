<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { MiuixTabRow, MiuixDialog, MiuixButton, MiuixNavigationBar, MiuixSnackbarHost } from 'miuix-vue'
import SiteNav from './components/SiteNav.vue'
import AppPreviewPhone from './components/AppPreviewPhone.vue'
import ScreenshotGallery from './components/ScreenshotGallery.vue'
import FeatureGrid from './components/FeatureGrid.vue'
import DownloadSection from './components/DownloadSection.vue'
import IosGuideView from './components/IosGuideView.vue'
import AboutView from './components/AboutView.vue'

const faviconUrl = `${import.meta.env.BASE_URL}assets/favicon.svg`
const VALID_ROUTES = ['home', 'preview', 'download', 'ios-guide', 'about']
const MAIN_TABS = ['home', 'preview', 'about']

const mobileNavItems = [
  { label: '概览' },
  { label: '预览' },
  { label: '关于' },
]

function detectDefaultPlatform() {
  return /iPhone|iPad|iPod/i.test(navigator.userAgent || '') ? 'ios' : 'android'
}

function parseHashState() {
  const cleaned = window.location.hash.replace(/^#\/?/, '')
  const [rawRoute, rawQuery = ''] = cleaned.split('?')
  const route = VALID_ROUTES.includes(rawRoute) ? rawRoute : 'home'
  const params = new URLSearchParams(rawQuery)
  const platformParam = (params.get('platform') || '').toLowerCase()
  const platform = platformParam === 'ios' || platformParam === 'android'
    ? platformParam
    : detectDefaultPlatform()
  return { route, platform }
}

const initialHashState = parseHashState()
const currentRoute = ref(initialHashState.route)
const downloadPlatform = ref(initialHashState.platform)

const mobileNavIndex = computed({
  get: () => {
    const idx = MAIN_TABS.indexOf(currentRoute.value)
    return idx >= 0 ? idx : -1
  },
  set: (idx) => {
    if (MAIN_TABS[idx]) navigate(MAIN_TABS[idx])
  },
})

function navigate(route, options = {}) {
  const target = VALID_ROUTES.includes(route) ? route : 'home'
  if (options.platform === 'ios' || options.platform === 'android') {
    downloadPlatform.value = options.platform
  }
  currentRoute.value = target
  const targetHash = target === 'home' ? '#/' : `#/${target}`
  if (window.location.hash !== targetHash) {
    window.location.hash = targetHash
  }
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function handleHashChange() {
  const next = parseHashState()
  currentRoute.value = next.route
  downloadPlatform.value = next.platform
  window.scrollTo({ top: 0, behavior: 'instant' })
}

const showcaseTabs = ['交互预览', '真机截图']
const activeShowcaseTab = ref(0)

const lightboxOpen = ref(false)
const lightboxItem = ref(null)

function openLightbox(item) {
  lightboxItem.value = item
  lightboxOpen.value = true
}

function handleLightboxKeydown(e) {
  if (e.key === 'Escape') lightboxOpen.value = false
}

onMounted(() => {
  window.addEventListener('hashchange', handleHashChange)
  window.addEventListener('keydown', handleLightboxKeydown)
})

onUnmounted(() => {
  window.removeEventListener('hashchange', handleHashChange)
  window.removeEventListener('keydown', handleLightboxKeydown)
})
</script>

<template>
  <div class="page-shell">
    <SiteNav :current-route="currentRoute" @navigate="navigate" />

    <main class="view-main">
      <Transition name="view-fade" mode="out-in">
        <!-- 视图 1: 概览 -->
        <div v-if="currentRoute === 'home'" key="home" class="view-pane">
          <section class="tile-section hero-section hero-home">
            <img :src="faviconUrl" width="64" height="64" alt="重科课表图标" class="hero-app-icon">
            <h1 class="hero-title">重科课表</h1>
            <p class="hero-tagline">
              重庆科技大学开源课表应用，支持课表、考试与成绩查询，校外免连 VPN 一键同步。
            </p>
            <div class="hero-cta-row">
              <MiuixButton type="primary" class="hero-cta-btn" @click="navigate('download')">
                下载安装
              </MiuixButton>
              <MiuixButton type="default" class="hero-cta-btn" @click="navigate('preview')">
                在线预览
              </MiuixButton>
            </div>
          </section>

          <FeatureGrid />
        </div>

        <!-- 视图 2: 预览 -->
        <section v-else-if="currentRoute === 'preview'" key="preview" class="tile-section view-section">
          <div class="showcase-tab-wrap">
            <MiuixTabRow v-model="activeShowcaseTab" :tabs="showcaseTabs" :contour="true" class="showcase-tabs" />
          </div>

          <AppPreviewPhone v-if="activeShowcaseTab === 0" />
          <ScreenshotGallery v-else @open-lightbox="openLightbox" />
        </section>

        <!-- 视图 3: 下载 -->
        <DownloadSection v-else-if="currentRoute === 'download'" key="download"
          :initial-platform="downloadPlatform" @open-ios-guide="navigate('ios-guide')" />

        <!-- 视图 4: iOS 自签教程（仅从下载 -> iOS 进入） -->
        <IosGuideView v-else-if="currentRoute === 'ios-guide'" key="ios-guide"
          @back="navigate('download', { platform: 'ios' })" />

        <!-- 视图 5: 关于 -->
        <AboutView v-else key="about" />
      </Transition>
    </main>

    <footer class="global-mini-footer">
      <div class="global-mini-footer-inner">
        <span>© 2026 yuexps</span>
        <span>仅供技术学习交流，请勿滥用</span>
      </div>
    </footer>

    <!-- 手机端底部 3-Tab 导航（与顶栏一致，下载统一由右上角主按钮进入） -->
    <div class="mobile-bottom-nav">
      <MiuixNavigationBar v-model="mobileNavIndex" :items="mobileNavItems">
        <template #icon="{ index, selected }">
          <svg v-if="index === 0" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            :stroke-width="selected ? 2.2 : 1.8" stroke-linecap="round" stroke-linejoin="round">
            <path d="M3 9.5L12 3l9 6.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"></path>
          </svg>
          <svg v-else-if="index === 1" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            :stroke-width="selected ? 2.2 : 1.8" stroke-linecap="round" stroke-linejoin="round">
            <rect x="6" y="2" width="12" height="20" rx="3"></rect>
            <line x1="12" y1="18" x2="12.01" y2="18"></line>
          </svg>
          <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            :stroke-width="selected ? 2.2 : 1.8" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="9"></circle>
            <line x1="12" y1="11" x2="12" y2="16"></line>
            <line x1="12" y1="8" x2="12.01" y2="8"></line>
          </svg>
        </template>
      </MiuixNavigationBar>
    </div>

    <MiuixDialog v-model="lightboxOpen" :title="lightboxItem?.title || '截图预览'">
      <div v-if="lightboxItem" class="lightbox-dialog-body">
        <img :src="lightboxItem.src" :alt="lightboxItem.alt" class="lightbox-dialog-img">
        <p class="lightbox-dialog-caption">{{ lightboxItem.caption }}</p>
        <MiuixButton type="default" class="lightbox-close-btn" @click="lightboxOpen = false">关闭</MiuixButton>
      </div>
    </MiuixDialog>

    <MiuixSnackbarHost />
  </div>
</template>
