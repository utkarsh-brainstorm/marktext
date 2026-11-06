<template>
  <el-dialog
    v-model="visible"
    title="Export Document"
    width="480px"
    class="export-dialog"
    destroy-on-close
  >
    <div class="export-options">
      <div class="option-row">
        <label>Export Format:</label>
        <el-radio-group v-model="exportFormat">
          <el-radio label="html">HTML</el-radio>
          <el-radio label="pdf">PDF (Print)</el-radio>
          <el-radio label="md">Markdown (.md)</el-radio>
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
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="visible = false">Cancel</el-button>
        <el-button type="primary" :loading="isExporting" @click="handleExport">
          Export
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
const exportFormat = ref<'html' | 'pdf' | 'md'>('html')
const exportTheme = ref('light')
const isExporting = ref(false)

const editorStore = useEditorStore()

function open() {
  visible.value = true
}

defineExpose({ open })

async function handleExport() {
  const currentTab = editorStore.activeTab
  if (!currentTab) return

  isExporting.value = true
  try {
    const title = currentTab.filename.replace(/\.md$/i, '')

    if (exportFormat.value === 'md') {
      // Download raw markdown
      const blob = new Blob([currentTab.markdown], { type: 'text/markdown;charset=utf-8' })
      downloadBlob(blob, `${title}.md`)
      ElMessage.success('Markdown file exported!')
    } else if (exportFormat.value === 'html') {
      // Convert markdown to standalone styled HTML using @muyajs/core MarkdownToHtml
      let htmlBody = ''
      try {
        const mdToHtml = new MarkdownToHtml(currentTab.markdown)
        const res = await mdToHtml.generate()
        htmlBody = res.html || res
      } catch {
        htmlBody = `<div class="markdown-body">${currentTab.markdown}</div>`
      }

      const blob = await api.exportHtml(title, htmlBody, exportTheme.value)
      downloadBlob(blob, `${title}.html`)
      ElMessage.success('HTML file exported!')
    } else if (exportFormat.value === 'pdf') {
      // PDF export via browser print
      let htmlBody = ''
      try {
        const mdToHtml = new MarkdownToHtml(currentTab.markdown)
        const res = await mdToHtml.generate()
        htmlBody = res.html || res
      } catch {
        htmlBody = `<div class="markdown-body">${currentTab.markdown}</div>`
      }

      const fullHtml = await api.exportPdf(title, htmlBody, exportTheme.value)

      // Open print window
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
}

.option-row label {
  width: 110px;
  font-size: 13px;
  font-weight: 500;
}
</style>
