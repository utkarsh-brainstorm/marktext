import { defineStore } from 'pinia'
import { api } from '@/api'
import type { FileNode, RecentFile, SearchResult } from '@shared/types'

export const useWorkspaceStore = defineStore('workspace', {
  state: () => ({
    workspacePath: '',
    tree: [] as FileNode[],
    selectedPath: '',
    expandedPaths: new Set<string>(),
    recentFiles: [] as RecentFile[],
    searchResults: [] as SearchResult[],
    searchQuery: '',
    isLoading: false,
    isSearching: false
  }),

  actions: {
    async loadWorkspace() {
      this.isLoading = true
      try {
        const info = await api.getWorkspace()
        this.workspacePath = info.workspace_path
        this.tree = info.tree
        // Expand root top-level directories by default
        for (const item of this.tree) {
          if (item.is_dir) {
            this.expandedPaths.add(item.path)
          }
        }
      } catch (err) {
        console.error('Failed to load workspace:', err)
      } finally {
        this.isLoading = false
      }
    },

    async refreshTree() {
      try {
        const tree = await api.getFiles()
        this.tree = tree
      } catch (err) {
        console.error('Failed to refresh tree:', err)
      }
    },

    toggleExpand(path: string) {
      if (this.expandedPaths.has(path)) {
        this.expandedPaths.delete(path)
      } else {
        this.expandedPaths.add(path)
      }
    },

    isExpanded(path: string): boolean {
      return this.expandedPaths.has(path)
    },

    selectPath(path: string) {
      this.selectedPath = path
    },

    async createFile(path: string, content = ''): Promise<string> {
      await api.createItem(path, false, content)
      await this.refreshTree()
      return path
    },

    async createFolder(path: string): Promise<string> {
      await api.createItem(path, true)
      await this.refreshTree()
      this.expandedPaths.add(path)
      return path
    },

    async rename(oldPath: string, newPath: string) {
      await api.renameItem(oldPath, newPath)
      await this.refreshTree()
    },

    async delete(path: string) {
      await api.deleteItem(path)
      await this.refreshTree()
    },

    async loadRecentFiles(limit = 15) {
      try {
        this.recentFiles = await api.getRecentFiles(limit)
      } catch (err) {
        console.error('Failed to load recent files:', err)
      }
    },

    async fetchRecent(limit = 15) {
      return this.loadRecentFiles(limit)
    },

    async fetchTree() {
      return this.refreshTree()
    },

    async search(query: string) {
      this.searchQuery = query
      if (!query || query.trim().length === 0) {
        this.searchResults = []
        return
      }
      this.isSearching = true
      try {
        this.searchResults = await api.searchWorkspace(query)
      } catch (err) {
        console.error('Workspace search failed:', err)
      } finally {
        this.isSearching = false
      }
    }
  }
})
