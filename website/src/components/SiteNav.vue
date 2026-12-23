<script setup>
import { useTheme, setThemeMode, MiuixButton, MiuixIconButton } from 'miuix-vue'

defineProps({
  currentRoute: {
    type: String,
    required: true,
  },
})

const emit = defineEmits(['navigate'])

const faviconUrl = `${import.meta.env.BASE_URL}assets/favicon.svg`
const { theme } = useTheme()

const navItems = [
  { key: 'home', label: '概览' },
  { key: 'preview', label: '预览' },
  { key: 'about', label: '关于' },
]

function toggleTheme() {
  setThemeMode(theme.value === 'dark' ? 'light' : 'dark')
}

function openGithub() {
  window.open('https://github.com/yuexps/cqust-schedule-miuix', '_blank', 'noopener')
}
</script>

<template>
  <header class="site-nav">
    <div class="site-nav-container">
      <a href="#/" class="site-nav-brand" @click.prevent="emit('navigate', 'home')">
        <img class="brand-logo-icon" :src="faviconUrl" width="24" height="24" alt="重科课表图标">
        <span>重科课表</span>
      </a>

      <nav class="site-nav-menu" aria-label="主导航">
        <button v-for="item in navItems" :key="item.key" type="button"
          :class="['site-nav-tab', { 'site-nav-tab--active': currentRoute === item.key }]"
          @click="emit('navigate', item.key)">
          {{ item.label }}
        </button>
      </nav>

      <div class="site-nav-actions">
        <MiuixIconButton aria-label="GitHub 仓库" title="GitHub 仓库" class="theme-toggle-btn" @click="openGithub">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor">
            <path fill-rule="evenodd" clip-rule="evenodd"
              d="M12 2C6.477 2 2 6.484 2 12.017c0 4.425 2.865 8.18 6.839 9.504.5.092.682-.217.682-.483 0-.237-.008-.868-.013-1.703-2.782.605-3.369-1.343-3.369-1.343-.454-1.158-1.11-1.466-1.11-1.466-.908-.62.069-.608.069-.608 1.003.07 1.53 1.032 1.53 1.032.892 1.53 2.341 1.088 2.91.832.092-.647.35-1.088.636-1.338-2.22-.253-4.555-1.113-4.555-4.951 0-1.093.39-1.988 1.029-2.688-.103-.253-.446-1.272.098-2.65 0 0 .84-.27 2.75 1.026A9.564 9.564 0 0112 6.844c.85.004 1.705.115 2.504.337 1.909-1.296 2.747-1.027 2.747-1.027.546 1.379.202 2.398.1 2.651.64.7 1.028 1.595 1.028 2.688 0 3.848-2.339 4.695-4.566 4.943.359.309.678.92.678 1.855 0 1.338-.012 2.419-.012 2.747 0 .268.18.58.688.482A10.019 10.019 0 0022 12.017C22 6.484 17.522 2 12 2z">
            </path>
          </svg>
        </MiuixIconButton>

        <MiuixIconButton :aria-label="theme === 'dark' ? '切换浅色模式' : '切换深色模式'"
          :title="theme === 'dark' ? '切换浅色模式' : '切换深色模式'" class="theme-toggle-btn" @click="toggleTheme">
          <svg v-if="theme === 'dark'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="4"></circle>
            <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l1.41 1.41"></path>
          </svg>
          <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path>
          </svg>
        </MiuixIconButton>

        <MiuixButton type="primary" class="btn-nav-download" @click="emit('navigate', 'download')">
          下载
        </MiuixButton>
      </div>
    </div>
  </header>
</template>
