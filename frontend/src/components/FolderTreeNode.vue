<template>
  <div class="tree-node-group">
    <div
      v-if="node.is_dir"
      class="tree-row folder-row"
      :style="{ paddingLeft: `${depth * 14 + 8}px` }"
      @click="workspaceStore.toggleExpand(node.path)"
    >
      <span class="chevron" :class="{ open: isExpanded }">▶</span>
      <span class="node-icon">📁</span>
      <span class="node-name">{{ node.name }}</span>
      <div class="row-actions" @click.stop>
        <button
          class="row-action-btn"
          title="New File Inside Folder"
          aria-label="New file in folder"
          @click="$emit('create-in', node.path)"
        >
          +
        </button>
        <button
          class="row-action-btn"
          title="Rename Folder"
          aria-label="Rename folder"
          @click="$emit('rename', node)"
        >
          ✎
        </button>
        <button
          class="row-action-btn danger"
          title="Delete Folder"
          aria-label="Delete folder"
          @click="$emit('delete', node)"
        >
          ✕
        </button>
      </div>
    </div>

    <div
      v-if="node.is_dir && isExpanded"
      class="tree-children"
    >
      <FolderTreeNode
        v-for="child in node.children || []"
        :key="child.path"
        :node="child"
        :depth="depth + 1"
        @open="$emit('open', $event)"
        @create-in="$emit('create-in', $event)"
        @rename="$emit('rename', $event)"
        @delete="$emit('delete', $event)"
      />
      <div
        v-if="!node.children || node.children.length === 0"
        class="empty-folder-label"
        :style="{ paddingLeft: `${(depth + 1) * 14 + 10}px` }"
      >
        Empty folder
      </div>
    </div>

    <div
      v-else-if="!node.is_dir"
      class="tree-row file-row"
      :class="{ active: isActiveFile }"
      :style="{ paddingLeft: `${depth * 14 + 8}px` }"
      @click="$emit('open', node.path)"
    >
      <span class="node-icon file-badge">{{ fileExtBadge }}</span>
      <span class="node-name">{{ node.name }}</span>
      <div class="row-actions" @click.stop>
        <button
          class="row-action-btn"
          title="Rename File"
          aria-label="Rename file"
          @click="$emit('rename', node)"
        >
          ✎
        </button>
        <button
          class="row-action-btn danger"
          title="Delete File"
          aria-label="Delete file"
          @click="$emit('delete', node)"
        >
          ✕
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { FileNode } from '@shared/types'
import { useWorkspaceStore } from '@/stores/workspace'
import { useEditorStore } from '@/stores/editor'

defineOptions({ name: 'FolderTreeNode' })

const props = withDefaults(
  defineProps<{
    node: FileNode
    depth?: number
  }>(),
  { depth: 0 }
)

defineEmits<{
  (e: 'open', path: string): void
  (e: 'create-in', folderPath: string): void
  (e: 'rename', node: FileNode): void
  (e: 'delete', node: FileNode): void
}>()

const workspaceStore = useWorkspaceStore()
const editorStore = useEditorStore()

const isExpanded = computed(() => workspaceStore.isExpanded(props.node.path))
const isActiveFile = computed(() => editorStore.activeTab?.path === props.node.path)
const fileExtBadge = computed(() => {
  const parts = props.node.name.split('.')
  if (parts.length > 1) {
    return parts[parts.length - 1].slice(0, 3).toUpperCase()
  }
  return 'MD'
})
</script>

<style scoped>
.tree-row {
  display: flex;
  align-items: center;
  min-height: 40px;
  padding: 4px 6px 4px 8px;
  border-radius: 8px;
  cursor: pointer;
  gap: 7px;
  font-size: 13.5px;
  color: var(--editorColor, #abb2bf);
  user-select: none;
  transition: background-color 0.14s ease;
}

.tree-row:hover {
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.1));
}

.tree-row.active {
  background-color: color-mix(in srgb, var(--primaryColor, #4d78cc) 18%, transparent);
  color: var(--primaryColor, #4d78cc);
  font-weight: 600;
}

.chevron {
  font-size: 10px;
  width: 14px;
  text-align: center;
  opacity: 0.7;
  transition: transform 0.15s ease;
  flex-shrink: 0;
}

.chevron.open {
  transform: rotate(90deg);
}

.node-icon {
  flex-shrink: 0;
  font-size: 14px;
}

.file-badge {
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.3px;
  padding: 2px 5px;
  border-radius: 4px;
  background: var(--tabHoverBgColor, rgba(128, 128, 128, 0.15));
  color: var(--editorColor80, inherit);
}

.tree-row.active .file-badge {
  background: var(--primaryColor, #4d78cc);
  color: #ffffff;
}

.node-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
  opacity: 0.72;
}

.tree-row:hover .row-actions,
.tree-row.active .row-actions {
  opacity: 1;
}

.row-action-btn {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  border: none;
  background: transparent;
  color: inherit;
  font-size: 13px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background-color 0.12s ease, color 0.12s ease;
}

.row-action-btn:hover {
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.2));
}

.row-action-btn.danger:hover {
  color: #ff6969;
  background-color: rgba(255, 105, 105, 0.15);
}

.empty-folder-label {
  font-size: 11.5px;
  opacity: 0.55;
  padding-top: 4px;
  padding-bottom: 6px;
  font-style: italic;
}
</style>
