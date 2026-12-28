<script setup>
import { ref, onMounted } from 'vue'
import { MiuixCard, MiuixArrowPreference, MiuixDivider, MiuixButton, MiuixSmallTitle } from 'miuix-vue'

const emit = defineEmits(['back'])

const INSTALLER_FALLBACK_URL = 'https://github.com/yuexps/cqust-schedule-miuix/releases'
const installerUrl = ref(INSTALLER_FALLBACK_URL)
const installerSummary = ref('自动下载并签名安装 · GitHub Releases')

onMounted(async () => {
  try {
    const res = await fetch('https://cqust.msfxp.top/installer-latest.json')
    if (!res.ok) return
    const data = await res.json()
    if (data?.download_url) installerUrl.value = data.download_url
    if (data?.version) {
      const ver = String(data.version).replace(/^v/i, '')
      installerSummary.value = `自动下载并签名安装 · v${ver}`
    }
  } catch {
    // 静态回退到 GitHub Releases
  }
})

const steps = [
  {
    num: 1,
    title: '下载 IPA 安装包',
    desc: '返回下载页切换到 iOS，从 GitHub 或 Gitee 下载最新版 .ipa 文件到电脑。',
  },
  {
    num: 2,
    title: '准备签名工具与数据线',
    desc: '安装上方的 Sideloadly 或 iloader，用数据线连接 iPhone，手机上点击「信任此电脑」。',
  },
  {
    num: 3,
    title: '导入 IPA 并签名安装',
    desc: '把 .ipa 文件拖入签名工具，输入 Apple ID 完成签名，等待应用安装到桌面。',
  },
  {
    num: 4,
    title: '信任证书与开启开发者模式',
    desc: '在手机「设置 → 通用 → VPN 与设备管理」中信任证书；iOS 16 及以上还需在「隐私与安全性」里开启「开发者模式」。',
  },
]

function openExternal(url) {
  window.open(url, '_blank', 'noopener')
}
</script>

<template>
  <section class="tile-section view-section">
    <div class="section-inner ios-guide-container">
      <div class="ios-back-row">
        <MiuixButton type="default" class="ios-back-btn" @click="emit('back')">
          <span class="ios-back-inner">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"
              stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="15 18 9 12 15 6"></polyline>
            </svg>
            <span>返回下载</span>
          </span>
        </MiuixButton>
      </div>

      <div class="section-head">
        <h2 class="section-title">iOS 自签安装教程</h2>
        <p class="section-desc">
          iOS 版本暂未上架 App Store，使用电脑和免费 Apple ID 即可完成安装。
        </p>
      </div>

      <MiuixSmallTitle class="ios-section-label">工具获取（官方渠道与群文件）</MiuixSmallTitle>
      <MiuixCard class="ios-guide-card">
        <MiuixArrowPreference title="课表 iOS 安装器 (Windows)" :summary="installerSummary"
          @click="openExternal(installerUrl)" />
        <MiuixDivider />
        <MiuixArrowPreference title="Sideloadly 官网" summary="Windows / macOS 常用自签工具 · sideloadly.io"
          @click="openExternal('https://sideloadly.io/')" />
        <MiuixDivider />
        <MiuixArrowPreference title="iloader (GitHub)" summary="开源跨平台签名安装工具 · github.com/nab138/iloader"
          @click="openExternal('https://github.com/nab138/iloader')" />
        <MiuixDivider />
        <MiuixArrowPreference title="QQ 交流群 (767082393)" summary="群文件已备好常用工具，遇到问题也可直接问群友"
          @click="openExternal('https://qm.qq.com/q/doaRWwSe7C')" />
      </MiuixCard>

      <MiuixSmallTitle class="ios-section-label">安装步骤</MiuixSmallTitle>
      <MiuixCard class="ios-guide-card">
        <div class="ios-guide-steps">
          <div v-for="step in steps" :key="step.num" class="ios-guide-step-row">
            <span class="ios-step-num ios-step-num--lg">{{ step.num }}</span>
            <div class="ios-guide-step-content">
              <h3 class="ios-guide-step-title">{{ step.title }}</h3>
              <p class="ios-guide-step-desc">{{ step.desc }}</p>
            </div>
          </div>
        </div>
      </MiuixCard>

      <MiuixSmallTitle class="ios-section-label">常见问题</MiuixSmallTitle>
      <MiuixCard class="ios-guide-card">
        <div class="ios-faq-list">
          <div class="ios-faq-item">
            <div class="ios-faq-q">7 天到期打不开怎么办？</div>
            <div class="ios-faq-a">免费 Apple ID 证书有效期为 7 天，重新连接电脑用同一 Apple ID 覆盖续签即可，已同步的课表不会丢失。</div>
          </div>
          <MiuixDivider />
          <div class="ios-faq-item">
            <div class="ios-faq-q">提示「未受信任的开发者」？</div>
            <div class="ios-faq-a">前往「设置 → 通用 → VPN 与设备管理」，找到你的 Apple ID 证书并点击「信任」。</div>
          </div>
          <MiuixDivider />
          <div class="ios-faq-item">
            <div class="ios-faq-q">「纯净版」和「含桌面小组件版」有什么区别？</div>
            <div class="ios-faq-a">纯净版不含小组件，免费 Apple ID 自签兼容性最好；含小组件版内置今日/今明课程小组件，需签名工具保留小组件扩展并支持 App Group 才能正常显示课表。</div>
          </div>
          <MiuixDivider />
          <div class="ios-faq-item">
            <div class="ios-faq-q">设置里找不到「开发者模式」？</div>
            <div class="ios-faq-a">需先完成一次 IPA 安装后，该开关才会在「设置 → 隐私与安全性」底部出现。</div>
          </div>
        </div>
      </MiuixCard>
    </div>
  </section>
</template>
