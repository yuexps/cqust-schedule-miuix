<script setup>
import { MiuixCard, MiuixArrowPreference, MiuixDivider, MiuixSmallTitle } from 'miuix-vue'
import { useLatestRelease } from '../composables/useLatestRelease'

const faviconUrl = `${import.meta.env.BASE_URL}assets/favicon.svg`
const { versionText } = useLatestRelease()

function openExternal(url) {
  window.open(url, '_blank', 'noopener')
}
</script>

<template>
  <section class="tile-section view-section about-section">
    <div class="section-inner about-container">
      <MiuixCard class="about-brand-card">
        <div class="about-brand-inner">
          <img :src="faviconUrl" width="60" height="60" alt="重科课表图标" class="about-app-icon">
          <div class="about-brand-name">重科课表</div>
          <div v-if="versionText" class="hero-eyebrow about-version-pill">{{ versionText }}</div>
          <p class="about-brand-desc">
            专为重庆科技大学同学打造的开源课表应用
          </p>
        </div>
      </MiuixCard>

      <MiuixSmallTitle class="ios-section-label">项目与交流</MiuixSmallTitle>
      <MiuixCard class="ios-guide-card">
        <MiuixArrowPreference title="GitHub 仓库" summary="yuexps/cqust-schedule-miuix"
          @click="openExternal('https://github.com/yuexps/cqust-schedule-miuix')" />
        <MiuixDivider />
        <MiuixArrowPreference title="Gitee 镜像" summary="国内访问更稳定"
          @click="openExternal('https://gitee.com/yuexps/cqust-schedule-miuix')" />
        <MiuixDivider />
        <MiuixArrowPreference title="B站（yuexps）" summary="作者个人空间"
          @click="openExternal('https://space.bilibili.com/390288930')" />
        <MiuixDivider />
        <MiuixArrowPreference title="QQ 交流群 (767082393)" summary="日常答疑与获取安装工具"
          @click="openExternal('https://qm.qq.com/q/doaRWwSe7C')" />
      </MiuixCard>

      <MiuixSmallTitle class="ios-section-label">免责声明</MiuixSmallTitle>
      <MiuixCard class="ios-guide-card">
        <div class="about-disclaimer-inner">
          <p>
            本项目由个人维护，非重庆科技大学官方。应用无自建服务器，不收集、不上传任何学号、密码或课表数据，所有凭据均加密保存在你的手机本地。
          </p>
          <p class="about-disclaimer-sub">
            课表、考试与成绩请以学校教务处官方通知为准。严禁用于高频请求、批量爬取、攻击教务系统或任何商业用途；如相关单位认为存在不妥，请联系作者配合修改或下架。
          </p>
        </div>
      </MiuixCard>
    </div>
  </section>
</template>
