import { get, post, put, del } from '../request'

export interface KnowledgePointNode {
  id: string
  name: string
  description?: string
}

export interface ChapterNode {
  id: string
  name: string
  knowledgePoints: KnowledgePointNode[]
}

export interface SubjectNode {
  id: string
  name: string
  code?: string
  scope: 'platform' | 'private'
  chapters: ChapterNode[]
}

export interface KnowledgePointVO {
  id: string
  chapterId: string
  subjectId: string
  name: string
  description?: string
}

export interface SubjectAdminVO {
  id: string
  name: string
  code?: string
  sort: number
  enabled: number
  scope: 'platform' | 'private'
  createdAt?: string
}

export interface ChapterAdminVO {
  id: string
  subjectId: string
  name: string
  sort: number
  scope: 'platform' | 'private'
}

export interface KpAdminVO {
  id: string
  chapterId: string
  subjectId: string
  name: string
  description?: string
  sort: number
  scope: 'platform' | 'private'
}

// ---------------- 教师端 ----------------

export function getSubjectTree(): Promise<SubjectNode[]> {
  return get<SubjectNode[]>('/subjects/tree')
}

export function listKnowledgePoints(params: {
  subjectId?: string
  chapterId?: string
  keyword?: string
}): Promise<KnowledgePointVO[]> {
  return get<KnowledgePointVO[]>('/knowledge-points', params)
}

// ---------------- 管理端 ----------------

export function listAdminSubjects(): Promise<SubjectAdminVO[]> {
  return get<SubjectAdminVO[]>('/admin/subjects')
}

export function createSubject(data: {
  name: string
  code?: string
  sort?: number
  enabled?: boolean
}): Promise<SubjectAdminVO> {
  return post<SubjectAdminVO>('/admin/subjects', data)
}

export function updateSubject(
  id: string,
  data: { name: string; code?: string; sort?: number; enabled?: boolean }
): Promise<void> {
  return put<void>(`/admin/subjects/${id}`, data)
}

export function deleteSubject(id: string): Promise<void> {
  return del<void>(`/admin/subjects/${id}`)
}

export function listAdminChapters(subjectId: string): Promise<ChapterAdminVO[]> {
  return get<ChapterAdminVO[]>('/admin/chapters', { subjectId })
}

export function createChapter(data: { subjectId: string; name: string; sort?: number }): Promise<ChapterAdminVO> {
  return post<ChapterAdminVO>('/admin/chapters', data)
}

export function updateChapter(id: string, data: { subjectId: string; name: string; sort?: number }): Promise<void> {
  return put<void>(`/admin/chapters/${id}`, data)
}

export function deleteChapter(id: string): Promise<void> {
  return del<void>(`/admin/chapters/${id}`)
}

export function listAdminKps(params: { chapterId?: string; subjectId?: string }): Promise<KpAdminVO[]> {
  return get<KpAdminVO[]>('/admin/knowledge-points', params)
}

export function createKp(data: {
  chapterId: string
  name: string
  description?: string
  sort?: number
}): Promise<KpAdminVO> {
  return post<KpAdminVO>('/admin/knowledge-points', data)
}

export function updateKp(
  id: string,
  data: { chapterId: string; name: string; description?: string; sort?: number }
): Promise<void> {
  return put<void>(`/admin/knowledge-points/${id}`, data)
}

export function deleteKp(id: string): Promise<void> {
  return del<void>(`/admin/knowledge-points/${id}`)
}
