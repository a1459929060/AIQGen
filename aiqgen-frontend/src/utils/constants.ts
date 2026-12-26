/**
 * 枚举与常量集中管理（约束规范 §3/§5：禁止在页面散落魔法值）
 */

/** 题型 */
export const QUESTION_TYPES = [
  { value: 'single', label: '单选题' },
  { value: 'multiple', label: '多选题' },
  { value: 'judge', label: '判断题' },
  { value: 'fill', label: '填空题' },
  { value: 'short', label: '简答题' }
] as const

export type QuestionType = (typeof QUESTION_TYPES)[number]['value']

/** 难度 */
export const DIFFICULTIES = [
  { value: 'easy', label: '容易', color: 'success' },
  { value: 'medium', label: '中等', color: 'warning' },
  { value: 'hard', label: '困难', color: 'danger' }
] as const

export type Difficulty = (typeof DIFFICULTIES)[number]['value']

/** 试题状态 */
export const QUESTION_STATUS = [
  { value: 'pending', label: '待审核' },
  { value: 'approved', label: '已通过' },
  { value: 'rejected', label: '已驳回' }
] as const

/** 题型默认分值 */
export const QUESTION_TYPE_DEFAULT_SCORE: Record<QuestionType, number> = {
  single: 2,
  multiple: 3,
  judge: 2,
  fill: 3,
  short: 10
}

/** 生成数量上限（与后端一致） */
export const MAX_GENERATE_COUNT = 10

/** 单选题干公式包裹符（KaTeX 渲染） */
export const LATEX_WRAPPER = '$'
