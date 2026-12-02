<template>
  <el-dialog
    v-model="visible"
    title="About MarkText"
    width="92%"
    style="max-width: 480px"
    class="about-dialog"
  >
    <div class="about-content">
      <div class="about-header">
        <img :src="logoUrl" alt="MarkText" class="about-logo-img" />
        <h3>MarkText</h3>
        <p class="version">Version 2.0.0 · Android &amp; Web</p>
      </div>

      <p class="description">
        Lightweight, real-time WYSIWYG Markdown editor powered by the <strong>Muya</strong> engine, KaTeX math, PrismJS syntax highlighting, diagrams, and native Android integration.
      </p>

      <div class="meta-section">
        <div class="meta-row">
          <span class="meta-label">Repository</span>
          <span class="meta-val">
            <a href="https://github.com/utkarsh-brainstorm/marktext" target="_blank" rel="noopener">utkarsh-brainstorm/marktext</a>
          </span>
        </div>
        <div class="meta-row">
          <span class="meta-label">Upstream Engine</span>
          <span class="meta-val">
            <a href="https://github.com/marktext/marktext" target="_blank" rel="noopener">marktext/marktext</a>
          </span>
        </div>
        <div class="meta-row">
          <span class="meta-label">Maintainer</span>
          <span class="meta-val"><strong>Utkarsh Yadav</strong></span>
        </div>
        <div class="meta-row">
          <span class="meta-label">License</span>
          <span class="meta-val">MIT License</span>
        </div>
      </div>

      <div class="storage-card">
        <div class="card-title">📁 Workspace &amp; Storage</div>
        <div class="storage-row">
          <span class="storage-label">Workspace Location</span>
          <code class="storage-path">{{ currentWorkspacePath || '/sdcard/Documents/MarkText' }}</code>
        </div>
        <div v-if="isAndroidApp" class="permission-row">
          <span class="storage-label">External File Access</span>
          <span v-if="hasStoragePermission" class="perm-badge ok">✓ All Files Access Granted</span>
          <button v-else class="perm-btn" @click="requestPermission">
            Grant Storage Permission
          </button>
        </div>
      </div>

      <div class="feature-pills">
        <span class="pill">Open With .md</span>
        <span class="pill">MD &amp; PDF Share</span>
        <span class="pill">Muya WYSIWYG</span>
        <span class="pill">KaTeX Math</span>
        <span class="pill">31 Themes</span>
        <span class="pill">Touch Scrollbar</span>
      </div>
    </div>

    <template #footer>
      <el-button type="primary" @click="visible = false">Close</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { useWorkspaceStore } from '@/stores/workspace'
import logoUrl from '@/assets/logo.png'

const visible = ref(false)
const workspaceStore = useWorkspaceStore()

const isAndroidApp = computed(() => !!(window as any).AndroidBridge)

const currentWorkspacePath = computed(() => {
  if ((window as any).AndroidBridge?.getWorkspacePath) {
    return (window as any).AndroidBridge.getWorkspacePath()
  }
  return workspaceStore.workspacePath || ''
})

const hasStoragePermission = computed(() => {
  if ((window as any).AndroidBridge?.hasStoragePermission) {
    return (window as any).AndroidBridge.hasStoragePermission()
  }
  return true
})

function requestPermission() {
  if ((window as any).AndroidBridge?.requestStoragePermission) {
    ;(window as any).AndroidBridge.requestStoragePermission()
  }
}

function open() {
  visible.value = true
}

defineExpose({ open })
</script>

<style scoped>
.about-content {
  text-align: center;
  max-width: 480px;
  margin: 0 auto;
}

.about-header {
  margin-bottom: 12px;
}

.about-logo-img {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: block;
  margin: 0 auto 8px auto;
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.25);
}

.about-header h3 {
  margin: 4px 0 2px 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--editorColor);
}

.version {
  font-size: 12px;
  color: var(--editorColor50);
  margin: 0;
}

.description {
  font-size: 13px;
  line-height: 1.55;
  color: var(--editorColor);
  margin: 10px 0 14px 0;
  text-align: left;
}

.meta-section {
  background: var(--editorBgColor);
  border-radius: 10px;
  padding: 10px 12px;
  margin-bottom: 12px;
  text-align: left;
  border: 1px solid var(--borderColor);
}

.meta-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  padding: 4px 0;
  gap: 8px;
}

.meta-label {
  color: var(--editorColor50);
}

.meta-val {
  color: var(--editorColor);
  text-align: right;
}

.meta-val a {
  color: var(--primaryColor);
  text-decoration: none;
}

.storage-card {
  background: color-mix(in srgb, var(--primaryColor) 8%, var(--editorBgColor));
  border: 1px solid var(--borderColor);
  border-radius: 10px;
  padding: 10px 12px;
  margin-bottom: 14px;
  text-align: left;
}

.card-title {
  font-weight: 700;
  font-size: 12.5px;
  color: var(--primaryColor);
  margin-bottom: 8px;
}

.storage-row,
.permission-row {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  margin-bottom: 6px;
}

.storage-label {
  color: var(--editorColor60);
  font-weight: 600;
}

.storage-path {
  background: var(--tabHoverBgColor);
  padding: 6px 8px;
  border-radius: 6px;
  font-size: 11px;
  word-break: break-all;
  color: var(--editorColor);
}

.perm-badge.ok {
  color: #67c23a;
  font-weight: 600;
}

.perm-btn {
  background: var(--primaryColor);
  color: #fff;
  border: none;
  border-radius: 7px;
  padding: 7px 12px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  align-self: flex-start;
  margin-top: 2px;
}

.feature-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  justify-content: center;
}

.pill {
  background-color: color-mix(in srgb, var(--primaryColor) 14%, transparent);
  color: var(--primaryColor);
  border-radius: 999px;
  padding: 3px 9px;
  font-size: 11px;
  font-weight: 600;
}
</style>
