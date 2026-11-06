<template>
  <div v-if="editorStore.recoverySnapshots.length > 0" class="recovery-banner">
    <div class="recovery-content">
      <span class="recovery-icon">⚠️</span>
      <span class="recovery-msg">
        Found {{ editorStore.recoverySnapshots.length }} unsaved draft{{ editorStore.recoverySnapshots.length > 1 ? 's' : '' }} from an earlier session:
        <b>{{ snapshotNames }}</b>
      </span>
    </div>
    <div class="recovery-actions">
      <button class="restore-btn" @click="restoreAll">Restore</button>
      <button class="dismiss-btn" @click="dismiss">Dismiss</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useEditorStore } from '@/stores/editor'
import { ElMessage } from 'element-plus'

const editorStore = useEditorStore()

const snapshotNames = computed(() => {
  return editorStore.recoverySnapshots.map((s) => s.title || s.pathname || 'Untitled').join(', ')
})

function restoreAll() {
  const snapshots = [...editorStore.recoverySnapshots]
  for (const s of snapshots) {
    editorStore.restoreSnapshot(s)
  }
  ElMessage.success('Restored previous drafts')
}

function dismiss() {
  editorStore.dismissRecovery()
}
</script>

<style scoped>
.recovery-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background-color: #fdf6ec;
  border-bottom: 1px solid #faecd8;
  color: #e6a23c;
  padding: 8px 16px;
  font-size: 13px;
  z-index: 100;
}

.recovery-content {
  display: flex;
  align-items: center;
  gap: 8px;
}

.recovery-actions {
  display: flex;
  gap: 8px;
}

.restore-btn {
  background: #e6a23c;
  color: #fff;
  border: none;
  padding: 4px 12px;
  border-radius: 4px;
  font-size: 12px;
  cursor: pointer;
  font-weight: 500;
}

.dismiss-btn {
  background: transparent;
  color: #909399;
  border: 1px solid #dcdfe6;
  padding: 4px 10px;
  border-radius: 4px;
  font-size: 12px;
  cursor: pointer;
}
</style>
