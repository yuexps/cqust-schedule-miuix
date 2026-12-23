<script setup>
const emit = defineEmits(['open-lightbox'])

const screenshots = [
  {
    src: `${import.meta.env.BASE_URL}assets/screenshot-schedule.jpg`,
    title: '周课表主视图',
    subtitle: '全周排课直观掌控 · 教师地点与调课标记一目了然',
    alt: '重科课表周课表主视图真实截图',
    caption: '周课表主视图：遵循 Miuix 视觉语言，时间轴与地点一目了然，支持平滑周次切换与调课标记',
  },
  {
    src: `${import.meta.env.BASE_URL}assets/screenshot-settings.jpg`,
    title: '设置与自动化',
    subtitle: '课前横幅 · 课中免打扰 · 系统日历与壁纸定制',
    alt: '重科课表设置与自动化真实截图',
    caption: '设置与自动化：支持个性化壁纸裁剪、课前横幅提醒、课中自动免打扰与系统日历同步',
  },
]
</script>

<template>
  <div class="screenshot-showcase-dual">
    <div v-for="item in screenshots" :key="item.src" class="screenshot-card" @click="emit('open-lightbox', item)">
      <div class="screenshot-card-header">
        <div class="screenshot-card-title">{{ item.title }}</div>
        <div class="screenshot-card-subtitle">{{ item.subtitle }}</div>
      </div>
      <div class="phone-mockup">
        <div class="phone-screen">
          <img :src="item.src" :alt="item.alt" class="screenshot-img" loading="lazy">
        </div>
      </div>
    </div>
  </div>
</template>
