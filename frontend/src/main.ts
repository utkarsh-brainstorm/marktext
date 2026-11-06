import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import App from './App.vue'

import './assets/styles/index.css'

console.log('[MarkText] Bootstrapping Vue application...')

const app = createApp(App)
const pinia = createPinia()

app.config.errorHandler = (err: any, instance, info) => {
  console.error('[Vue App Error]', err, info)
  if (typeof (window as any).showDebugError === 'function') {
    (window as any).showDebugError('[Vue Error] ' + (err?.stack || err?.message || String(err)))
  }
}

app.use(pinia)
app.use(ElementPlus)

app.mount('#app')
console.log('[MarkText] Vue mounted successfully')
