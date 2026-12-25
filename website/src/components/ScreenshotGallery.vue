<script setup>
const emit = defineEmits(['open-lightbox'])

const base = import.meta.env.BASE_URL
const screenshots = [
  {
    src: `${base}assets/screenshot-schedule.jpg`,
    title: '周课表主视图',
    subtitle: '理论课、实践与考试座位一目了然',
    alt: '重科课表周课表主视图真实截图',
    caption: '周课表主视图：同步展示理论课、实验与考试安排及座位号，支持平滑周次切换',
  },
  {
    src: `${base}assets/screenshot-detail.jpg`,
    title: '课程详情',
    subtitle: '教室步行导航与行课周次矩阵',
    alt: '重科课表课程详情真实截图',
    caption: '课程详情抽屉：直观查看地点、教师、学分、人数与周次分布，一键唤起地图步行导航',
  },
  {
    src: `${base}assets/screenshot-weeks.jpg`,
    title: '选择教学周次',
    subtitle: '4×5 网格直观切换全学期',
    alt: '重科课表选择教学周次真实截图',
    caption: '选择教学周次：高亮当前教学周并统计每周排课数量，点击即可快速跳转',
  },
  {
    src: `${base}assets/screenshot-overview.jpg`,
    title: '课程总览',
    subtitle: '考场座位、成绩分项与绩点汇总',
    alt: '重科课表课程总览真实截图',
    caption: '课程总览：集中查看本学期所有课程、考试时间地点、平时/期末成绩与 GPA',
  },
  {
    src: `${base}assets/screenshot-theme.jpg`,
    title: '外观编辑器',
    subtitle: '原创校园涂鸦壁纸实时预览',
    alt: '重科课表外观编辑器真实截图',
    caption: '外观编辑器：支持自定义壁纸、卡片不透明度与配色，所见即所得',
  },
  {
    src: `${base}assets/screenshot-settings.jpg`,
    title: '设置与自动化',
    subtitle: '课前横幅 · 日历同步 · 自动勿扰',
    alt: '重科课表设置与自动化真实截图',
    caption: '设置与自动化：支持课前横幅提醒、同步系统日历、课中自动切换勿扰/静音与桌面微件',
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
