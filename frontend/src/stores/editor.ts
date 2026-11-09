import { defineStore } from 'pinia'
import { api } from '@/api'
import type { TabState, RecoverySnapshot } from '@shared/types'
import { usePreferencesStore } from './preferences'

export interface TocItem {
  lvl: number
  content: string
  slug: string
}

export const SUPPORTED_EXTENSIONS = [
  '.md', '.markdown', '.mdown', '.mmd', '.mkd', '.mdwn',
  '.mdtxt', '.mdtext', '.text', '.txt'
]

export function isSupportedFile(filename: string): boolean {
  if (!filename) return false
  const lower = filename.toLowerCase().trim()
  return SUPPORTED_EXTENSIONS.some((ext) => lower.endsWith(ext))
}

let autosaveTimer: any = null

function calculateWordCount(text: string) {
  const lines = text.split('\n').length
  const characters = text.length
  const words = (text.trim().match(/\S+/g) || []).length
  return { words, lines, characters }
}

function extractToc(markdown: string): TocItem[] {
  const items: TocItem[] = []
  const lines = markdown.split('\n')
  let inCodeBlock = false

  for (const line of lines) {
    if (line.trim().startsWith('```')) {
      inCodeBlock = !inCodeBlock
      continue
    }
    if (inCodeBlock) continue

    const match = line.match(/^(#{1,6})\s+(.+)$/)
    if (match) {
      const lvl = match[1].length
      const content = match[2].trim()
      const slug = content
        .toLowerCase()
        .replace(/[^\w\s-]/g, '')
        .replace(/\s+/g, '-')
      items.push({ lvl, content, slug })
    }
  }
  return items
}

const TABS_STORAGE_KEY = 'marktext_open_tabs'
const ACTIVE_TAB_STORAGE_KEY = 'marktext_active_tab'

function saveTabsToStorage(tabs: TabState[], activeTabId: string) {
  try {
    const data = tabs.map(t => ({
      id: t.id,
      path: t.path,
      filename: t.filename,
      markdown: t.markdown,
      isModified: t.isModified,
      isSaved: t.isSaved
    }))
    localStorage.setItem(TABS_STORAGE_KEY, JSON.stringify(data))
    localStorage.setItem(ACTIVE_TAB_STORAGE_KEY, activeTabId)
  } catch (e) {
    console.warn('Failed to save tabs to localStorage:', e)
  }
}

function loadTabsFromStorage(): { tabs: TabState[]; activeTabId: string } | null {
  try {
    const savedTabs = localStorage.getItem(TABS_STORAGE_KEY)
    const savedActiveId = localStorage.getItem(ACTIVE_TAB_STORAGE_KEY)
    if (savedTabs) {
      const parsed = JSON.parse(savedTabs)
      if (Array.isArray(parsed) && parsed.length > 0) {
        const tabs: TabState[] = parsed.map((t: any) => ({
          id: t.id || 'tab_' + Math.random().toString(36).substring(2, 9),
          path: t.path || '',
          filename: t.filename || 'Untitled.md',
          markdown: t.markdown || '',
          isModified: !!t.isModified,
          isSaved: !!t.isSaved,
          wordCount: calculateWordCount(t.markdown || '')
        }))
        const activeTabId = tabs.some(t => t.id === savedActiveId)
          ? (savedActiveId || tabs[0].id)
          : tabs[0].id
        return { tabs, activeTabId }
      }
    }
  } catch (e) {
    console.warn('Failed to load tabs from localStorage:', e)
  }
  return null
}

export const useEditorStore = defineStore('editor', {
  state: () => ({
    tabs: [] as TabState[],
    activeTabId: '',
    recoverySnapshots: [] as RecoverySnapshot[],
    toc: [] as TocItem[],
    isSaving: false
  }),

  getters: {
    activeTab: (state): TabState | null => {
      return state.tabs.find((t) => t.id === state.activeTabId) || null
    },
    hasUnsavedChanges: (state): boolean => {
      return state.tabs.some((t) => t.isModified)
    }
  },

  actions: {
    initFromStorage(): boolean {
      const restored = loadTabsFromStorage()
      if (restored && restored.tabs.length > 0) {
        this.tabs = restored.tabs
        this.activeTabId = restored.activeTabId
        const active = this.activeTab
        if (active) {
          this.updateTocAndWordCount(active.markdown)
        }
        return true
      }
      return false
    },

    persist() {
      saveTabsToStorage(this.tabs, this.activeTabId)
    },

    async openDocument(path: string): Promise<TabState> {
      if (!isSupportedFile(path)) {
        throw new Error(`Unsupported file type: "${path}". MarkText only supports Markdown (.md) and plain text (.txt) files.`)
      }

      // Check if already open
      const existing = this.tabs.find((t) => t.path === path)
      if (existing) {
        this.activeTabId = existing.id
        this.updateTocAndWordCount(existing.markdown)
        this.persist()
        return existing
      }

      const fileDoc = await api.readFile(path)
      const tabId = 'tab_' + Math.random().toString(36).substring(2, 9)
      const wordCount = calculateWordCount(fileDoc.content)

      const tab: TabState = {
        id: tabId,
        path: fileDoc.path,
        filename: fileDoc.name,
        markdown: fileDoc.content,
        isModified: false,
        isSaved: true,
        wordCount
      }

      this.tabs.push(tab)
      this.activeTabId = tabId
      this.updateTocAndWordCount(tab.markdown)
      this.persist()
      return tab
    },

    newDocument(initialMarkdown = '', targetPath = ''): TabState {
      const tabId = 'tab_' + Math.random().toString(36).substring(2, 9)
      const filename = targetPath ? targetPath.split('/').pop() || 'Untitled.md' : 'Untitled.md'
      const wordCount = calculateWordCount(initialMarkdown)

      const tab: TabState = {
        id: tabId,
        path: targetPath,
        filename,
        markdown: initialMarkdown,
        isModified: initialMarkdown.length > 0,
        isSaved: false,
        wordCount
      }

      this.tabs.push(tab)
      this.activeTabId = tabId
      this.updateTocAndWordCount(initialMarkdown)
      this.persist()
      return tab
    },

    switchTab(tabId: string) {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (tab) {
        this.activeTabId = tabId
        this.updateTocAndWordCount(tab.markdown)
        this.persist()
      }
    },

    closeTab(tabId: string) {
      const index = this.tabs.findIndex((t) => t.id === tabId)
      if (index === -1) return

      const tab = this.tabs[index]
      this.tabs.splice(index, 1)

      // Clean up recovery snapshot
      api.deleteRecovery(tabId).catch(() => {})

      if (this.activeTabId === tabId) {
        if (this.tabs.length > 0) {
          const nextTab = this.tabs[Math.max(0, index - 1)]
          this.activeTabId = nextTab.id
          this.updateTocAndWordCount(nextTab.markdown)
        } else {
          this.activeTabId = ''
          this.toc = []
        }
      }
      this.persist()
    },

    updateContent(tabId: string, markdown: string) {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (!tab) return

      if (tab.markdown === markdown) return

      tab.markdown = markdown
      tab.isModified = true
      tab.wordCount = calculateWordCount(markdown)

      if (this.activeTabId === tabId) {
        this.updateTocAndWordCount(markdown)
      }

      this.persist()

      // Schedule Autosave and Recovery snapshot
      this.scheduleAutosave(tab)
    },

    updateTocAndWordCount(markdown: string) {
      this.toc = extractToc(markdown)
    },

    scheduleAutosave(tab: TabState) {
      const prefs = usePreferencesStore()

      // Save recovery snapshot immediately
      api.saveRecovery(tab.id, tab.path, tab.markdown, tab.filename).catch(() => {})

      if (!prefs.settings.autosave || !tab.path) return

      if (autosaveTimer) clearTimeout(autosaveTimer)
      autosaveTimer = setTimeout(() => {
        if (tab.isModified && tab.path) {
          this.saveDocument(tab.id)
        }
      }, prefs.settings.autosaveInterval * 1000)
    },

    async saveDocument(tabId: string): Promise<boolean> {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (!tab) return false

      if (!tab.path) {
        // Needs a path (save as)
        return false
      }

      this.isSaving = true
      try {
        await api.writeFile(tab.path, tab.markdown)
        tab.isModified = false
        tab.isSaved = true
        this.persist()
        // Clear recovery snapshot on clean save
        await api.deleteRecovery(tabId)
        return true
      } catch (err) {
        console.error('Failed to save document:', err)
        throw err
      } finally {
        this.isSaving = false
      }
    },

    async saveCurrentDocument(): Promise<boolean> {
      if (!this.activeTabId) return false
      return this.saveDocument(this.activeTabId)
    },

    autosaveTick() {
      const active = this.activeTab
      if (active && active.isModified && active.path && !this.isSaving) {
        this.saveDocument(active.id).catch(() => {})
      }
    },

    async saveAll(): Promise<void> {
      for (const tab of this.tabs) {
        if (tab.isModified && tab.path) {
          await this.saveDocument(tab.id)
        }
      }
    },

    async checkRecovery() {
      try {
        const snapshots = await api.getRecoverySnapshots()
        this.recoverySnapshots = snapshots
      } catch (err) {
        console.error('Failed to check recovery:', err)
      }
    },

    restoreSnapshot(snapshot: RecoverySnapshot) {
      const tab = this.newDocument(snapshot.markdown, snapshot.pathname)
      tab.filename = snapshot.title || snapshot.pathname.split('/').pop() || 'Recovered.md'
      tab.isModified = true
      tab.isSaved = false
      // Remove from pending list
      this.recoverySnapshots = this.recoverySnapshots.filter((s) => s.id !== snapshot.id)
      api.deleteRecovery(snapshot.id).catch(() => {})
    },

    dismissRecovery() {
      this.recoverySnapshots = []
      api.deleteRecovery('all').catch(() => {})
    }
  }
})
