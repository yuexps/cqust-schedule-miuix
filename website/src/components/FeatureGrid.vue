<script setup>
import { MiuixCard } from 'miuix-vue'

const features = [
  {
    tag: '同步课表',
    title: '校内外一键同步导入',
    body: '并行同步理论课、实验与实践安排，支持图形验证码验证；凭据加密保存在手机本地。',
  },
  {
    tag: '考试与成绩',
    title: '考场座位与绩点汇总',
    body: '考试时间、地点与座位号同步显示在对应周次课表内，课程总览支持搜索课程、查看成绩分项与绩点。',
  },
  {
    tag: '外观定制',
    title: '玻璃质感与个性外观',
    body: 'Miuix 玻璃/纯色两档材质，全屏外观编辑器支持实时预览、自定义壁纸库与原创校园涂鸦壁纸，零广告推广。',
  },
  {
    tag: '微件与提醒',
    title: '桌面小组件、自动静音与导航',
    body: '双端提供今日/今明课程桌面小组件，支持课前提醒、上课自动静音或勿扰、系统日历同步与地图步行导航。',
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
