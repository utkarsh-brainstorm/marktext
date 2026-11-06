<template>
  <div class="source-editor-wrapper" :class="{ 'dark-theme': isDarkTheme }">
    <textarea ref="textareaRef" />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch, computed } from 'vue'
import CodeMirror from 'codemirror'
import 'codemirror/lib/codemirror.css'
import 'codemirror/mode/markdown/markdown.js'
import 'codemirror/mode/gfm/gfm.js'
import 'codemirror/mode/javascript/javascript.js'
import 'codemirror/mode/python/python.js'
import 'codemirror/mode/xml/xml.js'
import 'codemirror/mode/css/css.js'
import 'codemirror/mode/htmlmixed/htmlmixed.js'
import '@/assets/themes/codemirror/one-dark.css'
import 'codemirror/addon/edit/closebrackets.js'
import { usePreferencesStore } from '@/stores/preferences'

const props = defineProps<{
  modelValue: string
  tabId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'change', value: string): void
}>()

const preferencesStore = usePreferencesStore()
const textareaRef = ref<HTMLTextAreaElement | null>(null)
let cmInstance: CodeMirror.EditorFromTextArea | null = null
let isLocalChange = false

const isDarkTheme = computed(() => preferencesStore.isDarkTheme)

onMounted(() => {
  if (!textareaRef.value) return

  cmInstance = CodeMirror.fromTextArea(textareaRef.value, {
    mode: {
      name: 'gfm',
      gitHubSpice: true,
      taskLists: true,
      strikethrough: true,
      emoji: true
    },
    theme: isDarkTheme.value ? 'one-dark' : 'default',
    lineNumbers: preferencesStore.settings.showLineNumbers,
    lineWrapping: true,
    tabSize: preferencesStore.settings.tabSize,
    indentUnit: preferencesStore.settings.tabSize,
    autoCloseBrackets: true,
    viewportMargin: Infinity
  })

  cmInstance.setValue(props.modelValue || '')

  // Close sidebar immediately on click/touch in editor
  cmInstance.getWrapperElement().addEventListener('pointerdown', () => {
    if (preferencesStore.sidebarOpen) {
      preferencesStore.closeSidebar()
    }
  })

  cmInstance.on('change', () => {
    if (!cmInstance) return
    isLocalChange = true
    const val = cmInstance.getValue()
    emit('update:modelValue', val)
    emit('change', val)
    setTimeout(() => {
      isLocalChange = false
    }, 10)
  })
})

onBeforeUnmount(() => {
  if (cmInstance) {
    cmInstance.toTextArea()
    cmInstance = null
  }
})

watch(
  () => props.tabId,
  () => {
    if (cmInstance) {
      cmInstance.setValue(props.modelValue || '')
      cmInstance.clearHistory()
    }
  }
)

watch(
  () => props.modelValue,
  (newVal) => {
    if (isLocalChange || !cmInstance) return
    if (cmInstance.getValue() !== newVal) {
      const cursor = cmInstance.getCursor()
      cmInstance.setValue(newVal || '')
      cmInstance.setCursor(cursor)
    }
  }
)

watch(
  () => isDarkTheme.value,
  (dark) => {
    if (cmInstance) {
      cmInstance.setOption('theme', dark ? 'one-dark' : 'default')
    }
  }
)

function undo() {
  if (cmInstance) {
    cmInstance.undo()
  }
}

function redo() {
  if (cmInstance) {
    cmInstance.redo()
  }
}

defineExpose({
  undo,
  redo
})
</script>

<style scoped>
.source-editor-wrapper {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background-color: var(--editorBgColor, #ffffff);
}

:deep(.CodeMirror) {
  height: 100%;
  font-family: var(--codeFontFamily, monospace);
  font-size: 15px;
  line-height: 1.6;
}

:deep(.CodeMirror-gutters) {
  background-color: transparent;
  border-right: 1px solid var(--borderColor, #eaecef);
}

:global(body.is-android) .source-editor-container :deep(.CodeMirror),
:global(.is-android-app) .source-editor-container :deep(.CodeMirror) {
  font-size: calc(10.5px * var(--canvas-zoom, 1)) !important;
  line-height: 1.35 !important;
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

@media (max-width: 768px) {
  :deep(.CodeMirror) {
    font-size: calc(10.5px * var(--canvas-zoom, 1)) !important;
    line-height: 1.35 !important;
    -webkit-text-size-adjust: 100% !important;
    text-size-adjust: 100% !important;
  }
  :deep(.CodeMirror-lines) {
    padding: 3px 2px !important;
  }
}
</style>
