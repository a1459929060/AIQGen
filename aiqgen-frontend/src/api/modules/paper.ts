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

/**
 * 导出试卷（下载文件）。
 * 使用原生 axios 以 blob 方式请求（绕开统一 JSON 拦截器），带 JWT。
 */
export async function exportPaper(id: string, format: 'docx' | 'pdf', includeAnswer: boolean): Promise<void> {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const token = localStorage.getItem('aiqgen_token')
  try {
    const resp = await axios.get(`${base}/papers/${id}/export`, {
      params: { format, includeAnswer },
      responseType: 'blob',
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      timeout: 120000
    })
    const disposition = (resp.headers['content-disposition'] || '') as string
    let filename = `试卷_${id}_${includeAnswer ? '教师卷' : '学生卷'}.${format}`
    const match = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
    if (match) {
      filename = decodeURIComponent(match[1])
    }
    const url = URL.createObjectURL(resp.data as Blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (error) {
    throw error
  }
}
