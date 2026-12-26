import { get } from '../request'

export interface DayCount {
  date: string
  count: number
}

export interface NameCount {
  name: string
  count: number
}

export interface StatsOverviewVO {
  questionTotal: number
  questionApproved: number
  questionPending: number
  questionRejected: number
  questionOnShelf: number
  paperTotal: number
  paperDraft: number
  paperPublished: number
  genTotal: number
  genSuccess: number
  genPartial: number
  genFail: number
  genTotalQuestions: number
  genToday: number
  genSuccessRate: number
  genAvgDurationMs: number
  recentDays: DayCount[]
}

export interface AdminStatsVO {
  userTotal: number
  userActive: number
  userPending: number
  userDisabled: number
  questionTotal: number
  questionApproved: number
  questionPending: number
  questionRejected: number
  paperTotal: number
  paperDraft: number
  paperPublished: number
  genTotal: number
  genSuccess: number
  genSuccessRate: number
  genAvgDurationMs: number
  llmTodayCalls: number
  llmTotalCalls: number
  llmTotalTokens: number
  llmAvgDurationMs: number
  llmQuota: number
  llmQuotaUsed: number
  subjectDist: NameCount[]
  callTrend: DayCount[]
}

export function getStatsOverview(): Promise<StatsOverviewVO> {
  return get<StatsOverviewVO>('/stats/overview')
}

export function getAdminStats(): Promise<AdminStatsVO> {
  return get<AdminStatsVO>('/admin/stats/overview')
}
