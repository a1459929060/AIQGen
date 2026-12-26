import { get, post, put } from '../request'
import type { PageResult } from '../request'

export interface OptionDTO {
  key: string
  text: string
}

export interface DraftQuestionDTO {
  id?: string
  seqNo: number
  type: 'single' | 'multiple' | 'judge' | 'fill' | 'short'
  stem: string
  options: OptionDTO[]
  answer: string | string[]
  analysis?: string
  difficulty: string
  score: number
  knowledgePointIds: string[]
}

export interface GenerateResponse {
  recordId: string
  successCount: number
  failCount: number
  model?: string
  durationMs?: number
  errorMsg?: string
  questions: DraftQuestionDTO[]
}

export interface RecordVO {
  id: string
  businessType: string
  subjectId?: string
  questionCount: number
  successCount: number
  status: string
  errorMsg?: string
  durationMs?: number
  model?: string
  createdAt?: string
}

export interface RecordDetailVO extends RecordVO {
  questions: DraftQuestionDTO[]
}

/** 批量生成（同步长请求，65s 超时由 axios 控制） */
export function generateQuestions(data: {
  subjectId: string
  chapterId?: string
  knowledgePointIds: string[]
  questionType: string
  questionCount: number
  difficulty: string
  score: number
  extraRequirements?: string
}): Promise<GenerateResponse> {
  return post<GenerateResponse>('/generate/questions', data)
}

/** 基于题库原题生成变式题（同考点、不同情境） */
export function generateVariants(data: {
  questionId: string
  count: number
  difficulty?: string
  requirement?: string
}): Promise<GenerateResponse> {
  return post<GenerateResponse>('/generate/variants', data)
}

/** 保存草稿（整批） */
export function saveDraft(recordId: string, questions: Partial<DraftQuestionDTO>[]): Promise<void> {
  return put<void>(`/generate/drafts/${recordId}`, { questions })
}

/** 单题重新生成 */
export function regenerate(
  recordId: string,
  seqNo: number,
  reason?: string
): Promise<DraftQuestionDTO> {
  return post<DraftQuestionDTO>(`/generate/drafts/${recordId}/questions/${seqNo}/regenerate`, {
    reason
  })
}

/** 提交审核（团队→pending；个人→approved 直接入库） */
export function submitQuestions(recordId: string, seqNos: number[]): Promise<number> {
  return post<number>('/questions/submit', { recordId, seqNos })
}

/** 我的生成记录 */
export function listRecords(page: number, size: number): Promise<PageResult<RecordVO>> {
  return get<PageResult<RecordVO>>('/generate/records', { page, size })
}

export function getRecordDetail(id: string): Promise<RecordDetailVO> {
  return get<RecordDetailVO>(`/generate/records/${id}`)
}
