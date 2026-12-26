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
  getFile?(): Promise<File>
  remove?(): Promise<void>
}

/**
 * 导出试卷。
 * - 优先使用 File System Access API（Chrome/Edge）弹出系统「另存为」对话框，自选保存位置与文件名；
 * - 若「另存为」写入被浏览器拒绝（createWritable 权限/环境限制），清理空文件后回退为
 *   服务端直链 + 隐藏 iframe 触发浏览器原生下载（不依赖用户手势、不被 blob 下载拦截）。
 * 返回：'saved' 已保存到用户选择的位置 / 'downloaded' 已交给浏览器下载 / 'cancelled' 用户取消。
 */
export async function exportPaper(
  id: string,
  format: 'docx' | 'pdf',
  includeAnswer: boolean,
  suggestedName?: string
): Promise<'saved' | 'downloaded' | 'cancelled'> {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const token = localStorage.getItem('aiqgen_token') || ''
  const roleName = includeAnswer ? '教师卷' : '学生卷'
  const fallbackName = (suggestedName || `试卷_${id}_${roleName}.${format}`).replace(/[\\/:*?"<>|]/g, '_')
  const mime =
    format === 'pdf'
      ? 'application/pdf'
      : 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'

  /**
   * 可靠回退：服务端直链（?token=）+ 隐藏 iframe 触发浏览器原生下载。
   * 响应为 Content-Disposition: attachment，浏览器直接走下载管理器，SPA 不跳转。
   */
  const navigationDownload = (): 'downloaded' => {
    const url = `${base}/papers/${id}/export?format=${format}&includeAnswer=${includeAnswer}&token=${encodeURIComponent(token)}`
    const frame = document.createElement('iframe')
    frame.style.display = 'none'
    frame.src = url
    document.body.appendChild(frame)
    window.setTimeout(() => frame.remove(), 60_000)
    return 'downloaded'
  }

  const picker = (window as unknown as {
    showSaveFilePicker?: (options: unknown) => Promise<FileSystemFileHandleLike>
  }).showSaveFilePicker
  if (typeof picker === 'function') {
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
      // 弹窗本身被禁止（无手势/权限）：直接走直链下载
      return navigationDownload()
    }
    if (!handle) {
      return 'cancelled'
    }

    try {
      const writable = await handle.createWritable()
      try {
        const resp = await axios.get(`${base}/papers/${id}/export`, {
          params: { format, includeAnswer },
          responseType: 'blob',
          headers: token ? { Authorization: `Bearer ${token}` } : {},
          timeout: 120000
        })
        await writable.write(resp.data as Blob)
        await writable.close()
        return 'saved'
      } catch (e) {
        // 下载/写入失败：放弃临时文件，避免留下空文件
        try {
          await writable.abort?.()
        } catch {
          /* ignore */
        }
        throw e
      }
    } catch (e) {
      // createWritable 被浏览器拒绝（权限/环境限制）：清理弹窗创建的空文件，改用直链下载
      try {
        const file = await handle.getFile?.()
        if (file && file.size === 0) {
          await handle.remove?.()
        }
      } catch {
        /* ignore */
      }
      console.warn('[export] createWritable 不可用，已回退直链下载：', e)
      return navigationDownload()
    }
  }

  return navigationDownload()
}
