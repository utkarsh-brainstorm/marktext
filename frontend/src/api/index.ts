import type { FileNode, FileDocument, RecentFile, RecoverySnapshot, SearchResult } from '@shared/types'

const API_BASE = '/api'

declare global {
  interface Window {
    AndroidBridge?: {
      getWorkspacePath(): string
      listFiles(dirSubpath: string): string
      readFile(subpath: string): string
      writeFile(subpath: string, content: string): string
      createItem(subpath: string, isDir: boolean, content: string): string
      renameItem(oldSubpath: string, newSubpath: string): string
      deleteItem(subpath: string): string
      getRecentFiles(limit: number): string
      searchWorkspace(query: string): string
      saveImageBase64(filename: string, base64: string): string
      exportFile(filename: string, content: string): string
      printPage(): void
      shareDocument(filename: string, content: string, mimeType: string): void
      sharePdf(title: string): void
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
  // Workspace and File Management
  async getWorkspace(): Promise<{ workspace_path: string; tree: FileNode[] }> {
    if (window.AndroidBridge) {
      try {
        const workspace_path = window.AndroidBridge.getWorkspacePath()
        const treeStr = window.AndroidBridge.listFiles('')
        const tree: FileNode[] = JSON.parse(treeStr || '[]')
        return { workspace_path, tree }
      } catch (err: any) {
        throw new Error(err.message || 'Failed to get workspace')
      }
    }
    return request('/workspace')
  },

  async getFiles(dir?: string): Promise<FileNode[]> {
    if (window.AndroidBridge) {
      try {
        const treeStr = window.AndroidBridge.listFiles(dir || '')
        return JSON.parse(treeStr || '[]')
      } catch (err: any) {
        throw new Error(err.message || 'Failed to list files')
      }
    }
    const query = dir ? `?dir=${encodeURIComponent(dir)}` : ''
    return request(`/files${query}`)
  },

  async readFile(path: string): Promise<FileDocument> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.readFile(path)
        const res = JSON.parse(resStr)
        if (res.error) throw new Error(res.error)
        return res
      } catch (err: any) {
        throw new Error(err.message || 'Failed to read file')
      }
    }
    return request(`/files/read?path=${encodeURIComponent(path)}`)
  },

  async writeFile(path: string, content: string): Promise<{ success: boolean; path: string }> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.writeFile(path, content)
        const res = JSON.parse(resStr)
        if (res.error || res.success === false) throw new Error(res.error || 'Failed to save file')
        return { success: true, path: res.path || path }
      } catch (err: any) {
        throw new Error(err.message || 'Failed to write file')
      }
    }
    return request('/files/write', {
      method: 'POST',
      body: JSON.stringify({ path, content })
    })
  },

  async createItem(path: string, is_dir = false, content = ''): Promise<{ success: boolean; path: string }> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.createItem(path, is_dir, content)
        const res = JSON.parse(resStr)
        if (res.error || res.success === false) throw new Error(res.error || 'Failed to create item')
        return { success: true, path: res.path || path }
      } catch (err: any) {
        throw new Error(err.message || 'Failed to create item')
      }
    }
    return request('/files/create', {
      method: 'POST',
      body: JSON.stringify({ path, is_dir, content })
    })
  },

  async renameItem(old_path: string, new_path: string): Promise<{ success: boolean; old_path: string; new_path: string }> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.renameItem(old_path, new_path)
        const res = JSON.parse(resStr)
        if (res.error || res.success === false) throw new Error(res.error || 'Failed to rename item')
        return { success: true, old_path: res.old_path || old_path, new_path: res.new_path || new_path }
      } catch (err: any) {
        throw new Error(err.message || 'Failed to rename item')
      }
    }
    return request('/files/rename', {
      method: 'POST',
      body: JSON.stringify({ old_path, new_path })
    })
  },

  async deleteItem(path: string): Promise<{ success: boolean }> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.deleteItem(path)
        const res = JSON.parse(resStr)
        if (res.error || res.success === false) throw new Error(res.error || 'Failed to delete item')
        return { success: true }
      } catch (err: any) {
        throw new Error(err.message || 'Failed to delete item')
      }
    }
    return request(`/files/delete?path=${encodeURIComponent(path)}`, {
      method: 'DELETE'
    })
  },

  async searchWorkspace(q: string): Promise<SearchResult[]> {
    if (window.AndroidBridge) {
      try {
        const resStr = window.AndroidBridge.searchWorkspace(q)
        return JSON.parse(resStr || '[]')
      } catch (err: any) {
        throw new Error(err.message || 'Failed to search')
      }
    }
    return request(`/files/search?q=${encodeURIComponent(q)}`)
  },

  // Recent files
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
    if (window.AndroidBridge) {
      return
    }
    await request('/files/recent', {
      method: 'POST',
      body: JSON.stringify({ path })
    })
  },

  // Image Upload
  async uploadImage(file: File, docDir?: string): Promise<{ success: boolean; url: string; filename: string }> {
    if (window.AndroidBridge) {
      try {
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
      } catch (err: any) {
        throw new Error(`Failed to upload image: ${err.message}`)
      }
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

  // Recovery
  async getRecoverySnapshots(): Promise<RecoverySnapshot[]> {
    if (window.AndroidBridge) {
      try {
        const raw = localStorage.getItem('marktext_recovery_snapshots')
        return raw ? JSON.parse(raw) : []
      } catch {
        return []
      }
    }
    return request('/recovery')
  },

  async saveRecovery(id: string, pathname: string, markdown: string, title?: string): Promise<void> {
    if (window.AndroidBridge) {
      try {
        const raw = localStorage.getItem('marktext_recovery_snapshots')
        const list: RecoverySnapshot[] = raw ? JSON.parse(raw) : []
        const existing = list.findIndex(s => s.id === id)
        const snapshot: RecoverySnapshot = {
          id,
          pathname,
          markdown,
          title: title || pathname || 'Untitled',
          saved_at: new Date().toISOString()
        }
        if (existing >= 0) {
          list[existing] = snapshot
        } else {
          list.push(snapshot)
        }
        localStorage.setItem('marktext_recovery_snapshots', JSON.stringify(list))
      } catch {}
      return
    }
    await request('/recovery', {
      method: 'POST',
      body: JSON.stringify({ id, pathname, markdown, title })
    })
  },

  async deleteRecovery(id: string): Promise<void> {
    if (window.AndroidBridge) {
      try {
        const raw = localStorage.getItem('marktext_recovery_snapshots')
        if (raw) {
          const list: RecoverySnapshot[] = JSON.parse(raw)
          const filtered = list.filter(s => s.id !== id)
          localStorage.setItem('marktext_recovery_snapshots', JSON.stringify(filtered))
        }
      } catch {}
      return
    }
    await request(`/recovery/${encodeURIComponent(id)}`, {
      method: 'DELETE'
    })
  },

  // Export
  async exportHtml(title: string, htmlContent: string, theme = 'light'): Promise<Blob> {
    const fullHtml = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${title}</title><meta name="viewport" content="width=device-width, initial-scale=1.0"><style>body{font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Helvetica,Arial,sans-serif;padding:24px;line-height:1.6;color:#333;background:#fff;max-width:800px;margin:0 auto;}</style></head><body>${htmlContent}</body></html>`
    if (window.AndroidBridge) {
      window.AndroidBridge.exportFile(`${title}.html`, fullHtml)
      return new Blob([fullHtml], { type: 'text/html' })
    }
    const response = await fetch(`${API_BASE}/export/html`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, html_content: htmlContent, theme })
    })
    if (!response.ok) throw new Error('Failed to export HTML')
    return response.blob()
  },

  async exportPdf(title: string, htmlContent: string, theme = 'light'): Promise<string> {
    const fullHtml = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${title}</title><meta name="viewport" content="width=device-width, initial-scale=1.0"><style>body{font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Helvetica,Arial,sans-serif;padding:24px;line-height:1.6;color:#333;background:#fff;}@media print{@page{margin:15mm;}}</style></head><body>${htmlContent}</body></html>`
    if (window.AndroidBridge) {
      window.AndroidBridge.printPage()
      return fullHtml
    }
    const response = await fetch(`${API_BASE}/export/pdf`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, html_content: htmlContent, theme })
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
          await navigator.share({
            files: [file],
            title: filename
          })
          return
        }
      } catch (err: any) {
        if (err.name === 'AbortError') return
      }
    }

    // Fallback: download the file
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

  async sharePdf(title: string, htmlContent: string): Promise<void> {
    if (window.AndroidBridge) {
      window.AndroidBridge.sharePdf(title)
      return
    }

    // Web fallback: open print dialog
    const fullHtml = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${title}</title><meta name="viewport" content="width=device-width, initial-scale=1.0"><style>body{font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Helvetica,Arial,sans-serif;padding:24px;line-height:1.6;color:#333;background:#fff;}@media print{@page{margin:15mm;}}</style></head><body>${htmlContent}</body></html>`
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
}
