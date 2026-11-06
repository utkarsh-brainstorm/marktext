<template>
  <el-dialog
    v-model="visible"
    title="Open Recent Documents"
    width="520px"
    class="recent-dialog"
    destroy-on-close
  >
    <div class="recent-dialog-body">
      <div class="search-box">
        <input
          ref="searchInputRef"
          v-model="filterQuery"
          placeholder="Filter recent files..."
          class="recent-filter-input"
          @keydown.down.prevent="selectNext"
          @keydown.up.prevent="selectPrev"
          @keydown.enter.prevent="openSelected"
        />
      </div>

      <div class="recent-list-container">
        <div
          v-for="(file, idx) in filteredFiles"
          :key="file.path"
          class="recent-row"
          :class="{ selected: selectedIndex === idx }"
          @click="openFile(file.path)"
          @mouseenter="selectedIndex = idx"
        >
          <div class="row-left">
            <span class="file-icon">📝</span>
            <div class="file-meta">
              <span class="file-name">{{ file.name }}</span>
              <span class="file-path">{{ file.path }}</span>
            </div>
          </div>
          <span class="file-time">{{ formatTime(file.opened_at) }}</span>
        </div>

        <div v-if="filteredFiles.length === 0" class="empty-recent">
          {{ workspaceStore.recentFiles.length === 0 ? 'No recent documents found.' : 'No matching files.' }}
        </div>
      </div>
    </div>

    <template #footer>
      <div class="recent-dialog-footer">
        <span class="hint-text">Showing last 15 files • Click to open</span>
        <el-button size="small" @click="visible = false">Close</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed, nextTick } from 'vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { useEditorStore } from '@/stores/editor'
import { ElMessage } from 'element-plus'

const workspaceStore = useWorkspaceStore()
const editorStore = useEditorStore()

const visible = ref(false)
const filterQuery = ref('')
const selectedIndex = ref(0)
const searchInputRef = ref<HTMLInputElement | null>(null)

const filteredFiles = computed(() => {
  const list = workspaceStore.recentFiles.slice(0, 15)
  if (!filterQuery.value.trim()) return list
  const q = filterQuery.value.toLowerCase()
  return list.filter((f) => f.name.toLowerCase().includes(q) || f.path.toLowerCase().includes(q))
})

function formatTime(isoString?: string) {
  if (!isoString) return ''
  try {
    const date = new Date(isoString)
    const now = new Date()
    const diffSec = Math.floor((now.getTime() - date.getTime()) / 1000)
    if (diffSec < 60) return 'Just now'
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m ago`
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h ago`
    return `${Math.floor(diffSec / 86400)}d ago`
  } catch {
    return ''
  }
}

async function openFile(path: string) {
  try {
    await editorStore.openDocument(path)
    visible.value = false
  } catch (err: any) {
    ElMessage.error(`Failed to open ${path}: ${err.message}`)
  }
}

function selectNext() {
  if (filteredFiles.value.length === 0) return
  selectedIndex.value = (selectedIndex.value + 1) % filteredFiles.value.length
}

function selectPrev() {
  if (filteredFiles.value.length === 0) return
  selectedIndex.value = (selectedIndex.value - 1 + filteredFiles.value.length) % filteredFiles.value.length
}

function openSelected() {
  if (filteredFiles.value.length > 0 && filteredFiles.value[selectedIndex.value]) {
    openFile(filteredFiles.value[selectedIndex.value].path)
  }
}

async function open() {
  await workspaceStore.fetchRecent(15)
  filterQuery.value = ''
  selectedIndex.value = 0
  visible.value = true
  nextTick(() => {
    searchInputRef.value?.focus()
  })
}

defineExpose({
  open
})
</script>

<style scoped>
.recent-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.recent-filter-input {
  width: 100%;
  padding: 8px 12px;
  border-radius: 6px;
  border: 1px solid var(--borderColor, #e5e6e8);
  background-color: var(--editorBgColor, #ffffff);
  color: var(--editorColor, #333);
  font-size: 13px;
  outline: none;
  box-sizing: border-box;
}

.recent-filter-input:focus {
  border-color: var(--primaryColor, #409eff);
}

.recent-list-container {
  max-height: 380px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.recent-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-radius: 6px;
  cursor: pointer;
  border: 1px solid transparent;
  transition: background-color 0.12s, border-color 0.12s;
}

.recent-row:hover,
.recent-row.selected {
  background-color: rgba(64, 158, 255, 0.08);
  border-color: rgba(64, 158, 255, 0.25);
}

.row-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.file-icon {
  font-size: 18px;
  flex-shrink: 0;
}

.file-meta {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-width: 0;
}

.file-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--titleBarTextColor, #222);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-path {
  font-size: 11px;
  color: #888;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-time {
  font-size: 11px;
  color: #999;
  flex-shrink: 0;
  margin-left: 8px;
}

.empty-recent {
  padding: 24px 8px;
  text-align: center;
  color: #888;
  font-size: 13px;
}

.recent-dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.hint-text {
  font-size: 11px;
  color: #888;
}

@media (max-width: 768px) {
  .recent-row {
    padding: 6px 8px;
  }
  .file-name {
    font-size: 12px;
  }
  .file-path {
    font-size: 10px;
  }
  .file-time {
    font-size: 10px;
  }
}
</style>
