<template>
  <el-dialog
    v-model="visible"
    title="Export & Share Document"
    width="92%"
    style="max-width: 480px"
    class="export-dialog"
    destroy-on-close
  >
    <div class="export-options">
      <div class="option-block">
        <label class="option-label">Format</label>
        <div class="format-pills">
          <button
            class="format-pill"
            :class="{ active: exportFormat === 'md' }"
            @click="exportFormat = 'md'"
          >
            <span class="fmt-icon">📝</span>
            <span>Markdown (.md)</span>
          </button>
          <button
            class="format-pill"
            :class="{ active: exportFormat === 'pdf' }"
            @click="exportFormat = 'pdf'"
          >
            <span class="fmt-icon">📑</span>
            <span>PDF Document</span>
          </button>
          <button
            class="format-pill"
            :class="{ active: exportFormat === 'html' }"
            @click="exportFormat = 'html'"
          >
            <span class="fmt-icon">🌐</span>
            <span>HTML Page</span>
          </button>
        </div>
      </div>

      <div v-if="exportFormat === 'html' || exportFormat === 'pdf'" class="option-block">
        <label class="option-label">Document Theme</label>
        <el-select v-model="exportTheme" style="width: 100%">
          <el-option label="Light (Clean Standard)" value="light" />
          <el-option label="Academic (Serif Paper)" value="academic" />
          <el-option label="Liber (Minimal)" value="liber" />
          <el-option label="Dark (Night)" value="dark" />
        </el-select>
      </div>

      <div class="share-hint-box">
        <template v-if="exportFormat === 'md'">
          📲 <strong>Share</strong> sends the raw <code>.md</code> file directly via Android Share (WhatsApp, Telegram, Gmail, Drive).
        </template>
        <template v-else-if="exportFormat === 'pdf'">
          📲 <strong>Share</strong> renders a paginated PDF directly to Android Share, or tap <strong>Save / Print</strong> for custom paper settings.
        </template>
        <template v-else>
          🌐 Produces a self-contained offline HTML document with KaTeX math &amp; syntax highlighting embedded.
        </template>
      </div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="visible = false">Cancel</el-button>
        <el-button type="success" :loading="isSharing" @click="handleShare">
          📲 Share
        </el-button>
        <el-button type="primary" :loading="isExporting" @click="handleExport">
          {{ exportFormat === 'pdf' ? '🖨 Save / Print PDF' : '💾 Save / Export' }}
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useEditorStore } from '@/stores/editor'
import { api } from '@/api'
import { MarkdownToHtml } from '@muyajs/core'
import { ElMessage } from 'element-plus'

const visible = ref(false)
const exportFormat = ref<'html' | 'pdf' | 'md'>('md')
const exportTheme = ref('light')
const isExporting = ref(false)
const isSharing = ref(false)

const editorStore = useEditorStore()

function open() {
  visible.value = true
}

defineExpose({ open })

function buildThemeCss(theme: string): string {
  const base =
    'body{margin:0;padding:24px;} .markdown-body{max-width:860px;margin:0 auto;} ' +
    '@media print{body{padding:0;} @page{margin:14mm;}}'
  if (theme === 'dark') {
    return (
      base +
      ' html,body{background:#1e222a;color:#d4dae3;} .markdown-body{background:#1e222a;color:#d4dae3;} ' +
      '.markdown-body pre,.markdown-body code{background:#282c34;color:#abb2bf;} ' +
      '.markdown-body th,.markdown-body td{border-color:#353c48;}'
    )
  }
  if (theme === 'academic') {
    return (
      base +
      ' .markdown-body{font-family:Georgia,"Times New Roman",serif;line-height:1.7;}'
    )
  }
  if (theme === 'liber') {
    return (
      base +
      ' html,body{background:#fdfcf9;color:#2c2a29;} .markdown-body{background:#fdfcf9;color:#2c2a29;}'
    )
  }
  return base
}

async function generateStandaloneHtml(markdown: string, title: string, theme: string): Promise<string> {
  try {
    const mdToHtml = new MarkdownToHtml(markdown)
    return await mdToHtml.generate({
      title,
      extraCSS: buildThemeCss(theme),
      inlineStyles: true
    })
  } catch {
    return `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${title}</title><style>${buildThemeCss(theme)}</style></head><body><article class="markdown-body"><pre>${markdown}</pre></article></body></html>`
  }
}

async function handleShare() {
  const currentTab = editorStore.activeTab
  if (!currentTab) return

  isSharing.value = true
  try {
    const title = currentTab.filename.replace(/\.[^.]+$/, '') || 'Document'

    if (exportFormat.value === 'md') {
      await api.shareDocument(`${title}.md`, currentTab.markdown, 'text/markdown')
      ElMessage.success('Opening share sheet for Markdown...')
    } else if (exportFormat.value === 'pdf') {
      const fullHtml = await generateStandaloneHtml(currentTab.markdown, title, exportTheme.value)
      await api.sharePdf(title, fullHtml)
      ElMessage.success('Preparing PDF share sheet...')
    } else {
      const fullHtml = await generateStandaloneHtml(currentTab.markdown, title, exportTheme.value)
      await api.shareDocument(`${title}.html`, fullHtml, 'text/html')
      ElMessage.success('Opening share sheet for HTML...')
    }

    visible.value = false
  } catch (err: any) {
    ElMessage.error(`Share failed: ${err.message}`)
  } finally {
    isSharing.value = false
  }
}

async function handleExport() {
  const currentTab = editorStore.activeTab
  if (!currentTab) return

  isExporting.value = true
  try {
    const title = currentTab.filename.replace(/\.[^.]+$/, '') || 'Document'

    if (exportFormat.value === 'md') {
      if (window.AndroidBridge) {
        window.AndroidBridge.exportFile(`${title}.md`, currentTab.markdown)
      } else {
        const blob = new Blob([currentTab.markdown], { type: 'text/markdown;charset=utf-8' })
        downloadBlob(blob, `${title}.md`)
      }
      ElMessage.success('Markdown file exported!')
    } else if (exportFormat.value === 'html') {
      const fullHtml = await generateStandaloneHtml(currentTab.markdown, title, exportTheme.value)
      const blob = await api.exportHtml(title, fullHtml, exportTheme.value)
      if (!window.AndroidBridge) {
        downloadBlob(blob, `${title}.html`)
      }
      ElMessage.success('HTML file exported!')
    } else if (exportFormat.value === 'pdf') {
      const fullHtml = await generateStandaloneHtml(currentTab.markdown, title, exportTheme.value)
      const returnedHtml = await api.exportPdf(title, fullHtml, exportTheme.value)

      if (!window.AndroidBridge) {
        const printWin = window.open('', '_blank')
        if (printWin) {
          printWin.document.write(returnedHtml)
          printWin.document.close()
          printWin.focus()
          setTimeout(() => printWin.print(), 500)
        } else {
          window.print()
        }
      }
      ElMessage.success('Opened PDF export / print')
    }

    visible.value = false
  } catch (err: any) {
    ElMessage.error(`Export failed: ${err.message}`)
  } finally {
    isExporting.value = false
  }
}

function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
.export-options {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.option-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.option-label {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--editorColor60);
  text-transform: uppercase;
  letter-spacing: 0.4px;
}

.format-pills {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.format-pill {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 12px 6px;
  border-radius: 10px;
  border: 1px solid var(--borderColor);
  background: var(--editorBgColor);
  color: var(--editorColor);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.14s ease;
}

.format-pill.active {
  border-color: var(--primaryColor);
  background: color-mix(in srgb, var(--primaryColor) 16%, var(--editorBgColor));
  color: var(--primaryColor);
}

.fmt-icon {
  font-size: 20px;
}

.share-hint-box {
  background-color: color-mix(in srgb, var(--primaryColor) 10%, var(--editorBgColor));
  border: 1px solid var(--borderColor);
  border-radius: 9px;
  padding: 10px 12px;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--editorColor);
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
