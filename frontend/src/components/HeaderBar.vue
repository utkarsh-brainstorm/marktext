<template>
  <header class="header-bar-container">
    <div class="left-section">
      <button
        class="icon-btn hamburger-btn"
        :class="{ active: preferencesStore.sidebarOpen }"
        title="Toggle Navigation Drawer"
        aria-label="Toggle Sidebar"
        @click.stop="preferencesStore.toggleSidebar"
      >
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="3" y1="6" x2="21" y2="6" />
          <line x1="3" y1="12" x2="21" y2="12" />
          <line x1="3" y1="18" x2="21" y2="18" />
        </svg>
      </button>

      <div class="brand" title="MarkText Menu" @click.stop="preferencesStore.toggleSidebar">
        <img :src="logoUrl" alt="MarkText" class="app-logo-img" />
        <span class="app-name">MarkText</span>
        <span
          v-if="editorStore.activeTab?.isModified"
          class="dirty-dot"
          title="Unsaved changes"
        />
      </div>
    </div>

    <div class="right-section">
      <!-- Segmented Text Scale Pill (- / +) -->
      <div class="zoom-controls" role="group" aria-label="Text zoom">
        <button
          class="icon-btn zoom-btn"
          title="Decrease Text Size"
          aria-label="Decrease Text Size"
          @click="preferencesStore.decreaseZoom"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
            <line x1="5" y1="12" x2="19" y2="12" />
          </svg>
        </button>
        <div class="zoom-divider" />
        <button
          class="icon-btn zoom-btn"
          title="Increase Text Size"
          aria-label="Increase Text Size"
          @click="preferencesStore.increaseZoom"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
            <line x1="12" y1="5" x2="12" y2="19" />
            <line x1="5" y1="12" x2="19" y2="12" />
          </svg>
        </button>
      </div>

      <!-- Undo -->
      <button
        class="icon-btn"
        :disabled="!editorStore.activeTab"
        title="Undo (Ctrl+Z)"
        aria-label="Undo"
        @click="$emit('undo')"
      >
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
          <path d="M3 7v6h6" />
          <path d="M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13" />
        </svg>
      </button>

      <!-- Redo -->
      <button
        class="icon-btn"
        :disabled="!editorStore.activeTab"
        title="Redo (Ctrl+Y)"
        aria-label="Redo"
        @click="$emit('redo')"
      >
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 7v6h-6" />
          <path d="M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7" />
        </svg>
      </button>

      <!-- Save Button -->
      <button
        class="icon-btn save-btn"
        :class="{
          'has-changes': editorStore.activeTab?.isModified,
          'is-saving': editorStore.isSaving
        }"
        :disabled="!editorStore.activeTab || (!editorStore.activeTab.isModified && !editorStore.isSaving)"
        title="Save (Ctrl+S)"
        aria-label="Save Document"
        @click="handleSave"
      >
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
          <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
          <polyline points="17 21 17 13 7 13 7 21" />
          <polyline points="7 3 7 8 15 8" />
        </svg>
      </button>
    </div>
  </header>
</template>

<script setup lang="ts">
import { useEditorStore } from '@/stores/editor'
import { usePreferencesStore } from '@/stores/preferences'
import { ElMessage } from 'element-plus'
import logoUrl from '@/assets/logo.png'

defineEmits<{
  (e: 'undo'): void
  (e: 'redo'): void
}>()

const editorStore = useEditorStore()
const preferencesStore = usePreferencesStore()

async function handleSave() {
  try {
    const ok = await editorStore.saveCurrentDocument()
    if (ok) {
      ElMessage.success({ message: 'Saved', duration: 1400 })
    }
  } catch (err: any) {
    ElMessage.error(`Save failed: ${err.message}`)
  }
}
</script>

<style scoped>
.header-bar-container {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 52px;
  background-color: var(--titleBarBgColor, #24282f);
  border-bottom: 1px solid var(--borderColor, rgba(255, 255, 255, 0.1));
  padding: 0 14px;
  padding-left: max(12px, env(safe-area-inset-left));
  padding-right: max(14px, env(safe-area-inset-right));
  box-sizing: border-box;
  user-select: none;
  z-index: 100;
  position: relative;
  flex-shrink: 0;
  width: 100%;
  min-width: 0;
}

.left-section {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-shrink: 0;
}

.brand {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 8px;
  transition: background-color 0.15s ease;
}

.brand:active {
  background-color: var(--tabHoverBgColor);
}

.app-logo-img {
  width: 26px;
  height: 26px;
  border-radius: 7px;
  object-fit: contain;
  vertical-align: middle;
}

.app-name {
  display: inline-block !important;
  font-weight: 700;
  font-size: 16px;
  color: var(--titleBarTextColor, #abb2bf);
  letter-spacing: -0.2px;
}

.dirty-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background-color: var(--primaryColor, #4d78cc);
  box-shadow: 0 0 6px var(--primaryColor, #4d78cc);
}

.right-section {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.icon-btn {
  background: transparent;
  border: none;
  width: 40px;
  height: 40px;
  border-radius: 10px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--titleBarTextColor, inherit);
  opacity: 0.88;
  transition: transform 0.1s ease, opacity 0.15s ease, background-color 0.15s ease;
  -webkit-tap-highlight-color: transparent;
}

.icon-btn:active:not(:disabled) {
  transform: scale(0.92);
}

.icon-btn:hover:not(:disabled) {
  opacity: 1;
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.15));
}

.icon-btn:disabled {
  opacity: 0.28;
  cursor: default;
  pointer-events: none;
}

.hamburger-btn.active {
  background-color: color-mix(in srgb, var(--primaryColor, #4d78cc) 18%, transparent);
  color: var(--primaryColor, #4d78cc);
  opacity: 1;
}

.zoom-controls {
  display: inline-flex;
  align-items: center;
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.12));
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.18));
  border-radius: 10px;
  padding: 2px;
  height: 36px;
  box-sizing: border-box;
}

.zoom-btn {
  width: 32px;
  height: 30px;
  border-radius: 7px;
}

.zoom-divider {
  width: 1px;
  height: 16px;
  background-color: var(--borderColor, rgba(128, 128, 128, 0.2));
}

.save-btn {
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2));
  background: var(--tabHoverBgColor, rgba(128, 128, 128, 0.1));
  border-radius: 10px;
  width: 40px;
  height: 38px;
}

.save-btn.has-changes {
  background: var(--primaryColor, #4d78cc) !important;
  color: #ffffff !important;
  border-color: transparent !important;
  opacity: 1 !important;
  box-shadow: 0 2px 8px color-mix(in srgb, var(--primaryColor, #4d78cc) 40%, transparent);
}

@media (max-width: 480px) {
  .header-bar-container {
    height: 50px;
    padding: 0 10px;
  }
  .right-section {
    gap: 4px;
  }
  .icon-btn {
    width: 38px;
    height: 38px;
  }
  .zoom-btn {
    width: 30px;
    height: 30px;
  }
  .app-name {
    font-size: 15px;
  }
}

@media (max-width: 370px) {
  .header-bar-container {
    padding: 0 8px;
  }
  .left-section {
    gap: 4px;
  }
  .brand {
    gap: 5px;
    padding: 2px 4px;
  }
  .app-logo-img {
    width: 22px;
    height: 22px;
  }
  .app-name {
    font-size: 13.5px;
  }
  .right-section {
    gap: 2px;
  }
  .icon-btn {
    width: 33px;
    height: 34px;
  }
  .zoom-controls {
    height: 32px;
  }
  .zoom-btn {
    width: 27px;
    height: 26px;
  }
  .save-btn {
    width: 34px;
    height: 34px;
  }
}
</style>
