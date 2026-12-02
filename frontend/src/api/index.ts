import type {
  FileNode,
  FileDocument,
  RecentFile,
  RecoverySnapshot,
  SearchResult,
  WorkspaceStats
} from '@shared/types'

const API_BASE = '/api'

export interface ExternalFilePayload {
  name: string
  content: string
  external_uri?: string
}

declare global {
  interface Window {
    AndroidBridge?: {
      getWorkspacePath(): string
      getWorkspaceStats(): string
      hasStoragePermission(): boolean
      requestStoragePermission(): void
      listFiles(dirSubpath: string): string
      readFile(subpath: string): string
      writeFile(subpath: string, content: string): string
      saveExternalUri(uriStr: string, fallbackFilename: string, content: string): string
      createItem(subpath: string, isDir: boolean, content: string): string
      renameItem(oldSubpath: string, newSubpath: string): string
      deleteItem(subpath: string): string
      getRecentFiles(limit: number): string
      searchWorkspace(query: string): string
      saveImageBase64(filename: string, base64: string): string
      exportFile(filename: string, content: string): string
      printPage(): void
      printHtml(title: string, fullHtml: string): void
      shareDocument(filename: string, content: string, mimeType: string): void
      sharePdf(title: string, fullHtml?: string): void
      consumePendingExternalFile(): string
      getRecoverySnapshots(): string
      saveRecoverySnapshot(docId: string, pathname: string, markdown: string, title: string): void
      deleteRecoverySnapshot(docId: string): void
      clearRecoverySnapshots(): void
      setSystemBarColors(bgColorHex: string, isDark: boolean): void
      showToast(message: string): void
    }
  }
}

async function request<T>(endpoint: string, options?: RequestInit): Promise<T> {
  const url = `${API_BASE}${endpoint}`
  const response = await fetch(url, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options?.headers || {})
    }
  })

  if (!response.ok) {
    const errorBody = await response.text()
    let errorMsg = `HTTP Error ${response.status}`
    try {
      const parsed = JSON.parse(errorBody)
      if (parsed.detail) errorMsg = parsed.detail
    } catch {
      if (errorBody) errorMsg = errorBody
    }
    throw new Error(errorMsg)
  }

  return response.json()
}

export const api = {
  async getWorkspace(): Promise<{ workspace_path: string; tree: FileNode[] }> {
    if (window.AndroidBridge) {
      const workspace_path = window.AndroidBridge.getWorkspacePath()
      const treeStr = window.AndroidBridge.listFiles('')
      const tree: FileNode[] = JSON.parse(treeStr || '[]')
      return { workspace_path, tree }
    }
    return request('/workspace')
  },

  async getWorkspaceStats(): Promise<WorkspaceStats> {
    if (window.AndroidBridge?.getWorkspaceStats) {
      return JSON.parse(window.AndroidBridge.getWorkspaceStats() || '{}')
    }
    return request('/workspace/stats')
  },

  async getFiles(dir?: string): Promise<FileNode[]> {
    if (window.AndroidBridge) {
      const treeStr = window.AndroidBridge.listFiles(dir || '')
      return JSON.parse(treeStr || '[]')
    }
    const query = dir ? `?dir=${encodeURIComponent(dir)}` : ''
    return request(`/files${query}`)
  },

  async readFile(path: string): Promise<FileDocument> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.readFile(path)
      const res = JSON.parse(resStr)
      if (res.error) throw new Error(res.error)
      return res
    }
    return request(`/files/read?path=${encodeURIComponent(path)}`)
  },

  async writeFile(path: string, content: string): Promise<{ success: boolean; path: string }> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.writeFile(path, content)
      const res = JSON.parse(resStr)
      if (res.error || res.success === false) throw new Error(res.error || 'Failed to save file')
      return { success: true, path: res.path || path }
    }
    return request('/files/write', {
      method: 'POST',
      body: JSON.stringify({ path, content })
    })
  },

  async writeExternalFile(
    externalUri: string,
    fallbackFilename: string,
    content: string
  ): Promise<{ success: boolean; saved_in_place: boolean; path?: string }> {
    if (window.AndroidBridge?.saveExternalUri) {
      const resStr = window.AndroidBridge.saveExternalUri(externalUri, fallbackFilename, content)
      const res = JSON.parse(resStr)
      if (res.error || res.success === false) {
        throw new Error(res.error || 'Failed to save document')
      }
      return {
        success: true,
        saved_in_place: !!res.saved_in_place,
        path: res.path
      }
    }
    const created = await this.writeFile(fallbackFilename, content)
    return { success: true, saved_in_place: false, path: created.path }
  },

  async importFile(file: File): Promise<FileDocument> {
    if (window.AndroidBridge) {
      const text = await file.text()
      await this.writeFile(file.name, text)
      return { path: file.name, name: file.name, content: text, size: file.size }
    }
    const formData = new FormData()
    formData.append('file', file)
    const response = await fetch(`${API_BASE}/files/import`, {
      method: 'POST',
      body: formData
    })
    if (!response.ok) {
      const errTxt = await response.text()
      let msg = errTxt
      try {
        msg = JSON.parse(errTxt).detail || errTxt
      } catch {}
      throw new Error(msg)
    }
    return response.json()
  },

  async createItem(path: string, is_dir = false, content = ''): Promise<{ success: boolean; path: string }> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.createItem(path, is_dir, content)
      const res = JSON.parse(resStr)
      if (res.error || res.success === false) throw new Error(res.error || 'Failed to create item')
      return { success: true, path: res.path || path }
    }
    return request('/files/create', {
      method: 'POST',
      body: JSON.stringify({ path, is_dir, content })
    })
  },

  async renameItem(old_path: string, new_path: string): Promise<{ success: boolean; old_path: string; new_path: string }> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.renameItem(old_path, new_path)
      const res = JSON.parse(resStr)
      if (res.error || res.success === false) throw new Error(res.error || 'Failed to rename item')
      return { success: true, old_path: res.old_path || old_path, new_path: res.new_path || new_path }
    }
    return request('/files/rename', {
      method: 'POST',
      body: JSON.stringify({ old_path, new_path })
    })
  },

  async deleteItem(path: string): Promise<{ success: boolean }> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.deleteItem(path)
      const res = JSON.parse(resStr)
      if (res.error || res.success === false) throw new Error(res.error || 'Failed to delete item')
      return { success: true }
    }
    return request(`/files/delete?path=${encodeURIComponent(path)}`, {
      method: 'DELETE'
    })
  },

  async searchWorkspace(q: string): Promise<SearchResult[]> {
    if (window.AndroidBridge) {
      const resStr = window.AndroidBridge.searchWorkspace(q)
      return JSON.parse(resStr || '[]')
    }
    return request(`/files/search?q=${encodeURIComponent(q)}`)
  },

  async getRecentFiles(limit = 15): Promise<RecentFile[]> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.getRecentFiles(limit)
        return JSON.parse(resStr || '[]')
      } catch {
        return []
      }
    }
    return request(`/files/recent?limit=${limit}`)
  },

  async addRecentFile(path: string): Promise<void> {
    if (window.AndroidBridge) return
    await request('/files/recent', {
      method: 'POST',
      body: JSON.stringify({ path })
    })
  },

  async uploadImage(file: File, docDir?: string): Promise<{ success: boolean; url: string; filename: string }> {
    if (window.AndroidBridge) {
      const reader = new FileReader()
      const base64Data = await new Promise<string>((resolve, reject) => {
        reader.onload = () => resolve(reader.result as string)
        reader.onerror = reject
        reader.readAsDataURL(file)
      })
      const ext = file.name.includes('.') ? file.name.substring(file.name.lastIndexOf('.')) : '.png'
      const filename = `image_${Date.now()}${ext}`
      window.AndroidBridge.saveImageBase64(filename, base64Data)
      return { success: true, url: base64Data, filename }
    }

    const formData = new FormData()
    formData.append('file', file)
    if (docDir) formData.append('doc_dir', docDir)

    const response = await fetch(`${API_BASE}/files/upload`, {
      method: 'POST',
      body: formData
    })

    if (!response.ok) {
      throw new Error(`Failed to upload image: ${await response.text()}`)
    }

    return response.json()
  },

  async getRecoverySnapshots(): Promise<RecoverySnapshot[]> {
    if (window.AndroidBridge?.getRecoverySnapshots) {
      try {
        const str = window.AndroidBridge.getRecoverySnapshots()
        return JSON.parse(str || '[]')
      } catch {
        return []
      }
    }
    return request('/recovery')
  },

  async saveRecovery(id: string, pathname: string, markdown: string, title?: string): Promise<void> {
    if (window.AndroidBridge?.saveRecoverySnapshot) {
      window.AndroidBridge.saveRecoverySnapshot(id, pathname, markdown, title || pathname || 'Untitled.md')
      return
    }
    await request('/recovery', {
      method: 'POST',
      body: JSON.stringify({ id, pathname, markdown, title })
    })
  },

  async deleteRecovery(id: string): Promise<void> {
    if (window.AndroidBridge) {
      if (id === 'all') {
        window.AndroidBridge.clearRecoverySnapshots?.()
      } else {
        window.AndroidBridge.deleteRecoverySnapshot?.(id)
      }
      return
    }
    if (id === 'all') {
      await request('/recovery', { method: 'DELETE' })
      return
    }
    await request(`/recovery/${encodeURIComponent(id)}`, {
      method: 'DELETE'
    })
  },

  consumePendingExternalFile(): ExternalFilePayload | null {
    if (window.AndroidBridge?.consumePendingExternalFile) {
      try {
        const raw = window.AndroidBridge.consumePendingExternalFile()
        if (!raw) return null
        return JSON.parse(raw)
      } catch {
        return null
      }
    }
    return null
  },

  async exportHtml(title: string, htmlDocument: string, theme = 'light'): Promise<Blob> {
    if (window.AndroidBridge) {
      window.AndroidBridge.exportFile(`${title}.html`, htmlDocument)
      return new Blob([htmlDocument], { type: 'text/html' })
    }
    const response = await fetch(`${API_BASE}/export/html`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, html_content: htmlDocument, theme })
    })
    if (!response.ok) throw new Error('Failed to export HTML')
    return response.blob()
  },

  async exportPdf(title: string, htmlDocument: string, theme = 'light'): Promise<string> {
    if (window.AndroidBridge) {
      if (typeof window.AndroidBridge.printHtml === 'function') {
        window.AndroidBridge.printHtml(title, htmlDocument)
      } else {
        window.AndroidBridge.printPage()
      }
      return htmlDocument
    }
    const response = await fetch(`${API_BASE}/export/pdf`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, html_content: htmlDocument, theme })
    })
    if (!response.ok) throw new Error('Failed to export PDF')
    return response.text()
  },

  async shareDocument(filename: string, content: string, mimeType = 'text/markdown'): Promise<void> {
    if (window.AndroidBridge) {
      window.AndroidBridge.shareDocument(filename, content, mimeType)
      return
    }

    if (navigator.share) {
      try {
        const file = new File([content], filename, { type: mimeType })
        if (navigator.canShare && navigator.canShare({ files: [file] })) {
          await navigator.share({ files: [file], title: filename })
          return
        }
      } catch (err: any) {
        if (err.name === 'AbortError') return
      }
    }

    const blob = new Blob([content], { type: mimeType })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
  },

  async sharePdf(title: string, htmlDocument: string): Promise<void> {
    if (window.AndroidBridge) {
      window.AndroidBridge.sharePdf(title, htmlDocument)
      return
    }

    const printWin = window.open('', '_blank')
    if (printWin) {
      printWin.document.write(htmlDocument)
      printWin.document.close()
      printWin.focus()
      setTimeout(() => printWin.print(), 500)
    } else {
      window.print()
    }
  }
}
