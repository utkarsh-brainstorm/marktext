import { defineStore } from 'pinia'
import type { EditorSettings } from '@shared/types'

const LOCAL_STORAGE_KEY = 'marktext_preferences_v2'
const LEGACY_STORAGE_KEY = 'marktext_preferences'
const ZOOM_STORAGE_KEY = 'marktext_canvas_zoom'

export interface ThemeMeta {
  id: string
  name: string
  dark: boolean
  bg: string
  sb: string
  accent: string
  fg: string
}

export const THEMES: ThemeMeta[] = [
  // Dark themes
  { id: 'one-dark', name: 'One Dark', dark: true, bg: '#282c34', sb: '#24282f', accent: '#4d78cc', fg: '#9da5b4' },
  { id: 'material-dark', name: 'Material Dark', dark: true, bg: '#34393f', sb: '#272d34', accent: '#f48237', fg: '#abb2bf' },
  { id: 'ayu-dark', name: 'Ayu Dark', dark: true, bg: '#0a0e14', sb: '#070a0e', accent: '#39bae6', fg: '#b3b1ad' },
  { id: 'ayu-mirage', name: 'Ayu Mirage', dark: true, bg: '#1f2430', sb: '#1b1f2a', accent: '#ffcc66', fg: '#cbccc6' },
  { id: 'catppuccin-mocha', name: 'Catppuccin Mocha', dark: true, bg: '#1e1e2e', sb: '#1b1b29', accent: '#89b4fa', fg: '#cdd6f4' },
  { id: 'cyberdream', name: 'Cyberdream', dark: true, bg: '#16181a', sb: '#121416', accent: '#5ea1ff', fg: '#ffffff' },
  { id: 'dark', name: 'Dark', dark: true, bg: '#282828', sb: '#232323', accent: '#409eff', fg: '#cccccc' },
  { id: 'dracula', name: 'Dracula', dark: true, bg: '#282a36', sb: '#242631', accent: '#bd93f9', fg: '#f8f8f2' },
  { id: 'everforest-dark', name: 'Everforest Dark', dark: true, bg: '#2d353b', sb: '#2a3137', accent: '#a7c080', fg: '#d3c6aa' },
  { id: 'gruvbox-dark', name: 'Gruvbox Dark', dark: true, bg: '#282828', sb: '#222424', accent: '#83a598', fg: '#ebdbb2' },
  { id: 'horizon-dark', name: 'Horizon Dark', dark: true, bg: '#1c1e26', sb: '#191b22', accent: '#e95678', fg: '#d5d8da' },
  { id: 'kanagawa', name: 'Kanagawa', dark: true, bg: '#1f1f28', sb: '#1a1a22', accent: '#7e9cd8', fg: '#dcd7ba' },
  { id: 'monokai-pro', name: 'Monokai Pro', dark: true, bg: '#2d2a2e', sb: '#272428', accent: '#ffd866', fg: '#fcfcfa' },
  { id: 'nightfox', name: 'Nightfox', dark: true, bg: '#192330', sb: '#161e2a', accent: '#719cd6', fg: '#cdcecf' },
  { id: 'nord', name: 'Nord', dark: true, bg: '#2e3440', sb: '#2b313c', accent: '#81a1c1', fg: '#d8dee9' },
  { id: 'oxocarbon-dark', name: 'Oxocarbon Dark', dark: true, bg: '#161616', sb: '#111111', accent: '#78a9ff', fg: '#f2f4f8' },
  { id: 'palenight', name: 'Palenight', dark: true, bg: '#292d3e', sb: '#252939', accent: '#82aaff', fg: '#a6accd' },
  { id: 'rose-pine', name: 'Rose Pine', dark: true, bg: '#191724', sb: '#161421', accent: '#c4a7e7', fg: '#e0def4' },
  { id: 'rose-pine-moon', name: 'Rose Pine Moon', dark: true, bg: '#232136', sb: '#1f1d2f', accent: '#c4a7e7', fg: '#e0def4' },
  { id: 'solarized-dark', name: 'Solarized Dark', dark: true, bg: '#002b36', sb: '#00242e', accent: '#268bd2', fg: '#839496' },
  { id: 'synthwave-84', name: 'Synthwave 84', dark: true, bg: '#262335', sb: '#221e2f', accent: '#ff7edb', fg: '#ffffff' },
  { id: 'tokyo-night', name: 'Tokyo Night', dark: true, bg: '#1a1b26', sb: '#181822', accent: '#7aa2f7', fg: '#c0caf5' },
  { id: 'tokyo-night-storm', name: 'Tokyo Night Storm', dark: true, bg: '#24283b', sb: '#1f2130', accent: '#7aa2f7', fg: '#c0caf5' },
  // Light themes
  { id: 'graphite', name: 'Graphite Light', dark: false, bg: '#f7f7f7', sb: '#ececec', accent: '#6886aa', fg: '#2b3032' },
  { id: 'ulysses', name: 'Ulysses Light', dark: false, bg: '#f3f3f3', sb: '#eaeaea', accent: '#0c8bba', fg: '#444444' },
  { id: 'ayu-light', name: 'Ayu Light', dark: false, bg: '#fafafa', sb: '#f5f5f5', accent: '#399ee6', fg: '#575f66' },
  { id: 'catppuccin-latte', name: 'Catppuccin Latte', dark: false, bg: '#eff1f5', sb: '#eaedf2', accent: '#1e66f5', fg: '#4c4f69' },
  { id: 'everforest-light', name: 'Everforest Light', dark: false, bg: '#fdf6e3', sb: '#f8f3de', accent: '#8da101', fg: '#5c6a72' },
  { id: 'gruvbox-light', name: 'Gruvbox Light', dark: false, bg: '#fbf1c7', sb: '#f3e6bc', accent: '#458588', fg: '#3c3836' },
  { id: 'rose-pine-dawn', name: 'Rose Pine Dawn', dark: false, bg: '#faf4ed', sb: '#f6eee7', accent: '#907aa9', fg: '#575279' },
  { id: 'solarized-light', name: 'Solarized Light', dark: false, bg: '#fdf6e3', sb: '#f5efdc', accent: '#268bd2', fg: '#657b83' },
  { id: 'tokyo-night-light', name: 'Tokyo Night Light', dark: false, bg: '#d5d6db', sb: '#d0d1d6', accent: '#34548a', fg: '#343b58' }
]

const PRISM_FALLBACK_MAP: Record<string, string> = {
  'material-dark': 'one-dark'
}

function getInitialSettings(): EditorSettings {
  const saved = localStorage.getItem(LOCAL_STORAGE_KEY) || localStorage.getItem(LEGACY_STORAGE_KEY)
  const defaults: EditorSettings = {
    theme: 'one-dark',
    fontSize: 16,
    fontFamily: 'Open Sans, -apple-system, BlinkMacSystemFont, Segoe UI, Helvetica, Arial, sans-serif',
    codeFontFamily: 'DejaVu Sans Mono, Fira Code, Consolas, Monaco, monospace',
    lineHeight: 1.6,
    tabSize: 4,
    focusMode: false,
    typewriterMode: false,
    sourceCodeMode: false,
    autosave: true,
    autosaveInterval: 3,
    showLineNumbers: true,
    wrapCodeBlocks: false,
    showFormatBar: true
  }

  if (saved) {
    try {
      return { ...defaults, ...JSON.parse(saved) }
    } catch {
      return defaults
    }
  }
  return defaults
}

function getInitialZoom(): number {
  const saved = localStorage.getItem(ZOOM_STORAGE_KEY)
  if (saved) {
    const val = parseFloat(saved)
    if (!isNaN(val) && val >= 0.6 && val <= 2.2) return val
  }
  return 1.0
}

export type SidebarTabId = 'files' | 'toc' | 'search' | 'recent' | 'themes' | 'menu'

export const usePreferencesStore = defineStore('preferences', {
  state: () => ({
    settings: getInitialSettings(),
    canvasZoom: getInitialZoom(),
    sidebarOpen: false,
    activeSidebarTab: 'files' as SidebarTabId
  }),

  getters: {
    activeThemeMeta: (state): ThemeMeta => {
      return THEMES.find((t) => t.id === state.settings.theme) || THEMES[0]
    },
    isDarkTheme: (state) => {
      const current = THEMES.find((t) => t.id === state.settings.theme)
      return current ? current.dark : true
    }
  },

  actions: {
    saveToStorage() {
      localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(this.settings))
    },

    setTheme(themeId: string) {
      this.settings.theme = themeId
      this.applyThemeToDom()
      this.saveToStorage()
    },

    increaseZoom() {
      this.canvasZoom = Math.min(2.0, Math.round((this.canvasZoom + 0.1) * 10) / 10)
      this.applyCanvasZoom()
    },

    decreaseZoom() {
      this.canvasZoom = Math.max(0.6, Math.round((this.canvasZoom - 0.1) * 10) / 10)
      this.applyCanvasZoom()
    },

    resetZoom() {
      this.canvasZoom = 1.0
      this.applyCanvasZoom()
    },

    applyCanvasZoom() {
      localStorage.setItem(ZOOM_STORAGE_KEY, String(this.canvasZoom))
      document.documentElement.style.setProperty('--canvas-zoom', String(this.canvasZoom))
    },

    toggleFocusMode() {
      this.settings.focusMode = !this.settings.focusMode
      this.saveToStorage()
    },

    toggleTypewriterMode() {
      this.settings.typewriterMode = !this.settings.typewriterMode
      this.saveToStorage()
    },

    toggleSourceCodeMode() {
      this.settings.sourceCodeMode = !this.settings.sourceCodeMode
      this.saveToStorage()
    },

    toggleLineNumbers() {
      this.settings.showLineNumbers = !this.settings.showLineNumbers
      this.saveToStorage()
    },

    toggleWrapCodeBlocks() {
      this.settings.wrapCodeBlocks = !this.settings.wrapCodeBlocks
      this.saveToStorage()
    },

    toggleFormatBar() {
      this.settings.showFormatBar = !this.settings.showFormatBar
      this.saveToStorage()
    },

    toggleAutosave() {
      this.settings.autosave = !this.settings.autosave
      this.saveToStorage()
    },

    toggleSidebar() {
      this.sidebarOpen = !this.sidebarOpen
    },

    openSidebar() {
      this.sidebarOpen = true
    },

    closeSidebar() {
      this.sidebarOpen = false
    },

    setSidebarTab(tab: SidebarTabId) {
      this.activeSidebarTab = tab
      if (!this.sidebarOpen) this.sidebarOpen = true
    },

    setFontSize(size: number) {
      this.settings.fontSize = Math.max(12, Math.min(32, size))
      this.saveToStorage()
    },

    applyThemeToDom() {
      const theme = THEMES.find((t) => t.id === this.settings.theme) || THEMES[0]
      const isDark = theme.dark

      const root = document.documentElement
      if (isDark) {
        root.classList.add('dark')
        root.classList.remove('light')
      } else {
        root.classList.add('light')
        root.classList.remove('dark')
      }

      // Sync app chrome colors coherently with the active theme palette
      root.style.setProperty('--titleBarBgColor', theme.sb)
      root.style.setProperty('--sideBarBgColor', theme.sb)
      root.style.setProperty('--cardBgColor', theme.sb)
      root.style.setProperty('--tabBarBgColor', theme.sb)
      root.style.setProperty('--tabActiveBgColor', theme.bg)
      root.style.setProperty('--titleBarTextColor', theme.fg)
      root.style.setProperty('--primaryColor', theme.accent)
      root.style.setProperty('--el-bg-color', theme.sb)
      root.style.setProperty('--el-bg-color-overlay', theme.bg)
      root.style.setProperty('--el-fill-color-blank', theme.bg)
      root.style.setProperty('--el-text-color-primary', theme.fg)

      // Inject theme stylesheet
      let themeLink = document.getElementById('marktext-theme-stylesheet') as HTMLLinkElement | null
      if (!themeLink) {
        themeLink = document.createElement('link')
        themeLink.id = 'marktext-theme-stylesheet'
        themeLink.rel = 'stylesheet'
        document.head.appendChild(themeLink)
      }
      themeLink.href = `./assets/themes/${theme.id}.theme.css`

      // Inject matching PrismJS syntax theme stylesheet
      const prismId = PRISM_FALLBACK_MAP[theme.id] || theme.id
      let prismLink = document.getElementById('marktext-prism-stylesheet') as HTMLLinkElement | null
      if (!prismLink) {
        prismLink = document.createElement('link')
        prismLink.id = 'marktext-prism-stylesheet'
        prismLink.rel = 'stylesheet'
        document.head.appendChild(prismLink)
      }
      prismLink.href = `./assets/themes/prismjs/${prismId}.theme.css`

      // Sync Android native status/navigation bar colors to prevent boxed border look
      const bridge = (window as any).AndroidBridge
      if (bridge && typeof bridge.setSystemBarColors === 'function') {
        bridge.setSystemBarColors(theme.bg, isDark)
      }
    }
  }
})
