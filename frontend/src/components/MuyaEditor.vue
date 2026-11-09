<template>
  <div
    class="muya-editor-wrapper"
    :class="{
      'typewriter-mode': preferencesStore.settings.typewriterMode,
      'focus-mode': preferencesStore.settings.focusMode
    }"
    :style="{
      fontSize: preferencesStore.settings.fontSize + 'px',
      lineHeight: preferencesStore.settings.lineHeight
    }"
    @paste="handlePaste"
    @dragover.prevent
    @drop="handleDrop"
  >
    <div ref="containerRef" class="muya-container" />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch, nextTick, markRaw } from 'vue'
import {
  Muya,
  CodeBlockLanguageSelector,
  EmojiSelector,
  FootnoteTool,
  ImageEditTool,
  ImageResizeBar,
  ImageToolBar,
  InlineFormatToolbar,
  LinkTools,
  ParagraphFrontButton,
  ParagraphFrontMenu,
  ParagraphQuickInsertMenu,
  PreviewToolBar,
  TableChessboard,
  TableColumnToolbar,
  TableDragBar,
  TableRowColumMenu
} from '@muyajs/core'
import { usePreferencesStore } from '@/stores/preferences'
import { api } from '@/api'
import { ElMessage } from 'element-plus'

// Styles for Muya and plugins
import 'katex/dist/katex.min.css'
import 'github-markdown-css/github-markdown.css'
import 'prismjs/themes/prism.css'
import '@/assets/styles/index.css'

// Muya core and UI component styles
import '../../../packages/muya/src/assets/styles/index.css'
import '../../../packages/muya/src/assets/styles/blockSyntax.css'
import '../../../packages/muya/src/assets/styles/inlineSyntax.css'
import '../../../packages/muya/src/assets/styles/githubAlerts.css'
import '../../../packages/muya/src/assets/styles/dragDropText.css'
import '../../../packages/muya/src/assets/styles/prismjs/light.theme.css'
import '../../../packages/muya/src/ui/baseFloat/index.css'
import '../../../packages/muya/src/ui/codeBlockLanguageSelector/index.css'
import '../../../packages/muya/src/ui/emojiSelector/index.css'
import '../../../packages/muya/src/ui/footnoteTool/index.css'
import '../../../packages/muya/src/ui/imageEditTool/index.css'
import '../../../packages/muya/src/ui/imagePicker/index.css'
import '../../../packages/muya/src/ui/imageResizeBar/index.css'
import '../../../packages/muya/src/ui/imageToolbar/index.css'
import '../../../packages/muya/src/ui/inlineFormatToolbar/index.css'
import '../../../packages/muya/src/ui/linkTools/index.css'
import '../../../packages/muya/src/ui/paragraphFrontButton/index.css'
import '../../../packages/muya/src/ui/paragraphFrontMenu/index.css'
import '../../../packages/muya/src/ui/paragraphQuickInsertMenu/index.css'
import '../../../packages/muya/src/ui/previewToolBar/index.css'
import '../../../packages/muya/src/ui/tableChessboard/index.css'
import '../../../packages/muya/src/ui/tableColumnToolbar/index.css'
import '../../../packages/muya/src/ui/tableDragBar/index.css'
import '../../../packages/muya/src/ui/tableRowColumMenu/index.css'
import '../../../packages/muya/src/ui/tooltip/index.css'
import '../../../packages/muya/src/utils/diagram/sequence/sequence-diagram.css'

const props = defineProps<{
  modelValue: string
  docPath?: string
  tabId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'change', value: string): void
}>()

const preferencesStore = usePreferencesStore()
const containerRef = ref<HTMLDivElement | null>(null)
let muyaInstance: any = null
let isLocalChange = false

async function handleImageUpload(image: any): Promise<string> {
  try {
    let file: File | null = null
    if (image instanceof File) {
      file = image
    } else if (typeof image === 'string' && image.startsWith('data:')) {
      const arr = image.split(',')
      const mime = arr[0].match(/:(.*?);/)?.[1] || 'image/png'
      const bstr = atob(arr[1])
      let n = bstr.length
      const u8arr = new Uint8Array(n)
      while (n--) {
        u8arr[n] = bstr.charCodeAt(n)
      }
      file = new File([u8arr], `pasted_${Date.now()}.png`, { type: mime })
    }
    if (file) {
      const docDir = props.docPath ? props.docPath.split('/').slice(0, -1).join('/') : undefined
      const res = await api.uploadImage(file, docDir)
      return res.url
    }
    return typeof image === 'string' ? image : ''
  } catch (err: any) {
    ElMessage.error(`Image upload failed: ${err.message}`)
    return ''
  }
}

// Register Muya plugins once
let pluginsRegistered = false
function registerPlugins() {
  if (pluginsRegistered) return
  pluginsRegistered = true

  Muya.use(EmojiSelector)
  Muya.use(FootnoteTool)
  Muya.use(InlineFormatToolbar)
  Muya.use(ImageEditTool, {
    imageAction: handleImageUpload
  })
  Muya.use(ImageToolBar)
  Muya.use(ImageResizeBar)
  Muya.use(CodeBlockLanguageSelector)
  Muya.use(LinkTools, {
    jumpClick: (linkInfo: any) => {
      if (linkInfo?.href) {
        window.open(linkInfo.href, '_blank', 'noopener,noreferrer')
      }
    }
  })
  Muya.use(ParagraphFrontButton)
  Muya.use(ParagraphFrontMenu)
  Muya.use(TableChessboard)
  Muya.use(TableColumnToolbar)
  Muya.use(ParagraphQuickInsertMenu)
  Muya.use(TableDragBar)
  Muya.use(TableRowColumMenu)
  Muya.use(PreviewToolBar)
}

onMounted(() => {
  if (!containerRef.value) return

  registerPlugins()

  // Clear container DOM node before mounting
  containerRef.value.innerHTML = ''

  const initialMarkdown = typeof props.modelValue === 'string' ? props.modelValue : ''

  const muya = markRaw(new Muya(containerRef.value, {
    markdown: initialMarkdown,
    fontSize: preferencesStore.settings.fontSize,
    lineHeight: preferencesStore.settings.lineHeight,
    focusMode: preferencesStore.settings.focusMode,
    frontMatter: true,
    footnote: true,
    math: true,
    superSubScript: true,
    texMathGfm: true,
    codeBlockLineNumbers: preferencesStore.settings.showLineNumbers,
    autoPairBracket: true,
    autoPairMarkdownSyntax: true,
    autoPairQuote: true,
    bulletListMarker: '-',
    orderListDelimiter: '.',
    tabSize: preferencesStore.settings.tabSize,
    mermaidTheme: preferencesStore.isDarkTheme ? 'dark' : 'default',
    vegaTheme: preferencesStore.isDarkTheme ? 'dark' : 'vox',
    sequenceTheme: 'simple',
    plantumlServer: 'https://www.plantuml.com/plantuml',
    imageAction: handleImageUpload
  }))

  // Initializing Muya builds the DOM block tree and starts listeners
  muya.init({ focus: true })
  muyaInstance = muya

  // Close sidebar immediately when user clicks/taps editor text area
  containerRef.value.addEventListener('pointerdown', () => {
    if (preferencesStore.sidebarOpen) {
      preferencesStore.closeSidebar()
    }
  })

  // Listen to Muya json-change events for all editor modifications
  muya.on('json-change', () => {
    if (!muyaInstance) return
    isLocalChange = true
    const markdown = muyaInstance.getMarkdown()
    emit('update:modelValue', markdown)
    emit('change', markdown)
    nextTick(() => {
      isLocalChange = false
    })
  })
})

onBeforeUnmount(() => {
  if (muyaInstance) {
    try {
      muyaInstance.destroy()
    } catch (e) {
      console.warn('Error destroying Muya instance:', e)
    }
    muyaInstance = null
  }
})

// Watch tabId to switch documents instantly without destroying Muya instance
watch(
  () => props.tabId,
  (newId, oldId) => {
    if (newId !== oldId && muyaInstance) {
      isLocalChange = true
      muyaInstance.setContent(props.modelValue || '', false)
      setTimeout(() => {
        isLocalChange = false
      }, 30)
    }
  }
)

// Watch modelValue from outside (e.g. content programmatic update or reset)
watch(
  () => props.modelValue,
  (newVal) => {
    if (isLocalChange || !muyaInstance) return
    const current = muyaInstance.getMarkdown()
    if (current !== newVal) {
      isLocalChange = true
      muyaInstance.setContent(newVal || '', false)
      setTimeout(() => {
        isLocalChange = false
      }, 30)
    }
  }
)

// Watch settings updates
watch(
  () => preferencesStore.settings.focusMode,
  (val) => {
    if (muyaInstance) {
      muyaInstance.setOptions({ focusMode: val })
    }
  }
)

watch(
  () => preferencesStore.settings.fontSize,
  (val) => {
    if (muyaInstance) {
      muyaInstance.setOptions({ fontSize: val })
    }
  }
)

watch(
  () => preferencesStore.isDarkTheme,
  (isDark) => {
    if (muyaInstance) {
      muyaInstance.setOptions({
        mermaidTheme: isDark ? 'dark' : 'default',
        vegaTheme: isDark ? 'dark' : 'vox'
      })
    }
  }
)

// Handle clipboard paste of images
async function handlePaste(e: ClipboardEvent) {
  const items = e.clipboardData?.items
  if (!items) return

  for (let i = 0; i < items.length; i++) {
    const item = items[i]
    if (item.type.indexOf('image') !== -1) {
      const file = item.getAsFile()
      if (file) {
        e.preventDefault()
        await uploadAndInsertImage(file)
        return
      }
    }
  }
}

// Handle drag and drop of images
async function handleDrop(e: DragEvent) {
  const files = e.dataTransfer?.files
  if (!files || files.length === 0) return

  for (let i = 0; i < files.length; i++) {
    const file = files[i]
    if (file.type.startsWith('image/')) {
      e.preventDefault()
      await uploadAndInsertImage(file)
      return
    }
  }
}

async function uploadAndInsertImage(file: File) {
  try {
    ElMessage.info('Uploading image...')
    const docDir = props.docPath ? props.docPath.split('/').slice(0, -1).join('/') : undefined
    const res = await api.uploadImage(file, docDir)

    // Insert image into Muya markdown
    if (muyaInstance) {
      const imgMarkdown = `![${file.name}](${res.url})\n`
      const current = muyaInstance.getMarkdown()
      muyaInstance.setContent(current + '\n' + imgMarkdown, true)
      ElMessage.success('Image uploaded and inserted!')
    }
  } catch (err: any) {
    ElMessage.error(`Image upload failed: ${err.message}`)
  }
}

function undo() {
  if (muyaInstance) {
    muyaInstance.undo()
  }
}

function redo() {
  if (muyaInstance) {
    muyaInstance.redo()
  }
}

defineExpose({
  undo,
  redo
})
</script>

<style scoped>
.muya-editor-wrapper {
  flex: 1;
  height: 100%;
  overflow-y: auto;
  padding: 24px 36px;
  box-sizing: border-box;
  background-color: var(--editorBgColor, #ffffff);
  color: var(--editorColor, #333333);
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

.muya-container {
  max-width: 860px;
  margin: 0 auto;
  min-height: calc(100vh - 120px);
}

.typewriter-mode .muya-container {
  padding-bottom: 50vh;
}

.focus-mode {
  /* handled internally by Muya */
}

/* Optimized for Android & Small Screens:
   - Decreased canvas content size by ~50% so user can see much more per page
   - Tight margins from screen edge so text fills the screen nicely
   - Scaled math, code blocks, tables, and diagrams proportionally
   - Responsive zoom support via --canvas-zoom CSS variable
*/
:global(body.is-android) .muya-editor-wrapper,
:global(.is-android-app) .muya-editor-wrapper {
  padding: 6px 10px !important;
}

:global(body.is-android) .muya-container,
:global(body.is-android) :deep(.mu-container),
:global(.is-android-app) .muya-container,
:global(.is-android-app) :deep(.mu-container) {
  padding: 0 4px 50px 6px !important;
  margin: 0 auto !important;
  max-width: 100% !important;
  width: 100% !important;
  font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
  line-height: 1.45 !important;
}

:global(body.is-android) :deep(.mu-editor),
:global(.is-android-app) :deep(.mu-editor) {
  font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
  line-height: 1.45 !important;
}

:global(body.is-android) :deep(.mu-container h1),
:global(body.is-android) :deep(.mu-container h2),
:global(body.is-android) :deep(.mu-container h3),
:global(body.is-android) :deep(.mu-container h4),
:global(body.is-android) :deep(.mu-container h5),
:global(body.is-android) :deep(.mu-container h6),
:global(.is-android-app) :deep(.mu-container h1),
:global(.is-android-app) :deep(.mu-container h2),
:global(.is-android-app) :deep(.mu-container h3),
:global(.is-android-app) :deep(.mu-container h4),
:global(.is-android-app) :deep(.mu-container h5),
:global(.is-android-app) :deep(.mu-container h6) {
  color: var(--headingColor, var(--editorColor, inherit)) !important;
}

:global(body.is-android) :deep(.mu-container p),
:global(body.is-android) :deep(.mu-container li),
:global(body.is-android) :deep(.mu-container blockquote),
:global(.is-android-app) :deep(.mu-container p),
:global(.is-android-app) :deep(.mu-container li),
:global(.is-android-app) :deep(.mu-container blockquote) {
  font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
  line-height: 1.45 !important;
  margin: 0.3em 0 !important;
}

:global(body.is-android) :deep(.mu-container h1),
:global(.is-android-app) :deep(.mu-container h1) {
  font-size: calc(1.42em * var(--canvas-zoom, 1)) !important;
  margin: 0.65rem 0 0.28rem 0 !important;
  line-height: 1.3 !important;
}

:global(body.is-android) :deep(.mu-container h2),
:global(.is-android-app) :deep(.mu-container h2) {
  font-size: calc(1.3em * var(--canvas-zoom, 1)) !important;
  margin: 0.55rem 0 0.24rem 0 !important;
  line-height: 1.3 !important;
}

:global(body.is-android) :deep(.mu-container h3),
:global(.is-android-app) :deep(.mu-container h3) {
  font-size: calc(1.2em * var(--canvas-zoom, 1)) !important;
  margin: 0.45rem 0 0.2rem 0 !important;
  line-height: 1.3 !important;
}

:global(body.is-android) :deep(.mu-container h4),
:global(body.is-android) :deep(.mu-container h5),
:global(body.is-android) :deep(.mu-container h6),
:global(.is-android-app) :deep(.mu-container h4),
:global(.is-android-app) :deep(.mu-container h5),
:global(.is-android-app) :deep(.mu-container h6) {
  font-size: calc(1.1em * var(--canvas-zoom, 1)) !important;
  margin: 0.35rem 0 0.16rem 0 !important;
  line-height: 1.3 !important;
}

:global(body.is-android) :deep(.mu-code-block),
:global(.is-android-app) :deep(.mu-code-block) {
  font-size: calc(11.5px * var(--canvas-zoom, 1)) !important;
  padding: 6px 8px !important;
  margin: 0.35em 0 !important;
  line-height: 1.35 !important;
}

:global(body.is-android) :deep(.mu-table),
:global(.is-android-app) :deep(.mu-table) {
  font-size: calc(11.5px * var(--canvas-zoom, 1)) !important;
}

@media (max-width: 768px) {
  .muya-editor-wrapper {
    padding: 6px 10px !important;
  }

  .muya-container,
  :deep(.mu-container) {
    padding: 0 4px 50px 6px !important;
    margin: 0 auto !important;
    max-width: 100% !important;
    width: 100% !important;
    font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
    line-height: 1.45 !important;
  }

  :deep(.mu-editor) {
    font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
    line-height: 1.45 !important;
  }

  :deep(.mu-container p),
  :deep(.mu-container li),
  :deep(.mu-container blockquote) {
    font-size: calc(13.5px * var(--canvas-zoom, 1)) !important;
    line-height: 1.45 !important;
    margin: 0.3em 0 !important;
  }

  :deep(.mu-container h1) {
    font-size: calc(1.42em * var(--canvas-zoom, 1)) !important;
    margin: 0.65rem 0 0.28rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h2) {
    font-size: calc(1.3em * var(--canvas-zoom, 1)) !important;
    margin: 0.55rem 0 0.24rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h3) {
    font-size: calc(1.2em * var(--canvas-zoom, 1)) !important;
    margin: 0.45rem 0 0.2rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h4),
  :deep(.mu-container h5),
  :deep(.mu-container h6) {
    font-size: calc(1.1em * var(--canvas-zoom, 1)) !important;
    margin: 0.35rem 0 0.16rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-code-block) {
    font-size: calc(11.5px * var(--canvas-zoom, 1)) !important;
    padding: 6px 8px !important;
    margin: 0.35em 0 !important;
    line-height: 1.35 !important;
  }

  :deep(.mu-table) {
    font-size: calc(11.5px * var(--canvas-zoom, 1)) !important;
  }

  :deep(.mu-table th),
  :deep(.mu-table td) {
    padding: 3px 6px !important;
  }

  :deep(.katex) {
    font-size: 1.03em !important;
    line-height: 1 !important;
    vertical-align: -0.1em !important;
  }

  :deep(.katex-display) {
    font-size: 1.12em !important;
    margin: 0.6em 0 !important;
    overflow-x: auto !important;
    overflow-y: hidden !important;
  }

  :deep(.mu-math-preview) {
    min-height: 1.6em;
  }

  :deep(.mu-inline-math),
  :deep(.mu-math),
  :deep(.mu-hide.mu-math) {
    font-size: 1.03em !important;
    display: inline !important;
    vertical-align: baseline !important;
    line-height: inherit !important;
  }

  :deep(.mu-math > .mu-math-render),
  :deep(.mu-hide.mu-math > .mu-math-render) {
    display: inline !important;
    vertical-align: baseline !important;
    overflow: visible !important;
    line-height: inherit !important;
    max-width: none !important;
  }

  :deep(.mu-math-render .katex),
  :deep(.mu-inline-math .katex) {
    font-size: 1.03em !important;
    display: inline-block !important;
    vertical-align: -0.1em !important;
    line-height: 1 !important;
    white-space: nowrap !important;
  }

  :deep(.mu-diagram) {
    max-height: 260px !important;
  }

  :deep(.mu-image-container img) {
    max-width: 90% !important;
    max-height: 240px !important;
  }
}

.muya-container,
:deep(.mu-container) {
  font-size: calc(16px * var(--canvas-zoom, 1));
}

:deep(.mu-container h1),
:deep(.mu-container h2),
:deep(.mu-container h3),
:deep(.mu-container h4),
:deep(.mu-container h5),
:deep(.mu-container h6),
:deep(.mu-editor h1),
:deep(.mu-editor h2),
:deep(.mu-editor h3),
:deep(.mu-editor h4),
:deep(.mu-editor h5),
:deep(.mu-editor h6) {
  color: var(--headingColor, var(--editorColor80, inherit)) !important;
  font-weight: 700 !important;
}

:deep(.mu-container em),
:deep(.mu-editor em) {
  color: inherit !important;
  font-style: italic !important;
}

:deep(.mu-container strong),
:deep(.mu-editor strong) {
  color: inherit !important;
  font-weight: 700 !important;
}

:deep(.katex) {
  font-size: 1.03em;
  line-height: 1;
  vertical-align: -0.1em !important;
}

:deep(.katex-display) {
  font-size: 1.12em;
  margin: 0.6em 0;
  overflow-x: auto;
  overflow-y: hidden;
}

:deep(.mu-math),
:deep(.mu-inline-math),
:deep(.mu-hide.mu-math) {
  display: inline !important;
  vertical-align: baseline !important;
  line-height: inherit !important;
}

:deep(.mu-math > .mu-math-render),
:deep(.mu-hide.mu-math > .mu-math-render) {
  display: inline !important;
  vertical-align: baseline !important;
  overflow: visible !important;
  line-height: inherit !important;
}
</style>
