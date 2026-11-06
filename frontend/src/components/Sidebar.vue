<template>
  <aside class="sidebar-container" @click.stop>
    <!-- Left Icon Navigation Bar -->
    <div class="sidebar-nav">
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'menu' }"
        title="Menu & Actions"
        @click="preferencesStore.setSidebarTab('menu')"
      >
        <span class="icon">☰</span>
      </button>
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'files' }"
        title="Workspace Files"
        @click="preferencesStore.setSidebarTab('files')"
      >
        <span class="icon">📁</span>
      </button>
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'toc' }"
        title="Table of Contents (Outline)"
        @click="preferencesStore.setSidebarTab('toc')"
      >
        <span class="icon">📑</span>
      </button>
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'search' }"
        title="Search in Workspace"
        @click="preferencesStore.setSidebarTab('search')"
      >
        <span class="icon">🔍</span>
      </button>
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'recent' }"
        title="Recent Documents"
        @click="preferencesStore.setSidebarTab('recent')"
      >
        <span class="icon">🕒</span>
      </button>
      <button
        class="nav-tab-btn"
        :class="{ active: preferencesStore.activeSidebarTab === 'themes' }"
        title="Themes"
        @click="preferencesStore.setSidebarTab('themes')"
      >
        <span class="icon">🎨</span>
      </button>
    </div>

    <!-- Main Sidebar Content Panel -->
    <div class="sidebar-content">
      <!-- Sidebar Header with Close Button -->
      <div class="sidebar-top-header">
        <div class="sidebar-brand">
          <span class="sidebar-logo">Ⓜ️</span>
          <span class="sidebar-title">MarkText</span>
        </div>
        <button
          class="sidebar-close-btn"
          title="Close Sidebar"
          aria-label="Close Sidebar"
          @click="preferencesStore.closeSidebar()"
        >
          ✕
        </button>
      </div>

      <!-- Quick Menus Strip (File, Edit, View, Themes, Help) -->
      <div class="sidebar-menu-strip">
        <!-- File Dropdown -->
        <el-dropdown trigger="click">
          <span class="menu-pill">File ▾</span>
          <template #dropdown>
            <el-dropdown-menu class="dropdown-styled">
              <el-dropdown-item @click="handleNewDocument">New Document (Ctrl+N)</el-dropdown-item>
              <el-dropdown-item @click="handleOpenFile">Open File... (Ctrl+O)</el-dropdown-item>
              <el-dropdown-item @click="handleOpenRecent">Open Recent (15 Files)...</el-dropdown-item>
              <el-dropdown-item :disabled="!editorStore.activeTab" @click="handleSaveDocument">Save (Ctrl+S)</el-dropdown-item>
              <el-dropdown-item :disabled="!editorStore.activeTab" @click="handleOpenExport">Export HTML / PDF...</el-dropdown-item>
              <el-dropdown-item :disabled="!editorStore.activeTab" divided @click="handleCloseDocument">Close Document</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <!-- Edit Dropdown -->
        <el-dropdown trigger="click">
          <span class="menu-pill">Edit ▾</span>
          <template #dropdown>
            <el-dropdown-menu class="dropdown-styled">
              <el-dropdown-item :disabled="!editorStore.activeTab" @click="handleUndo">
                <span class="menu-item-with-shortcut"><span>Undo</span><span class="shortcut-tag">Ctrl+Z</span></span>
              </el-dropdown-item>
              <el-dropdown-item :disabled="!editorStore.activeTab" @click="handleRedo">
                <span class="menu-item-with-shortcut"><span>Redo</span><span class="shortcut-tag">Ctrl+Y</span></span>
              </el-dropdown-item>
              <el-dropdown-item :disabled="!editorStore.activeTab" divided @click="handleSelectAll">
                <span class="menu-item-with-shortcut"><span>Select All</span><span class="shortcut-tag">Ctrl+A</span></span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <!-- View Dropdown -->
        <el-dropdown trigger="click">
          <span class="menu-pill">View ▾</span>
          <template #dropdown>
            <el-dropdown-menu class="dropdown-styled">
              <el-dropdown-item @click="preferencesStore.toggleSourceCodeMode()">
                {{ preferencesStore.settings.sourceCodeMode ? '✓ WYSIWYG Mode' : 'Source Code Mode' }}
              </el-dropdown-item>
              <el-dropdown-item @click="preferencesStore.toggleFocusMode()">
                {{ preferencesStore.settings.focusMode ? '✓ Focus Mode' : 'Focus Mode' }}
              </el-dropdown-item>
              <el-dropdown-item @click="preferencesStore.toggleTypewriterMode()">
                {{ preferencesStore.settings.typewriterMode ? '✓ Typewriter Mode' : 'Typewriter Mode' }}
              </el-dropdown-item>
              <el-dropdown-item @click="toggleFullScreen">
                Toggle Fullscreen (F11)
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <!-- Help Dropdown -->
        <el-dropdown trigger="click">
          <span class="menu-pill">Help ▾</span>
          <template #dropdown>
            <el-dropdown-menu class="dropdown-styled">
              <el-dropdown-item @click="handleOpenAbout">About MarkText</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>

      <!-- Quick Mode Toggle Buttons Row (Moved from HeaderBar) -->
      <div class="sidebar-mode-toggles">
        <button
          class="mode-toggle-btn"
          :class="{ active: preferencesStore.settings.sourceCodeMode }"
          title="Toggle Source Code Mode"
          @click="preferencesStore.toggleSourceCodeMode"
        >
          <span class="toggle-icon">&lt;/&gt;</span>
          <span class="toggle-label">Source</span>
        </button>

        <button
          class="mode-toggle-btn"
          :class="{ active: preferencesStore.settings.focusMode }"
          title="Toggle Focus Mode"
          @click="preferencesStore.toggleFocusMode"
        >
          <span class="toggle-icon">🎯</span>
          <span class="toggle-label">Focus</span>
        </button>

        <button
          class="mode-toggle-btn"
          :class="{ active: preferencesStore.settings.typewriterMode }"
          title="Toggle Typewriter Mode"
          @click="preferencesStore.toggleTypewriterMode"
        >
          <span class="toggle-icon">⌨️</span>
          <span class="toggle-label">Typewriter</span>
        </button>

        <button
          class="mode-toggle-btn"
          title="Toggle Fullscreen"
          @click="toggleFullScreen"
        >
          <span class="toggle-icon">⛶</span>
          <span class="toggle-label">Full</span>
        </button>
      </div>

      <!-- TAB 1: Menu & Actions Tab -->
      <div v-if="preferencesStore.activeSidebarTab === 'menu'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">ACTIONS &amp; EXPORT</span>
        </div>
        <div class="menu-actions-list">
          <button class="action-card-btn" @click="handleNewDocument">
            <span class="card-icon">📄</span>
            <div class="card-text">
              <div class="card-title">New Document</div>
              <div class="card-subtitle">Create a blank markdown note (Ctrl+N)</div>
            </div>
          </button>

          <button class="action-card-btn" @click="handleOpenFile">
            <span class="card-icon">📂</span>
            <div class="card-text">
              <div class="card-title">Open Local File...</div>
              <div class="card-subtitle">Open file from phone or computer (Ctrl+O)</div>
            </div>
          </button>

          <button class="action-card-btn" @click="handleOpenRecent">
            <span class="card-icon">🕒</span>
            <div class="card-text">
              <div class="card-title">Open Recent (15 Files)</div>
              <div class="card-subtitle">Quickly open from your 15 most recent files</div>
            </div>
          </button>

          <button class="action-card-btn" :disabled="!editorStore.activeTab" @click="handleSaveDocument">
            <span class="card-icon">💾</span>
            <div class="card-text">
              <div class="card-title">Save Document</div>
              <div class="card-subtitle">Save current document to workspace (Ctrl+S)</div>
            </div>
          </button>

          <button class="action-card-btn" :disabled="!editorStore.activeTab" @click="handleOpenExport">
            <span class="card-icon">📤</span>
            <div class="card-text">
              <div class="card-title">Export Document</div>
              <div class="card-subtitle">Export to styled HTML or PDF</div>
            </div>
          </button>

          <button class="action-card-btn" @click="preferencesStore.setSidebarTab('themes')">
            <span class="card-icon">🎨</span>
            <div class="card-text">
              <div class="card-title">Theme Settings</div>
              <div class="card-subtitle">Choose from 20+ dark and light themes</div>
            </div>
          </button>

          <button class="action-card-btn" @click="handleOpenAbout">
            <span class="card-icon">ℹ️</span>
            <div class="card-text">
              <div class="card-title">About MarkText</div>
              <div class="card-subtitle">Version and system info</div>
            </div>
          </button>
        </div>
      </div>

      <!-- TAB 2: Files Tab (Workspace Tree) -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'files'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">WORKSPACE</span>
          <div class="header-actions">
            <button class="action-btn" title="Open Local File" @click="handleOpenFile">📂</button>
            <button class="action-btn" title="New Document" @click="promptNewFile">📄+</button>
            <button class="action-btn" title="New Folder" @click="promptNewFolder">📁+</button>
            <button class="action-btn" title="Refresh" @click="workspaceStore.refreshTree">🔄</button>
          </div>
        </div>

        <div class="tree-list">
          <template v-for="node in workspaceStore.tree" :key="node.path">
            <div
              v-if="node.is_dir"
              class="tree-node folder-node"
              @click="workspaceStore.toggleExpand(node.path)"
            >
              <span class="chevron">{{ workspaceStore.isExpanded(node.path) ? '▼' : '▶' }}</span>
              <span class="icon">📁</span>
              <span class="name">{{ node.name }}</span>
              <div class="node-actions" @click.stop>
                <button title="Rename" @click="promptRename(node.path, node.name)">✏️</button>
                <button title="Delete" @click="promptDelete(node.path)">🗑️</button>
              </div>
            </div>

            <!-- Children if folder expanded -->
            <div
              v-if="node.is_dir && workspaceStore.isExpanded(node.path)"
              class="tree-children"
            >
              <div
                v-for="child in node.children || []"
                :key="child.path"
                class="tree-node file-node"
                :class="{ active: editorStore.activeTab?.path === child.path }"
                @click="openFileAndClose(child.path)"
              >
                <span class="icon">{{ child.is_dir ? '📁' : '📝' }}</span>
                <span class="name">{{ child.name }}</span>
                <div class="node-actions" @click.stop>
                  <button title="Rename" @click="promptRename(child.path, child.name)">✏️</button>
                  <button title="Delete" @click="promptDelete(child.path)">🗑️</button>
                </div>
              </div>
            </div>

            <div
              v-else-if="!node.is_dir"
              class="tree-node file-node"
              :class="{ active: editorStore.activeTab?.path === node.path }"
              @click="openFileAndClose(node.path)"
            >
              <span class="icon">📝</span>
              <span class="name">{{ node.name }}</span>
              <div class="node-actions" @click.stop>
                <button title="Rename" @click="promptRename(node.path, node.name)">✏️</button>
                <button title="Delete" @click="promptDelete(node.path)">🗑️</button>
              </div>
            </div>
          </template>

          <div v-if="workspaceStore.tree.length === 0" class="empty-hint">
            Workspace is empty. Create a document or folder to get started.
          </div>
        </div>
      </div>

      <!-- TAB 3: Outline (TOC) Tab -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'toc'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">OUTLINE</span>
        </div>
        <div class="toc-list">
          <div
            v-for="(item, idx) in editorStore.toc"
            :key="idx"
            class="toc-item"
            :style="{ paddingLeft: `${(item.level - 1) * 14 + 10}px` }"
            @click="scrollToHeading(item)"
          >
            <span class="toc-level">H{{ item.level }}</span>
            <span class="toc-text">{{ item.content }}</span>
          </div>
          <div v-if="editorStore.toc.length === 0" class="empty-hint">
            No headings found in current document.
          </div>
        </div>
      </div>

      <!-- TAB 4: Search Tab -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'search'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">SEARCH WORKSPACE</span>
        </div>
        <div class="search-input-wrapper">
          <input
            v-model="searchInput"
            placeholder="Type to search workspace..."
            class="search-input"
            @keyup.enter="performSearch"
          />
          <button class="action-btn" title="Search" @click="performSearch">🔍</button>
        </div>
        <div class="search-results">
          <div
            v-for="res in workspaceStore.searchResults"
            :key="res.path"
            class="search-result-item"
            @click="openFileAndClose(res.path)"
          >
            <div class="result-file">📝 {{ res.filename }}</div>
            <div
              v-for="(match, mIdx) in res.matches.slice(0, 3)"
              :key="mIdx"
              class="result-match"
            >
              <span class="line-no">L{{ match.line_number }}:</span>
              <span class="line-snippet">{{ match.line_text }}</span>
            </div>
          </div>
          <div v-if="workspaceStore.searchResults.length === 0 && searchInput" class="empty-hint">
            No matching files found.
          </div>
        </div>
      </div>

      <!-- TAB 5: Recent Tab -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'recent'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">RECENT DOCUMENTS</span>
        </div>
        <div class="recent-list">
          <div
            v-for="rec in workspaceStore.recentFiles"
            :key="rec.path"
            class="recent-item"
            @click="openFileAndClose(rec.path)"
          >
            <span class="icon">🕒</span>
            <div class="recent-details">
              <span class="recent-name">{{ rec.name }}</span>
              <span class="recent-path">{{ rec.path }}</span>
            </div>
          </div>
          <div v-if="workspaceStore.recentFiles.length === 0" class="empty-hint">
            No recent documents.
          </div>
        </div>
      </div>

      <!-- TAB 6: Themes Tab -->
      <div v-else-if="preferencesStore.activeSidebarTab === 'themes'" class="panel-section">
        <div class="panel-header">
          <span class="panel-title">THEMES</span>
        </div>
        <div class="themes-list">
          <div
            v-for="t in THEMES"
            :key="t.id"
            class="theme-card-item"
            :class="{ active: preferencesStore.settings.theme === t.id }"
            @click="preferencesStore.setTheme(t.id)"
          >
            <span class="theme-icon">{{ t.dark ? '🌙' : '☀️' }}</span>
            <div class="theme-info">
              <div class="theme-name">{{ t.name }}</div>
              <div class="theme-type">{{ t.dark ? 'Dark Mode' : 'Light Mode' }}</div>
            </div>
            <span v-if="preferencesStore.settings.theme === t.id" class="theme-check">✓</span>
          </div>
        </div>
      </div>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { usePreferencesStore, THEMES } from '@/stores/preferences'
import { useWorkspaceStore } from '@/stores/workspace'
import { useEditorStore, type TocItem } from '@/stores/editor'
import { ElMessageBox, ElMessage } from 'element-plus'

const preferencesStore = usePreferencesStore()
const workspaceStore = useWorkspaceStore()
const editorStore = useEditorStore()

const emit = defineEmits<{
  (e: 'trigger-open-file'): void
  (e: 'open-export'): void
  (e: 'open-about'): void
  (e: 'open-recent'): void
  (e: 'undo'): void
  (e: 'redo'): void
  (e: 'select-all'): void
}>()

const searchInput = ref('')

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

function handleSaveDocument() {
  editorStore.saveCurrentDocument()
}

function handleOpenExport() {
  emit('open-export')
  preferencesStore.closeSidebar()
}

function handleOpenAbout() {
  emit('open-about')
  preferencesStore.closeSidebar()
}

function handleCloseDocument() {
  if (editorStore.activeTabId) {
    editorStore.closeTab(editorStore.activeTabId)
  }
}

function handleUndo() {
  emit('undo')
}

function handleRedo() {
  emit('redo')
}

function handleSelectAll() {
  emit('select-all')
}

function toggleFullScreen() {
  if (!document.fullscreenElement) {
    document.documentElement.requestFullscreen().catch(() => {})
  } else {
    document.exitFullscreen().catch(() => {})
  }
}

async function openFileAndClose(path: string) {
  try {
    await editorStore.openDocument(path)
    preferencesStore.closeSidebar()
  } catch (err: any) {
    ElMessage.error(`Failed to open file: ${err.message}`)
  }
}

async function promptNewFile() {
  try {
    const { value } = await ElMessageBox.prompt('Enter filename (e.g. notes.md):', 'New Document', {
      confirmButtonText: 'Create',
      cancelButtonText: 'Cancel',
      inputPattern: /^[\w\-. ]+$/,
      inputErrorMessage: 'Invalid filename'
    })
    if (value) {
      const filename = value.endsWith('.md') ? value : `${value}.md`
      await workspaceStore.createFile(filename)
      await editorStore.openDocument(filename)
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
      await workspaceStore.createFolder(value)
      ElMessage.success(`Created folder ${value}`)
    }
  } catch {}
}

async function promptRename(path: string, oldName: string) {
  try {
    const { value } = await ElMessageBox.prompt('New name:', 'Rename', {
      inputValue: oldName,
      confirmButtonText: 'Rename',
      cancelButtonText: 'Cancel'
    })
    if (value && value !== oldName) {
      await workspaceStore.renameItem(path, value)
      ElMessage.success('Renamed successfully')
    }
  } catch {}
}

async function promptDelete(path: string) {
  try {
    await ElMessageBox.confirm(`Are you sure you want to delete ${path}?`, 'Delete', {
      confirmButtonText: 'Delete',
      cancelButtonText: 'Cancel',
      type: 'warning'
    })
    await workspaceStore.deleteItem(path)
    ElMessage.success('Deleted successfully')
  } catch {}
}

async function performSearch() {
  if (searchInput.value.trim()) {
    await workspaceStore.search(searchInput.value.trim())
  }
}

function scrollToHeading(item: TocItem) {
  const el = document.getElementById(item.slug)
  if (el) {
    el.scrollIntoView({ behavior: 'smooth' })
    preferencesStore.closeSidebar()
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
  width: 320px;
  max-width: 86vw;
  height: 100%;
  background-color: var(--sideBarBgColor, #f8f9fa);
  border-right: 1px solid var(--borderColor, #e5e6e8);
  box-sizing: border-box;
  z-index: 1000;
  box-shadow: 4px 0 24px rgba(0, 0, 0, 0.22);
}

.sidebar-nav {
  display: flex;
  flex-direction: column;
  width: 44px;
  background-color: var(--sideBarNavBg, #f0f1f3);
  border-right: 1px solid var(--borderColor, #e5e6e8);
  align-items: center;
  padding-top: 10px;
  gap: 8px;
  flex-shrink: 0;
}

.nav-tab-btn {
  background: transparent;
  border: none;
  width: 34px;
  height: 34px;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0.65;
  font-size: 16px;
  transition: background-color 0.15s, opacity 0.15s;
}

.nav-tab-btn:hover {
  opacity: 1;
  background-color: rgba(0, 0, 0, 0.08);
}

.nav-tab-btn.active {
  opacity: 1;
  background-color: rgba(64, 158, 255, 0.15);
  color: var(--primaryColor, #409eff);
}

.sidebar-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
  min-width: 0;
}

.sidebar-top-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  background-color: rgba(0, 0, 0, 0.02);
}

.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 700;
  font-size: 14px;
  color: var(--titleBarTextColor, #333333);
}

.sidebar-close-btn {
  background: transparent;
  border: none;
  font-size: 16px;
  width: 28px;
  height: 28px;
  border-radius: 4px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #888;
  transition: background-color 0.15s, color 0.15s;
}

.sidebar-close-btn:hover {
  background-color: rgba(0, 0, 0, 0.08);
  color: #222;
}

.sidebar-menu-strip {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  background-color: rgba(0, 0, 0, 0.015);
  flex-wrap: wrap;
}

.menu-pill {
  font-size: 12px;
  padding: 3px 7px;
  border-radius: 4px;
  cursor: pointer;
  color: var(--titleBarTextColor, #444);
  user-select: none;
  transition: background-color 0.15s;
}

.menu-pill:hover {
  background-color: rgba(0, 0, 0, 0.08);
}

.sidebar-mode-toggles {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 4px;
  padding: 8px 10px;
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
}

.mode-toggle-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 6px 2px;
  border-radius: 6px;
  border: 1px solid var(--borderColor, #e5e6e8);
  background-color: var(--editorBgColor, #ffffff);
  cursor: pointer;
  color: var(--editorColor, #333333);
  font-size: 11px;
  transition: background-color 0.15s, border-color 0.15s;
}

.mode-toggle-btn:hover {
  background-color: rgba(0, 0, 0, 0.05);
}

.mode-toggle-btn.active {
  background-color: rgba(64, 158, 255, 0.15);
  border-color: var(--primaryColor, #409eff);
  color: var(--primaryColor, #409eff);
  font-weight: 600;
}

.toggle-icon {
  font-size: 13px;
  margin-bottom: 2px;
}

.toggle-label {
  font-size: 10px;
}

.panel-section {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 10px;
  box-sizing: border-box;
  overflow-y: auto;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  margin-bottom: 8px;
}

.panel-title {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: var(--sideBarTitleColor, #888888);
}

.header-actions {
  display: flex;
  gap: 4px;
}

.action-btn {
  background: transparent;
  border: none;
  cursor: pointer;
  font-size: 12px;
  padding: 4px 6px;
  border-radius: 4px;
  color: inherit;
}
.action-btn:hover {
  background-color: rgba(0, 0, 0, 0.08);
}

.menu-actions-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 4px;
}

.action-card-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid var(--borderColor, #e5e6e8);
  background-color: var(--editorBgColor, #ffffff);
  color: var(--editorColor, #333333);
  text-align: left;
  cursor: pointer;
  transition: transform 0.12s, box-shadow 0.12s, background-color 0.12s;
}

.action-card-btn:hover:not(:disabled) {
  background-color: rgba(64, 158, 255, 0.06);
  border-color: var(--primaryColor, #409eff);
  transform: translateY(-1px);
}

.action-card-btn:disabled {
  opacity: 0.45;
  cursor: default;
}

.card-icon {
  font-size: 20px;
}

.card-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.card-title {
  font-size: 13px;
  font-weight: 600;
}

.card-subtitle {
  font-size: 11px;
  color: #888;
}

.tree-list, .toc-list, .search-results, .recent-list, .themes-list {
  flex: 1;
  overflow-y: auto;
}

.tree-node {
  display: flex;
  align-items: center;
  min-height: 32px;
  padding: 4px 8px;
  border-radius: 6px;
  cursor: pointer;
  gap: 6px;
  font-size: 13px;
  color: var(--sideBarColor, #333333);
  user-select: none;
}

.tree-node:hover {
  background-color: var(--sideBarItemHoverBgColor, rgba(0, 0, 0, 0.05));
}

.tree-node.active {
  background-color: rgba(64, 158, 255, 0.14);
  color: var(--primaryColor, #409eff);
  font-weight: 500;
}

.tree-node .name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tree-children {
  padding-left: 14px;
}

.node-actions {
  display: none;
  gap: 4px;
}

.tree-node:hover .node-actions {
  display: flex;
}

.node-actions button {
  background: transparent;
  border: none;
  font-size: 11px;
  cursor: pointer;
  padding: 2px;
}

.toc-item {
  padding: 6px 8px;
  border-radius: 4px;
  cursor: pointer;
  font-size: 12px;
  display: flex;
  gap: 6px;
  align-items: center;
  color: var(--sideBarColor, #444);
}
.toc-item:hover {
  background-color: rgba(0, 0, 0, 0.05);
}
.toc-level {
  font-size: 10px;
  color: #999;
  font-family: monospace;
}
.toc-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.search-input-wrapper {
  display: flex;
  gap: 4px;
  margin-bottom: 8px;
}

.search-input {
  flex: 1;
  padding: 6px 10px;
  border-radius: 6px;
  border: 1px solid var(--borderColor, #e5e6e8);
  font-size: 12px;
  outline: none;
  background-color: var(--editorBgColor, #ffffff);
  color: inherit;
}

.search-result-item {
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 6px;
  background-color: var(--editorBgColor, #ffffff);
  border: 1px solid var(--borderColor, #e5e6e8);
}
.search-result-item:hover {
  border-color: var(--primaryColor, #409eff);
}
.result-file {
  font-weight: 600;
  font-size: 12px;
  margin-bottom: 4px;
}
.result-match {
  font-size: 11px;
  color: #666;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.line-no {
  color: #999;
  margin-right: 4px;
}

.recent-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}
.recent-item:hover {
  background-color: rgba(0, 0, 0, 0.05);
}
.recent-details {
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.recent-name {
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.recent-path {
  font-size: 10px;
  color: #888;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.themes-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.theme-card-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 6px;
  border: 1px solid var(--borderColor, #e5e6e8);
  background-color: var(--editorBgColor, #ffffff);
  cursor: pointer;
  transition: border-color 0.15s, background-color 0.15s;
}

.theme-card-item:hover {
  background-color: rgba(0, 0, 0, 0.04);
}

.theme-card-item.active {
  border-color: var(--primaryColor, #409eff);
  background-color: rgba(64, 158, 255, 0.1);
}

.theme-icon {
  font-size: 16px;
}

.theme-info {
  flex: 1;
}

.theme-name {
  font-size: 12px;
  font-weight: 600;
}

.theme-type {
  font-size: 10px;
  color: #888;
}

.theme-check {
  color: var(--primaryColor, #409eff);
  font-weight: bold;
}

.empty-hint {
  padding: 16px 8px;
  font-size: 12px;
  color: #888;
  text-align: center;
}

.menu-item-with-shortcut {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 170px;
}

.shortcut-tag {
  font-size: 11px;
  color: #999;
}

.dropdown-styled {
  border-radius: 8px;
}
</style>
