import axios from 'axios'
import { get, post, put, del } from '../request'
import type { PageResult } from '../request'

export interface PaperVO {
  id: string
  title: string
  description?: string
  totalScore: number
  status: 'draft' | 'published'
  creatorId: string
  creatorName?: string
  questionCount: number
  createdAt?: string
  updatedAt?: string
}

export interface PaperQuestionVO {
  id: string
  questionId: string
  sort: number
  score: number
  type: 'single' | 'multiple' | 'judge' | 'fill' | 'short'
  difficulty: string
  stem: string
  options: { key: string; text: string }[]
  answer: string | string[]
  analysis?: string
  knowledgePointNames?: string[]
}

export interface PaperDetailVO extends PaperVO {
  questions: PaperQuestionVO[]
}

export interface AutoSection {
  type: string
  count: number
  score: number
}

export interface AutoPaperRequest {
  title: string
  description?: string
  subjectId: string
  chapterId?: string
  knowledgePointIds?: string[]
  sections: AutoSection[]
  difficultyRatio?: { easy: number; medium: number; hard: number }
}

export interface AutoPaperResult {
  paper: PaperDetailVO
  notes: string[]
}

export function listPapers(params: {
  keyword?: string
  status?: string
  page: number
  size: number
}): Promise<PageResult<PaperVO>> {
  return get<PageResult<PaperVO>>('/papers', params)
}

export function getPaper(id: string): Promise<PaperDetailVO> {
  return get<PaperDetailVO>(`/papers/${id}`)
}

export function createPaper(data: {
  title: string
  description?: string
  questionIds: string[]
}): Promise<PaperDetailVO> {
  return post<PaperDetailVO>('/papers', data)
}

export function autoPaper(data: AutoPaperRequest): Promise<AutoPaperResult> {
  return post<AutoPaperResult>('/papers/auto', data)
}

export function updatePaper(
  id: string,
  data: {
    title?: string
    description?: string
    items?: { questionId: string; score: number }[]
  }
): Promise<PaperDetailVO> {
  return put<PaperDetailVO>(`/papers/${id}`, data)
}

export function updatePaperStatus(id: string, status: 'draft' | 'published'): Promise<PaperDetailVO> {
  return put<PaperDetailVO>(`/papers/${id}/status`, { status })
}

export function deletePaper(id: string): Promise<void> {
  return del<void>(`/papers/${id}`)
}

/** File System Access API 最小类型（TS 默认 lib 未包含 showSaveFilePicker） */
interface FileSystemWritableLike {
  write(data: Blob): Promise<void>
  close(): Promise<void>
  abort?(): Promise<void>
}
interface FileSystemFileHandleLike {
  createWritable(): Promise<FileSystemWritableLike>
}

/**
 * 导出试卷。
 * - 优先使用 File System Access API（Chrome/Edge）弹出系统「另存为」对话框，自选保存位置与文件名；
 * - 不支持的浏览器回退为普通下载（保存到浏览器默认下载目录）。
 * 返回：'saved' 已保存到用户选择的位置 / 'downloaded' 已下载到默认目录 / 'cancelled' 用户取消。
 */
export async function exportPaper(
  id: string,
  format: 'docx' | 'pdf',
  includeAnswer: boolean,
  suggestedName?: string
): Promise<'saved' | 'downloaded' | 'cancelled'> {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const token = localStorage.getItem('aiqgen_token')
  const roleName = includeAnswer ? '教师卷' : '学生卷'
  const fallbackName = (suggestedName || `试卷_${id}_${roleName}.${format}`).replace(/[\\/:*?"<>|]/g, '_')
  const mime =
    format === 'pdf'
      ? 'application/pdf'
      : 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
  const authHeaders = token ? { Authorization: `Bearer ${token}` } : {}
  const fetchBlob = () =>
    axios.get(`${base}/papers/${id}/export`, {
      params: { format, includeAnswer },
      responseType: 'blob',
      headers: authHeaders,
      timeout: 120000
    })

  /** 回退：普通下载（浏览器默认下载目录） */
  const downloadFallback = async (): Promise<'downloaded'> => {
    const resp = await fetchBlob()
    const url = URL.createObjectURL(resp.data as Blob)
    const a = document.createElement('a')
    a.href = url
    a.download = fallbackName
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
    return 'downloaded'
  }

  const picker = (window as unknown as { showSaveFilePicker?: (options: unknown) => Promise<FileSystemFileHandleLike> })
    .showSaveFilePicker
  if (typeof picker === 'function') {
    // 先弹「另存为」对话框（必须在用户点击手势内调用），再请求文件流写入
    let handle: FileSystemFileHandleLike | null = null
    try {
      handle = await picker({
        suggestedName: fallbackName,
        types: [
          {
            description: format === 'pdf' ? 'PDF 文档' : 'Word 文档',
            accept: { [mime]: ['.' + format] }
          }
        ]
      })
    } catch (e: unknown) {
      if ((e as { name?: string })?.name === 'AbortError') {
        return 'cancelled'
      }
      throw e
    }
    if (!handle) {
      return 'cancelled'
    }
    // 重要：createWritable 必须在用户手势仍有效时调用，不能等 axios 下载完成后再调
    // （否则 Chrome 会报 "createWritable ... not allowed ... in the current context"）
    let writable: FileSystemWritableLike
    try {
      writable = await handle.createWritable()
    } catch {
      // 个别浏览器/上下文不允许 createWritable：自动回退为默认下载
      return downloadFallback()
    }
    try {
      const resp = await fetchBlob()
      await writable.write(resp.data as Blob)
      await writable.close()
      return 'saved'
    } catch (e) {
      // 写入失败时放弃临时文件，避免留下空文件
      try {
        await writable.abort?.()
      } catch {
        /* ignore */
      }
      throw e
    }
  }

  return downloadFallback()
}
