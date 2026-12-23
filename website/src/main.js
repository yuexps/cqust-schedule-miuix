import { createApp } from 'vue'
import 'miuix-vue/style.css'
import { setThemeMode } from 'miuix-vue'
import './styles.css'
import App from './App.vue'

// 默认跟随系统浅/深色主题
setThemeMode('system')

createApp(App).mount('#app')
