export const SUPPORTED_TEXT_EXTENSIONS = [
  '.md',
  '.markdown',
  '.mdown',
  '.mkdn',
  '.mmd',
  '.mkd',
  '.mdwn',
  '.mdtxt',
  '.mdtext',
  '.txt',
  '.text'
] as const

export function isSupportedTextFilename(filename: string): boolean {
  if (!filename) return false
  const lower = filename.toLowerCase().trim()
  return SUPPORTED_TEXT_EXTENSIONS.some((ext) => lower.endsWith(ext))
}

export interface FileNode {
  name: string
  path: string
  is_dir: boolean
  size?: number
  modified?: number
  children?: FileNode[]
}

export interface FileDocument {
  path: string
  name: string
  content: string
  size?: number
  modified?: number
  external_uri?: string
  read_only?: boolean
}

export interface TabState {
  id: string
  path: string
  filename: string
  markdown: string
  isModified: boolean
  isSaved: boolean
  externalUri?: string
  wordCount: {
    words: number
    lines: number
    characters: number
  }
}

export interface RecentFile {
  path: string
  name: string
  opened_at?: string
}

export interface RecoverySnapshot {
  id: string
  pathname: string
  markdown: string
  title: string
  timestamp: number
  saved_at?: string
}

export interface EditorSettings {
  theme: string
  fontSize: number
  fontFamily: string
  codeFontFamily: string
  lineHeight: number
  tabSize: number
  focusMode: boolean
  typewriterMode: boolean
  sourceCodeMode: boolean
  autosave: boolean
  autosaveInterval: number // in seconds
  showLineNumbers: boolean
  wrapCodeBlocks: boolean
  showFormatBar: boolean
}

export interface SearchMatch {
  line: number
  text: string
}

export interface SearchResult {
  path: string
  name: string
  matches: SearchMatch[]
}

export interface WorkspaceStats {
  workspace_path: string
  file_count: number
  folder_count: number
  total_bytes: number
}
