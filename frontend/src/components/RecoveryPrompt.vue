<template>
  <div v-if="editorStore.recoverySnapshots.length > 0" class="recovery-banner">
    <div class="recovery-content">
      <span class="recovery-icon">⚠️</span>
      <span class="recovery-msg">
        Recovered {{ editorStore.recoverySnapshots.length }} unsaved draft{{ editorStore.recoverySnapshots.length > 1 ? 's' : '' }}:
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
  flex-wrap: wrap;
  gap: 8px;
  background-color: color-mix(in srgb, #e6a23c 15%, var(--titleBarBgColor, #24282f));
  border-bottom: 1px solid color-mix(in srgb, #e6a23c 35%, transparent);
  color: var(--editorColor, #abb2bf);
  padding: 8px 14px;
  font-size: 12.5px;
  z-index: 95;
}

.recovery-content {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.recovery-actions {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.restore-btn {
  background: #e6a23c;
  color: #1f1f1f;
  border: none;
  padding: 5px 12px;
  border-radius: 7px;
  font-size: 12px;
  cursor: pointer;
  font-weight: 700;
}

.dismiss-btn {
  background: transparent;
  color: var(--editorColor60);
  border: 1px solid var(--borderColor);
  padding: 5px 10px;
  border-radius: 7px;
  font-size: 12px;
  cursor: pointer;
}
</style>
