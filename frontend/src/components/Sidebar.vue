<template>
  <aside class="sidebar-container" @click.stop>
    <!-- Left Vertical Navigation Rail (44px accessible targets) -->
    <nav class="sidebar-nav" aria-label="Sidebar sections">
      <button
        v-for="tab in navTabs"
        :key="tab.id"
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === tab.id }"
        :title="tab.title"
        :aria-label="tab.title"
        @click="preferencesStore.setSidebarTab(tab.id)"
      >
        <span class="nav-icon">{{ tab.icon }}</span>
        <span class="nav-tiny-label">{{ tab.short }}</span>
      </button>
    </nav>

    <!-- Main Sidebar Panel -->
    <div class="sidebar-content">
      <!-- Drawer Header -->
      <div class="sidebar-top-header">
        <div class="header-title-group">
          <span class="sidebar-section-title">{{ activeSectionTitle }}</span>
          <span v-if="statsLabel" class="stats-pill">{{ statsLabel }}</span>
        </div>
        <button
          class="sidebar-close-btn"
          title="Close Drawer"
          aria-label="Close Sidebar"
          @click="preferencesStore.closeSidebar()"
        >
          ✕
        </button>
      </div>

      <!-- Primary Quick Actions Strip -->
      <div class="quick-doc-actions">
        <button class="quick-btn" title="New Document (Ctrl+N)" @click="handleNewDocument">
          <span>📄</span> New
        </button>
        <button class="quick-btn" title="Open File (Ctrl+O)" @click="handleOpenFile">
          <span>📂</span> Open
        </button>
        <button
          class="quick-btn"
          :disabled="!editorStore.activeTab"
          title="Save Document (Ctrl+S)"
          @click="handleSaveDocument"
        >
          <span>💾</span> Save
        </button>
        <button
          class="quick-btn"
          :disabled="!editorStore.activeTab"
          title="Export & Share"
          @click="handleOpenExport"
        >
          <span>📤</span> Share
        </button>
      </div>

      <!-- Active Document Word Count Strip (when doc open) -->
      <div v-if="editorStore.activeTab" class="doc-meta-strip">
        <span class="doc-meta-name" :title="editorStore.activeTab.path || editorStore.activeTab.filename">
          {{ editorStore.activeTab.filename }}
        </span>
        <span class="doc-meta-counts">
          {{ editorStore.activeTab.wordCount.words }}w · {{ editorStore.activeTab.wordCount.lines }}L
        </span>
      </div>

      <!-- TAB 1: WORKSPACE FILES -->
      <div v-if="preferencesStore.activeSidebarTab === 'files'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">DOCUMENTS</span>
          <div class="header-actions">
            <button class="action-btn" title="New Markdown File" @click="promptNewFile()">📄+</button>
            <button class="action-btn" title="New Folder" @click="promptNewFolder()">📁+</button>
            <button class="action-btn" title="Refresh Workspace" @click="workspaceStore.refreshTree()">🔄</button>
          </div>
        </div>

        <div class="panel-scroll tree-list">
          <FolderTreeNode
            v-for="node in workspaceStore.tree"
            :key="node.path"
            :node="node"
            :depth="0"
            @open="openFileAndClose"
            @create-in="promptNewFile"
            @rename="promptRenameNode"
            @delete="promptDeleteNode"
          />

          <div v-if="workspaceStore.tree.length === 0" class="empty-hint">
            No documents yet. Tap <strong>New</strong> or <strong>Open</strong> to begin.
          </div>
        </div>
      </div>

      <!-- TAB 2: OUTLINE (TOC) -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'toc'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">TABLE OF CONTENTS</span>
          <span class="panel-badge">{{ editorStore.toc.length }}</span>
        </div>
        <div class="panel-scroll toc-list">
          <div
            v-for="item in editorStore.toc"
            :key="`${item.index}-${item.slug}`"
            class="toc-item"
            :style="{ paddingLeft: `${(item.lvl - 1) * 14 + 10}px` }"
            @click="handleTocClick(item)"
          >
            <span class="toc-level">H{{ item.lvl }}</span>
            <span class="toc-text">{{ item.content }}</span>
          </div>
          <div v-if="editorStore.toc.length === 0" class="empty-hint">
            Add headings (# H1, ## H2) to see your document outline here.
          </div>
        </div>
      </div>

      <!-- TAB 3: SEARCH WORKSPACE -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'search'" class="panel-section">
        <div class="search-input-wrapper">
          <input
            v-model="searchInput"
            placeholder="Search across all workspace notes..."
            class="search-input"
            @keyup.enter="performSearch"
          />
          <button v-if="searchInput" class="search-clear-btn" @click="clearSearch">✕</button>
        </div>
        <div class="panel-scroll search-results">
          <div v-if="workspaceStore.isSearching" class="empty-hint">Searching...</div>
          <div
            v-for="res in workspaceStore.searchResults"
            :key="res.path"
            class="search-result-item"
            @click="openFileAndClose(res.path, res.matches[0]?.line)"
          >
            <div class="result-file">
              <span>📝 {{ res.name }}</span>
              <span class="result-path">{{ res.path }}</span>
            </div>
            <div
              v-for="(match, mIdx) in res.matches.slice(0, 4)"
              :key="mIdx"
              class="result-match"
              @click.stop="openFileAndClose(res.path, match.line)"
            >
              <span class="line-no">L{{ match.line }}</span>
              <span class="line-snippet">{{ match.text }}</span>
            </div>
          </div>
          <div v-if="!workspaceStore.isSearching && workspaceStore.searchResults.length === 0 && searchInput.trim()" class="empty-hint">
            No matching files found for "{{ searchInput }}".
          </div>
        </div>
      </div>

      <!-- TAB 4: RECENT DOCUMENTS (15) -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'recent'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">RECENT (MAX 15)</span>
          <button class="action-btn" title="Open Expanded Recent Picker" @click="handleOpenRecent">⛶</button>
        </div>
        <div class="panel-scroll recent-list">
          <div
            v-for="rec in workspaceStore.recentFiles.slice(0, 15)"
            :key="rec.path"
            class="recent-item"
            @click="openFileAndClose(rec.path)"
          >
            <span class="recent-icon">🕒</span>
            <div class="recent-details">
              <span class="recent-name">{{ rec.name }}</span>
              <span class="recent-path">{{ rec.path }}</span>
            </div>
            <span class="recent-time">{{ formatTime(rec.opened_at) }}</span>
          </div>
          <div v-if="workspaceStore.recentFiles.length === 0" class="empty-hint">
            No recent documents yet.
          </div>
        </div>
      </div>

      <!-- TAB 5: THEMES (31 THEMES WITH PALETTE SWATCHES) -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'themes'" class="panel-section">
        <div class="search-input-wrapper">
          <input
            v-model="themeFilter"
            placeholder="Filter themes (dark, nord, solarized...)"
            class="search-input"
          />
        </div>
        <div class="panel-scroll themes-list">
          <div v-if="filteredDarkThemes.length > 0" class="theme-group-label">DARK THEMES</div>
          <div
            v-for="t in filteredDarkThemes"
            :key="t.id"
            class="theme-card-item"
            :class="{ active: preferencesStore.settings.theme === t.id }"
            @click="preferencesStore.setTheme(t.id)"
          >
            <div class="swatch-trio">
              <span class="swatch-dot" :style="{ background: t.bg }" />
              <span class="swatch-dot" :style="{ background: t.sb }" />
              <span class="swatch-dot" :style="{ background: t.accent }" />
            </div>
            <div class="theme-info">
              <div class="theme-name">{{ t.name }}</div>
            </div>
            <span v-if="preferencesStore.settings.theme === t.id" class="theme-check">✓</span>
          </div>

          <div v-if="filteredLightThemes.length > 0" class="theme-group-label" style="margin-top: 8px">LIGHT THEMES</div>
          <div
            v-for="t in filteredLightThemes"
            :key="t.id"
            class="theme-card-item"
            :class="{ active: preferencesStore.settings.theme === t.id }"
            @click="preferencesStore.setTheme(t.id)"
          >
            <div class="swatch-trio">
              <span class="swatch-dot" :style="{ background: t.bg }" />
              <span class="swatch-dot" :style="{ background: t.sb }" />
              <span class="swatch-dot" :style="{ background: t.accent }" />
            </div>
            <div class="theme-info">
              <div class="theme-name">{{ t.name }}</div>
            </div>
            <span v-if="preferencesStore.settings.theme === t.id" class="theme-check">✓</span>
          </div>
        </div>
      </div>

      <!-- TAB 6: TOOLS & EDITOR SETTINGS -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'menu'" class="panel-section">
        <div class="panel-scroll settings-stack">
          <div class="panel-title">EDITING MODES</div>
          <div class="mode-grid">
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.sourceCodeMode }"
              @click="preferencesStore.toggleSourceCodeMode()"
            >
              <span class="tile-icon">&lt;/&gt;</span>
              <span class="tile-label">Source Code</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.focusMode }"
              @click="preferencesStore.toggleFocusMode()"
            >
              <span class="tile-icon">🎯</span>
              <span class="tile-label">Focus Mode</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.typewriterMode }"
              @click="preferencesStore.toggleTypewriterMode()"
            >
              <span class="tile-icon">⌨️</span>
              <span class="tile-label">Typewriter</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.showFormatBar }"
              @click="preferencesStore.toggleFormatBar()"
            >
              <span class="tile-icon">🛠</span>
              <span class="tile-label">Format Bar</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.showLineNumbers }"
              @click="preferencesStore.toggleLineNumbers()"
            >
              <span class="tile-icon">🔢</span>
              <span class="tile-label">Line Numbers</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.wrapCodeBlocks }"
              @click="preferencesStore.toggleWrapCodeBlocks()"
            >
              <span class="tile-icon">↩️</span>
              <span class="tile-label">Wrap Code</span>
            </button>
            <button
              class="mode-tile"
              :class="{ active: preferencesStore.settings.autosave }"
              @click="preferencesStore.toggleAutosave()"
            >
              <span class="tile-icon">⚡</span>
              <span class="tile-label">Autosave</span>
            </button>
            <button class="mode-tile" @click="toggleFullScreen">
              <span class="tile-icon">⛶</span>
              <span class="tile-label">Fullscreen</span>
            </button>
          </div>

          <div class="zoom-card">
            <div class="zoom-card-row">
              <span>Canvas Scale</span>
              <strong>{{ Math.round(preferencesStore.canvasZoom * 100) }}%</strong>
            </div>
            <div class="zoom-card-actions">
              <button class="zoom-pill-btn" @click="preferencesStore.decreaseZoom()">− Smaller</button>
              <button class="zoom-pill-btn" @click="preferencesStore.resetZoom()">Reset</button>
              <button class="zoom-pill-btn" @click="preferencesStore.increaseZoom()">+ Larger</button>
            </div>
          </div>

          <div class="panel-title" style="margin-top: 6px">ACTIONS</div>
          <button
            class="action-card-btn"
            :disabled="!editorStore.activeTab"
            @click="handleOpenExport"
          >
            <span class="card-icon">📤</span>
            <div class="card-text">
              <div class="card-title">Export &amp; Share (MD / PDF / HTML)</div>
              <div class="card-subtitle">Share to Android apps or print cleanly</div>
            </div>
          </button>

          <button class="action-card-btn" @click="handleOpenRecent">
            <span class="card-icon">🕒</span>
            <div class="card-text">
              <div class="card-title">Open Recent Documents</div>
              <div class="card-subtitle">Quick switcher for your last 15 notes</div>
            </div>
          </button>

          <button class="action-card-btn" @click="handleOpenAbout">
            <span class="card-icon">ℹ️</span>
            <div class="card-text">
              <div class="card-title">About &amp; Storage Permissions</div>
              <div class="card-subtitle">MarkText v2.0.1 &amp; Android folder config</div>
            </div>
          </button>
        </div>
      </div>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { usePreferencesStore, THEMES, type SidebarTabId } from '@/stores/preferences'
import { useWorkspaceStore } from '@/stores/workspace'
import { useEditorStore, isSupportedFile, type TocItem } from '@/stores/editor'
import { ElMessageBox, ElMessage } from 'element-plus'
import type { FileNode } from '@shared/types'
import FolderTreeNode from './FolderTreeNode.vue'

const preferencesStore = usePreferencesStore()
const workspaceStore = useWorkspaceStore()
const editorStore = useEditorStore()

const navTabs: { id: SidebarTabId; icon: string; title: string; short: string }[] = [
  { id: 'files', icon: '📁', title: 'Workspace Files', short: 'Files' },
  { id: 'toc', icon: '📑', title: 'Document Outline', short: 'Outline' },
  { id: 'search', icon: '🔍', title: 'Search Workspace', short: 'Search' },
  { id: 'recent', icon: '🕒', title: 'Recent Files', short: 'Recent' },
  { id: 'themes', icon: '🎨', title: 'Themes', short: 'Themes' },
  { id: 'menu', icon: '⚙️', title: 'Tools & Settings', short: 'Tools' }
]

const sectionTitles: Record<SidebarTabId, string> = {
  files: 'WORKSPACE',
  toc: 'OUTLINE',
  search: 'SEARCH',
  recent: 'RECENT',
  themes: 'THEMES',
  menu: 'TOOLS & SETTINGS'
}

const activeSectionTitle = computed(() => {
  return sectionTitles[preferencesStore.activeSidebarTab] || 'WORKSPACE'
})

const statsLabel = computed(() => {
  if (workspaceStore.stats && preferencesStore.activeSidebarTab === 'files') {
    return `${workspaceStore.stats.file_count} files`
  }
  return ''
})

const emit = defineEmits<{
  (e: 'trigger-open-file'): void
  (e: 'open-export'): void
  (e: 'open-about'): void
  (e: 'open-recent'): void
  (e: 'scroll-to-heading', item: TocItem): void
  (e: 'scroll-to-line', line: number): void
}>()

const searchInput = ref('')
const themeFilter = ref('')
let searchDebounce: any = null

watch(searchInput, (val) => {
  if (searchDebounce) clearTimeout(searchDebounce)
  searchDebounce = setTimeout(() => {
    if (val.trim()) {
      workspaceStore.search(val.trim())
    } else {
      workspaceStore.searchResults = []
    }
  }, 220)
})

const filteredDarkThemes = computed(() => {
  const q = themeFilter.value.toLowerCase().trim()
  return THEMES.filter((t) => t.dark && (!q || t.name.toLowerCase().includes(q)))
})

const filteredLightThemes = computed(() => {
  const q = themeFilter.value.toLowerCase().trim()
  return THEMES.filter((t) => !t.dark && (!q || t.name.toLowerCase().includes(q)))
})

function handleOpenRecent() {
  emit('open-recent')
  preferencesStore.closeSidebar()
}

function handleNewDocument() {
  editorStore.newDocument()
  preferencesStore.closeSidebar()
}

function handleOpenFile() {
  emit('trigger-open-file')
  preferencesStore.closeSidebar()
}

async function handleSaveDocument() {
  try {
    const ok = await editorStore.saveCurrentDocument()
    if (ok) ElMessage.success({ message: 'Saved', duration: 1400 })
  } catch (err: any) {
    ElMessage.error(`Save failed: ${err.message}`)
  }
}

function handleOpenExport() {
  emit('open-export')
  preferencesStore.closeSidebar()
}

function handleOpenAbout() {
  emit('open-about')
  preferencesStore.closeSidebar()
}

function toggleFullScreen() {
  if (!document.fullscreenElement) {
    document.documentElement.requestFullscreen().catch(() => {})
  } else {
    document.exitFullscreen().catch(() => {})
  }
}

async function openFileAndClose(path: string, line?: number) {
  try {
    await editorStore.openDocument(path)
    preferencesStore.closeSidebar()
    if (line && line > 1) {
      setTimeout(() => emit('scroll-to-line', line), 80)
    }
  } catch (err: any) {
    ElMessage.error(`Failed to open file: ${err.message}`)
  }
}

async function promptNewFile(parentDir = '') {
  try {
    const promptTitle = parentDir ? `New Note in "${parentDir}"` : 'New Markdown Note'
    const { value } = await ElMessageBox.prompt('Enter filename (e.g. notes.md):', promptTitle, {
      confirmButtonText: 'Create',
      cancelButtonText: 'Cancel',
      inputPattern: /^[\w\-. ]+$/,
      inputErrorMessage: 'Use letters, numbers, spaces, hyphens, or dots'
    })
    if (value) {
      const base = value.trim()
      const filename = isSupportedFile(base) ? base : `${base}.md`
      const fullPath = parentDir ? `${parentDir}/${filename}` : filename
      await workspaceStore.createFile(fullPath, `# ${filename.replace(/\.[^.]+$/, '')}\n\n`)
      await editorStore.openDocument(fullPath)
      ElMessage.success(`Created ${filename}`)
      preferencesStore.closeSidebar()
    }
  } catch {}
}

async function promptNewFolder() {
  try {
    const { value } = await ElMessageBox.prompt('Enter folder name:', 'New Folder', {
      confirmButtonText: 'Create',
      cancelButtonText: 'Cancel',
      inputPattern: /^[\w\-. ]+$/,
      inputErrorMessage: 'Invalid folder name'
    })
    if (value) {
      await workspaceStore.createFolder(value.trim())
      ElMessage.success(`Created folder ${value.trim()}`)
    }
  } catch {}
}

async function promptRenameNode(node: FileNode) {
  try {
    const { value } = await ElMessageBox.prompt('Enter new name:', 'Rename', {
      inputValue: node.name,
      confirmButtonText: 'Rename',
      cancelButtonText: 'Cancel'
    })
    if (value && value.trim() && value.trim() !== node.name) {
      const trimmed = value.trim()
      const slashIdx = node.path.lastIndexOf('/')
      const parentPrefix = slashIdx >= 0 ? node.path.slice(0, slashIdx + 1) : ''
      let targetName = trimmed
      if (!node.is_dir && !isSupportedFile(targetName)) {
        targetName += '.md'
      }
      await workspaceStore.rename(node.path, parentPrefix + targetName)
      ElMessage.success('Renamed successfully')
    }
  } catch (err: any) {
    if (err && err !== 'cancel') {
      ElMessage.error(`Rename failed: ${err.message || err}`)
    }
  }
}

async function promptDeleteNode(node: FileNode) {
  try {
    await ElMessageBox.confirm(
      `Delete "${node.name}"${node.is_dir ? ' and all files inside it' : ''}?`,
      'Delete',
      {
        confirmButtonText: 'Delete',
        cancelButtonText: 'Cancel',
        type: 'warning'
      }
    )
    await workspaceStore.delete(node.path)
    ElMessage.success('Deleted successfully')
  } catch (err: any) {
    if (err && err !== 'cancel') {
      ElMessage.error(`Delete failed: ${err.message || err}`)
    }
  }
}

async function performSearch() {
  if (searchInput.value.trim()) {
    await workspaceStore.search(searchInput.value.trim())
  }
}

function clearSearch() {
  searchInput.value = ''
  workspaceStore.searchResults = []
}

function handleTocClick(item: TocItem) {
  emit('scroll-to-heading', item)
  preferencesStore.closeSidebar()
}

function formatTime(isoString?: string) {
  if (!isoString) return ''
  try {
    const date = new Date(isoString)
    const diffSec = Math.floor((Date.now() - date.getTime()) / 1000)
    if (diffSec < 60) return 'now'
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m`
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h`
    return `${Math.floor(diffSec / 86400)}d`
  } catch {
    return ''
  }
}
</script>

<style scoped>
.sidebar-container {
  display: flex;
  position: absolute;
  top: 0;
  left: 0;
  bottom: 0;
  width: 356px;
  max-width: 90vw;
  height: 100%;
  background-color: var(--sideBarBgColor, #24282f);
  border-right: 1px solid var(--borderColor, rgba(255, 255, 255, 0.12));
  box-sizing: border-box;
  z-index: 1000;
  box-shadow: 6px 0 28px rgba(0, 0, 0, 0.34);
}

.sidebar-nav {
  display: flex;
  flex-direction: column;
  width: 58px;
  background-color: var(--sideBarNavBg, rgba(0, 0, 0, 0.18));
  border-right: 1px solid var(--borderColor, rgba(255, 255, 255, 0.1));
  align-items: center;
  padding: 10px 4px;
  gap: 8px;
  flex-shrink: 0;
}

.nav-tab-btn {
  background: transparent;
  border: none;
  width: 48px;
  height: 46px;
  border-radius: 10px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  color: var(--editorColor, #abb2bf);
  opacity: 0.65;
  transition: background-color 0.15s ease, opacity 0.15s ease;
}

.nav-icon {
  font-size: 17px;
  line-height: 1.1;
}

.nav-tiny-label {
  font-size: 9.5px;
  font-weight: 600;
}

.nav-tab-btn:hover {
  opacity: 0.95;
  background-color: var(--tabHoverBgColor);
}

.nav-tab-btn.active {
  opacity: 1;
  background-color: color-mix(in srgb, var(--primaryColor, #4d78cc) 20%, transparent);
  color: var(--primaryColor, #4d78cc);
}

.sidebar-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  height: 100%;
  overflow: hidden;
}

.sidebar-top-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-bottom: 1px solid var(--borderColor);
}

.header-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.sidebar-section-title {
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.6px;
  color: var(--titleBarTextColor, inherit);
}

.stats-pill {
  font-size: 10.5px;
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--tabHoverBgColor);
  color: var(--editorColor60, inherit);
  font-weight: 600;
}

.sidebar-close-btn {
  background: transparent;
  border: none;
  font-size: 18px;
  width: 34px;
  height: 34px;
  border-radius: 8px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--editorColor60, #888);
}

.sidebar-close-btn:hover {
  background-color: var(--tabHoverBgColor);
  color: var(--editorColor);
}

.quick-doc-actions {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
  padding: 10px 12px;
  border-bottom: 1px solid var(--borderColor);
}

.quick-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 7px 4px;
  border-radius: 9px;
  border: 1px solid var(--borderColor);
  background-color: var(--tabActiveBgColor, var(--editorBgColor));
  color: var(--editorColor, inherit);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.14s ease, transform 0.1s ease;
}

.quick-btn:active:not(:disabled) {
  transform: scale(0.95);
}

.quick-btn:hover:not(:disabled) {
  border-color: var(--primaryColor, #4d78cc);
}

.quick-btn:disabled {
  opacity: 0.4;
  cursor: default;
}

.doc-meta-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 14px;
  font-size: 11.5px;
  background-color: var(--tabHoverBgColor);
  border-bottom: 1px solid var(--borderColor);
  gap: 8px;
}

.doc-meta-name {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--editorColor);
}

.doc-meta-counts {
  color: var(--editorColor60, #888);
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.panel-section {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  padding: 10px 12px;
  box-sizing: border-box;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--borderColor);
  margin-bottom: 8px;
  flex-shrink: 0;
}

.panel-title {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: var(--editorColor60, #888);
}

.panel-badge {
  font-size: 11px;
  font-weight: 600;
  color: var(--primaryColor);
}

.header-actions {
  display: flex;
  gap: 4px;
}

.action-btn {
  background: transparent;
  border: 1px solid transparent;
  cursor: pointer;
  font-size: 13px;
  width: 32px;
  height: 30px;
  border-radius: 7px;
  color: var(--editorColor);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.action-btn:hover {
  background-color: var(--tabHoverBgColor);
  border-color: var(--borderColor);
}

.panel-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

/* Outline */
.toc-item {
  padding: 9px 10px;
  border-radius: 7px;
  cursor: pointer;
  font-size: 13px;
  display: flex;
  gap: 8px;
  align-items: center;
  color: var(--editorColor);
}

.toc-item:hover {
  background-color: var(--tabHoverBgColor);
}

.toc-level {
  font-size: 10px;
  font-weight: 700;
  padding: 2px 5px;
  border-radius: 4px;
  background: var(--tabHoverBgColor);
  color: var(--primaryColor);
  font-family: monospace;
  flex-shrink: 0;
}

.toc-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Search */
.search-input-wrapper {
  position: relative;
  display: flex;
  align-items: center;
  margin-bottom: 10px;
  flex-shrink: 0;
}

.search-input {
  width: 100%;
  padding: 9px 32px 9px 12px;
  border-radius: 9px;
  border: 1px solid var(--borderColor);
  font-size: 13px;
  outline: none;
  background-color: var(--editorBgColor);
  color: var(--editorColor);
  box-sizing: border-box;
}

.search-input:focus {
  border-color: var(--primaryColor);
}

.search-clear-btn {
  position: absolute;
  right: 8px;
  background: transparent;
  border: none;
  color: var(--editorColor60);
  font-size: 14px;
  cursor: pointer;
  padding: 4px;
}

.search-result-item {
  padding: 10px;
  border-radius: 9px;
  cursor: pointer;
  margin-bottom: 8px;
  background-color: var(--editorBgColor);
  border: 1px solid var(--borderColor);
}

.search-result-item:hover {
  border-color: var(--primaryColor);
}

.result-file {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  font-size: 13px;
  margin-bottom: 5px;
  color: var(--editorColor);
}

.result-path {
  font-size: 10.5px;
  font-weight: 400;
  color: var(--editorColor50);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-match {
  font-size: 11.5px;
  padding: 4px 6px;
  border-radius: 5px;
  color: var(--editorColor80, var(--editorColor));
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.result-match:hover {
  background-color: var(--tabHoverBgColor);
}

.line-no {
  color: var(--primaryColor);
  font-weight: 600;
  font-family: monospace;
  margin-right: 6px;
}

/* Recent */
.recent-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border-radius: 8px;
  cursor: pointer;
  margin-bottom: 4px;
}

.recent-item:hover {
  background-color: var(--tabHoverBgColor);
}

.recent-icon {
  font-size: 16px;
  flex-shrink: 0;
}

.recent-details {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.recent-name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--editorColor);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-path {
  font-size: 11px;
  color: var(--editorColor50);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-time {
  font-size: 11px;
  color: var(--editorColor50);
  flex-shrink: 0;
}

/* Themes */
.themes-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.theme-group-label {
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.6px;
  color: var(--editorColor50);
  padding: 2px 4px;
}

.theme-card-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid var(--borderColor);
  background-color: var(--editorBgColor);
  cursor: pointer;
  transition: border-color 0.14s ease;
}

.theme-card-item.active {
  border-color: var(--primaryColor);
  background-color: color-mix(in srgb, var(--primaryColor) 12%, var(--editorBgColor));
}

.swatch-trio {
  display: flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
}

.swatch-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 1px solid rgba(128, 128, 128, 0.35);
}

.theme-info {
  flex: 1;
  min-width: 0;
}

.theme-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--editorColor);
}

.theme-check {
  color: var(--primaryColor);
  font-weight: 800;
  font-size: 15px;
}

/* Tools & Settings */
.settings-stack {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.mode-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 7px;
}

.mode-tile {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 10px;
  border-radius: 9px;
  border: 1px solid var(--borderColor);
  background-color: var(--editorBgColor);
  color: var(--editorColor);
  cursor: pointer;
  font-size: 12.5px;
  font-weight: 600;
  text-align: left;
}

.mode-tile.active {
  border-color: var(--primaryColor);
  background-color: color-mix(in srgb, var(--primaryColor) 16%, var(--editorBgColor));
  color: var(--primaryColor);
}

.tile-icon {
  font-size: 15px;
  flex-shrink: 0;
}

.zoom-card {
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid var(--borderColor);
  background-color: var(--editorBgColor);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.zoom-card-row {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  color: var(--editorColor);
}

.zoom-card-actions {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
}

.zoom-pill-btn {
  padding: 7px 4px;
  border-radius: 7px;
  border: 1px solid var(--borderColor);
  background: var(--tabHoverBgColor);
  color: var(--editorColor);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.action-card-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 12px;
  border-radius: 10px;
  border: 1px solid var(--borderColor);
  background-color: var(--editorBgColor);
  color: var(--editorColor);
  text-align: left;
  cursor: pointer;
}

.action-card-btn:hover:not(:disabled) {
  border-color: var(--primaryColor);
}

.action-card-btn:disabled {
  opacity: 0.45;
  cursor: default;
}

.card-icon {
  font-size: 19px;
}

.card-text {
  min-width: 0;
}

.card-title {
  font-size: 13px;
  font-weight: 600;
}

.card-subtitle {
  font-size: 11px;
  color: var(--editorColor50);
}

.empty-hint {
  padding: 20px 10px;
  font-size: 12.5px;
  color: var(--editorColor50);
  text-align: center;
  line-height: 1.5;
}
</style>
