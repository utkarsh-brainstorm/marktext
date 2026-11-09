<template>
  <div
    class="app-container"
    :class="{ 'focus-mode': preferencesStore.settings.focusMode, 'is-android-app': isAndroidApp }"
    @dragover.prevent
    @drop="handleWindowFileDrop"
  >
    <!-- Hidden Local File Input with validation for Markdown and plain text files -->
    <input
      ref="localFileInputRef"
      type="file"
      multiple
      accept=".md,.markdown,.mdown,.mmd,.mkd,.mdwn,.mdtxt,.mdtext,.txt,.text,text/markdown,text/plain,*/*"
      style="display: none"
      @change="handleLocalFileSelect"
    />

    <!-- Minimal Top Header Bar (App icon, MarkText, +/-, Undo/Redo, Save) -->
    <HeaderBar
      @undo="handleUndo"
      @redo="handleRedo"
    />

    <!-- Recovery Prompt Banner if unexpected shutdown -->
    <RecoveryPrompt />

    <!-- Main Workspace Area -->
    <div class="main-body">
      <!-- Hovering Sidebar Backdrop Overlay -->
      <Transition name="backdrop-fade">
        <div
          v-if="preferencesStore.sidebarOpen"
          class="sidebar-backdrop"
          aria-hidden="true"
          @click="preferencesStore.closeSidebar()"
        />
      </Transition>

      <!-- Hovering Drawer Sidebar (Slides in over the canvas) -->
      <Transition name="sidebar-slide">
        <Sidebar
          v-if="preferencesStore.sidebarOpen"
          @trigger-open-file="triggerLocalFileOpen"
          @open-export="openExportDialog"
          @open-about="openAboutDialog"
          @open-recent="openRecentDialog"
          @undo="handleUndo"
          @redo="handleRedo"
          @select-all="handleSelectAll"
        />
      </Transition>

      <!-- Editor Content Area: Takes full canvas width, never squished -->
      <div class="editor-area" @click="handleEditorAreaClick">
        <!-- Multiple Document Tabs (Desktop Only) -->
        <TabBar v-if="!isAndroidApp" />

        <!-- Document Views -->
        <div
          v-if="editorStore.activeTab"
          class="editor-viewport"
          @click="handleEditorAreaClick"
        >
          <!-- WYSIWYG Mode (Muya): Fast in-place setContent on tab switch (no slow 5-second unmounts) -->
          <MuyaEditor
            v-if="!preferencesStore.settings.sourceCodeMode"
            ref="muyaEditorRef"
            :tab-id="editorStore.activeTab.id"
            :model-value="editorStore.activeTab.markdown"
            :doc-path="editorStore.activeTab.path"
            @update:model-value="onContentUpdate"
          />

          <!-- Source Code Mode (CodeMirror) -->
          <SourceEditor
            v-else
            ref="sourceEditorRef"
            :tab-id="editorStore.activeTab.id"
            :model-value="editorStore.activeTab.markdown"
            @update:model-value="onContentUpdate"
          />
        </div>

        <!-- Empty State (No Document Open) -->
        <div v-else class="empty-state" @click="handleEditorAreaClick">
          <div class="empty-card">
            <img :src="logoUrl" alt="MarkText" class="empty-logo-img" />
            <h2>Welcome to MarkText</h2>
            <p>A lightweight, real-time WYSIWYG Markdown editor.</p>

            <div class="quick-actions">
              <el-button type="primary" size="large" @click="createNewDoc">
                📄 New Document
              </el-button>
              <el-button size="large" @click="triggerLocalFileOpen">
                📂 Open File...
              </el-button>
              <el-button size="large" @click="openRecentDialog">
                🕒 Recent Files (15)
              </el-button>
            </div>

            <!-- Recent 15 Files Quick Access Section on Empty State -->
            <div v-if="workspaceStore.recentFiles.length > 0" class="empty-recent-section">
              <div class="empty-recent-title">RECENT DOCUMENTS</div>
              <div class="empty-recent-list">
                <div
                  v-for="rec in workspaceStore.recentFiles.slice(0, 15)"
                  :key="rec.path"
                  class="empty-recent-item"
                  @click="openLocalRecent(rec.path)"
                >
                  <span class="empty-recent-icon">📝</span>
                  <span class="empty-recent-name">{{ rec.name }}</span>
                </div>
              </div>
            </div>

            <div class="shortcuts-guide">
              <div class="shortcut-row"><span>Undo / Redo:</span> <kbd>Ctrl</kbd> + <kbd>Z</kbd> / <kbd>Ctrl</kbd> + <kbd>Y</kbd></div>
              <div class="shortcut-row"><span>Open Recent (15):</span> <kbd>Ctrl</kbd> + <kbd>P</kbd></div>
              <div class="shortcut-row"><span>Save Document:</span> <kbd>Ctrl</kbd> + <kbd>S</kbd></div>
              <div class="shortcut-row"><span>New Document:</span> <kbd>Ctrl</kbd> + <kbd>N</kbd></div>
              <div class="shortcut-row"><span>Source Code Mode:</span> <kbd>Ctrl</kbd> + <kbd>Shift</kbd> + <kbd>S</kbd></div>
              <div class="shortcut-row"><span>Focus Mode:</span> <kbd>Ctrl</kbd> + <kbd>Shift</kbd> + <kbd>F</kbd></div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Modals -->
    <ExportDialog ref="exportDialogRef" />
    <AboutDialog ref="aboutDialogRef" />
    <RecentFilesDialog ref="recentFilesDialogRef" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import HeaderBar from '@/components/HeaderBar.vue'
import TabBar from '@/components/TabBar.vue'
import Sidebar from '@/components/Sidebar.vue'
import MuyaEditor from '@/components/MuyaEditor.vue'
import SourceEditor from '@/components/SourceEditor.vue'
import ExportDialog from '@/components/ExportDialog.vue'
import AboutDialog from '@/components/AboutDialog.vue'
import RecentFilesDialog from '@/components/RecentFilesDialog.vue'
import RecoveryPrompt from '@/components/RecoveryPrompt.vue'
import logoUrl from '@/assets/logo.png'

import { useEditorStore, isSupportedFile } from '@/stores/editor'
import { useWorkspaceStore } from '@/stores/workspace'
import { usePreferencesStore } from '@/stores/preferences'
import { ElMessage } from 'element-plus'

const editorStore = useEditorStore()
const workspaceStore = useWorkspaceStore()
const preferencesStore = usePreferencesStore()

const isAndroidApp = computed(() => {
  return !!(window as any).AndroidBridge || /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent)
})

const exportDialogRef = ref<InstanceType<typeof ExportDialog> | null>(null)
const aboutDialogRef = ref<InstanceType<typeof AboutDialog> | null>(null)
const recentFilesDialogRef = ref<InstanceType<typeof RecentFilesDialog> | null>(null)
const localFileInputRef = ref<HTMLInputElement | null>(null)
const muyaEditorRef = ref<InstanceType<typeof MuyaEditor> | null>(null)
const sourceEditorRef = ref<InstanceType<typeof SourceEditor> | null>(null)

function onContentUpdate(newVal: string) {
  if (editorStore.activeTabId) {
    editorStore.updateContent(editorStore.activeTabId, newVal)
  }
}

// Automatically close hovering sidebar when user clicks the editor canvas / text area
function handleEditorAreaClick() {
  if (preferencesStore.sidebarOpen) {
    preferencesStore.closeSidebar()
  }
}

function openRecentDialog() {
  preferencesStore.closeSidebar()
  recentFilesDialogRef.value?.open()
}

async function openLocalRecent(path: string) {
  try {
    await editorStore.openDocument(path)
  } catch (err: any) {
    ElMessage.error(`Failed to open file: ${err.message}`)
  }
}

function handleUndo() {
  if (!preferencesStore.settings.sourceCodeMode) {
    muyaEditorRef.value?.undo()
  } else {
    sourceEditorRef.value?.undo()
  }
}

function handleRedo() {
  if (!preferencesStore.settings.sourceCodeMode) {
    muyaEditorRef.value?.redo()
  } else {
    sourceEditorRef.value?.redo()
  }
}

function handleSelectAll() {
  // If needed
}

function openExportDialog() {
  preferencesStore.closeSidebar()
  exportDialogRef.value?.open()
}

function openAboutDialog() {
  preferencesStore.closeSidebar()
  aboutDialogRef.value?.open()
}

function triggerLocalFileOpen() {
  preferencesStore.closeSidebar()
  if (localFileInputRef.value) {
    localFileInputRef.value.value = ''
    localFileInputRef.value.click()
  }
}

async function handleLocalFileSelect(e: Event) {
  const target = e.target as HTMLInputElement
  const files = target.files
  if (!files || files.length === 0) return

  for (let i = 0; i < files.length; i++) {
    const file = files[i]
    if (!isSupportedFile(file.name)) {
      ElMessage.error(`Cannot open "${file.name}": Unsupported file type. MarkText only supports Markdown (.md, .markdown) and plain text (.txt) files.`)
      continue
    }
    await openLocalFile(file)
  }
}

async function openLocalFile(file: File) {
  if (!isSupportedFile(file.name)) {
    ElMessage.error(`Cannot open "${file.name}": Unsupported format. Only Markdown and plain text files are allowed.`)
    return
  }

  try {
    const text = await file.text()
    // Quick validation against binary files
    if (text.includes('\0')) {
      ElMessage.error(`Cannot open "${file.name}": Binary file content detected.`)
      return
    }

    editorStore.newDocument(text, file.name)
    try {
      await workspaceStore.createFile(file.name, text)
    } catch {}
    ElMessage.success(`Opened ${file.name}`)
  } catch (err: any) {
    ElMessage.error(`Failed to read file ${file.name}: ${err.message}`)
  }
}

function handleWindowFileDrop(e: DragEvent) {
  const files = e.dataTransfer?.files
  if (!files || files.length === 0) return

  let openedAny = false
  for (let i = 0; i < files.length; i++) {
    const file = files[i]
    if (isSupportedFile(file.name)) {
      e.preventDefault()
      openLocalFile(file)
      openedAny = true
    } else {
      ElMessage.error(`Cannot open "${file.name}": Only Markdown (.md) and plain text (.txt) files are supported.`)
    }
  }
  if (openedAny) {
    e.preventDefault()
  }
}

async function createNewDoc() {
  const initialContent = `# Welcome to MarkText

Real-time WYSIWYG Markdown editing.

## Features
- **CommonMark & GFM**: Full support for headings, bold, italic, lists, and blockquotes.
- **Math expressions**: Rendered using KaTeX:
  $$\\int_{-\\infty}^{\\infty} e^{-x^2} dx = \\sqrt{\\pi}$$
- **Tables**:
  | Feature | Status |
  | :--- | :---: |
  | WYSIWYG | Full |
  | Source Mode | Full |
  | Themes | 20+ |
- **Code Blocks**: PrismJS syntax highlighting.
- **Images**: Paste or upload images with local storage.
- **Autosave & Crash Recovery**: Unsaved drafts are protected automatically.

Start editing by typing right here!
`
  const defaultFile = 'welcome.md'
  try {
    await workspaceStore.createFile(defaultFile, initialContent)
    await editorStore.openDocument(defaultFile)
  } catch {
    editorStore.newDocument(initialContent, defaultFile)
  }
}

function handleGlobalKeydown(e: KeyboardEvent) {
  const isCtrlOrMeta = e.ctrlKey || e.metaKey

  // Check if active element is a regular form input or search box
  const target = e.target as HTMLElement | null
  const isInput = target && (
    target.tagName === 'INPUT' ||
    (target.tagName === 'TEXTAREA' && !target.classList.contains('CodeMirror'))
  )

  if (isCtrlOrMeta && e.key.toLowerCase() === 'z') {
    if (!isInput) {
      e.preventDefault()
      if (e.shiftKey) {
        handleRedo()
      } else {
        handleUndo()
      }
    }
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'y') {
    if (!isInput) {
      e.preventDefault()
      handleRedo()
    }
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 's') {
    e.preventDefault()
    if (e.shiftKey) {
      openExportDialog()
    } else {
      editorStore.saveCurrentDocument()
    }
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'n') {
    e.preventDefault()
    editorStore.newDocument()
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'o') {
    e.preventDefault()
    triggerLocalFileOpen()
  } else if (isCtrlOrMeta && (e.key.toLowerCase() === 'p' || e.key.toLowerCase() === 'r')) {
    e.preventDefault()
    openRecentDialog()
  } else if (isCtrlOrMeta && (e.key === 'b' || e.key === 'B')) {
    e.preventDefault()
    preferencesStore.toggleSidebar()
  } else if (e.key === 'Escape') {
    if (preferencesStore.sidebarOpen) {
      preferencesStore.closeSidebar()
    }
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleGlobalKeydown)
  preferencesStore.applyThemeToDom()
  preferencesStore.applyCanvasZoom()

  if (isAndroidApp.value) {
    document.body.classList.add('is-android')
  }

  // 1. Immediately restore open tabs and active document synchronously (0ms wait time on refresh!)
  const restored = editorStore.initFromStorage()

  // 2. Load workspace files and recent documents in parallel in the background
  try {
    await Promise.all([
      workspaceStore.fetchTree(),
      workspaceStore.fetchRecent(15)
    ])
  } catch (err) {
    console.warn('Initial data load warning:', err)
  }

  // 3. If no tabs were restored, open most recent file or welcome doc
  if (!restored || editorStore.tabs.length === 0) {
    if (workspaceStore.recentFiles.length > 0) {
      const mostRecent = workspaceStore.recentFiles[0]
      try {
        await editorStore.openDocument(mostRecent.path)
      } catch {
        createNewDoc()
      }
    } else {
      createNewDoc()
    }
  }

  // Periodic autosave
  setInterval(() => {
    try {
      if (preferencesStore.settings.autosave && typeof editorStore.autosaveTick === 'function') {
        editorStore.autosaveTick()
      }
    } catch (e) {
      console.warn('Autosave tick error:', e)
    }
  }, 3000)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleGlobalKeydown)
})
</script>

<style scoped>
.app-container {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  max-width: 100%;
  max-height: 100%;
  box-sizing: border-box;
  overflow: hidden;
  background-color: var(--editorBgColor, #ffffff);
  color: var(--editorColor, #333333);
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

.main-body {
  position: relative;
  display: flex;
  flex: 1;
  min-height: 0;
  height: auto;
  width: 100%;
  max-width: 100%;
  box-sizing: border-box;
  overflow: hidden;
}

/* Semi-transparent backdrop overlay when hovering sidebar is open */
.sidebar-backdrop {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.35);
  backdrop-filter: blur(1px);
  z-index: 999;
}

/* Transitions for sidebar drawer & backdrop */
.sidebar-slide-enter-active,
.sidebar-slide-leave-active {
  transition: transform 0.22s cubic-bezier(0.16, 1, 0.3, 1), opacity 0.2s ease;
}

.sidebar-slide-enter-from,
.sidebar-slide-leave-to {
  transform: translateX(-100%);
  opacity: 0.8;
}

.backdrop-fade-enter-active,
.backdrop-fade-leave-active {
  transition: opacity 0.2s ease;
}

.backdrop-fade-enter-from,
.backdrop-fade-leave-to {
  opacity: 0;
}

/* Editor content area: spans 100% width cleanly */
.editor-area {
  flex: 1;
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;
}

.editor-viewport {
  flex: 1;
  height: calc(100% - 38px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

.empty-state {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  overflow-y: auto;
}

.empty-card {
  max-width: 500px;
  width: 100%;
  text-align: center;
  padding: 24px 18px;
  border-radius: 12px;
  background-color: var(--cardBgColor, var(--sideBarBgColor, #f8f9fa));
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2));
  color: var(--titleBarTextColor, inherit);
  box-sizing: border-box;
}

.empty-logo-img {
  width: 58px;
  height: 58px;
  border-radius: 14px;
  display: block;
  margin: 0 auto 8px auto;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.22);
}

.empty-card h2 {
  margin: 8px 0 4px 0;
  font-size: 19px;
  color: var(--titleBarTextColor, inherit);
}

.empty-card p {
  color: var(--tabTextColor, #888);
  font-size: 13px;
  margin-bottom: 18px;
}

.quick-actions {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 18px;
}

.empty-recent-section {
  text-align: left;
  margin-bottom: 18px;
  border-top: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2));
  padding-top: 12px;
}

.empty-recent-title {
  font-size: 10.5px;
  font-weight: 700;
  color: var(--tabTextColor, #888);
  letter-spacing: 0.5px;
  margin-bottom: 8px;
}

.empty-recent-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-height: 160px;
  overflow-y: auto;
}

.empty-recent-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  border-radius: 6px;
  background-color: var(--tabActiveBgColor, var(--editorBgColor, #ffffff));
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2));
  color: var(--titleBarTextColor, inherit);
  cursor: pointer;
  font-size: 12.5px;
  transition: border-color 0.12s, background-color 0.12s;
}

.empty-recent-item:hover {
  border-color: var(--primaryColor, #409eff);
  background-color: var(--tabHoverBgColor, rgba(64, 158, 255, 0.08));
}

.empty-recent-icon {
  font-size: 14px;
}

.empty-recent-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shortcuts-guide {
  border-top: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2));
  padding-top: 12px;
  font-size: 11.5px;
  color: var(--tabTextColor, #888);
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.shortcut-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

kbd {
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.15));
  border-radius: 3px;
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.25));
  color: var(--titleBarTextColor, inherit);
  padding: 1px 5px;
  font-size: 10.5px;
  font-family: inherit;
}

.is-android-app .main-body,
@media (max-width: 768px) {
  .main-body {
    flex: 1;
    min-height: 0;
    height: auto;
  }
  .editor-viewport {
    height: 100%;
    min-height: 0;
    flex: 1;
  }
  .empty-card {
    padding: 18px 12px;
  }
  .empty-card h2 {
    font-size: 17px;
  }
  .quick-actions .el-button {
    padding: 5px 10px;
    font-size: 12px;
  }
}
</style>
