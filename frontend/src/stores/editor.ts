import { defineStore } from 'pinia'
import { api, type ExternalFilePayload } from '@/api'
import {
  SUPPORTED_TEXT_EXTENSIONS,
  isSupportedTextFilename,
  type TabState,
  type RecoverySnapshot
} from '@shared/types'
import { usePreferencesStore } from './preferences'

export { SUPPORTED_TEXT_EXTENSIONS, isSupportedTextFilename }

export function isSupportedFile(filename: string): boolean {
  return isSupportedTextFilename(filename)
}

export interface TocItem {
  lvl: number
  content: string
  slug: string
  index: number
  line: number
}

let autosaveTimer: any = null

function calculateWordCount(text: string) {
  const lines = text ? text.split('\n').length : 0
  const characters = text.length
  const words = (text.trim().match(/\S+/g) || []).length
  return { words, lines, characters }
}

function extractToc(markdown: string): TocItem[] {
  const items: TocItem[] = []
  const lines = markdown.split('\n')
  let inCodeBlock = false
  let headingIdx = 0

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]
    if (line.trim().startsWith('```') || line.trim().startsWith('~~~')) {
      inCodeBlock = !inCodeBlock
      continue
    }
    if (inCodeBlock) continue

    const match = line.match(/^(#{1,6})\s+(.+)$/)
    if (match) {
      const lvl = match[1].length
      const content = match[2].replace(/\s+#+\s*$/, '').trim()
      const slug = content
        .toLowerCase()
        .replace(/[^\w\s-]/g, '')
        .replace(/\s+/g, '-')
      items.push({ lvl, content, slug, index: headingIdx++, line: i + 1 })
    }
  }
  return items
}

const TABS_STORAGE_KEY = 'marktext_open_tabs'
const ACTIVE_TAB_STORAGE_KEY = 'marktext_active_tab'

function saveTabsToStorage(tabs: TabState[], activeTabId: string) {
  try {
    const data = tabs.map((t) => ({
      id: t.id,
      path: t.path,
      filename: t.filename,
      markdown: t.markdown,
      isModified: t.isModified,
      isSaved: t.isSaved,
      externalUri: t.externalUri || ''
    }))
    localStorage.setItem(TABS_STORAGE_KEY, JSON.stringify(data))
    localStorage.setItem(ACTIVE_TAB_STORAGE_KEY, activeTabId)
  } catch (e) {
    console.warn('Failed to save tabs from localStorage:', e)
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
          externalUri: t.externalUri || undefined,
          wordCount: calculateWordCount(t.markdown || '')
        }))
        const activeTabId = tabs.some((t) => t.id === savedActiveId)
          ? savedActiveId || tabs[0].id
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
    isSaving: false,
    lastSavedAt: ''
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
        throw new Error(
          `Unsupported file type: "${path}". MarkText supports Markdown (.md, .markdown) and plain text (.txt) files.`
        )
      }

      const existing = this.tabs.find((t) => t.path === path && !t.externalUri)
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

    openExternalDocument(payload: ExternalFilePayload): TabState {
      if (payload.external_uri) {
        const existing = this.tabs.find((t) => t.externalUri === payload.external_uri)
        if (existing) {
          existing.markdown = payload.content
          existing.wordCount = calculateWordCount(payload.content)
          existing.isModified = false
          existing.isSaved = true
          this.activeTabId = existing.id
          this.updateTocAndWordCount(existing.markdown)
          this.persist()
          return existing
        }
      }

      const tabId = 'tab_' + Math.random().toString(36).substring(2, 9)
      const filename = payload.name || 'Document.md'
      const tab: TabState = {
        id: tabId,
        path: payload.external_uri ? '' : filename,
        filename,
        markdown: payload.content || '',
        isModified: false,
        isSaved: true,
        externalUri: payload.external_uri || undefined,
        wordCount: calculateWordCount(payload.content || '')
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
        isModified: initialMarkdown.length > 0 && !targetPath,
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

      this.tabs.splice(index, 1)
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

    syncRenamedPath(oldPath: string, newPath: string) {
      const prefix = oldPath + '/'
      for (const tab of this.tabs) {
        if (tab.path === oldPath) {
          tab.path = newPath
          tab.filename = newPath.split('/').pop() || newPath
        } else if (tab.path.startsWith(prefix)) {
          tab.path = newPath + tab.path.slice(oldPath.length)
        }
      }
      this.persist()
    },

    syncDeletedPath(deletedPath: string) {
      const prefix = deletedPath + '/'
      const affectedIds = this.tabs
        .filter((t) => t.path === deletedPath || t.path.startsWith(prefix))
        .map((t) => t.id)
      for (const id of affectedIds) {
        this.closeTab(id)
      }
    },

    updateContent(tabId: string, markdown: string) {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (!tab || tab.markdown === markdown) return

      tab.markdown = markdown
      tab.isModified = true
      tab.wordCount = calculateWordCount(markdown)

      if (this.activeTabId === tabId) {
        this.updateTocAndWordCount(markdown)
      }

      this.persist()
      this.scheduleAutosave(tab)
    },

    updateTocAndWordCount(markdown: string) {
      this.toc = extractToc(markdown)
    },

    scheduleAutosave(tab: TabState) {
      const prefs = usePreferencesStore()

      api.saveRecovery(tab.id, tab.path || tab.externalUri || '', tab.markdown, tab.filename).catch(() => {})

      if (!prefs.settings.autosave || (!tab.path && !tab.externalUri)) return

      if (autosaveTimer) clearTimeout(autosaveTimer)
      autosaveTimer = setTimeout(() => {
        if (tab.isModified && (tab.path || tab.externalUri)) {
          this.saveDocument(tab.id).catch(() => {})
        }
      }, prefs.settings.autosaveInterval * 1000)
    },

    async saveDocument(tabId: string): Promise<boolean> {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (!tab) return false

      // Save external Android content:// URI directly if opened via "Open with"
      if (tab.externalUri && !tab.path) {
        this.isSaving = true
        try {
          const res = await api.writeExternalFile(tab.externalUri, tab.filename, tab.markdown)
          if (!res.saved_in_place && res.path) {
            tab.path = res.path
            tab.externalUri = undefined
          }
          tab.isModified = false
          tab.isSaved = true
          this.lastSavedAt = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
          this.persist()
          await api.deleteRecovery(tabId)
          return true
        } finally {
          this.isSaving = false
        }
      }

      const targetPath = tab.path || tab.filename
      if (!targetPath) return false

      this.isSaving = true
      try {
        const res = await api.writeFile(targetPath, tab.markdown)
        tab.path = res.path || targetPath
        tab.isModified = false
        tab.isSaved = true
        this.lastSavedAt = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
        this.persist()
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
      if (active && active.isModified && (active.path || active.externalUri) && !this.isSaving) {
        this.saveDocument(active.id).catch(() => {})
      }
    },

    async saveAll(): Promise<void> {
      for (const tab of this.tabs) {
        if (tab.isModified && (tab.path || tab.externalUri)) {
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
      this.recoverySnapshots = this.recoverySnapshots.filter((s) => s.id !== snapshot.id)
      api.deleteRecovery(snapshot.id).catch(() => {})
    },

    dismissRecovery() {
      this.recoverySnapshots = []
      api.deleteRecovery('all').catch(() => {})
    }
  }
})
