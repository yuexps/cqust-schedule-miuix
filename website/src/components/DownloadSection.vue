<script setup>
import { ref, watch } from 'vue'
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
          GitHub 与 Gitee 同步发布最新安装包，完全免费、无广告。
        </p>
      </div>

      <MiuixCard id="specs" class="download-single-card">
        <div class="download-single-inner">
          <div class="platform-tab-wrap">
            <MiuixTabRow v-model="activePlatform" :tabs="platformTabs" :contour="true" class="showcase-tabs" />
          </div>

          <template v-if="activePlatform === 0">
            <div class="download-platform-desc">
              Android 12 及以上手机下载 APK 后直接安装即可。
            </div>
            <div class="download-action-row">
              <MiuixButton type="primary" class="channel-btn"
                :title="releaseInfo.apkName ? `直链下载 ${releaseInfo.apkName}` : '从 GitHub 下载 APK'"
                @click="openDownload('github', 'android')">
                GitHub 下载 APK
              </MiuixButton>
              <MiuixButton type="primary" class="channel-btn channel-btn--gitee"
                :title="releaseInfo.apkName ? `直链下载 ${releaseInfo.apkName}` : '从 Gitee 下载 APK'"
                @click="openDownload('gitee', 'android')">
                Gitee 镜像下载
              </MiuixButton>
            </div>
          </template>

          <template v-else>
            <div class="download-platform-desc">
              下载 IPA 后，使用 Sideloadly 或 iloader 自签安装到 iPhone / iPad。
            </div>
            <div class="download-action-row">
              <MiuixButton type="primary" class="channel-btn"
                :title="releaseInfo.ipaName ? `下载 ${releaseInfo.ipaName}` : '从 GitHub 下载 IPA'"
                @click="openDownload('github', 'ios')">
                GitHub 下载 IPA
              </MiuixButton>
              <MiuixButton type="primary" class="channel-btn channel-btn--gitee"
                :title="releaseInfo.ipaName ? `下载 ${releaseInfo.ipaName}` : '从 Gitee 下载 IPA'"
                @click="openDownload('gitee', 'ios')">
                Gitee 镜像下载
              </MiuixButton>
            </div>
            <MiuixDivider class="download-inner-divider" />
            <MiuixArrowPreference title="iOS 自签安装教程" summary="含 Sideloadly / iloader 获取方式与 QQ 群文件"
              class="ios-inline-pref" @click="emit('open-ios-guide')" />
          </template>
        </div>
      </MiuixCard>

      <MiuixCard class="download-extra-card">
        <MiuixArrowPreference title="版本更新日志" summary="查看 GitHub 最新版本改动与历史发行版"
          @click="openExternal('https://github.com/yuexps/cqust-schedule-miuix/releases/latest')" />
        <MiuixDivider />
        <MiuixArrowPreference title="反馈与建议" summary="提交 Bug 或功能建议 (GitHub Issues)"
          @click="openExternal('https://github.com/yuexps/cqust-schedule-miuix/issues')" />
      </MiuixCard>
    </div>
  </section>
</template>
