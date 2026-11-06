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
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="3" y1="6" x2="21" y2="6" />
          <line x1="3" y1="12" x2="21" y2="12" />
          <line x1="3" y1="18" x2="21" y2="18" />
        </svg>
      </button>

      <!-- App Icon and Name (clicking toggles sidebar) -->
      <div class="brand" title="MarkText Menu" @click.stop="preferencesStore.toggleSidebar">
        <img :src="logoUrl" alt="MarkText" class="app-logo-img" />
        <span class="app-name">MarkText</span>
      </div>
    </div>

    <!-- Right Section: Zoom (+ / -), Undo, Redo, Save -->
    <div class="right-section">
      <!-- Canvas Zoom / Size Adjustment: Minimal Minus and Plus buttons -->
      <div class="zoom-controls">
        <button
          class="icon-btn zoom-btn"
          title="Decrease Text Size (-)"
          aria-label="Decrease Text Size"
          @click="preferencesStore.decreaseZoom"
        >
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round">
            <line x1="5" y1="12" x2="19" y2="12" />
          </svg>
        </button>

        <button
          class="icon-btn zoom-btn"
          title="Increase Text Size (+)"
          aria-label="Increase Text Size"
          @click="preferencesStore.increaseZoom"
        >
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round">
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
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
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
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 7v6h-6" />
          <path d="M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7" />
        </svg>
      </button>

      <!-- Save Button with safety margin away from screen edge -->
      <button
        class="icon-btn save-btn"
        :class="{ 'has-changes': editorStore.activeTab?.isModified }"
        :disabled="!editorStore.activeTab || !editorStore.activeTab.isModified"
        title="Save (Ctrl+S)"
        aria-label="Save"
        @click="editorStore.saveCurrentDocument"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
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
import logoUrl from '@/assets/logo.png'

defineEmits<{
  (e: 'undo'): void
  (e: 'redo'): void
}>()

const editorStore = useEditorStore()
const preferencesStore = usePreferencesStore()
</script>

<style scoped>
.header-bar-container {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 48px;
  background-color: var(--titleBarBgColor, #ffffff);
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  padding: 0 16px;
  padding-left: max(12px, env(safe-area-inset-left));
  padding-right: max(16px, env(safe-area-inset-right));
  box-sizing: border-box;
  user-select: none;
  z-index: 100;
  position: relative;
  flex-wrap: nowrap;
}

.left-section {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-shrink: 0;
}

.hamburger-btn {
  width: 36px;
  height: 36px;
  border-radius: 7px;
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
  gap: 7px;
  cursor: pointer;
  user-select: none;
}

.brand:hover {
  opacity: 0.85;
}

.app-name {
  display: inline-block !important;
  font-weight: 700;
  font-size: 15.5px;
  color: var(--titleBarTextColor, #333333);
  letter-spacing: -0.2px;
}

.app-logo-img {
  width: 26px;
  height: 26px;
  border-radius: 6px;
  object-fit: contain;
  vertical-align: middle;
}

.right-section {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-shrink: 0;
}

/* Minimal Zoom Controls (+ / -) */
.zoom-controls {
  display: inline-flex;
  align-items: center;
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.12));
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.18));
  border-radius: 7px;
  padding: 2px;
  margin-right: 2px;
}

.zoom-btn {
  width: 29px;
  height: 29px;
  border-radius: 5px;
  padding: 0;
  color: var(--titleBarTextColor, inherit);
}

.icon-btn {
  background: transparent;
  border: none;
  width: 34px;
  height: 34px;
  border-radius: 7px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--titleBarTextColor, inherit);
  opacity: 0.88;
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
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.18));
  background: var(--tabHoverBgColor, rgba(128, 128, 128, 0.12));
  border-radius: 7px;
  margin-right: 2px;
}

.save-btn.has-changes {
  background: var(--primaryColor, #409eff) !important;
  color: #ffffff !important;
  border-color: transparent !important;
  opacity: 1 !important;
  cursor: pointer !important;
  pointer-events: auto !important;
  box-shadow: 0 2px 5px rgba(64, 158, 255, 0.3);
}

.save-btn.has-changes:hover {
  filter: brightness(1.1);
}

@media (max-width: 480px) {
  .header-bar-container {
    height: 46px;
    padding: 0 12px;
    padding-left: max(10px, env(safe-area-inset-left));
    padding-right: max(14px, env(safe-area-inset-right));
  }

  .left-section {
    gap: 6px;
  }

  .hamburger-btn {
    width: 32px;
    height: 32px;
  }

  .app-logo-img {
    width: 24px;
    height: 24px;
  }

  .app-name {
    font-size: 14.5px;
  }

  .right-section {
    gap: 5px;
  }

  .zoom-btn {
    width: 27px;
    height: 27px;
  }

  .icon-btn {
    width: 32px;
    height: 32px;
  }

  .save-btn {
    margin-right: 2px;
  }
}
</style>
