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
      <div class="option-row">
        <label>Format:</label>
        <el-radio-group v-model="exportFormat">
          <el-radio label="md">Markdown (.md)</el-radio>
          <el-radio label="pdf">PDF</el-radio>
          <el-radio label="html">HTML</el-radio>
        </el-radio-group>
      </div>

      <div v-if="exportFormat === 'html' || exportFormat === 'pdf'" class="option-row">
        <label>Theme:</label>
        <el-select v-model="exportTheme" style="width: 200px">
          <el-option label="Light (Default)" value="light" />
          <el-option label="Academic" value="academic" />
          <el-option label="Liber" value="liber" />
          <el-option label="Dark" value="dark" />
        </el-select>
      </div>

      <div class="share-hint-box" v-if="exportFormat === 'md'">
        <span>💡 <strong>Share</strong> will open the Android share menu with the <code>.md</code> file attached (for WhatsApp, Telegram, Gmail, Drive, etc.).</span>
      </div>
      <div class="share-hint-box" v-else-if="exportFormat === 'pdf'">
        <span>💡 <strong>Share</strong> opens Android print / share spooler where you can directly save or share as PDF.</span>
      </div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="visible = false">Cancel</el-button>
        <el-button
          type="success"
          :loading="isSharing"
          @click="handleShare"
        >
          📲 Share
        </el-button>
        <el-button
          type="primary"
          :loading="isExporting"
          @click="handleExport"
        >
          💾 Save / Export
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

async function generateHtmlBody(markdown: string): Promise<string> {
  try {
    const mdToHtml = new MarkdownToHtml(markdown)
    const res = await mdToHtml.generate()
    return res.html || res
  } catch {
    return `<div class="markdown-body">${markdown}</div>`
  }
}

async function handleShare() {
  const currentTab = editorStore.activeTab
  if (!currentTab) return

  isSharing.value = true
  try {
    const title = currentTab.filename.replace(/\.md$/i, '')

    if (exportFormat.value === 'md') {
      await api.shareDocument(`${title}.md`, currentTab.markdown, 'text/markdown')
      ElMessage.success('Opening share menu for Markdown document...')
    } else if (exportFormat.value === 'pdf') {
      const htmlBody = await generateHtmlBody(currentTab.markdown)
      await api.sharePdf(title, htmlBody)
      ElMessage.success('Opening PDF export & share...')
    } else if (exportFormat.value === 'html') {
      const htmlBody = await generateHtmlBody(currentTab.markdown)
      const fullHtml = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${title}</title><meta name="viewport" content="width=device-width, initial-scale=1.0"><style>body{font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Helvetica,Arial,sans-serif;padding:24px;line-height:1.6;color:#333;background:#fff;max-width:800px;margin:0 auto;}</style></head><body>${htmlBody}</body></html>`
      await api.shareDocument(`${title}.html`, fullHtml, 'text/html')
      ElMessage.success('Opening share menu for HTML document...')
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
    const title = currentTab.filename.replace(/\.md$/i, '')

    if (exportFormat.value === 'md') {
      // Download or save raw markdown
      if (window.AndroidBridge) {
        window.AndroidBridge.exportFile(`${title}.md`, currentTab.markdown)
      } else {
        const blob = new Blob([currentTab.markdown], { type: 'text/markdown;charset=utf-8' })
        downloadBlob(blob, `${title}.md`)
      }
      ElMessage.success('Markdown file exported!')
    } else if (exportFormat.value === 'html') {
      const htmlBody = await generateHtmlBody(currentTab.markdown)
      const blob = await api.exportHtml(title, htmlBody, exportTheme.value)
      if (!window.AndroidBridge) {
        downloadBlob(blob, `${title}.html`)
      }
      ElMessage.success('HTML file exported!')
    } else if (exportFormat.value === 'pdf') {
      const htmlBody = await generateHtmlBody(currentTab.markdown)
      const fullHtml = await api.exportPdf(title, htmlBody, exportTheme.value)

      if (!window.AndroidBridge) {
        const printWin = window.open('', '_blank')
        if (printWin) {
          printWin.document.write(fullHtml)
          printWin.document.close()
          printWin.focus()
          setTimeout(() => {
            printWin.print()
          }, 500)
        } else {
          window.print()
        }
      }
      ElMessage.success('Opened print dialog for PDF export')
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
  padding: 10px 0;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.option-row label {
  font-weight: 600;
  min-width: 65px;
  color: var(--editorColor, #333333);
}

.share-hint-box {
  background-color: var(--cardBgColor, rgba(64, 158, 255, 0.08));
  border: 1px solid var(--borderColor, rgba(64, 158, 255, 0.2));
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.45;
  color: var(--editorColor, #555);
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
