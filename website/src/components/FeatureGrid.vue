<script setup>
import { MiuixCard } from 'miuix-vue'

const features = [
  {
    tag: '同步课表',
    title: '校外免连 VPN 一键导入',
    body: '登录统一身份认证即可同步理论课、实验与实践安排，凭据加密保存在手机本地。',
  },
  {
    tag: '考试与成绩',
    title: '考场座位与绩点汇总',
    body: '考试时间、地点与座位号同步显示在对应周次课表内，课程总览可查看成绩分项与绩点。',
  },
  {
    tag: '外观定制',
    title: '无广告、零弹窗推广',
    body: '支持自定义课表壁纸、卡片不透明度与 16 色课程配色，并提供桌面小组件随时查课。',
  },
  {
    tag: '提醒与导航',
    title: '自动静音、日历与导航',
    body: '课前横幅提醒、上课自动静音或勿扰，支持同步至系统日历、临时调课及高德/百度/腾讯地图导航。',
  },
]
</script>

<template>
  <section id="features" class="tile-section tile-parchment">
    <div class="section-inner">
      <div class="features-grid">
        <MiuixCard v-for="item in features" :key="item.tag" press-feedback="sink" class="utility-card">
          <div class="utility-card-inner utility-card-inner--compact">
            <div class="card-tag">{{ item.tag }}</div>
            <h3 class="card-title">{{ item.title }}</h3>
            <p class="card-body">{{ item.body }}</p>
          </div>
        </MiuixCard>
      </div>
    </div>
  </section>
</template>
