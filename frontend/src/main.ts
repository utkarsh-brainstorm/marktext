import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'

import './assets/styles/index.css'

console.log('[MarkText] Bootstrapping Vue application...')

const app = createApp(App)
const pinia = createPinia()

app.config.errorHandler = (err: any, instance, info) => {
  console.error('[Vue App Error]', err, info)
  const box = document.getElementById('debug-error-box') || document.createElement('div')
  box.id = 'debug-error-box'
  box.style.cssText = 'position:fixed;top:0;left:0;right:0;bottom:0;background:#990000;color:#fff;padding:20px;font-family:monospace;font-size:13px;z-index:999999;overflow:auto;white-space:pre-wrap;'
  box.innerText = '=== Vue Runtime Error ===\n\n' + (err?.stack || err?.message || String(err)) + '\n\nComponent Info: ' + info
  document.body.appendChild(box)
}

app.use(pinia)
app.use(ElementPlus)

app.mount('#app')
console.log('[MarkText] Vue mounted successfully')
