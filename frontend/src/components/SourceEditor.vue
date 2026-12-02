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

watch(
  () => preferencesStore.settings.showLineNumbers,
  (show) => {
    if (cmInstance) {
      cmInstance.setOption('lineNumbers', show)
    }
  }
)

function undo() {
  cmInstance?.undo()
}

function redo() {
  cmInstance?.redo()
}

function selectAll() {
  cmInstance?.execCommand('selectAll')
}

function scrollToLine(line: number) {
  if (!cmInstance) return
  const targetLine = Math.max(0, line - 1)
  cmInstance.scrollIntoView({ line: targetLine, ch: 0 }, 80)
  cmInstance.setCursor({ line: targetLine, ch: 0 })
  cmInstance.focus()
}

function applyMarkdownWrap(before: string, after: string, placeholder = 'text') {
  if (!cmInstance) return
  const sel = cmInstance.getSelection()
  if (sel) {
    cmInstance.replaceSelection(`${before}${sel}${after}`)
  } else {
    const cursor = cmInstance.getCursor()
    cmInstance.replaceSelection(`${before}${placeholder}${after}`)
    cmInstance.setSelection(
      { line: cursor.line, ch: cursor.ch + before.length },
      { line: cursor.line, ch: cursor.ch + before.length + placeholder.length }
    )
  }
  cmInstance.focus()
}

function applyLinePrefix(prefix: string) {
  if (!cmInstance) return
  const cursor = cmInstance.getCursor()
  const lineText = cmInstance.getLine(cursor.line) || ''
  cmInstance.replaceRange(
    `${prefix}${lineText}`,
    { line: cursor.line, ch: 0 },
    { line: cursor.line, ch: lineText.length }
  )
  cmInstance.setCursor({ line: cursor.line, ch: prefix.length + lineText.length })
  cmInstance.focus()
}

defineExpose({
  undo,
  redo,
  selectAll,
  scrollToLine,
  applyMarkdownWrap,
  applyLinePrefix
})
</script>

<style scoped>
.source-editor-wrapper {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background-color: var(--editorBgColor, #282c34);
}

:deep(.CodeMirror) {
  height: 100%;
  font-family: var(--codeFontFamily, 'DejaVu Sans Mono', Consolas, monospace);
  font-size: calc(14.5px * var(--canvas-zoom, 1));
  line-height: 1.6;
  background-color: var(--editorBgColor, #282c34) !important;
  color: var(--editorColor, #abb2bf) !important;
}

:deep(.CodeMirror-gutters) {
  background-color: var(--editorBgColor, #282c34) !important;
  border-right: 1px solid var(--borderColor, rgba(128, 128, 128, 0.2)) !important;
  padding-right: 6px;
}

:deep(.CodeMirror-linenumber) {
  color: var(--editorColor40, #6c7583) !important;
  padding: 0 8px 0 6px !important;
  min-width: 28px;
}

:deep(.CodeMirror-lines) {
  padding: 12px 14px 35vh 10px !important;
}

@media (max-width: 768px) {
  :deep(.CodeMirror) {
    font-size: calc(13px * var(--canvas-zoom, 1)) !important;
    line-height: 1.5 !important;
  }

  :deep(.CodeMirror-lines) {
    padding: 10px 14px 40vh 8px !important;
  }
}
</style>
