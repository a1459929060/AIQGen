import { get, post, put, del } from '../request'
import type { PageResult } from '../request'

export interface LlmConfigVO {
  baseUrl: string
  apiKeyMasked?: string
  model: string
  temperature: number
  maxTokens: number
  timeoutMs: number
  dailyQuota: number
  enabled: boolean
  scope?: string
  message?: string
}

export interface PromptTemplateVO {
  id: string
  type: string
  name: string
  systemPrompt: string
  userPrompt: string
  description?: string
  builtin: number
  enabled: number
  scope: 'platform' | 'private'
  updatedAt?: string
}

// ---------------- 模型配置 ----------------

export function getLlmConfig(): Promise<LlmConfigVO> {
  return get<LlmConfigVO>('/admin/llm/config')
}

export function saveLlmConfig(data: {
  baseUrl: string
  apiKey?: string
  model: string
  temperature: number
  maxTokens: number
  timeoutMs: number
  dailyQuota: number
  enabled: boolean
}): Promise<LlmConfigVO> {
  return put<LlmConfigVO>('/admin/llm/config', data)
}

export function testLlm(): Promise<LlmConfigVO> {
  return post<LlmConfigVO>('/admin/llm/test')
}

// ---------------- 提示词模板 ----------------

export function listTemplates(params?: { type?: string; keyword?: string }): Promise<PromptTemplateVO[]> {
  return get<PromptTemplateVO[]>('/admin/prompt-templates', params)
}

export function createTemplate(data: {
  type: string
  name: string
  systemPrompt: string
  userPrompt: string
  description?: string
  enabled?: boolean
}): Promise<PromptTemplateVO> {
  return post<PromptTemplateVO>('/admin/prompt-templates', data)
}

export function updateTemplate(
  id: string,
  data: {
    type: string
    name: string
    systemPrompt: string
    userPrompt: string
    description?: string
    enabled?: boolean
  }
): Promise<void> {
  return put<void>(`/admin/prompt-templates/${id}`, data)
}

export function updateTemplateStatus(id: string, enabled: boolean): Promise<void> {
  return put<void>(`/admin/prompt-templates/${id}/status`, undefined, { params: { enabled } })
}

export function deleteTemplate(id: string): Promise<void> {
  return del<void>(`/admin/prompt-templates/${id}`)
}

export function testTemplate(id: string, variables?: Record<string, string>): Promise<string> {
  return post<string>(`/admin/prompt-templates/${id}/test`, variables || {})
}

export function templateVariables(): Promise<{ name: string; description: string }[]> {
  return get<{ name: string; description: string }[]>('/admin/prompt-templates/variables')
}

// ---------------- 调用日志 ----------------

export interface LlmCallLogVO {
  id: string
  businessType: string
  model: string
  promptTokens: number
  completionTokens: number
  durationMs: number
  status: string
  errorMsg?: string
  userId: string
  creatorName?: string
  createdAt: string
}

export interface LlmCallLogDetailVO extends LlmCallLogVO {
  requestContent: string
  responseContent: string
}

export function listCallLogs(params: {
  businessType?: string
  status?: string
  keyword?: string
  page: number
  size: number
}): Promise<PageResult<LlmCallLogVO>> {
  return get<PageResult<LlmCallLogVO>>('/admin/llm/call-logs', params)
}

export function getCallLog(id: string): Promise<LlmCallLogDetailVO> {
  return get<LlmCallLogDetailVO>(`/admin/llm/call-logs/${id}`)
}
