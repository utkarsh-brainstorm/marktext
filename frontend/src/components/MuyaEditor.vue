<template>
  <div
    class="muya-editor-wrapper"
    :class="{
      'typewriter-mode': preferencesStore.settings.typewriterMode,
      'focus-mode': preferencesStore.settings.focusMode,
      'mu-code-wrap': preferencesStore.settings.wrapCodeBlocks,
      'is-android-view': isAndroidView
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
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick, markRaw } from 'vue'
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

// KaTeX & MarkText Muya core stylesheets
import 'katex/dist/katex.min.css'
import '@/assets/styles/index.css'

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

const isAndroidView = computed(() => {
  return (
    !!(window as any).AndroidBridge ||
    /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent)
  )
})

async function copyTextToClipboard(text: string): Promise<boolean> {
  try {
    const bridge = (window as any).AndroidBridge
    if (bridge && typeof bridge.copyToClipboard === 'function') {
      const ok = !!bridge.copyToClipboard(text)
      if (ok) {
        ElMessage.success({ message: 'Code copied', duration: 1300 })
        return true
      }
    }
  } catch {}

  try {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      await navigator.clipboard.writeText(text)
      ElMessage.success({ message: 'Code copied', duration: 1300 })
      return true
    }
  } catch {}

  try {
    const ta = document.createElement('textarea')
    ta.value = text
    ta.setAttribute('readonly', '')
    ta.style.position = 'fixed'
    ta.style.left = '-9999px'
    ta.style.top = '0'
    ta.style.opacity = '0'
    document.body.appendChild(ta)
    ta.focus()
    ta.select()
    const ok = document.execCommand('copy')
    document.body.removeChild(ta)
    if (ok) {
      ElMessage.success({ message: 'Code copied', duration: 1300 })
    }
    return ok
  } catch {
    return false
  }
}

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
  containerRef.value.innerHTML = ''

  const initialMarkdown = typeof props.modelValue === 'string' ? props.modelValue : ''

  const muya = markRaw(
    new Muya(containerRef.value, {
      markdown: initialMarkdown,
      fontSize: preferencesStore.settings.fontSize,
      lineHeight: preferencesStore.settings.lineHeight,
      focusMode: preferencesStore.settings.focusMode,
      frontMatter: true,
      footnote: true,
      math: true,
      githubAlerts: true,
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
      imageAction: handleImageUpload,
      clipboardWriteText: copyTextToClipboard
    })
  )

  muya.init({ focus: false })
  muyaInstance = muya

  containerRef.value.addEventListener('pointerdown', () => {
    if (preferencesStore.sidebarOpen) {
      preferencesStore.closeSidebar()
    }
  })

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

watch(
  () => preferencesStore.settings.focusMode,
  (val) => {
    if (muyaInstance) {
      muyaInstance.setOptions({ focusMode: val })
    }
  }
)

watch(
  () => preferencesStore.settings.showLineNumbers,
  (val) => {
    if (muyaInstance) {
      muyaInstance.setOptions({ codeBlockLineNumbers: val }, true)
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
  muyaInstance?.undo()
}

function redo() {
  muyaInstance?.redo()
}

function selectAll() {
  muyaInstance?.selectAll()
}

function applyFormat(formatType: string) {
  if (!muyaInstance) return
  try {
    muyaInstance.format(formatType)
  } catch (e) {
    console.warn('Format failed:', formatType, e)
  }
}

function applyBlock(blockType: string) {
  if (!muyaInstance) return
  try {
    muyaInstance.updateParagraph(blockType)
  } catch (e) {
    console.warn('UpdateParagraph failed:', blockType, e)
  }
}

function scrollToHeading(index: number, title?: string) {
  if (!containerRef.value) return
  const headings = containerRef.value.querySelectorAll('h1, h2, h3, h4, h5, h6')
  if (headings[index]) {
    headings[index].scrollIntoView({ behavior: 'smooth', block: 'start' })
    return
  }
  if (title) {
    const lower = title.toLowerCase().trim()
    for (let i = 0; i < headings.length; i++) {
      const txt = (headings[i].textContent || '').replace(/^#+\s*/, '').trim().toLowerCase()
      if (txt === lower) {
        headings[i].scrollIntoView({ behavior: 'smooth', block: 'start' })
        return
      }
    }
  }
}

defineExpose({
  undo,
  redo,
  selectAll,
  applyFormat,
  applyBlock,
  scrollToHeading
})
</script>

<style scoped>
.muya-editor-wrapper {
  flex: 1;
  width: 100%;
  min-width: 0;
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 16px clamp(14px, 3vw, 32px);
  box-sizing: border-box;
  background-color: var(--editorBgColor, #282c34);
  color: var(--editorColor, #abb2bf);
  -webkit-overflow-scrolling: touch;
  -webkit-text-size-adjust: 100% !important;
  text-size-adjust: 100% !important;
}

.muya-container {
  width: 100%;
  max-width: min(920px, 100%);
  min-width: 0;
  margin: 0 auto;
  min-height: 100%;
  padding-bottom: 30vh;
  box-sizing: border-box;
}

.typewriter-mode .muya-container {
  padding-bottom: 50vh;
}

/* Muya Container & Responsive Typography */
:deep(.mu-container) {
  box-sizing: border-box;
  width: 100%;
  max-width: 100% !important;
  margin: 0 auto;
  padding: 8px clamp(18px, 3.2vw, 42px) 34vh clamp(24px, 4vw, 48px);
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
  color: var(--strongColor, inherit) !important;
  font-weight: 700 !important;
}

/* Crisp Code Blocks with guaranteed non-overlapping line-number gutter */
:deep(.mu-code-block) {
  --mu-code-pad-y: 12px;
  --mu-code-pad-x: 14px;
  padding: var(--mu-code-pad-y) var(--mu-code-pad-x) !important;
  border-radius: 8px !important;
  border: 1px solid var(--borderColor, var(--editorColor10)) !important;
}

:deep(.mu-code-block.mu-line-numbers),
:deep(.mu-code-block:has(.mu-line-numbers-rows)) {
  padding-left: 3.4em !important;
}

:deep(.mu-line-numbers-rows) {
  top: var(--mu-code-pad-y, 12px) !important;
  bottom: var(--mu-code-pad-y, 12px) !important;
  width: 2.8em !important;
  border-right: 1px solid var(--borderColor, var(--editorColor10)) !important;
}

/* Blockquotes & Alerts */
:deep(.mu-container blockquote) {
  padding: 6px 14px 6px 18px !important;
  border-radius: 0 8px 8px 0;
  background-color: var(--editorColor04, rgba(128, 128, 128, 0.05));
}

:deep(.mu-container blockquote::before) {
  left: 0 !important;
  width: 3px !important;
  border-radius: 2px;
}

/* Responsive Images */
:deep(.mu-image-container img) {
  max-width: 100%;
  height: auto;
  object-fit: contain;
  border-radius: 8px;
}

/* Android & Small Screen Layout Refinements (strictly scoped to .muya-editor-wrapper!) */
.muya-editor-wrapper.is-android-view {
  padding: 8px 14px 8px 10px !important;
}

.muya-editor-wrapper.is-android-view .muya-container,
.muya-editor-wrapper.is-android-view :deep(.mu-container) {
  padding: 4px 10px 42vh 12px !important;
  margin: 0 auto !important;
  max-width: min(920px, 100%) !important;
  width: 100% !important;
  --mu-font-size: calc(14px * var(--canvas-zoom, 1)) !important;
  --mu-line-height: 1.5 !important;
  font-size: calc(14px * var(--canvas-zoom, 1)) !important;
  line-height: 1.5 !important;
}

.muya-editor-wrapper.is-android-view :deep(.mu-editor) {
  font-size: calc(14px * var(--canvas-zoom, 1)) !important;
  line-height: 1.5 !important;
}

.muya-editor-wrapper.is-android-view :deep(.mu-container p),
.muya-editor-wrapper.is-android-view :deep(.mu-container li),
.muya-editor-wrapper.is-android-view :deep(.mu-container blockquote) {
  font-size: calc(14px * var(--canvas-zoom, 1)) !important;
  line-height: 1.5 !important;
  margin: 0.36em 0 !important;
}

.muya-editor-wrapper.is-android-view :deep(.mu-code-block) {
  --mu-code-pad-y: 10px;
  --mu-code-pad-x: 10px;
  font-size: calc(12px * var(--canvas-zoom, 1)) !important;
  padding: var(--mu-code-pad-y) var(--mu-code-pad-x) !important;
  margin: 0.55em 0 !important;
  line-height: 1.45 !important;
}

.muya-editor-wrapper.is-android-view :deep(.mu-code-block.mu-line-numbers),
.muya-editor-wrapper.is-android-view :deep(.mu-code-block:has(.mu-line-numbers-rows)) {
  padding-left: 3.35em !important;
}

@media (max-width: 768px) {
  .muya-editor-wrapper {
    padding: 10px 14px 10px 12px !important;
  }

  .muya-container,
  :deep(.mu-container) {
    padding: 4px 12px 42vh 12px !important;
    margin: 0 auto !important;
    max-width: 100% !important;
    width: 100% !important;
    --mu-font-size: calc(14px * var(--canvas-zoom, 1)) !important;
    --mu-line-height: 1.5 !important;
    font-size: calc(14px * var(--canvas-zoom, 1)) !important;
    line-height: 1.5 !important;
  }

  :deep(.mu-editor) {
    font-size: calc(14px * var(--canvas-zoom, 1)) !important;
    line-height: 1.5 !important;
  }

  :deep(.mu-container p),
  :deep(.mu-container li),
  :deep(.mu-container blockquote) {
    font-size: calc(14px * var(--canvas-zoom, 1)) !important;
    line-height: 1.5 !important;
    margin: 0.36em 0 !important;
  }

  :deep(.mu-container h1) {
    font-size: calc(1.45em * var(--canvas-zoom, 1)) !important;
    margin: 0.7rem 0 0.3rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h2) {
    font-size: calc(1.3em * var(--canvas-zoom, 1)) !important;
    margin: 0.6rem 0 0.25rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h3) {
    font-size: calc(1.18em * var(--canvas-zoom, 1)) !important;
    margin: 0.5rem 0 0.22rem 0 !important;
    line-height: 1.3 !important;
  }

  :deep(.mu-container h4),
  :deep(.mu-container h5),
  :deep(.mu-container h6) {
    font-size: calc(1.08em * var(--canvas-zoom, 1)) !important;
    margin: 0.4rem 0 0.18rem 0 !important;
    line-height: 1.3 !important;
  }

  /* Keep task list gutter clear of screen edge */
  :deep(ul.mu-task-list),
  :deep(ol.mu-task-list) {
    padding-inline-start: 28px !important;
  }

  /* Keep heading fold/copy controls inside viewport without clipping left */
  :deep(.mu-container :is(h1, h2, h3, h4, h5, h6) > .mu-copy-header-link) {
    left: -14px !important;
    width: 16px !important;
  }
  :deep(.mu-container :is(h1, h2, h3, h4, h5, h6) > .mu-fold-toggle) {
    left: -13px !important;
  }

  /* Code blocks preserve full line-number gutter on mobile */
  :deep(.mu-code-block) {
    --mu-code-pad-y: 10px;
    --mu-code-pad-x: 10px;
    font-size: calc(12px * var(--canvas-zoom, 1)) !important;
    padding: var(--mu-code-pad-y) var(--mu-code-pad-x) !important;
    margin: 0.55em 0 !important;
    line-height: 1.45 !important;
  }

  :deep(.mu-code-block.mu-line-numbers),
  :deep(.mu-code-block:has(.mu-line-numbers-rows)) {
    padding-left: 3.35em !important;
  }

  :deep(.mu-table) {
    font-size: calc(12.5px * var(--canvas-zoom, 1)) !important;
  }

  :deep(.mu-table th),
  :deep(.mu-table td) {
    padding: 5px 9px !important;
  }

  /* Single non-compounding 1.03em inline math scale locked flush to baseline */
  :deep(.mu-inline-math),
  :deep(.mu-math),
  :deep(.mu-hide.mu-math) {
    font-size: 1em !important;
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

  :deep(.katex),
  :deep(.mu-math-render .katex),
  :deep(.mu-inline-math .katex) {
    font-size: 1.03em !important;
    display: inline-block !important;
    vertical-align: -0.08em !important;
    line-height: 1 !important;
    white-space: nowrap !important;
  }

  :deep(.katex-display) {
    font-size: 1.1em !important;
    margin: 0.55em 0 !important;
    overflow-x: auto !important;
    overflow-y: hidden !important;
  }

  :deep(.mu-image-container img) {
    max-width: 100% !important;
    max-height: 45vh !important;
    height: auto !important;
    object-fit: contain;
  }
}
</style>
