<template>
  <div
    class="app-container"
    :class="{ 'focus-mode': preferencesStore.settings.focusMode, 'is-android-app': isAndroidApp }"
    @dragover.prevent
    @drop="handleWindowFileDrop"
  >
    <!-- Hidden Local File Input with validation for Markdown & plain text files -->
    <input
      ref="localFileInputRef"
      type="file"
      multiple
      accept=".md,.markdown,.mdown,.mkdn,.mmd,.mkd,.mdwn,.mdtxt,.mdtext,.txt,.text,text/markdown,text/plain,*/*"
      style="display: none"
      @change="handleLocalFileSelect"
    />

    <!-- Minimal Top Header Bar -->
    <HeaderBar @undo="handleUndo" @redo="handleRedo" />

    <!-- Crash Recovery Prompt Banner -->
    <RecoveryPrompt />

    <!-- Main Workspace Area -->
    <div class="main-body">
      <Transition name="backdrop-fade">
        <div
          v-if="preferencesStore.sidebarOpen"
          class="sidebar-backdrop"
          aria-hidden="true"
          @click="preferencesStore.closeSidebar()"
        />
      </Transition>

      <Transition name="sidebar-slide">
        <Sidebar
          v-if="preferencesStore.sidebarOpen"
          @trigger-open-file="triggerLocalFileOpen"
          @open-export="openExportDialog"
          @open-about="openAboutDialog"
          @open-recent="openRecentDialog"
          @scroll-to-heading="handleScrollToHeading"
          @scroll-to-line="handleScrollToLine"
        />
      </Transition>

      <!-- Editor Content Area -->
      <div class="editor-area" @click="handleEditorAreaClick">
        <TabBar v-if="!isAndroidApp && editorStore.tabs.length > 0" />

        <div
          v-if="editorStore.activeTab"
          class="editor-viewport"
          @click="handleEditorAreaClick"
        >
          <MuyaEditor
            v-if="!preferencesStore.settings.sourceCodeMode"
            ref="muyaEditorRef"
            :tab-id="editorStore.activeTab.id"
            :model-value="editorStore.activeTab.markdown"
            :doc-path="editorStore.activeTab.path"
            @update:model-value="onContentUpdate"
          />

          <SourceEditor
            v-else
            ref="sourceEditorRef"
            :tab-id="editorStore.activeTab.id"
            :model-value="editorStore.activeTab.markdown"
            @update:model-value="onContentUpdate"
          />

          <!-- Custom Accessible Interactive Touch Scrollbar -->
          <CustomScrollbar
            :container-selector="preferencesStore.settings.sourceCodeMode ? '.CodeMirror-scroll' : '.muya-editor-wrapper'"
            :watch-key="`${editorStore.activeTab.id}-${preferencesStore.settings.sourceCodeMode}-${preferencesStore.canvasZoom}`"
          />

          <!-- Discreet button to restore Quick Format Bar when collapsed -->
          <button
            v-if="!preferencesStore.settings.showFormatBar && !preferencesStore.settings.focusMode"
            class="restore-format-fab"
            title="Show Quick Formatting Bar"
            aria-label="Show Quick Formatting Bar"
            @click.stop="preferencesStore.toggleFormatBar()"
          >
            🛠
          </button>
        </div>

        <!-- Empty State (No Document Open) -->
        <div v-else class="empty-state" @click="handleEditorAreaClick">
          <div class="empty-card">
            <img :src="logoUrl" alt="MarkText" class="empty-logo-img" />
            <h2>Welcome to MarkText</h2>
            <p>Lightweight, real-time WYSIWYG Markdown editor.</p>

            <div class="quick-actions">
              <el-button type="primary" size="large" @click="createNewDoc">
                📄 New Document
              </el-button>
              <el-button size="large" @click="triggerLocalFileOpen">
                📂 Open File
              </el-button>
              <el-button size="large" @click="openRecentDialog">
                🕒 Recent (15)
              </el-button>
            </div>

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

            <div v-if="!isAndroidApp" class="shortcuts-guide">
              <div class="shortcut-row"><span>Undo / Redo</span> <kbd>Ctrl</kbd>+<kbd>Z</kbd> / <kbd>Y</kbd></div>
              <div class="shortcut-row"><span>Recent (15)</span> <kbd>Ctrl</kbd>+<kbd>P</kbd></div>
              <div class="shortcut-row"><span>Save</span> <kbd>Ctrl</kbd>+<kbd>S</kbd></div>
              <div class="shortcut-row"><span>New Note</span> <kbd>Ctrl</kbd>+<kbd>N</kbd></div>
            </div>
          </div>
        </div>

        <!-- Quick Formatting & Mode Bar -->
        <QuickFormatBar
          v-if="!preferencesStore.settings.focusMode"
          @format="handleQuickFormat"
          @block="handleQuickBlock"
        />
      </div>
    </div>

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
import CustomScrollbar from '@/components/CustomScrollbar.vue'
import QuickFormatBar from '@/components/QuickFormatBar.vue'
import ExportDialog from '@/components/ExportDialog.vue'
import AboutDialog from '@/components/AboutDialog.vue'
import RecentFilesDialog from '@/components/RecentFilesDialog.vue'
import RecoveryPrompt from '@/components/RecoveryPrompt.vue'
import logoUrl from '@/assets/logo.png'

import { api } from '@/api'
import { useEditorStore, isSupportedFile, type TocItem } from '@/stores/editor'
import { useWorkspaceStore } from '@/stores/workspace'
import { usePreferencesStore } from '@/stores/preferences'
import { ElMessage } from 'element-plus'

const editorStore = useEditorStore()
const workspaceStore = useWorkspaceStore()
const preferencesStore = usePreferencesStore()

const isAndroidApp = computed(() => {
  return (
    !!(window as any).AndroidBridge ||
    /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent)
  )
})

const exportDialogRef = ref<InstanceType<typeof ExportDialog> | null>(null)
const aboutDialogRef = ref<InstanceType<typeof AboutDialog> | null>(null)
const recentFilesDialogRef = ref<InstanceType<typeof RecentFilesDialog> | null>(null)
const muyaEditorRef = ref<InstanceType<typeof MuyaEditor> | null>(null)
const sourceEditorRef = ref<InstanceType<typeof SourceEditor> | null>(null)
const localFileInputRef = ref<HTMLInputElement | null>(null)

let autosaveIntervalId: any = null

function onContentUpdate(newMarkdown: string) {
  if (editorStore.activeTab) {
    editorStore.updateContent(editorStore.activeTab.id, newMarkdown)
  }
}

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

function handleQuickFormat(muyaType: string, mdBefore: string, mdAfter: string) {
  if (!preferencesStore.settings.sourceCodeMode) {
    muyaEditorRef.value?.applyFormat(muyaType)
  } else {
    sourceEditorRef.value?.applyMarkdownWrap(mdBefore, mdAfter)
  }
}

function handleQuickBlock(muyaType: string, mdPrefix: string) {
  if (!preferencesStore.settings.sourceCodeMode) {
    muyaEditorRef.value?.applyBlock(muyaType)
  } else {
    sourceEditorRef.value?.applyLinePrefix(mdPrefix)
  }
}

function handleScrollToHeading(item: TocItem) {
  if (!preferencesStore.settings.sourceCodeMode) {
    muyaEditorRef.value?.scrollToHeading(item.index, item.content)
  } else {
    sourceEditorRef.value?.scrollToLine(item.line)
  }
}

function handleScrollToLine(line: number) {
  if (preferencesStore.settings.sourceCodeMode) {
    sourceEditorRef.value?.scrollToLine(line)
  }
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
      ElMessage.error(
        `Cannot open "${file.name}": Unsupported file type. Only Markdown (.md, .markdown) and plain text (.txt) files are allowed.`
      )
      continue
    }
    await openLocalFile(file)
  }
}

async function openLocalFile(file: File) {
  if (!isSupportedFile(file.name)) {
    ElMessage.error(`Cannot open "${file.name}": Unsupported format.`)
    return
  }

  try {
    const text = await file.text()
    if (text.includes('\0')) {
      ElMessage.error(`Cannot open "${file.name}": Binary content detected.`)
      return
    }

    if (window.AndroidBridge) {
      editorStore.newDocument(text, file.name)
      try {
        await workspaceStore.createFile(file.name, text)
      } catch {}
    } else {
      const imported = await api.importFile(file)
      await editorStore.openDocument(imported.path)
      await workspaceStore.refreshTree()
    }
    ElMessage.success(`Opened ${file.name}`)
  } catch (err: any) {
    ElMessage.error(`Failed to open "${file.name}": ${err.message}`)
  }
}

function handleWindowFileDrop(e: DragEvent) {
  const files = e.dataTransfer?.files
  if (!files || files.length === 0) return

  e.preventDefault()
  for (let i = 0; i < files.length; i++) {
    const file = files[i]
    if (isSupportedFile(file.name)) {
      openLocalFile(file)
    } else {
      ElMessage.error(`Cannot open "${file.name}": Only Markdown (.md) and plain text (.txt) files are supported.`)
    }
  }
}

function checkIncomingExternalFile(): boolean {
  const payload = api.consumePendingExternalFile()
  if (!payload || !payload.name) return false
  editorStore.openExternalDocument(payload)
  ElMessage.success(`Opened ${payload.name}`)
  return true
}

async function createNewDoc() {
  const initialContent = `# Welcome to MarkText

Real-time WYSIWYG Markdown editing.

## Features
- **CommonMark & GFM**: Headings, bold, italic, lists, blockquotes, and alerts.
- **Math expressions**: Inline $E = mc^2$ and display blocks:
  $$\\int_{-\\infty}^{\\infty} e^{-x^2} \\, dx = \\sqrt{\\pi}$$
- **Code Blocks**: Syntax highlighting with crisp non-overlapping line numbers.
- **Open With & Share**: Tap any \`.md\` file on Android to open in MarkText, or share directly as Markdown or PDF.
`
  const defaultFile = 'Welcome.md'
  try {
    await workspaceStore.createFile(defaultFile, initialContent)
    await editorStore.openDocument(defaultFile)
  } catch {
    editorStore.newDocument(initialContent, defaultFile)
  }
}

function handleGlobalKeydown(e: KeyboardEvent) {
  const isCtrlOrMeta = e.ctrlKey || e.metaKey
  const target = e.target as HTMLElement | null
  const isInput =
    target && (target.tagName === 'INPUT' || (target.tagName === 'TEXTAREA' && !target.classList.contains('CodeMirror')))

  if (isCtrlOrMeta && e.key.toLowerCase() === 'z') {
    if (!isInput) {
      e.preventDefault()
      if (e.shiftKey) handleRedo()
      else handleUndo()
    }
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'y') {
    if (!isInput) {
      e.preventDefault()
      handleRedo()
    }
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 's') {
    e.preventDefault()
    if (e.shiftKey) openExportDialog()
    else editorStore.saveCurrentDocument()
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'n') {
    e.preventDefault()
    editorStore.newDocument()
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'o') {
    e.preventDefault()
    triggerLocalFileOpen()
  } else if (isCtrlOrMeta && (e.key.toLowerCase() === 'p' || e.key.toLowerCase() === 'r')) {
    e.preventDefault()
    openRecentDialog()
  } else if (isCtrlOrMeta && e.key.toLowerCase() === 'b') {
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
  ;(window as any).__marktextCheckExternal = checkIncomingExternalFile

  preferencesStore.applyThemeToDom()
  preferencesStore.applyCanvasZoom()

  if (isAndroidApp.value) {
    document.body.classList.add('is-android')
  }

  // 1. Check external "Open with" Intent file immediately (highest priority)
  const openedExternal = checkIncomingExternalFile()

  // 2. Restore open tabs synchronously when not launching directly into external intent
  const restored = openedExternal ? true : editorStore.initFromStorage()

  // 3. Load workspace files, recent docs & crash recovery in background
  try {
    await Promise.all([
      workspaceStore.loadWorkspace(),
      workspaceStore.fetchRecent(15),
      editorStore.checkRecovery()
    ])
  } catch (err) {
    console.warn('Initial data load warning:', err)
  }

  // 4. Fallback if no tabs exist
  if (!openedExternal && (!restored || editorStore.tabs.length === 0)) {
    if (workspaceStore.recentFiles.length > 0) {
      try {
        await editorStore.openDocument(workspaceStore.recentFiles[0].path)
      } catch {
        createNewDoc()
      }
    } else {
      createNewDoc()
    }
  }

  autosaveIntervalId = setInterval(() => {
    try {
      if (preferencesStore.settings.autosave && typeof editorStore.autosaveTick === 'function') {
        editorStore.autosaveTick()
      }
    } catch {}
  }, 3000)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleGlobalKeydown)
  if (autosaveIntervalId) clearInterval(autosaveIntervalId)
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
  background-color: var(--editorBgColor, #282c34);
  color: var(--editorColor, #abb2bf);
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

.main-body {
  position: relative;
  display: flex;
  flex: 1;
  min-height: 0;
  width: 100%;
  max-width: 100%;
  box-sizing: border-box;
  overflow: hidden;
}

.sidebar-backdrop {
  position: absolute;
  inset: 0;
  background-color: rgba(0, 0, 0, 0.45);
  z-index: 900;
  backdrop-filter: blur(2px);
}

.sidebar-slide-enter-active,
.sidebar-slide-leave-active {
  transition: transform 0.22s cubic-bezier(0.25, 0.8, 0.25, 1), opacity 0.22s ease;
}

.sidebar-slide-enter-from,
.sidebar-slide-leave-to {
  transform: translateX(-100%);
  opacity: 0;
}

.backdrop-fade-enter-active,
.backdrop-fade-leave-active {
  transition: opacity 0.2s ease;
}

.backdrop-fade-enter-from,
.backdrop-fade-leave-to {
  opacity: 0;
}

.editor-area {
  flex: 1;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;
  box-sizing: border-box;
}

.editor-viewport {
  position: relative;
  flex: 1;
  width: 100%;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-sizing: border-box;
}

.restore-format-fab {
  position: absolute;
  bottom: 14px;
  left: 14px;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1px solid var(--borderColor);
  background: var(--sideBarBgColor, #24282f);
  color: var(--editorColor);
  font-size: 16px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.28);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  z-index: 40;
  opacity: 0.78;
}

.restore-format-fab:hover {
  opacity: 1;
}

.empty-state {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 18px;
  overflow-y: auto;
}

.empty-card {
  max-width: 480px;
  width: 100%;
  text-align: center;
  padding: 24px 18px;
  border-radius: 14px;
  background-color: var(--cardBgColor, var(--sideBarBgColor));
  border: 1px solid var(--borderColor);
  color: var(--editorColor);
  box-sizing: border-box;
}

.empty-logo-img {
  width: 60px;
  height: 60px;
  border-radius: 14px;
  display: block;
  margin: 0 auto 10px auto;
  box-shadow: 0 6px 18px rgba(0, 0, 0, 0.25);
}

.empty-card h2 {
  margin: 0 0 6px 0;
  font-size: 20px;
  font-weight: 700;
  color: var(--editorColor);
}

.empty-card p {
  color: var(--editorColor60);
  margin-bottom: 18px;
  font-size: 13.5px;
}

.quick-actions {
  display: flex;
  gap: 8px;
  justify-content: center;
  margin-bottom: 18px;
  flex-wrap: wrap;
}

.empty-recent-section {
  text-align: left;
  border-top: 1px solid var(--borderColor);
  padding-top: 12px;
  margin-bottom: 14px;
}

.empty-recent-title {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: var(--editorColor50);
  margin-bottom: 8px;
}

.empty-recent-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-height: 210px;
  overflow-y: auto;
}

.empty-recent-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: var(--editorColor);
}

.empty-recent-item:hover {
  background-color: var(--tabHoverBgColor);
}

.empty-recent-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shortcuts-guide {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px 14px;
  text-align: left;
  border-top: 1px solid var(--borderColor);
  padding-top: 12px;
  font-size: 11.5px;
  color: var(--editorColor60);
}

.shortcut-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

kbd {
  background-color: var(--tabHoverBgColor);
  border-radius: 4px;
  border: 1px solid var(--borderColor);
  color: var(--editorColor);
  padding: 1px 5px;
  font-size: 10.5px;
  font-family: inherit;
}
</style>
