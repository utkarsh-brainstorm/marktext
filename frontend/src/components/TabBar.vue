<template>
  <div class="tab-bar-container">
    <div class="tabs-scroll-wrapper">
      <div
        v-for="tab in editorStore.tabs"
        :key="tab.id"
        class="tab-item"
        :class="{ active: tab.id === editorStore.activeTabId, modified: tab.isModified }"
        @click="editorStore.switchTab(tab.id)"
      >
        <span class="tab-title" :title="tab.path || tab.filename">
          {{ tab.filename }}
        </span>
        <span v-if="tab.isModified" class="tab-unsaved-dot" title="Unsaved changes">●</span>
        <span
          class="tab-close-btn"
          title="Close tab"
          @click.stop="editorStore.closeTab(tab.id)"
        >
          ×
        </span>
      </div>
      <button class="new-tab-btn" title="New file" @click="editorStore.newDocument()">
        +
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useEditorStore } from '@/stores/editor'

const editorStore = useEditorStore()
</script>

<style scoped>
.tab-bar-container {
  display: flex;
  align-items: center;
  background-color: var(--tabBarBgColor, #f5f6f8);
  border-bottom: 1px solid var(--borderColor, #e5e6e8);
  user-select: none;
  height: 38px;
  box-sizing: border-box;
  overflow: hidden;
}

.tabs-scroll-wrapper {
  display: flex;
  align-items: center;
  height: 100%;
  overflow-x: auto;
  scrollbar-width: none;
}
.tabs-scroll-wrapper::-webkit-scrollbar {
  display: none;
}

.tab-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 100%;
  padding: 0 14px;
  font-size: 13px;
  color: var(--tabTextColor, #666666);
  cursor: pointer;
  border-right: 1px solid var(--borderColor, #e5e6e8);
  white-space: nowrap;
  transition: background-color 0.15s, color 0.15s;
  background-color: transparent;
  max-width: 200px;
}

.tab-item:hover {
  background-color: var(--tabHoverBgColor, rgba(0, 0, 0, 0.04));
  color: var(--tabActiveTextColor, #111111);
}

.tab-item.active {
  background-color: var(--tabActiveBgColor, var(--editorBgColor, #ffffff));
  color: var(--tabActiveTextColor, #111111);
  font-weight: 500;
  border-bottom: 2px solid var(--primaryColor, #409eff);
}

.tab-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tab-unsaved-dot {
  font-size: 8px;
  color: #e6a23c;
}

.tab-close-btn {
  font-size: 16px;
  line-height: 14px;
  width: 16px;
  height: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  opacity: 0.6;
}

.tab-close-btn:hover {
  opacity: 1;
  background-color: rgba(0, 0, 0, 0.1);
}

.new-tab-btn {
  background: transparent;
  border: none;
  font-size: 18px;
  color: var(--tabTextColor, #888888);
  padding: 0 12px;
  height: 100%;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}

.new-tab-btn:hover {
  background-color: var(--tabHoverBgColor, rgba(0, 0, 0, 0.04));
  color: var(--tabActiveTextColor, #111111);
}

:global(.is-android-app) .tab-bar-container,
@media (max-width: 768px) {
  .tab-bar-container {
    height: 32px;
  }
  .tab-item {
    padding: 0 8px;
    font-size: 11.5px;
    max-width: 130px;
    gap: 4px;
  }
  .tab-close-btn {
    width: 18px;
    height: 18px;
    font-size: 15px;
  }
  .new-tab-btn {
    padding: 0 8px;
    font-size: 16px;
  }
}
</style>
