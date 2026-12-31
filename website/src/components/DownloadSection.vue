<script setup>
import { ref, computed, watch } from 'vue'
import { MiuixCard, MiuixButton, MiuixTabRow, MiuixDivider, MiuixArrowPreference } from 'miuix-vue'
import { useLatestRelease } from '../composables/useLatestRelease'

const props = defineProps({
  initialPlatform: {
    type: String,
    default: 'android',
  },
})

const emit = defineEmits(['open-ios-guide'])

const { releaseInfo, versionText, openDownload } = useLatestRelease()

const platformTabs = ['Android', 'iOS']
const activePlatform = ref(props.initialPlatform === 'ios' ? 1 : 0)
const selectedAndroidVariant = ref('default') // 'default' | 'x86'
const selectedIosVariant = ref('default') // 'default' | 'widget'

const isIos = computed(() => activePlatform.value === 1)
const isInAppBrowser = computed(() => /MicroMessenger|QQ\//i.test(navigator.userAgent || ''))

const androidVariants = computed(() => {
  const list = [
    {
      key: 'default',
      label: 'arm64-v8a',
      badge: '推荐',
      desc: '绝大多数 Android 13 及以上手机真机',
      name: releaseInfo.value.apkName,
      sizeText: releaseInfo.value.apkSizeText,
      sha256: releaseInfo.value.apkSha256,
    },
  ]
  if (releaseInfo.value.hasApkX86Asset) {
    list.push({
      key: 'x86',
      label: 'x86_64',
      badge: '',
      desc: '电脑模拟器等 x86_64 架构设备',
      name: releaseInfo.value.apkX86Name,
      sizeText: releaseInfo.value.apkX86SizeText,
      sha256: releaseInfo.value.apkX86Sha256,
    })
  }
  return list
})

const iosVariants = computed(() => {
  const list = [
    {
      key: 'default',
      label: '纯净自签版',
      badge: '推荐',
      desc: '兼容 Sideloadly / iloader 等常规自签工具',
      name: releaseInfo.value.ipaName,
      sizeText: releaseInfo.value.ipaSizeText,
      sha256: releaseInfo.value.ipaSha256,
    },
  ]
  if (releaseInfo.value.hasIpaWidgetAsset) {
    list.push({
      key: 'widget',
      label: '含桌面小组件版',
      badge: '',
      desc: '需签名环境支持 App Group 才能共享课表数据',
      name: releaseInfo.value.ipaWidgetName,
      sizeText: releaseInfo.value.ipaWidgetSizeText,
      sha256: releaseInfo.value.ipaWidgetSha256,
    })
  }
  return list
})

const activeVariants = computed(() => (isIos.value ? iosVariants.value : androidVariants.value))

const currentVariantKey = computed({
  get: () => (isIos.value ? selectedIosVariant.value : selectedAndroidVariant.value),
  set: (val) => {
    if (isIos.value) selectedIosVariant.value = val
    else selectedAndroidVariant.value = val
  },
})

const selectedVariant = computed(() =>
  activeVariants.value.find((item) => item.key === currentVariantKey.value) || activeVariants.value[0],
)

const currentMetaText = computed(() =>
  [selectedVariant.value?.name, selectedVariant.value?.sizeText].filter(Boolean).join(' · '),
)

const isShaCopied = ref(false)
let copyResetTimer = null

const currentSha256 = computed(() => selectedVariant.value?.sha256 || '')
const shortSha256 = computed(() =>
  currentSha256.value ? currentSha256.value.slice(0, 8) : '',
)

async function copySha256() {
  if (!currentSha256.value || !navigator.clipboard?.writeText) return
  try {
    await navigator.clipboard.writeText(currentSha256.value)
    isShaCopied.value = true
    if (copyResetTimer) clearTimeout(copyResetTimer)
    copyResetTimer = setTimeout(() => {
      isShaCopied.value = false
    }, 1500)
  } catch {
    // 剪贴板不可用时静默忽略
  }
}

watch([activePlatform, currentVariantKey], () => {
  isShaCopied.value = false
})

function openExternal(url) {
  window.open(url, '_blank', 'noopener')
}

watch(
  () => props.initialPlatform,
  (val) => {
    activePlatform.value = val === 'ios' ? 1 : 0
  },
)
</script>

<template>
  <section id="download" class="tile-section view-section">
    <div class="section-inner">
      <div class="section-head">
        <div v-if="versionText" class="hero-eyebrow">{{ versionText }}</div>
        <h2 class="section-title">下载重科课表</h2>
        <p class="section-desc">
          完全免费、开源无广告，选择你的设备与版本下载安装。
        </p>
      </div>

      <div v-if="isInAppBrowser" class="download-inapp-tip">
        检测到当前在微信 / QQ 内置浏览器中打开，请点击右上角「在浏览器中打开」后再下载安装包。
      </div>

      <MiuixCard id="specs" class="download-single-card">
        <div class="download-single-inner">
          <div class="platform-tab-wrap">
            <MiuixTabRow v-model="activePlatform" :tabs="platformTabs" :contour="true" class="showcase-tabs" />
          </div>

          <div class="variant-list" role="radiogroup" :aria-label="isIos ? '选择 iOS 版本' : '选择 Android 架构'">
            <button
              v-for="item in activeVariants"
              :key="item.key"
              type="button"
              role="radio"
              :aria-checked="currentVariantKey === item.key"
              :class="['variant-item', { 'variant-item--active': currentVariantKey === item.key }]"
              @click="currentVariantKey = item.key"
            >
              <span class="variant-radio" aria-hidden="true"></span>
              <span class="variant-body">
                <span class="variant-head">
                  <span class="variant-label">{{ item.label }}</span>
                  <span v-if="item.badge" class="variant-badge">{{ item.badge }}</span>
                </span>
                <span class="variant-desc">{{ item.desc }}</span>
              </span>
              <span v-if="item.sizeText" class="variant-size">{{ item.sizeText }}</span>
            </button>
          </div>

          <div class="download-action-row">
            <MiuixButton type="primary" class="channel-btn channel-btn--gitee"
              :title="currentMetaText || '从 Gitee 镜像下载'"
              @click="openDownload('gitee', isIos ? 'ios' : 'android', currentVariantKey)">
              <span class="channel-btn-content">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M11.984 0A12 12 0 0 0 0 12a12 12 0 0 0 12 12 12 12 0 0 0 12-12A12 12 0 0 0 12 0a12 12 0 0 0-.016 0zm6.09 5.333c.328 0 .593.266.592.593v1.482a.594.594 0 0 1-.593.592H9.777c-.982 0-1.778.796-1.778 1.778v5.63c0 .327.266.592.593.592h5.63c.982 0 1.778-.796 1.778-1.778v-.296a.593.593 0 0 0-.592-.593h-4.15a.592.592 0 0 1-.592-.592v-1.482a.593.593 0 0 1 .593-.592h6.815c.327 0 .593.265.593.592v3.408a4 4 0 0 1-4 4H5.926a.593.593 0 0 1-.593-.593V9.778a4.444 4.444 0 0 1 4.445-4.444h8.296z"/>
                </svg>
                <span>Gitee 镜像下载</span>
              </span>
            </MiuixButton>
            <MiuixButton type="primary" class="channel-btn"
              :title="currentMetaText || '从 GitHub 下载'"
              @click="openDownload('github', isIos ? 'ios' : 'android', currentVariantKey)">
              <span class="channel-btn-content">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path fill-rule="evenodd" clip-rule="evenodd"
                    d="M12 2C6.477 2 2 6.484 2 12.017c0 4.425 2.865 8.18 6.839 9.504.5.092.682-.217.682-.483 0-.237-.008-.868-.013-1.703-2.782.605-3.369-1.343-3.369-1.343-.454-1.158-1.11-1.466-1.11-1.466-.908-.62.069-.608.069-.608 1.003.07 1.53 1.032 1.53 1.032.892 1.53 2.341 1.088 2.91.832.092-.647.35-1.088.636-1.338-2.22-.253-4.555-1.113-4.555-4.951 0-1.093.39-1.988 1.029-2.688-.103-.253-.446-1.272.098-2.65 0 0 .84-.27 2.75 1.026A9.564 9.564 0 0112 6.844c.85.004 1.705.115 2.504.337 1.909-1.296 2.747-1.027 2.747-1.027.546 1.379.202 2.398.1 2.651.64.7 1.028 1.595 1.028 2.688 0 3.848-2.339 4.695-4.566 4.943.359.309.678.92.678 1.855 0 1.338-.012 2.419-.012 2.747 0 .268.18.58.688.482A10.019 10.019 0 0022 12.017C22 6.484 17.522 2 12 2z" />
                </svg>
                <span>GitHub 下载</span>
              </span>
            </MiuixButton>
          </div>

          <div v-if="selectedVariant?.name || currentSha256" class="download-meta-line">
            <span v-if="selectedVariant?.name">{{ selectedVariant.name }}</span>
            <template v-if="currentSha256">
              <span v-if="selectedVariant?.name" class="download-meta-sep"> · </span>
              <button
                type="button"
                class="download-sha-btn"
                :title="`点击复制完整 sha256：${currentSha256}`"
                @click="copySha256"
              >
                {{ isShaCopied ? '已复制 sha256' : `sha256: ${shortSha256}` }}
              </button>
            </template>
          </div>

          <template v-if="isIos">
            <MiuixDivider class="download-inner-divider" />
            <MiuixArrowPreference title="iOS 自签安装教程" summary="含 Sideloadly / iloader 获取方式与双版本说明"
              class="ios-inline-pref" @click="emit('open-ios-guide')" />
          </template>
        </div>
      </MiuixCard>

      <MiuixCard class="download-extra-card">
        <MiuixArrowPreference title="版本更新日志"
          class="release-notes-pref"
          :summary="releaseInfo.body || '查看 GitHub 最新版本改动与历史发行版'"
          @click="openExternal('https://github.com/yuexps/cqust-schedule-miuix/releases/latest')" />
        <MiuixDivider />
        <MiuixArrowPreference title="反馈与建议" summary="提交 Bug 或功能建议 (GitHub Issues)"
          @click="openExternal('https://github.com/yuexps/cqust-schedule-miuix/issues')" />
      </MiuixCard>
    </div>
  </section>
</template>
