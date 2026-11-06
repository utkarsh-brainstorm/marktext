<template>
  <header class="header-bar-container">
    <div class="left-section">
      <!-- 3 Lines Hamburger Sidebar Toggle Button -->
      <button
        class="icon-btn hamburger-btn"
        :class="{ active: preferencesStore.sidebarOpen }"
        title="Toggle Sidebar"
        aria-label="Toggle Sidebar"
        @click.stop="preferencesStore.toggleSidebar"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="3" y1="6" x2="21" y2="6" />
          <line x1="3" y1="12" x2="21" y2="12" />
          <line x1="3" y1="18" x2="21" y2="18" />
        </svg>
      </button>

      <div class="brand">
        <img :src="logoUrl" alt="MarkText" class="app-logo-img" />
        <span class="app-name">MarkText</span>
      </div>
    </div>

    <!-- Center Section: Active Document Title & Unsaved Status -->
    <div class="center-section">
      <div class="title-row">
        <span class="doc-title" :title="editorStore.activeTab?.path || ''">
          {{ editorStore.activeTab?.filename || 'MarkText' }}
        </span>
        <span v-if="editorStore.activeTab?.isModified" class="unsaved-badge" title="Unsaved changes">●</span>
      </div>
    </div>

    <!-- Right Section: Zoom (+ / -), Undo, Redo, Recent, Save Buttons -->
    <div class="right-section">
      <!-- Canvas Zoom / Size Adjustment: Minimal Minus and Plus buttons -->
      <div class="zoom-controls">
        <button
          class="icon-btn zoom-btn"
          title="Decrease Text Size (-)"
          aria-label="Decrease Text Size"
          @click="preferencesStore.decreaseZoom"
        >
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round">
            <line x1="5" y1="12" x2="19" y2="12" />
          </svg>
        </button>

        <button
          class="icon-btn zoom-btn"
          title="Increase Text Size (+)"
          aria-label="Increase Text Size"
          @click="preferencesStore.increaseZoom"
        >
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round">
            <line x1="12" y1="5" x2="12" y2="19" />
            <line x1="5" y1="12" x2="19" y2="12" />
          </svg>
        </button>
      </div>

      <!-- Undo Button -->
      <button
        class="icon-btn"
        :disabled="!editorStore.activeTab"
        title="Undo (Ctrl+Z)"
        aria-label="Undo"
        @click="$emit('undo')"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M3 7v6h6" />
          <path d="M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13" />
        </svg>
      </button>

      <!-- Redo Button -->
      <button
        class="icon-btn"
        :disabled="!editorStore.activeTab"
        title="Redo (Ctrl+Y / Ctrl+Shift+Z)"
        aria-label="Redo"
        @click="$emit('redo')"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 7v6h-6" />
          <path d="M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7" />
        </svg>
      </button>

      <!-- Recent Files Button (Last 15 files) -->
      <button
        class="icon-btn"
        title="Open Recent Documents (Last 15 Files)"
        aria-label="Recent Documents"
        @click="$emit('open-recent')"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="10" />
          <polyline points="12 6 12 12 16 14" />
        </svg>
      </button>

      <!-- Save Button -->
      <button
        class="save-btn"
        :class="{ 'has-changes': editorStore.activeTab?.isModified }"
        :disabled="!editorStore.activeTab || !editorStore.activeTab.isModified"
        title="Save (Ctrl+S)"
        aria-label="Save"
        @click="editorStore.saveCurrentDocument"
      >
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
          <polyline points="17 21 17 13 7 13 7 21" />
          <polyline points="7 3 7 8 15 8" />
        </svg>
        <span class="save-label">Save</span>
      </button>
    </div>
  </header>
</template>

<script setup lang="ts">
import { useEditorStore } from '@/stores/editor'
import { usePreferencesStore } from '@/stores/preferences'
import logoUrl from '@/assets/logo.png'

const emit = defineEmits<{
  (e: 'undo'): void
  (e: 'redo'): void
  (e: 'open-recent'): void
}>()

const editorStore = useEditorStore()
const preferencesStore = usePreferencesStore()
</script>

<style scoped>
.header-bar-container {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 40px;
  background-color: var(--titleBarBgColor, #ffffff);
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  padding: 0 8px;
  box-sizing: border-box;
  user-select: none;
  z-index: 100;
  position: relative;
}

.left-section {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.hamburger-btn {
  width: 30px;
  height: 30px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  background: transparent;
  border: none;
  color: var(--titleBarTextColor, #333333);
  transition: background-color 0.15s;
}

.hamburger-btn:hover {
  background-color: rgba(0, 0, 0, 0.08);
}

.hamburger-btn.active {
  background-color: rgba(64, 158, 255, 0.16);
  color: var(--primaryColor, #409eff);
}

.brand {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 700;
  font-size: 13.5px;
  color: var(--titleBarTextColor, #333333);
}

.app-logo-img {
  width: 22px;
  height: 22px;
  border-radius: 5px;
  object-fit: contain;
  vertical-align: middle;
}

.center-section {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 0;
  flex: 1;
  padding: 0 6px;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
}

.doc-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--titleBarTextColor, #222222);
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.unsaved-badge {
  color: #e6a23c;
  font-size: 10px;
}

.right-section {
  display: flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
}

/* Minimal Zoom Controls (+ / -) */
.zoom-controls {
  display: inline-flex;
  align-items: center;
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.12));
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.15));
  border-radius: 5px;
  padding: 1px;
  margin-right: 2px;
}

.zoom-btn {
  width: 24px;
  height: 24px;
  border-radius: 4px;
  padding: 0;
  color: var(--titleBarTextColor, inherit);
}

.zoom-indicator {
  font-size: 10.5px;
  font-weight: 600;
  padding: 0 4px;
  color: var(--titleBarTextColor, inherit);
  cursor: pointer;
  min-width: 30px;
  text-align: center;
}

.zoom-indicator:hover {
  text-decoration: underline;
}

.icon-btn {
  background: transparent;
  border: none;
  width: 28px;
  height: 28px;
  border-radius: 5px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--titleBarTextColor, inherit);
  opacity: 0.85;
  transition: opacity 0.15s, background-color 0.15s;
}

.icon-btn:hover:not(:disabled) {
  opacity: 1;
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.15));
}

.icon-btn:disabled {
  opacity: 0.25;
  cursor: default;
  pointer-events: none;
}

.save-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  background: var(--tabHoverBgColor, rgba(128, 128, 128, 0.15));
  color: var(--titleBarTextColor, inherit);
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.15));
  padding: 4px 9px;
  border-radius: 5px;
  font-size: 11.5px;
  cursor: default;
  font-weight: 500;
  transition: background-color 0.15s, color 0.15s;
}

.save-btn.has-changes {
  background: var(--primaryColor, #409eff);
  color: #ffffff;
  border-color: transparent;
  cursor: pointer;
  box-shadow: 0 2px 4px rgba(64, 158, 255, 0.25);
}

.save-btn.has-changes:hover {
  filter: brightness(1.08);
}

.save-btn:disabled {
  opacity: 0.5;
  cursor: default;
  box-shadow: none;
}

:global(.is-android-app) .header-bar-container,
@media (max-width: 768px) {
  .header-bar-container {
    height: 38px;
    padding: 0 4px;
  }
}

:global(.is-android-app) .brand .app-name,
@media (max-width: 768px) {
  .brand .app-name {
    display: none;
  }
}

:global(.is-android-app) .doc-title,
@media (max-width: 768px) {
  .doc-title {
    max-width: 100px;
    font-size: 11.5px;
  }
}

:global(.is-android-app) .zoom-indicator,
@media (max-width: 768px) {
  .zoom-indicator {
    display: none;
  }
}

:global(.is-android-app) .save-btn,
@media (max-width: 768px) {
  .save-btn {
    padding: 4px 6px;
  }
}

:global(.is-android-app) .save-label,
@media (max-width: 768px) {
  .save-label {
    display: none;
  }
}
</style>
