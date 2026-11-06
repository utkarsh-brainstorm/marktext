<template>
  <el-dialog
    v-model="visible"
    title="About MarkText"
    width="92%"
    class="about-dialog"
  >
    <div class="about-content">
      <div class="about-header">
        <img :src="logoUrl" alt="MarkText" class="about-logo-img" />
        <h3>MarkText</h3>
        <p class="version">Version 1.0.3</p>
      </div>

      <p class="description">
        MarkText is a lightweight, real-time WYSIWYG Markdown editor. This application is a client-server and native Android fork of the original open-source <strong>MarkText</strong> desktop editor, powered by the original <strong>Muya</strong> editing engine, KaTeX math rendering, and multi-diagramming support.
      </p>

      <!-- Credits & AI Assist Section -->
      <div class="meta-section">
        <div class="meta-row">
          <span class="meta-label">Original Project:</span>
          <span class="meta-val">
            <a href="https://github.com/marktext/marktext" target="_blank" rel="noopener">marktext/marktext</a>
          </span>
        </div>
        <div class="meta-row">
          <span class="meta-label">Maintainer:</span>
          <span class="meta-val"><strong>Utkarsh</strong> (<code>utkarsh-brainstorm</code>)</span>
        </div>
        <div class="meta-row">
          <span class="meta-label">Development:</span>
          <span class="meta-val">Agentic AI Pair-Programming Assistance</span>
        </div>
        <div class="meta-row">
          <span class="meta-label">License:</span>
          <span class="meta-val">MIT License</span>
        </div>
      </div>

      <!-- Android Storage & Logistics Section -->
      <div class="storage-card">
        <div class="card-title">📁 Storage &amp; Documents</div>
        <div class="storage-row">
          <span class="storage-label">Default Save Location:</span>
          <code class="storage-path">{{ currentWorkspacePath || '/sdcard/Documents/MarkText' }}</code>
        </div>
        <div v-if="isAndroidApp" class="permission-row">
          <span class="storage-label">Storage Access:</span>
          <span v-if="hasStoragePermission" class="perm-badge ok">✓ Granted</span>
          <button v-else class="perm-btn" @click="requestPermission">
            Grant Storage Permission
          </button>
        </div>
      </div>

      <!-- Feature Badges -->
      <div class="feature-pills">
        <span class="pill">Real-time WYSIWYG</span>
        <span class="pill">Muya Engine</span>
        <span class="pill">KaTeX Math</span>
        <span class="pill">GFM Tables</span>
        <span class="pill">Mermaid &amp; Vega</span>
        <span class="pill">CodeMirror Source Mode</span>
        <span class="pill">20+ Themes</span>
        <span class="pill">Offline Fast Storage</span>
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
    (window as any).AndroidBridge.requestStoragePermission()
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
  padding: 4px 0;
  max-width: 480px;
  margin: 0 auto;
}

.about-header {
  margin-bottom: 12px;
}

.about-logo-img {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  display: block;
  margin: 0 auto 6px auto;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.2);
}

.about-header h3 {
  margin: 4px 0 2px 0;
  font-size: 19px;
  font-weight: 700;
}

.version {
  font-size: 11.5px;
  color: #888;
  margin: 0;
}

.description {
  font-size: 12.5px;
  line-height: 1.5;
  color: #444;
  margin: 10px 0 14px 0;
  text-align: left;
}

.meta-section {
  background: rgba(0, 0, 0, 0.03);
  border-radius: 8px;
  padding: 10px 12px;
  margin-bottom: 12px;
  text-align: left;
  border: 1px solid var(--borderColor, #e5e6e8);
}

.meta-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 11.5px;
  padding: 3px 0;
}

.meta-label {
  color: #777;
}

.meta-val {
  color: #222;
  text-align: right;
}

.meta-val a {
  color: #409eff;
  text-decoration: none;
}

.meta-val code {
  background: rgba(0, 0, 0, 0.06);
  padding: 1px 4px;
  border-radius: 3px;
  font-size: 11px;
}

.storage-card {
  background: rgba(64, 158, 255, 0.05);
  border: 1px solid rgba(64, 158, 255, 0.2);
  border-radius: 8px;
  padding: 10px 12px;
  margin-bottom: 14px;
  text-align: left;
}

.card-title {
  font-weight: 600;
  font-size: 12px;
  color: #409eff;
  margin-bottom: 6px;
}

.storage-row,
.permission-row {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 11.5px;
  margin-bottom: 6px;
}

.storage-label {
  color: #666;
  font-weight: 500;
}

.storage-path {
  background: rgba(0, 0, 0, 0.06);
  padding: 4px 6px;
  border-radius: 4px;
  font-size: 10.5px;
  word-break: break-all;
  color: #333;
}

.perm-badge.ok {
  color: #67c23a;
  font-weight: 600;
}

.perm-btn {
  background: #409eff;
  color: #fff;
  border: none;
  border-radius: 4px;
  padding: 4px 8px;
  font-size: 11px;
  cursor: pointer;
  align-self: flex-start;
  margin-top: 2px;
}

.feature-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  justify-content: center;
  margin: 12px 0 6px 0;
}

.pill {
  background-color: rgba(64, 158, 255, 0.1);
  color: #409eff;
  border-radius: 12px;
  padding: 2px 7px;
  font-size: 10.5px;
  font-weight: 500;
}
</style>
