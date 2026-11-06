import { defineStore } from 'pinia'
import type { EditorSettings } from '@shared/types'

const LOCAL_STORAGE_KEY = 'marktext_preferences'
const ZOOM_STORAGE_KEY = 'marktext_canvas_zoom'

export const THEMES = [
  // Dark themes
  { id: 'one-dark', name: 'One Dark', dark: true },
  { id: 'material-dark', name: 'Material Dark', dark: true },
  { id: 'ayu-dark', name: 'Ayu Dark', dark: true },
  { id: 'dracula', name: 'Dracula', dark: true },
  { id: 'dark', name: 'Dark', dark: true },
  { id: 'everforest-dark', name: 'Everforest Dark', dark: true },
  { id: 'gruvbox-dark', name: 'Gruvbox Dark', dark: true },
  { id: 'nord', name: 'Nord', dark: true },
  { id: 'monokai-pro', name: 'Monokai Pro', dark: true },
  { id: 'tokyo-night', name: 'Tokyo Night', dark: true },
  { id: 'cyberdream', name: 'Cyberdream', dark: true },
  { id: 'synthwave-84', name: 'Synthwave 84', dark: true },
  // Light themes
  { id: 'graphite', name: 'Graphite Light', dark: false },
  { id: 'ulysses', name: 'Ulysses Light', dark: false },
  { id: 'ayu-light', name: 'Ayu Light', dark: false },
  { id: 'catppuccin-latte', name: 'Catppuccin Latte', dark: false },
  { id: 'everforest-light', name: 'Everforest Light', dark: false },
  { id: 'gruvbox-light', name: 'Gruvbox Light', dark: false },
  { id: 'solarized-light', name: 'Solarized Light', dark: false },
  { id: 'tokyo-night-light', name: 'Tokyo Night Light', dark: false }
]

function getInitialSettings(): EditorSettings {
  const saved = localStorage.getItem(LOCAL_STORAGE_KEY)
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
    showLineNumbers: true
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

export const usePreferencesStore = defineStore('preferences', {
  state: () => ({
    settings: getInitialSettings(),
    canvasZoom: getInitialZoom(),
    sidebarOpen: false,
    activeSidebarTab: 'files' as 'files' | 'toc' | 'search' | 'recent' | 'menu' | 'themes'
  }),

  getters: {
    isDarkTheme: (state) => {
      const current = THEMES.find((t) => t.id === state.settings.theme)
      return current ? current.dark : false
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

    toggleSidebar() {
      this.sidebarOpen = !this.sidebarOpen
    },

    openSidebar() {
      this.sidebarOpen = true
    },

    closeSidebar() {
      this.sidebarOpen = false
    },

    setSidebarTab(tab: 'files' | 'toc' | 'search' | 'recent' | 'menu' | 'themes') {
      this.activeSidebarTab = tab
      if (!this.sidebarOpen) this.sidebarOpen = true
    },

    setFontSize(size: number) {
      this.settings.fontSize = Math.max(12, Math.min(32, size))
      this.saveToStorage()
    },

    applyThemeToDom() {
      const theme = THEMES.find((t) => t.id === this.settings.theme)
      const isDark = theme ? theme.dark : false

      // Update root classes for dark/light
      const root = document.documentElement
      if (isDark) {
        root.classList.add('dark')
        root.classList.remove('light')
      } else {
        root.classList.add('light')
        root.classList.remove('dark')
      }

      // Update or inject theme CSS link
      let themeLink = document.getElementById('marktext-theme-stylesheet') as HTMLLinkElement
      if (!themeLink) {
        themeLink = document.createElement('link')
        themeLink.id = 'marktext-theme-stylesheet'
        themeLink.rel = 'stylesheet'
        document.head.appendChild(themeLink)
      }
      themeLink.href = `./assets/themes/${this.settings.theme}.theme.css`
    }
  }
})
