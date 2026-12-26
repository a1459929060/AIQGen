import { get, put, del } from '../request'
import type { PageResult } from '../request'

export interface QuestionOption {
  key: string
  text: string
}

export interface QuestionVO {
  id: string
  subjectId: string
  subjectName?: string
  chapterId?: string
  chapterName?: string
  type: 'single' | 'multiple' | 'judge' | 'fill' | 'short'
  difficulty: string
  score: number
  stem: string
  options: QuestionOption[]
  answer: string | string[]
  analysis?: string
  source?: string
  sourceQuestionId?: string
  status: 'pending' | 'approved' | 'rejected'
  onShelf: number
  creatorId: string
  creatorName?: string
  reviewerId?: string
  reviewedAt?: string
  rejectReason?: string
  knowledgePointIds: string[]
  knowledgePointNames: string[]
  createdAt?: string
  updatedAt?: string
}

export interface QuestionQuery {
  scope: 'all' | 'mine'
  subjectId?: string
  chapterId?: string
  knowledgePointIds?: string[]
  type?: string
  difficulty?: string
  status?: string
  keyword?: string
  page: number
  size: number
}

/** 题库检索分页 */
export function listQuestions(query: QuestionQuery): Promise<PageResult<QuestionVO>> {
  return get<PageResult<QuestionVO>>('/questions', {
    ...query,
    knowledgePointIds: query.knowledgePointIds?.length
      ? query.knowledgePointIds.join(',')
      : undefined
  })
}

export function getQuestion(id: string): Promise<QuestionVO> {
  return get<QuestionVO>(`/questions/${id}`)
}

export function updateQuestion(
  id: string,
  data: {
    stem: string
    options?: QuestionOption[]
    answer: string | string[]
    analysis?: string
    difficulty: string
    score: number
    knowledgePointIds?: string[]
  }
): Promise<QuestionVO> {
  return put<QuestionVO>(`/questions/${id}`, data)
}

export function deleteQuestion(id: string): Promise<void> {
  return del<void>(`/questions/${id}`)
}

export function updateShelf(id: string, onShelf: boolean): Promise<void> {
  return put<void>(`/questions/${id}/shelf`, { onShelf })
}

/** 管理端：审核列表（status 默认 pending；all 全部） */
export function listReviewQuestions(params: {
  status?: string
  subjectId?: string
  type?: string
  keyword?: string
  page: number
  size: number
}): Promise<PageResult<QuestionVO>> {
  return get<PageResult<QuestionVO>>('/admin/questions', params)
}

/** 管理端：审核 */
export function reviewQuestion(id: string, decision: 'approve' | 'reject', reason?: string): Promise<void> {
  return put<void>(`/admin/questions/${id}/review`, { decision, reason })
}
